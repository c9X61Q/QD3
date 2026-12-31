package dev.qd3

import android.app.Activity
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.recyclerview.widget.AIORecycleView
import com.tencent.mobileqq.aio.input.edit.AIOEditText

/** Uses the system IME and the production action with synthetic chat data. */
internal class ChatKeyboardProbe(
    private val activity: Activity,
    private val styles: Styles,
    private val actions: Actions
) {
    fun show(root: LinearLayout) {
        fun visible() = root.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
        fun await(label: String, ready: () -> Boolean, run: () -> Unit) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            fun poll() {
                if (ready()) run()
                else {
                    check(SystemClock.uptimeMillis() < deadline) { "Timed out: $label" }
                    root.postDelayed({ poll() }, 40)
                }
            }
            poll()
        }
        val imeType = WindowInsets.Type.ime()
        val manager = activity.getSystemService(InputMethodManager::class.java)
        fun showIme(editor: EditText, label: String, run: () -> Unit) {
            val controller = checkNotNull(editor.windowInsetsController)
            var controllable = false
            val listener = WindowInsetsController.OnControllableInsetsChangedListener { _, types ->
                controllable = types and imeType != 0
            }
            controller.addOnControllableInsetsChangedListener(listener)
            var lastShow = -1_000L
            // The previous test screen can still be releasing its IME control when this
            // Activity receives focus. Wait for the editor, and retry a cancelled request.
            await(label, {
                if (!visible() && editor.hasFocus() && editor.hasWindowFocus() &&
                    manager.isActive(editor) && (controllable || SystemClock.uptimeMillis() - lastShow >= 500)) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastShow >= 250) {
                        controller.show(imeType)
                        lastShow = now
                    }
                }
                visible()
            }) {
                controller.removeOnControllableInsetsChangedListener(listener)
                run()
            }
        }

        val p = styles.p
        val history = AIORecycleView(activity).apply {
            addView(TextView(context).apply {
                text = (1..30).joinToString("\n\n") { "历史消息 $it" }
                setTextColor(p.text)
                setPadding(p.dp(16), p.dp(8), p.dp(16), 0)
            })
        }
        val otherList = ScrollView(activity)
        val otherInput = EditText(activity).apply { id = Target.INPUT; hint = "无关输入框" }
        val draft = "未发送的测试草稿"
        val input = AIOEditText(activity).apply { hint = "聊天输入框"; setText(draft); setSelection(2) }

        root.addView(history, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(otherList, -1, p.dp(8))
        root.addView(otherInput, -1, -2)
        root.addView(input, -1, -2)
        styles.input(input)

        await("window focus", { root.hasWindowFocus() }) {
            check(otherInput.requestFocus())
            showIme(otherInput, "IME shown for unrelated editor") {
                input.id = View.NO_ID
                actions.scroll(history, 1, styles)
                root.postDelayed({
                    check(visible() && activity.currentFocus === otherInput)
                    otherInput.id = View.NO_ID
                    input.id = Target.INPUT
                    check(input.requestFocus())
                    showIme(input, "IME shown for chat composer") {
                        check(chatInputForDrag(history, 1, true) === input)
                        check(chatInputForDrag(history, 1, false) == null)
                        actions.scroll(otherList, 1, styles)
                        actions.scroll(history, 0, styles)
                        actions.scroll(history, 2, styles)
                        root.postDelayed({
                            check(visible() && activity.currentFocus === input)
                            actions.scroll(history, 1, styles)
                            await("drag hides IME", { !visible() }) {
                                check(activity.currentFocus === input && input.text.toString() == draft)
                                check(input.selectionStart == 2 && input.selectionEnd == 2)
                                actions.scroll(history, 1, styles)
                                showIme(input, "IME can be reopened") {
                                    Log.i("QD3Probe", "PASS chat keyboard drag-only preserves draft caret and focus night=" + p.night)
                                }
                            }
                        }, 500)
                    }
                }, 500)
            }
        }
    }
}
