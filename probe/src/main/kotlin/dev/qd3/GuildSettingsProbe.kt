package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

internal class GuildSettingsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = GuildSettingStyles(styles)
    private fun dp(value: Int) = p.dp(value)

    private fun verifyTargets() {
        val manager = activity.packageManager
        val res = manager.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(
            Target.GUILD_SETTINGS_BAR to "rlCommenTitle",
            Target.GUILD_SETTINGS_TITLE to "ivTitleName",
            Target.GUILD_SETTINGS_BACK to "ivTitleBtnLeft",
            Target.GUILD_SETTINGS_ITEM to "2uj",
            Target.GUILD_SETTINGS_TIP to "2ob",
            Target.GUILD_SETTINGS_AUDIO_TIP to "2oc",
            Target.GUILD_SETTINGS_AUDIO_MORE to "2od",
            Target.GUILD_SETTINGS_DELETE to "k72",
            Target.GUILD_MISSION_DELETE_SHEET to "p7w",
            Target.GUILD_MISSION_DELETE_HANDLE to "swt",
            Target.GUILD_MISSION_DELETE_HINT to "s8d",
            Target.GUILD_MISSION_DELETE_CANCEL to "afr",
            Target.GUILD_MISSION_DELETE_CONFIRM to "agp"
        )
        ids.forEach { (key, name) -> check(res.getResourceEntryName(key) == name) }
        val info = manager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val methods = linkedSetOf<String>()
        val recorder = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(methods.add(method.declaringClass.name.substringAfter(".managev2.") + "." + method.name))
            }

            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        GuildSettings(recorder, loader) { styles }.run {
            installPage()
            installRows()
            installMissionSheet()
        }
        check(methods == setOf(
            "ChannelSettingFragment.doOnCreateView",
            "item.arrowform.g.onCreateView", "item.audioactivity.e.onCreateView",
            "com.tencent.mobileqq.widget.listitem.QUISingleLineListItem.setConfig",
            "com.tencent.mobileqq.widget.listitem.QUIListItem.s",
            "item.divider.b.onCreateView", "item.delete.b.onCreateView",
            "item.delete.MissionChannelDeleteConfirmFragment.onCreateView"
        ))
        Log.i("QD3Probe", "PASS Guild channel settings targets ${ids.size} resources ${methods.size} hook signatures")
    }

    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, id: Int = View.NO_ID) = TextView(activity).apply {
        this.id = id
        text = value
        gravity = Gravity.CENTER_VERTICAL
        setTextColor(Color.MAGENTA)
    }

    private fun renderedColor(glyph: Drawable): Int {
        val old = android.graphics.Rect(glyph.bounds)
        val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        return try {
            glyph.setBounds(0, 0, 48, 48)
            glyph.draw(Canvas(bitmap))
            bitmap.getPixel(24, 24)
        } finally {
            glyph.bounds = old
            bitmap.recycle()
        }
    }

    private fun LinearLayout.tile(text: String, value: String, shape: String): View {
        val row = line().apply {
            id = Target.GUILD_SETTINGS_ITEM
            setPaddingRelative(dp(24), 0, dp(20), 0)
            minimumHeight = dp(56)
        }
        val title = label(text)
        val detail = label(value).apply { if (value.isEmpty()) visibility = View.GONE }
        val arrow = ImageView(activity).apply {
            setImageDrawable(Symbol(Mark.BACK, Color.MAGENTA, width = dp(16)))
            rotation = 180f
        }
        row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(detail, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(12) })
        row.addView(arrow, dp(16), dp(16))
        addView(row, -1, -2)
        ui.row(row, title, detail, arrow, shape)
        val background = row.background as SettingsTile
        check(background.top == (shape == "TopRound" || shape == "AllRound"))
        check(background.bottom == (shape == "BottomRound" || shape == "AllRound"))
        check(title.currentTextColor == p.text && detail.currentTextColor == p.muted)
        check(renderedColor(arrow.drawable) == p.muted)
        // Simulate a host rebind without touching the original row click listener.
        detail.text = "已更新"
        detail.setTextColor(Color.MAGENTA)
        ui.row(row, title, detail, arrow, shape)
        check(detail.text == "已更新" && detail.currentTextColor == p.muted)
        detail.text = value
        check(row.background === background && row.paddingStart == dp(24))
        return row
    }

    fun show(root: LinearLayout, confirmation: Boolean) {
        verifyTargets()
        var backClicks = 0
        val header = line().apply {
            id = Target.GUILD_SETTINGS_BAR
            setPaddingRelative(dp(12), 0, dp(16), 0)
        }
        val back = label("", Target.GUILD_SETTINGS_BACK).apply {
            contentDescription = "返回"
            background = Symbol(Mark.BACK, Color.WHITE, width = dp(24))
            setOnClickListener { backClicks++ }
        }
        val title = label("子频道设置", Target.GUILD_SETTINGS_TITLE)
        header.addView(back, dp(48), dp(48))
        header.addView(title, -1, -1)
        root.addView(header, -1, dp(64))
        val page = column().apply { setPaddingRelative(dp(8), dp(8), dp(8), dp(8)) }
        val scroll = ScrollView(activity).apply {
            isSmoothScrollingEnabled = false
            addView(page, -1, -2)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        ui.screen(root, scroll)
        check(title.currentTextColor == p.text && title.isAccessibilityHeading)
        check(renderedColor(back.background) == p.text && back.performClick() && backClicks == 1)
        var rowClicks = 0
        val name = page.tile("子频道名称", "设计讨论", "TopRound").apply { setOnClickListener { rowClicks++ } }
        check(name.performClick() && rowClicks == 1)
        page.tile("子频道分组", "社区", "BottomRound")
        val gap = View(activity)
        ui.gap(gap)
        check(gap.minimumHeight == dp(16))
        page.addView(gap, -1, -2)
        val restricted = page.tile("发言权限", "仅管理员", "TopRound").apply {
            // QQ's SettingItemEnableUIState uses alpha and clickability.
            alpha = .5f
            isClickable = false
        }
        check(!restricted.isClickable && restricted.alpha == .5f)
        page.tile("子频道成员", "全部成员", "NoneRound")
        page.tile("通知设置", "接收提醒", "BottomRound")
        page.tile("慢速模式", "关闭", "AllRound")
        val tips = label("限制成员在两条消息之间的发送间隔。", Target.GUILD_SETTINGS_TIP)
        tips.setPaddingRelative(dp(24), dp(8), dp(24), dp(16))
        page.addView(tips)
        page.tile("语音活动", "活动中", "AllRound")
        var tipClicks = 0
        val audioTip = label("查看语音活动说明", Target.GUILD_SETTINGS_AUDIO_TIP).apply {
            setPaddingRelative(dp(24), 0, dp(24), 0)
            setOnClickListener { tipClicks++ }
        }
        val hiddenTip = label("语音活动已结束", Target.GUILD_SETTINGS_AUDIO_MORE).apply {
            visibility = View.GONE
        }
        page.addView(audioTip)
        page.addView(hiddenTip)
        ui.tips(page)
        check(tips.currentTextColor == p.muted && audioTip.currentTextColor == p.primary)
        check(audioTip.performClick() && tipClicks == 1 && hiddenTip.visibility == View.GONE)
        var deleteClicks = 0
        val delete = label("删除子频道", Target.GUILD_SETTINGS_DELETE).apply {
            gravity = Gravity.CENTER
            setOnClickListener { deleteClicks++ }
        }
        page.addView(delete, LinearLayout.LayoutParams(-1, dp(56)).apply {
            setMargins(dp(8), dp(16), dp(8), dp(16))
        })
        ui.dangerRow(delete)
        check(delete.currentTextColor == p.error && delete.background is RippleDrawable)
        check(delete.performClick() && deleteClicks == 1)
        if (confirmation) showConfirmation(root)
        root.post {
            scroll.fullScroll(View.FOCUS_DOWN)
            if (scroll.height < page.height) check(scroll.scrollY > 0)
            scroll.scrollTo(0, 0)
            Log.i("QD3Probe", "PASS Guild channel settings confirmation=$confirmation night=${p.night}")
        }
    }

    private fun showConfirmation(root: LinearLayout) {
        val sheet = column().apply {
            id = Target.GUILD_MISSION_DELETE_SHEET
            gravity = Gravity.CENTER_HORIZONTAL
            setPaddingRelative(dp(24), dp(12), dp(24), dp(24))
        }
        val handle = ImageView(activity).apply { id = Target.GUILD_MISSION_DELETE_HANDLE }
        sheet.addView(handle, -2, -2)
        val title = label("删除任务频道？").apply { gravity = Gravity.CENTER }
        sheet.addView(title, -1, dp(52))
        val hint = label("删除后，任务频道的内容无法恢复。", Target.GUILD_MISSION_DELETE_HINT)
        hint.gravity = Gravity.CENTER
        hint.text = SpannableString(hint.text).apply {
            setSpan(ForegroundColorSpan(Color.BLUE), 4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        sheet.addView(hint, -1, dp(32))
        val actions = line()
        var action = ""
        val cancel = Button(activity).apply {
            id = Target.GUILD_MISSION_DELETE_CANCEL
            text = "取消"
            setOnClickListener { action = "cancel" }
        }
        val confirm = Button(activity).apply {
            id = Target.GUILD_MISSION_DELETE_CONFIRM
            text = "删除"
            setOnClickListener { action = "confirm" }
        }
        actions.addView(cancel, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
        actions.addView(confirm, LinearLayout.LayoutParams(0, -2, 1f))
        sheet.addView(actions, LinearLayout.LayoutParams(-1, dp(40)).apply { topMargin = dp(16) })
        root.addView(sheet, -1, -2)
        check(ui.missionSheet(sheet))
        check(title.isAccessibilityHeading && title.currentTextColor == p.text)
        check((sheet.background as GradientDrawable).color?.defaultColor == p.high)
        check(handle.background.intrinsicWidth == dp(32) && handle.background.intrinsicHeight == dp(4))
        val spannable = hint.text as Spanned
        val span = spannable.getSpans(0, hint.length(), ForegroundColorSpan::class.java).single()
        check(span.foregroundColor == p.primary && spannable.getSpanStart(span) == 4)
        check(confirm.currentTextColor == p.onError && cancel.currentTextColor == p.onSecondaryContainer)
        check(confirm.minimumHeight >= dp(48) && actions.layoutParams.height == -2)
        confirm.isEnabled = false
        check(confirm.currentTextColor != p.onError && !confirm.isEnabled)
        check(cancel.performClick() && action == "cancel")
        confirm.isEnabled = true
        check(confirm.performClick() && action == "confirm")
    }
}
