package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

internal class SecondaryProbe(private val activity: Activity, private val styles: Styles) {
    private val s = SecondaryStyles(styles)
    private val p = styles.p

    private fun text(value: String) = TextView(activity).apply {
        text = value
        gravity = Gravity.CENTER_VERTICAL
    }
    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }

    fun show(root: LinearLayout, name: String) {
        val content = column().apply { setPaddingRelative(p.dp(16), 0, p.dp(16), 0) }
        root.addView(content, -1, -1)
        when (name) {
            "search" -> search(root, content)
            "settings" -> settings(content)
            "profile" -> profile(content)
        }
    }

    private fun search(root: LinearLayout, content: LinearLayout) {
        val bar = line().apply { id = Target.SEARCH_PAGE_BAR }
        val field = FrameLayout(activity)
        val bg = View(activity).apply { id = Target.SEARCH_BG }
        val input = EditText(activity).apply {
            id = Target.SEARCH_INPUT
            hint = "搜索消息、联系人和群聊"
            isSingleLine = true
            showSoftInputOnFocus = false
            background = null
            setPaddingRelative(p.dp(16), 0, p.dp(44), 0)
            compoundDrawablePadding = p.dp(12)
            setCompoundDrawablesRelativeWithIntrinsicBounds(Symbol(Mark.SEARCH, p.muted, width = p.dp(24)),
                null, null, null)
        }
        val clear = ImageView(activity).apply {
            id = Target.SEARCH_CLEAR
            contentDescription = "清除搜索内容"
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(Symbol(Mark.ADD, p.text, width = p.dp(20)))
            rotation = 45f
            setOnClickListener { input.text.clear() }
        }
        field.addView(bg, -1, -1)
        field.addView(input, -1, -1)
        field.addView(clear, FrameLayout.LayoutParams(p.dp(48), -1, Gravity.END))
        bar.addView(field, LinearLayout.LayoutParams(0, p.dp(56), 1f))
        var cancels = 0
        val cancel = text("取消").apply {
            id = Target.SEARCH_CANCEL
            gravity = Gravity.CENTER
            setOnClickListener {
                cancels++
                input.clearFocus()
                root.requestFocus()
            }
        }
        bar.addView(cancel, p.dp(64), p.dp(48))
        s.search(bar)
        trackSearchFocus(bar)
        content.addView(bar, -1, p.dp(72))
        val emptyTitle = text("没有搜索结果")
        s.title(emptyTitle)
        content.addView(emptyTitle, -1, p.dp(56))
        val explanation = text("试试其他关键词，或返回查看最近搜索。")
        s.settingsDetail(explanation)
        content.addView(explanation, -1, p.dp(48))
        root.post {
            root.requestFocus()
            check(!bg.isActivated && pixel(bg.background, bg.width, bg.height) == p.container)
            check(input.requestFocus())
            input.setText("周末徒步")
            input.setSelection(2)
            s.search(bar) // The host can renew style during a state change.
            check(input.hasFocus() && bg.isActivated && input.selectionStart == 2)
            check(pixel(bg.background, bg.width, bg.height) == p.high)
            check(clear.performClick() && input.length() == 0 && input.hasFocus())
            check(cancel.performClick() && cancels == 1)
            root.post {
                check(!input.hasFocus() && !bg.isActivated) {
                    "Search remained focused after cancel (input=${input.hasFocus()}, field=${bg.isActivated})"
                }
                check(input.requestFocus())
                input.setText("周末徒步")
                Log.i("QD3Probe", "PASS secondary search night=" + p.night)
            }
        }
    }

    private fun settings(content: LinearLayout) {
        val header = text("设置")
        s.title(header)
        content.addView(header, -1, p.dp(64))
        var launches = 0
        var toggles = 0
        lateinit var toggle: Switch
        val labels = listOf("通用", "消息通知", "隐私与权限")
        for ((i, value) in labels.withIndex()) {
            val row = line().apply { setPaddingRelative(p.dp(24), 0, p.dp(24), 0) }
            val label = text(value).apply { id = Target.SETTINGS_LABEL }
            s.settingsTitle(label)
            row.addView(label, LinearLayout.LayoutParams(0, -1, 1f))
            if (i == 1) {
                toggle = Switch(activity).apply {
                    showText = false
                    contentDescription = value
                    trackDrawable = SwitchPart(geometry(52, 32), p, false)
                    thumbDrawable = SwitchPart(geometry(24, 32), p, true)
                    setOnCheckedChangeListener { _, _ -> toggles++ }
                }
                row.addView(toggle, p.dp(64), p.dp(52))
            } else {
                row.addView(text("›").apply { s.settingsDetail(this) }, p.dp(16), -1)
                row.setOnClickListener { launches++ }
            }
            s.settingsTile(row, top = i == 0, bottom = i == labels.lastIndex)
            check(row.paddingStart == p.dp(24))
            content.addView(row, -1, p.dp(64))
        }
        content.post {
            check(content.getChildAt(1).performClick() && launches == 1)
            check(!toggle.isChecked)
            toggle.performClick()
            check(toggle.isChecked && toggles == 1)
            val info: AccessibilityNodeInfo = toggle.createAccessibilityNodeInfo()
            check(info.isCheckable && info.isChecked)
            checkSwitchPart()
            Log.i("QD3Probe", "PASS secondary settings night=" + p.night)
        }
    }

    private fun profile(content: LinearLayout) {
        val header = text("个人资料")
        s.title(header)
        content.addView(header, -1, p.dp(64))
        val cover = text("虚构资料封面").apply {
            gravity = Gravity.CENTER
            setTextColor(p.onTertiaryContainer)
            background = styles.shape(p.tertiaryContainer, 24)
        }
        val oldCover = cover.background
        content.addView(cover, -1, p.dp(168))
        val name = text("林澈")
        s.title(name)
        content.addView(name, -1, p.dp(64))
        val details = text("备注和资料").apply { setPaddingRelative(p.dp(24), 0, p.dp(24), 0) }
        s.settingsTile(details, top = true, bottom = true)
        s.settingsTitle(details)
        content.addView(details, -1, p.dp(60))
        content.addView(View(activity), -1, p.dp(18))
        val actions = line()
        var clicks = 0
        val first = Button(activity).apply { text = "更多操作"; setOnClickListener { clicks += 10 } }
        val send = Button(activity).apply { text = "进入会话"; setOnClickListener { clicks++ } }
        s.profileAction(first, primary = false, mode = 0)
        s.profileAction(send, primary = true, mode = 0)
        actions.addView(first, LinearLayout.LayoutParams(0, p.dp(48), 1f).apply { marginEnd = p.dp(8) })
        actions.addView(send, LinearLayout.LayoutParams(0, p.dp(48), 1f))
        content.addView(actions, -1, p.dp(56))
        content.post {
            check(cover.background === oldCover)
            val enabled = intArrayOf(android.R.attr.state_enabled)
            first.background.state = enabled
            send.background.state = enabled
            check(pixel(first.background, first.width, first.height) == p.secondaryContainer)
            check(pixel(send.background, send.width, send.height) == p.primary)
            s.profileAction(send, primary = true, mode = 2)
            send.background.state = enabled
            check(pixel(send.background, send.width, send.height) == p.high)
            send.isEnabled = false
            check(send.currentTextColor == p.muted)
            send.isEnabled = true
            s.profileAction(send, primary = true, mode = 0)
            check(first.performClick() && send.performClick() && clicks == 11)
            Log.i("QD3Probe", "PASS secondary profile night=" + p.night)
        }
    }

    private fun geometry(w: Int, h: Int) = GradientDrawable().apply {
        setColor(Color.TRANSPARENT)
        setSize(p.dp(w), p.dp(h))
    }

    private fun checkSwitchPart() {
        val source = geometry(52, 32).apply { setPadding(2, 4, 6, 8) }
        val track = SwitchPart(source, p, false)
        val thumb = SwitchPart(source, p, true)
        val enabled = intArrayOf(android.R.attr.state_enabled)
        val checked = enabled + android.R.attr.state_checked
        check(track.intrinsicWidth == source.intrinsicWidth && thumb.intrinsicHeight == source.intrinsicHeight)
        check(track.getPadding(Rect()) && Rect().also { track.getPadding(it) } == Rect(2, 4, 6, 8))
        track.state = checked
        check(pixel(track, p.dp(52), p.dp(32)) == p.primary)
        track.state = enabled
        check(pixel(track, p.dp(52), p.dp(32)) == p.high)
        track.state = intArrayOf()
        check(pixel(track, p.dp(52), p.dp(32)) == p.container)
        thumb.state = checked
        check(pixel(thumb, p.dp(24), p.dp(32)) == p.onPrimary)
        thumb.state = enabled
        check(pixel(thumb, p.dp(24), p.dp(32)) == p.outline)
    }

    private fun pixel(drawable: Drawable, w: Int, h: Int): Int {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bounds = Rect(drawable.bounds)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(Canvas(bmp))
        drawable.bounds = bounds
        return bmp.getPixel(w / 2, h / 2).also { bmp.recycle() }
    }
}
