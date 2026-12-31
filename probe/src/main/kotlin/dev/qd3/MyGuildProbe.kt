package dev.qd3

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class MyGuildProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = MyGuildStyles(styles)
    private val qq by lazy { activity.packageManager.getResourcesForApplication(Target.PACKAGE) }
    private fun dp(n: Int) = p.dp(n)

    private fun verifyTargets() {
        val ids = mapOf(
            Target.MY_GUILD_LOADING to "2_q", Target.MY_GUILD_LIST to "i4m",
            Target.MY_GUILD_STATE_IMAGE to "q5z", Target.MY_GUILD_STATE_TITLE to "q64",
            Target.MY_GUILD_STATE_DESCRIPTION to "q5y", Target.MY_GUILD_RETRY to "q60",
            Target.MY_GUILD_FOOTER to "vpo", Target.MY_GUILD_FOOTER_PROGRESS to "lz7",
            Target.MY_GUILD_FOOTER_LABEL to "kbr", Target.MY_GUILD_FOOTER_LINE_START to "lpp",
            Target.MY_GUILD_FOOTER_LINE_END to "m69", 0x7f08193c to "guild_my_guild_list_loading",
            0x7f0815da to "guild_empty_feeds", 0x7f08195b to "guild_no_joined", 0x7f08194a to "guild_net_error",
            0x7f0d0c3b to "e0j", 0x7f0d09b9 to "dj7", 0x7f0d0658 to "cyl", 0x7f0d0978 to "dhf"
        )
        ids.forEach { (id, name) -> check(qq.getResourceEntryName(id) == name) }
        val info = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val hooks = linkedMapOf<String, Int>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex < method.parameterCount.coerceAtLeast(1))
                check(hooks.put(method.declaringClass.simpleName + "." + method.name, argumentIndex) == null)
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        MyGuild(bridge, loader) { styles }.apply {
            installPage()
            installStandaloneChrome()
            installEmpty()
            installOffline()
            installStateTheme()
            installFooter()
        }
        check(hooks == mapOf(
            "MyGuildFragment.doOnCreateView" to 0, "ScanningLightView.onVisibilityAggregated" to 0,
            "MyGuildFragment.Gf" to 0, "MyGuildFragment.gg" to 0,
            "ScanningLightView.onThemeChanged" to 0, "MyGuildEmptyDelegate.c" to 0, "MyGuildEmptyDelegate.h" to 1,
            "MyGuildNoNetworkDelegate.c" to 0, "MyGuildNoNetworkDelegate.h" to 1,
            "QUIEmptyState.onThemeChanged" to 0, "GuildQUIEmptyState.onThemeChanged" to 0, "QUIButton.m" to 0,
            "h.onCreateViewHolder" to 0, "h.onBindViewHolder" to 0
        ))
        Log.i("QD3Probe", "PASS My Guild targets ${ids.size} resources and ${hooks.size} hooks")
    }

    private fun label(value: String, size: Float, viewId: Int = View.NO_ID) = TextView(activity).apply {
        id = viewId
        text = value
        textSize = size
        setTextColor(p.text)
    }

    private fun tap(view: View) {
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            MotionEvent.obtain(time, time, action, view.width / 2f, view.height / 2f, 0).also {
                view.dispatchTouchEvent(it)
                it.recycle()
            }
        }
    }

    fun show(root: LinearLayout, mode: String) {
        verifyTargets()
        verifyStandaloneBar()
        root.addView(label("我的频道", 22f).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(20), dp(12), dp(20), dp(8))
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(label("频道发现  ·  测试预览", 12f).apply {
            setTextColor(p.muted)
            setPaddingRelative(dp(20), 0, dp(20), dp(12))
        })
        when (mode) {
            "loading" -> loading(root)
            "footer" -> footer(root)
            else -> state(root, mode)
        }
    }

    private fun verifyStandaloneBar() {
        val bar = FrameLayout(activity)
        val title = label("我的频道", 17f)
        val back = View(activity).apply { background = ColorDrawable(p.muted) }
        val plus = ImageView(activity).apply { setImageDrawable(ColorDrawable(p.muted)) }
        var exits = 0
        var creates = 0
        back.setOnClickListener { exits++ }
        plus.setOnClickListener { creates++ }
        plus.visibility = View.GONE
        val vector = plus.drawable
        ui.standaloneBar(bar, title, back, plus)
        check((bar.background as ColorDrawable).color == p.surface)
        check(title.text.contentEquals("我的频道") && title.currentTextColor == p.text && title.isAccessibilityHeading)
        val pixel = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        back.background.setBounds(0, 0, 2, 2)
        back.background.draw(Canvas(pixel))
        check(pixel.getPixel(1, 1) == p.text)
        pixel.recycle()
        check(plus.drawable === vector && plus.visibility == View.GONE)
        plus.visibility = View.VISIBLE
        check(back.performClick() && plus.performClick() && exits == 1 && creates == 1)
        Log.i("QD3Probe", "PASS My Guild standalone shell preserves actions night=${p.night}")
    }

    private fun loading(root: LinearLayout) {
        val scan = ImageView(activity).apply { id = Target.MY_GUILD_LOADING }
        fun native() = qq.getDrawable(qq.getIdentifier("guild_my_guild_list_loading", "drawable", Target.PACKAGE), null)
        val base = native()
        scan.setImageDrawable(base)
        check(ui.skeleton(scan) && scan.drawable !== base)
        check(scan.drawable.intrinsicHeight == base.intrinsicHeight && scan.drawable.intrinsicWidth == base.intrinsicWidth)
        val first = scan.drawable
        check(ui.skeleton(scan) && scan.drawable === first)
        scan.visibility = View.GONE
        scan.setImageDrawable(null)
        check(!ui.skeleton(scan) && scan.visibility == View.GONE && scan.drawable == null)
        scan.visibility = View.VISIBLE
        scan.setImageDrawable(native())
        check(ui.skeleton(scan) && scan.drawable.javaClass == first.javaClass)
        root.addView(scan, LinearLayout.LayoutParams(MATCH_PARENT, dp(440)))
        passed("loading")
    }

    private fun state(root: LinearLayout, mode: String) {
        val offline = mode == "offline"
        val compact = mode == "compact"
        val noUpdates = mode == "updates"
        val titleText = when {
            offline -> "网络异常"
            noUpdates -> "暂无频道更新"
            else -> "暂无加入的频道"
        }
        val caption = if (offline) "网络连接不可用，请检查连接后重试" else "去探索发现新频道吧"
        val artId = when {
            offline -> 0x7f08194a
            noUpdates -> 0x7f0815da
            else -> 0x7f08195b
        }
        val row = FrameLayout(activity)
        val state = FrameLayout(activity)
        row.addView(state, FrameLayout.LayoutParams(if (offline) MATCH_PARENT else WRAP_CONTENT,
            if (offline) MATCH_PARENT else WRAP_CONTENT, Gravity.CENTER))
        val panel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        state.addView(panel, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        val art = qq.getDrawable(artId, null)
        val image = ImageView(activity).apply {
            id = Target.MY_GUILD_STATE_IMAGE
            setImageDrawable(art)
        }
        val title = label(titleText, 17f, Target.MY_GUILD_STATE_TITLE)
        val info = label(caption, 14f, Target.MY_GUILD_STATE_DESCRIPTION)
        panel.addView(image)
        panel.addView(title)
        panel.addView(info)
        val retry = Button(activity).apply {
            id = Target.MY_GUILD_RETRY
            text = "重试"
            isAllCaps = false
            contentDescription = "重试"
            visibility = if (offline) View.VISIBLE else View.GONE
        }
        panel.addView(retry)
        var taps = 0
        retry.setOnClickListener { taps += 1 }
        root.addView(row, if (compact) LinearLayout.LayoutParams(MATCH_PARENT, dp(250))
            else LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        if (!compact) row.layoutParams.height = MATCH_PARENT
        val result = ui.state(row, offline)
        if (!compact) row.layoutParams.height = 0
        check(result === (if (offline) retry else null))
        if (compact) {
            check(row.layoutParams.height == WRAP_CONTENT && row.minimumHeight == dp(250))
            row.layoutParams.height = MATCH_PARENT
            ui.state(row, false)
            check(row.minimumHeight == 0 && row.layoutParams.height == MATCH_PARENT)
            row.layoutParams.height = dp(250)
            ui.state(row, false)
            root.addView(label("推荐频道（占位）", 16f).apply {
                setPaddingRelative(dp(20), dp(16), dp(20), dp(8))
            })
        }
        check(image.drawable === art && image.layoutParams.height == dp(72))
        check(title.isAccessibilityHeading && title.text == titleText && info.text == caption)
        check((panel.background as GradientDrawable).color?.defaultColor == p.low)

        row.post {
            check(panel.height > 0 && panel.height <= row.height && title.height >= title.lineHeight)
            check(info.lineCount > 0 && info.height >= info.lineHeight * info.lineCount - dp(4))
            if (offline) {
                check(retry.height >= dp(48) && retry.width >= dp(80) && retry.background.current is RippleDrawable)
                check(retry.contentDescription == "重试" && retry.currentTextColor == p.onPrimary)
                retry.isEnabled = false
                check(retry.currentTextColor != p.onPrimary)
                tap(retry)
                retry.post {
                    check(taps == 0)
                    retry.isEnabled = true
                    retry.background = styles.shape(p.error, 4)
                    ui.retry(retry)
                    check(retry.background.current is RippleDrawable)
                    tap(retry)
                    retry.post { check(taps == 1); passed(mode) }
                }
            } else {
                check(retry.visibility == View.GONE)
                passed(mode)
            }
        }
    }

    private fun footer(root: LinearLayout) {
        val footer = LinearLayout(activity).apply {
            id = Target.MY_GUILD_FOOTER
            gravity = Gravity.CENTER
        }
        val left = View(activity).apply { id = Target.MY_GUILD_FOOTER_LINE_START; setBackgroundColor(p.muted) }
        val right = View(activity).apply { id = Target.MY_GUILD_FOOTER_LINE_END; setBackgroundColor(p.muted) }
        val progress = ProgressBar(activity).apply { id = Target.MY_GUILD_FOOTER_PROGRESS; isIndeterminate = true }
        val caption = label("已经到底了", 14f, Target.MY_GUILD_FOOTER_LABEL)
        for (view in listOf(left, progress, caption, right)) {
            footer.addView(view, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                if (view == caption || view == right) marginStart = dp(8)
            })
        }
        root.addView(footer, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        fun state(active: Boolean, end: Boolean) {
            footer.visibility = if (active || end) View.VISIBLE else View.GONE
            progress.visibility = if (active) View.VISIBLE else View.GONE
            for (view in listOf(left, caption, right)) view.visibility = if (end) View.VISIBLE else View.GONE
        }
        state(true, false)
        ui.footer(footer)
        check(progress.visibility == View.VISIBLE && progress.layoutParams.height == dp(24))
        check(progress.indeterminateTintList?.defaultColor == p.primary && caption.visibility == View.GONE)
        state(false, false)
        ui.footer(footer)
        check(footer.visibility == View.GONE)
        state(false, true)
        check(progress.visibility == View.GONE && caption.visibility == View.VISIBLE)
        check(caption.text == "已经到底了" && caption.currentTextColor == p.muted)
        check(left.backgroundTintList?.defaultColor == p.divider && right.layoutParams.height == dp(1))
        passed("footer")
    }

    private fun passed(mode: String) {
        Log.i("QD3Probe", "PASS My Guild state=$mode night=${p.night} font=${activity.resources.configuration.fontScale}")
    }
}
