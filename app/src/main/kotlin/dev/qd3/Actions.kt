package dev.qd3

import android.app.Activity
import android.os.Build
import android.view.accessibility.AccessibilityManager
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import java.lang.ref.WeakReference
import java.util.WeakHashMap

internal class Actions {
    private val buttons = WeakHashMap<View, WeakReference<TopButton>>()
    private var handledDown = -1L

    fun key(activity: Activity, e: KeyEvent): Boolean {
        if (e.keyCode != KeyEvent.KEYCODE_ENTER) return false
        if (e.downTime == handledDown) {
            if (e.action == KeyEvent.ACTION_UP) handledDown = -1L
            return true
        }
        if (e.action != KeyEvent.ACTION_DOWN || e.repeatCount != 0 ||
            !e.hasModifiers(KeyEvent.META_CTRL_ON) || e.isCanceled) return false
        val input = activity.currentFocus ?: return false
        if (input.id != Target.INPUT || !input.isShown || input.javaClass.name != Target.EDIT)
            return false
        // Never search the whole window for send buttons or inspect the message.
        val composer = input.parent as? View ?: return false
        val send = composer.findViewById<View>(Target.SEND) ?: return false
        if (send.javaClass.name != Target.BUTTON || !send.isShown || !send.isEnabled ||
            !send.isClickable || send.alpha <= 0 || !send.isAttachedToWindow) return false
        handledDown = e.downTime
        send.performClick()
        return true
    }

    fun scroll(list: View, state: Int, styles: Styles) {
        if (!list.isAttachedToWindow || !list.isShown) return
        if (state == 1) {
            dismissSearch(list)
            dismissChatKeyboard(list, state)
        }
        if (list.id != Target.LIST || list.javaClass.name != Target.CHATS) return
        var button = buttons[list]?.get()
        val show = state == 0 && list.canScrollVertically(-1) && list.height > 0 &&
            list.javaClass.getMethod("computeVerticalScrollOffset").invoke(list) as Int >= list.height
        if (button == null && show) {
            val frame = generateSequence(list.parent as? View) { it.parent as? View }
                .take(6).firstOrNull { it.id == Target.FRAME || it.id == Target.FRAME_ROOT }
                as? FrameLayout ?: return
            val p = styles.p
            val params = FrameLayout.LayoutParams(p.dp(48), p.dp(48), Gravity.END or Gravity.BOTTOM)
            params.marginEnd = p.dp(16)
            params.bottomMargin = p.dp(88)
            button = TopButton(list, styles)
            frame.addView(button, params)
            buttons[list] = WeakReference(button)
            list.addOnAttachStateChangeListener(button)
        }
        button?.showTemporarily(show)
    }

    private fun dismissSearch(list: View) {
        val focus = list.rootView.findFocus() ?: return
        if (focus.id != Target.SEARCH_INPUT || !focus.isShown) return
        val inSearch = generateSequence(focus.parent as? View) { it.parent as? View }
            .any { it.javaClass.name == Target.SEARCH }
        if (inSearch) list.context.getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(focus.windowToken, 0)
    }

    private fun dismissChatKeyboard(list: View, state: Int) {
        if (list.javaClass.name != Target.CHAT_HISTORY) return
        val keyboard = list.context.getSystemService(InputMethodManager::class.java) ?: return
        val imeVisible = if (Build.VERSION.SDK_INT >= 30) {
            list.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
        } else {
            keyboard.isActive
        }
        val input = chatInputForDrag(list, state, imeVisible) ?: return
        if (Build.VERSION.SDK_INT >= 30) input.windowInsetsController?.hide(WindowInsets.Type.ime())
        else keyboard.hideSoftInputFromWindow(input.windowToken, 0)
    }

    private inner class TopButton(list: View, styles: Styles) :
        View(list.context), View.OnAttachStateChangeListener {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = styles.p.text
            strokeWidth = styles.p.dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
        }

        init {
            val jump = list.javaClass.getMethod("scrollToPosition", Int::class.javaPrimitiveType)
            contentDescription = "回到会话顶部"
            isFocusable = true
            elevation = styles.p.dp(3).toFloat()
            background = styles.ripple(styles.shape(styles.p.secondaryContainer, 16))
            setOnClickListener {
                visibility = GONE
                if (list.isShown) attempt { jump.invoke(list, 0) }
            }
        }

        private val hide = Runnable {
            if (!isPressed && !isFocused && !isAccessibilityFocused) {
                visibility = GONE
            }
        }

        fun showTemporarily(show: Boolean) {
            removeCallbacks(hide)
            visibility = if (show) VISIBLE else GONE
            if (!show) return
            val manager = context.getSystemService(AccessibilityManager::class.java)
            val delay = if (Build.VERSION.SDK_INT >= 29 && manager != null) {
                manager.getRecommendedTimeoutMillis(3200, AccessibilityManager.FLAG_CONTENT_CONTROLS)
            } else 3200
            if (manager?.isTouchExplorationEnabled != true) postDelayed(hide, delay.toLong())
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                scaleX = .64f
                scaleY = .64f
                animate().scaleX(1f).scaleY(1f).setDuration(360).setInterpolator(spring).start()
            }
        }

        override fun getAccessibilityClassName() = "android.widget.Button"
        override fun onDraw(canvas: Canvas) {
            val x = width * .5f
            val y = height * .5f
            val s = width / 6f
            canvas.drawLine(x, y-s, x, y+s, paint)
            canvas.drawLine(x, y-s, x-s, y, paint)
            canvas.drawLine(x, y-s, x+s, y, paint)
        }
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) {
            v.removeOnAttachStateChangeListener(this)
            removeCallbacks(hide)
            buttons.remove(v)
            visibility = GONE
            (parent as? FrameLayout)?.let { frame -> frame.post { frame.removeView(this) } }
        }
    }
}

internal fun chatInputForDrag(list: View, state: Int, imeVisible: Boolean): View? {
    if (state != 1 || !imeVisible || list.javaClass.name != Target.CHAT_HISTORY ||
        !list.isAttachedToWindow || !list.isShown || !list.hasWindowFocus()
    ) return null
    val input = list.rootView.findFocus() ?: return null
    return input.takeIf { it.id == Target.INPUT && it.javaClass.name == Target.EDIT && it.isShown }
}
