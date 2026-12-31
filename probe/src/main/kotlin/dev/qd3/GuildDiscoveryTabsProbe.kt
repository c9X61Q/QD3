package dev.qd3

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable
import kotlin.math.abs

internal class GuildDiscoveryTabsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = GuildDiscoveryTabStyles(styles)
    private fun dp(n: Int) = p.dp(n)

    private fun targets() {
        val pm = activity.packageManager
        val r = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(Target.DISCOVERY_TAB_BAR to "s_f", Target.DISCOVERY_TAB_HEADER to "te2",
            Target.DISCOVERY_TAB_HOST to "ppa", 0x7f0a35ec to "thq", 0x7f0a7eee to "34b",
            0x7f0d0988 to "dhv", 0x7f0d097e to "dhl")
        ids.forEach { (id, name) -> check(r.getResourceEntryName(id) == name) }
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val hooks = mutableSetOf<String>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(hooks.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        GuildDiscoveryTabs(bridge, loader) { styles }.install()
        check(hooks == setOf("QUIPageTabBar.notifyDataSetChanged", "QUIPageTabBar.setUnderlineColor",
            "QUIPageTabBar.onConfigurationChanged", "GuildDiscoveryTitleTabBar.updateTextColor",
            "GuildDiscoveryTitleTabBar.onLayout", "GuildDiscoveryTitleTabBar.setTabTextShadow",
            "GuildDiscoveryTitleTabBar.getUnderLineRect"))
        Log.i("QD3Probe", "PASS Guild discovery category targets " + ids.size + " resources and " + hooks.size + " hooks")
    }

    private inner class Fixture(private val immersive: Boolean) {
        var selected = 0
        var taps = 0
        var reselections = 0
        val labels = listOf("关注", "发现", "热门讨论", "周末户外与旅行摄影活动", "游戏", "小说")
        val coverInk = 0xfff4ebff.toInt()
        val delegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.isSelected = host.tag == selected
            }
        }
        val strip = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bar: HorizontalScrollView = object : HorizontalScrollView(activity) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val rect = shape(selected) ?: return
                paint.color = ui.indicatorColor(coverInk, if (immersive) 1f else 0f)
                paint.alpha = if (immersive) 224 else 255
                canvas.drawRoundRect(rect[0].toFloat(), rect[1].toFloat(), rect[2].toFloat(),
                    rect[3].toFloat(), dp(2).toFloat(), dp(2).toFloat(), paint)
            }
        }.apply {
            id = Target.DISCOVERY_TAB_BAR
            setWillNotDraw(false)
            isHorizontalScrollBarEnabled = false
            addView(strip, FrameLayout.LayoutParams(-2, -1))
        }
        val host = FrameLayout(activity).apply {
            id = Target.DISCOVERY_TAB_HOST
            if (immersive) background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff251b3b.toInt(), 0xff533e75.toInt(), 0xff293c58.toInt()))
            val header = FrameLayout(activity).apply {
                id = Target.DISCOVERY_TAB_HEADER
                setPadding(0, dp(4), 0, 0)
                addView(bar, FrameLayout.LayoutParams(-1, dp(44)))
            }
            addView(header, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                marginStart = dp(22)
                marginEnd = dp(22)
            })
        }

        fun bind(data: List<String>, fontSp: Float = 17f) {
            strip.removeAllViews()
            selected = selected.coerceIn(0, data.lastIndex)
            data.forEachIndexed { index, label ->
                val tab = TextView(activity).apply {
                    text = label
                    textSize = fontSp
                    setSingleLine()
                    isFocusable = true
                    tag = index
                    setAccessibilityDelegate(delegate)
                    if (immersive) {
                        setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), Color.BLACK)
                        alpha = .88f
                    }
                    setOnClickListener {
                        taps++
                        if (selected == index) reselections++ else {
                            selected = index
                            style()
                        }
                    }
                }
                strip.addView(tab, LinearLayout.LayoutParams(-2, -1))
            }
            ui.layout(bar, strip) { fontSp / 17f }
            style()
        }

        fun tab(i: Int) = strip.getChildAt(i) as TextView
        fun shape(i: Int) = ui.indicator(tab(i), bar.height)
        fun style(reveal: Float = if (immersive) 1f else 0f) {
            for (i in 0 until strip.childCount) tab(i).isSelected = i == selected
            ui.appearance(strip, selected, reveal, coverInk)
            bar.invalidate()
        }
    }

    private fun layoutThrough(view: View, exactWidth: Int) {
        view.measure(View.MeasureSpec.makeMeasureSpec(exactWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, exactWidth, view.measuredHeight)
    }

    fun show(screen: LinearLayout, immersive: Boolean) {
        targets()
        val f = Fixture(immersive)
        val width = activity.resources.displayMetrics.widthPixels - dp(32)
        f.bind(f.labels)
        layoutThrough(f.host, width)
        val expected = if (immersive) f.coverInk else p.primary
        val rest = if (immersive) f.coverInk else p.muted
        check(f.bar.height >= dp(48) && f.tab(0).width >= dp(48))
        check(f.tab(0).isSelected && f.tab(0).getAccessibilityDelegate() === f.delegate)
        check(f.tab(0).currentTextColor == expected && f.tab(1).currentTextColor == rest)
        check(f.tab(1).isFocusable && f.tab(1).foreground is RippleDrawable)
        check(f.tab(3).ellipsize == TextUtils.TruncateAt.END && f.strip.width > f.bar.width)

        val from = checkNotNull(f.shape(0))
        val to = checkNotNull(f.shape(1))
        val middle = (from[0] + to[0]) / 2
        check(from[0] < middle && middle < to[0] && f.selected == 0)
        check(from[3] - from[1] == dp(3) && from[2] - from[0] >= dp(24))
        check(abs((to[0] + to[2]) / 2f - (f.tab(1).left + f.tab(1).width / 2f)) <= 1f)
        check(f.tab(1).performClick() && f.selected == 1 && f.tab(1).isSelected)
        check(f.tab(1).performClick() && f.reselections == 1 && f.taps == 2)
        check(f.tab(1).currentTextColor == expected && f.tab(0).currentTextColor == rest)
        f.bar.scrollTo(dp(130), 0)
        check(f.bar.scrollX > 0)
        f.tab(1).isEnabled = false
        val whenDisabled = f.tab(1).currentTextColor
        val tapTime = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            MotionEvent.obtain(tapTime, tapTime, action, 6f, 6f, 0).also {
                f.tab(1).dispatchTouchEvent(it)
                it.recycle()
            }
        }
        check(f.taps == 2 && (immersive || whenDisabled != expected))
        f.tab(1).isEnabled = true
        f.style(.5f)
        check(f.tab(1).currentTextColor == mix(p.primary, f.coverInk, .5f))
        if (immersive) check(f.tab(1).alpha == .88f && f.tab(1).shadowRadius > 0)

        f.bind(f.labels.take(1))
        layoutThrough(f.host, dp(300))
        check(f.selected == 0 && f.tab(0).isSelected && f.shape(0) != null)
        f.host.layoutDirection = View.LAYOUT_DIRECTION_RTL
        f.bind(f.labels.take(3), 29f)
        layoutThrough(f.host, dp(300))
        check(f.bar.height > dp(48) && f.tab(0).width >= dp(48))
        val rtl = checkNotNull(f.shape(0))
        check(abs((rtl[0] + rtl[2]) / 2f - (f.tab(0).left + f.tab(0).width / 2f)) <= 1f)
        f.host.layoutDirection = View.LAYOUT_DIRECTION_LTR
        f.bind(f.labels)
        f.selected = 1
        f.style()
        f.bar.scrollTo(0, 0)

        screen.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(16), dp(16), dp(16), 0)
            addView(TextView(activity).apply {
                text = "频道发现"
                textSize = 26f
                setTextColor(p.text)
                isAccessibilityHeading = true
            }, -1, -2)
            addView(f.host, LinearLayout.LayoutParams(-1, if (immersive) dp(148) else -2).apply {
                topMargin = dp(18)
            })
            addView(TextView(activity).apply {
                text = "发现"
                textSize = 18f
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(p.text)
                setPaddingRelative(dp(16), 0, dp(16), 0)
                background = styles.shape(p.container, 16)
            }, LinearLayout.LayoutParams(-1, dp(64)).apply { topMargin = dp(16) })
        }, -1, -2)
        screen.post {
            check(f.bar.height >= dp(48) && f.bar.scrollX == 0)
            check(f.tab(1).createAccessibilityNodeInfo().isSelected && !f.tab(0).createAccessibilityNodeInfo().isSelected)
            Log.i("QD3Probe", "PASS Guild discovery categories immersive=$immersive night=${p.night}")
        }
    }
}
