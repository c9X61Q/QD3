package dev.qd3

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

internal class ChatAndSettingsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private fun dp(n: Int) = p.dp(n)
    private fun text(value: String) = TextView(activity).apply {
        text = value
        textSize = 16f
        setTextColor(p.text)
    }

    fun show(root: LinearLayout, section: String, rtl: Boolean) {
        root.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        verifyHooks()
        when (section) {
            "chat-grouping" -> groups(root)
            "avatar-menu" -> menu(root)
            "account-security" -> account(root)
            else -> error("Unknown coverage case")
        }
        root.postDelayed({
            check(root.childCount > 0)
            Log.i("QD3Probe", "PASS $section rtl=$rtl night=${p.night} font=${activity.resources.configuration.fontScale}")
        }, 500L)
    }

    private fun groups(root: LinearLayout) {
        val alice = ChatGroupEntry(2, "fixture-room", "a", false, 1_000, 50, true, false)
        val continuation = alice.copy(seconds = 1_017, sequence = 51)
        check(chatPresentation(continuation, alice, null) == ChatRowPresentation.GROUP_CONTINUATION)
        check(chatPresentation(continuation, null, alice) == ChatRowPresentation.GROUP_CONTINUATION)
        check(chatPresentation(continuation, alice.copy(sender = "b"), null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation, alice.copy(peer = "other"), null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation, alice.copy(text = false), null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation, alice.copy(outgoing = true), null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation, alice.copy(seconds = 0), null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation.copy(startsWithDate = true), alice, null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation.copy(chatType = 1), null, null) == ChatRowPresentation.PRIVATE)
        check(chatPresentation(continuation.copy(seconds = alice.seconds), alice, null) == ChatRowPresentation.GROUP_CONTINUATION)
        check(chatPresentation(continuation.copy(seconds = 1_140), alice, null) == ChatRowPresentation.GROUP_CONTINUATION)
        check(chatPresentation(continuation, null, null) == ChatRowPresentation.ORIGINAL)
        check(chatPresentation(continuation, alice.copy(sender = "b"), alice) == ChatRowPresentation.ORIGINAL)
        val layout = ChatGroupLayout()
        val original = ColorDrawable(Color.MAGENTA)
        val motion = AnimationDrawable().apply {
            addFrame(ColorDrawable(Color.MAGENTA), 100)
            addFrame(ColorDrawable(Color.GREEN), 100)
        }
        var taps = 0
        for ((i, intent) in listOf(ChatRowPresentation.ORIGINAL, ChatRowPresentation.GROUP_CONTINUATION,
            ChatRowPresentation.ORIGINAL, ChatRowPresentation.PRIVATE).withIndex()) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (i == 3) Gravity.END else Gravity.START
                setPaddingRelative(dp(12), 0, dp(12), 0)
            }
            root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            val avatar = text("●").apply { gravity = Gravity.CENTER }
            row.addView(avatar, dp(40), dp(40))
            val body = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = ColorDrawable(Color.RED)
            }
            row.addView(body, -2, -2)
            val nick = text("成员 ${if (i == 2) 2 else 1}")
            body.addView(nick, -2, -2)
            val bubble = text("测试文本 ${i + 1}").apply {
                layoutDirection = root.layoutDirection
                background = if (i == 1) motion else original
                minimumHeight = dp(54)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener { taps++ }
            }
            body.addView(bubble, -2, -2)
            check(TextBubbleSurface.apply(styles, bubble, null, body, outgoing = i == 3, nativeDecoration = i == 1))
            check(bubble.background is TextBubble && bubble.background !== motion && body.background == null)
            check(bubble.paddingStart == dp(12))
            if (i == 1) check(bubble.minimumHeight == 0)
            if (i == 3) nick.visibility = View.GONE
            layout.apply(row, avatar, nick, intent, p)
            if (i == 1) {
                val shape = bubble.background as TextBubble
                val radii = checkNotNull(shape.cornerRadii)
                check(radii.any { it == dp(8).toFloat() })
                check(avatar.visibility == View.INVISIBLE && avatar.layoutParams.height == 1)
                check(nick.visibility == View.GONE && (row.layoutParams as ViewGroup.MarginLayoutParams).topMargin == dp(2))
                layout.restore(row)
                check(avatar.visibility == View.VISIBLE && avatar.layoutParams.height == dp(40) && nick.visibility == View.VISIBLE)
                check((row.layoutParams as ViewGroup.MarginLayoutParams).topMargin == dp(8))
                layout.apply(row, avatar, nick, intent, p)
            }
            if (i == 3) check(avatar.visibility == View.GONE)
            check(bubble.performClick())
        }
        check(taps == 4)
        val flat = text("flat")
        check(!TextBubbleSurface.apply(styles, flat, null, flat, outgoing = false, nativeDecoration = true))
    }

    private fun menu(root: LinearLayout) {
        var clicks = 0
        for (i in 1..4) {
            val row = LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(24), dp(4), dp(24), dp(4))
                setOnClickListener { clicks++ }
                isEnabled = i != 4
            }
            root.addView(row, LinearLayout.LayoutParams(-1, dp(48)))
            row.addView(ImageView(activity).apply {
                id = Target.ME_MENU_ICON
                setImageDrawable(Symbol(Mark.PROFILE, p.muted, width = dp(24)))
            }, dp(24), dp(24))
            val labelSlot = LinearLayout(activity).apply {
                id = Target.ME_MENU_LABEL_SLOT
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(labelSlot, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(16) })
            val label = text(listOf("设置", "收藏", "账号和个人资料", "不可用动作")[i - 1]).apply { id = Target.ME_MENU_LABEL }
            labelSlot.addView(label, -1, -2)
            row.addView(ImageView(activity).apply {
                id = Target.ME_MENU_CHEVRON
                setImageDrawable(Symbol(Mark.MORE, p.muted, width = dp(24)))
            }, dp(24), dp(24))
            check(AvatarMenuStyles.row(row, styles))
            val old = row.background
            check(AvatarMenuStyles.row(row, styles) && row.background === old)
            check(row.layoutParams.height == -2 && row.minimumHeight >= dp(56) && label.maxLines == 2)
            check(label.textAlignment == View.TEXT_ALIGNMENT_VIEW_START)
            if (row.isEnabled) check(row.performClick()) else check(!row.createAccessibilityNodeInfo().isEnabled)
        }
        check(clicks == 3)
        check(!AvatarMenuStyles.row(View(activity), styles))
    }

    private fun account(root: LinearLayout) {
        val look = AccountSettingsStyles()
        val bar = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(4), dp(8), dp(12), dp(8))
        }
        val arrow = ImageView(activity).apply {
            contentDescription = "返回"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setImageDrawable(Symbol(Mark.BACK, p.text, width = dp(24)))
            if (root.layoutDirection == View.LAYOUT_DIRECTION_RTL) scaleX = -1f
        }
        val title = text("账号与安全").apply { textAlignment = View.TEXT_ALIGNMENT_VIEW_START }
        root.addView(bar, -1, -2)
        bar.addView(arrow, -2, -2)
        bar.addView(title, -1, -2)
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPaddingRelative(0, dp(4), 0, dp(4)) }
        root.addView(ScrollView(activity).apply { addView(list) }, -1, -1)
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            minimumHeight = dp(68)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        list.addView(card, -1, -2)
        val art = text("✓").apply {
            id = Target.ACCOUNT_RISK_ART
            gravity = Gravity.CENTER
            background = styles.shape(p.secondaryContainer, 40)
        }
        card.addView(art, LinearLayout.LayoutParams(dp(72), dp(72)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(29)
        })
        val content = RelativeLayout(activity).apply { id = Target.ACCOUNT_RISK_CONTENT }
        card.addView(content, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(16)
            bottomMargin = dp(14)
        })
        val risk = text("账号安全状态待核对，请查看记录和登录设备").apply { id = Target.ACCOUNT_RISK_LABEL }
        val safe = text("账号安全").apply { id = Target.ACCOUNT_RISK_SAFE_LABEL; visibility = View.GONE }
        content.addView(risk, -2, -2)
        content.addView(safe, RelativeLayout.LayoutParams(-2, -2).apply { addRule(RelativeLayout.CENTER_IN_PARENT) })
        val riskArrow = ImageView(activity).apply {
            id = Target.ACCOUNT_RISK_CHEVRON
            setImageDrawable(Symbol(Mark.BACK, p.text, width = dp(16)))
            if (root.layoutDirection != View.LAYOUT_DIRECTION_RTL) scaleX = -1f
        }
        content.addView(riskArrow, RelativeLayout.LayoutParams(dp(16), dp(16)).apply {
            addRule(RelativeLayout.RIGHT_OF, risk.id)
            addRule(RelativeLayout.ALIGN_PARENT_TOP)
        })
        var visits = 0
        var back = 0
        arrow.setOnClickListener { back++ }
        risk.setOnClickListener { visits++ }
        riskArrow.setOnClickListener { visits += 10 }
        look.page(root, list, styles)
        look.page(root, list, styles)
        check(list.paddingStart == dp(8) && list.paddingTop == dp(4))
        look.appBar(bar, title, arrow, styles)
        look.riskCard(card, styles)
        check(title.isAccessibilityHeading && arrow.contentDescription == "返回")
        check(arrow.performClick() && back == 1 && risk.performClick() && visits == 1 && safe.visibility == View.GONE)
        check(riskArrow.performClick() && visits == 11)
        val arrowPosition = riskArrow.layoutParams as RelativeLayout.LayoutParams
        check(arrowPosition.width == dp(48) && arrowPosition.getRule(RelativeLayout.CENTER_VERTICAL) != 0)
        val tiles = SecondaryStyles(styles)
        for (index in 0..2) {
            val row = LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(16), 0, dp(16), 0)
            }
            list.addView(row, -1, dp(48))
            val labels = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            val caption = text(listOf("登录设备管理", "测试开关", "当前不可用")[index]).apply { isSingleLine = true }
            labels.addView(caption, -1, -2)
            val description = if (index == 0) text("检查设备登录记录").apply {
                isSingleLine = true
                labels.addView(this, -1, -2)
            } else null
            val toggle = if (index != 0) Switch(activity).apply {
                contentDescription = caption.text
                isEnabled = index == 1
                trackDrawable = SwitchPart(trackDrawable, p, thumb = false)
                thumbDrawable = SwitchPart(thumbDrawable, p, thumb = true)
                setOnCheckedChangeListener { _, _ -> visits++ }
                row.addView(this, -2, -2)
            } else null
            look.row(row, caption, description, null, null, toggle, styles)
            tiles.settingsTile(row, top = index == 0, bottom = index == 2)
            check(row.layoutParams.height == -2 && row.minimumHeight >= dp(56) && caption.maxLines == 2)
            check(caption.textAlignment == View.TEXT_ALIGNMENT_VIEW_START)
            if (toggle != null) {
                check(toggle.trackDrawable is SwitchPart && toggle.thumbDrawable is SwitchPart)
                if (toggle.isEnabled) {
                    toggle.performClick()
                    check(toggle.isChecked && visits == 12)
                } else check(!toggle.createAccessibilityNodeInfo().isEnabled && !toggle.isChecked && visits == 12)
            }
        }
        root.post {
            check(arrow.height >= dp(48) && arrow.width >= dp(48))
            check(title.layout?.getEllipsisCount(0) == 0)
        }
        root.postDelayed({
            check(risk.width > 0 && riskArrow.width == dp(48) && riskArrow.height == dp(48))
            check(if (root.layoutDirection == View.LAYOUT_DIRECTION_RTL) riskArrow.right <= risk.left
                else riskArrow.left >= risk.right)
            val measured = checkNotNull(risk.layout)
            check(measured.getLineEnd(measured.lineCount - 1) == risk.length())
            check((0 until measured.lineCount).all { measured.getEllipsisCount(it) == 0 })
        }, 400L)
    }

    private fun verifyHooks() {
        val pkg = activity.packageManager
        val app = pkg.getApplicationInfo(Target.PACKAGE, 0)
        val loader = PathClassLoader((listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator),
            ClassLoader.getSystemClassLoader())
        val hooks = mutableListOf<String>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                hooks += method.name
            }
            override fun beforeBind(method: Executable, callback: (Any?) -> Unit) {
                check(method.declaringClass.classLoader === loader && method.name == "onBindViewHolder")
                hooks += "before bind"
            }
            override fun beforeKey(method: Executable, callback: (Activity, KeyEvent) -> Boolean) =
                error("Unexpected key hook")
        }
        ChatGrouping(bridge, loader) { styles }.install()
        AccountSettings(bridge, loader) { styles }.install()
        AvatarMenu(bridge, loader) { styles }.install()
        Bubbles(bridge, loader) { styles }.installText()
        check(hooks.size == 14) { hooks.toString() }
        val resources = pkg.getResourcesForApplication(Target.PACKAGE)
        for ((id, name) in mapOf(Target.ME_MENU_PANEL to "pue", Target.ME_MENU_LIST to "puz",
            Target.ME_MENU_ICON to "pum", Target.ACCOUNT_RISK_LABEL to "ib9", Target.ACCOUNT_RISK_SAFE_LABEL to "1w1",
            Target.ACCOUNT_RISK_ART to "1vo", Target.ACCOUNT_RISK_CHEVRON to "iav", Target.ACCOUNT_RISK_CONTENT to "ib_")
        ) check(resources.getResourceEntryName(id) == name)
        Log.i("QD3Probe", "PASS QQ chat grouping, avatar menu and account security resource and hook signatures")
    }
}
