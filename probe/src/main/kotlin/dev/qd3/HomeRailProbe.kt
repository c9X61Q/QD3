package dev.qd3

import android.animation.ValueAnimator
import android.app.Activity
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

/** Exercises the Kotlin controller with a simulated host and verifies the exact APK hook signature. */
internal class HomeRailProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private fun dp(dp: Int) = p.dp(dp)

    fun show(root: LinearLayout, rtl: Boolean) {
        verifyHook()
        val names = listOf("消息", "频道", "联系人", "动态")
        val marks = listOf(Mark.CHAT, Mark.FORUM, Mark.PEOPLE, Mark.EXPLORE)
        val frame = FrameLayout(activity).apply {
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val container = FrameLayout(activity).also {
            frame.addView(it, FrameLayout.LayoutParams(-1, -1).apply { marginStart = dp(4) })
        }
        val pager = FrameLayout(activity).apply { setPaddingRelative(dp(6), 0, dp(5), 0) }
        val page = TextView(activity).apply {
            text = names.first()
            textSize = 28f
            setTextColor(p.text)
            setPaddingRelative(dp(24), dp(36), dp(24), 0)
        }
        pager.addView(page, -1, -2)
        container.addView(pager, -1, -1)
        val blur = View(activity).apply { setBackgroundColor(p.high) }
        container.addView(blur, FrameLayout.LayoutParams(-1, dp(48), Gravity.BOTTOM))
        val bottom = LinearLayout(activity).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setBackgroundColor(p.container)
        }
        container.addView(bottom, FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM))
        val overlay = View(activity).apply { visibility = View.GONE }
        frame.addView(overlay, -1, -1)
        var selected = 0
        var nativeSelection = 0
        var nativeReselection = 0
        var nativeLong = 0
        var updatedCount: HomeRail.Badge? = HomeRail.Badge("9", true, "9 unread")
        var unsupported = false
        val tabs = names.mapIndexed { i, name ->
            TextView(activity).apply {
                text = name
                textSize = 14f
                setTextColor(p.text)
                gravity = Gravity.CENTER
                setOnClickListener {
                    if (selected == i) nativeReselection++ else nativeSelection++
                    selected = i
                    page.text = name
                }
                if (i == 1) setOnLongClickListener { nativeLong++; true }
                bottom.addView(this, LinearLayout.LayoutParams(0, -1, 1f))
            }
        }
        HomeRail(frame, container, pager, bottom, blur, overlay, { styles }) {
            if (unsupported) null else tabs.mapIndexed { i, tab ->
                HomeRail.Destination(i.toString(), tab, names[i], marks[i], i == selected,
                    if (i == 0) updatedCount else null)
            }
        }.install()
        val rail = frame.getChildAt(2) as LinearLayout
        val toggle = rail.getChildAt(0) as ImageButton
        val buttons = (rail.getChildAt(1) as ScrollView).getChildAt(0) as LinearLayout
        val fallback = rail.getChildAt(2) as ImageButton
        val restore = frame.getChildAt(3) as ImageButton
        root.addView(frame, dp(599), -1)

        fun width(value: Int) = run {
            frame.layoutParams = frame.layoutParams.apply { width = dp(value) }
        }
        fun original(bottomPadding: Int = 0) {
            check(rail.visibility == View.GONE && bottom.visibility == View.VISIBLE && blur.visibility == View.VISIBLE)
            check(bottom.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_YES)
            check((container.layoutParams as FrameLayout.LayoutParams).marginStart == dp(4))
            check(pager.paddingBottom == dp(bottomPadding) && pager.paddingStart == dp(6) && pager.paddingEnd == dp(5))
        }
        fun active(width: Int) {
            check(rail.isShown && rail.width == dp(width)) { "Rail width ${rail.width}, frame width ${frame.width}" }
            check(bottom.visibility == View.INVISIBLE && blur.visibility == View.INVISIBLE)
            check(bottom.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
            check(pager.paddingBottom == 0 && pager.paddingStart == dp(6) && pager.paddingEnd == dp(5))
            check(container.width == frame.width - rail.width - dp(4))
            check(if (rtl) container.right <= rail.left else rail.right <= container.left)
            check(buttons.childCount == 4 && buttons.getChildAt(selected).isSelected)
            if (width == 220) {
                val row = buttons.getChildAt(selected) as LinearLayout
                val icon = row.getChildAt(0)
                val label = row.getChildAt(1) as TextView
                val textLayout = checkNotNull(label.layout)
                check(textLayout.getEllipsisCount(0) == 0)
                if (rtl) {
                    check(icon.left - label.right == dp(8))
                    check(textLayout.getLineRight(0) >= label.width - 1)
                } else {
                    check(label.left - icon.right == dp(8))
                    check(textLayout.getLineLeft(0) <= 1)
                }
            }
        }
        fun tap(row: View) {
            val point = IntArray(2)
            val start = IntArray(2)
            row.getLocationInWindow(point)
            frame.getLocationInWindow(start)
            val time = SystemClock.uptimeMillis()
            for (kind in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                MotionEvent.obtain(time, time, kind, (point[0] - start[0]) + row.width / 2f,
                    (point[1] - start[1]) + row.height / 2f, 0).also {
                    try { check(frame.dispatchTouchEvent(it)) } finally { it.recycle() }
                }
            }
        }
        val widths = mutableListOf<Int>()
        rail.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ -> widths += right - left }
        val sampledMotion = ValueAnimator.areAnimatorsEnabled()
        fun checkMotion() {
            check(widths.any { it > dp(80) && it < dp(220) } == sampledMotion) {
                "Expected animated=$sampledMotion, measured rail widths=$widths"
            }
        }
        val steps = listOf<Pair<Long, () -> Unit>>(
            140L to {
                original()
                check(restore.visibility == View.GONE)
                width(600)
            },
            140L to {
                active(80)
                check(toggle.visibility == View.GONE && fallback.isShown)
                check(buttons.getChildAt(0).contentDescription.contains("9 unread"))
                check(buttons.getChildAt(0).createAccessibilityNodeInfo().isSelected)
                tap(buttons.getChildAt(1))
            },
            140L to {
                active(80)
                check(selected == 1 && nativeSelection == 1 && nativeReselection == 0)
                tap(buttons.getChildAt(1))
                check(buttons.getChildAt(1).performLongClick() && nativeLong == 1)
                updatedCount = HomeRail.Badge("99+", true, "99+ unread")
                width(839)
            },
            140L to {
                active(80)
                check(nativeReselection == 1 && toggle.visibility == View.GONE)
                width(840)
            },
            140L to {
                active(80)
                check(toggle.isShown)
                check(buttons.getChildAt(0).contentDescription.contains("99+ unread"))
                widths.clear()
                tap(toggle)
            },
            550L to {
                active(220)
                checkMotion()
                widths.clear()
                tap(toggle)
            },
            550L to {
                active(80)
                checkMotion()
                tap(toggle)
                updatedCount = null
                tabs[2].isEnabled = false
            },
            550L to {
                active(220)
                val disabled = buttons.getChildAt(2)
                check(!disabled.isEnabled && !disabled.createAccessibilityNodeInfo().isEnabled)
                tap(disabled)
                check(!buttons.getChildAt(0).contentDescription.contains("unread"))
                tap(fallback)
            },
            140L to {
                original()
                check(restore.isShown && selected == 1)
                tap(restore)
            },
            140L to {
                active(220)
                pager.setPaddingRelative(dp(6), 0, dp(5), dp(64))
            },
            140L to {
                original(bottomPadding = 64)
                pager.setPaddingRelative(dp(6), 0, dp(5), 0)
            },
            140L to {
                active(220)
                unsupported = true
                frame.invalidate()
            },
            140L to {
                original()
                unsupported = false
                overlay.visibility = View.VISIBLE
            },
            140L to {
                original()
                check(restore.visibility == View.GONE)
                overlay.visibility = View.GONE
            },
            140L to {
                active(220)
                bottom.translationY = dp(24).toFloat()
                frame.invalidate()
            },
            140L to {
                original()
                check(bottom.translationY == dp(24).toFloat())
                bottom.translationY = 0f
                width(599)
            },
            140L to {
                original()
                updatedCount = HomeRail.Badge("99+", true, "99+ unread")
                width(840)
            },
            140L to {
                active(220)
                val message = buttons.getChildAt(0) as LinearLayout
                val badge = message.getChildAt(2) as TextView
                check(badge.isShown && badge.text == "99+" && message.contentDescription.contains("99+ unread"))
                check(selected == 1 && nativeSelection == 1 && nativeReselection == 1)
                Log.i("QD3Probe", "PASS adaptive home rail rtl=$rtl night=${p.night} motion=$sampledMotion font=${activity.resources.configuration.fontScale}")
            }
        )
        fun runStep(index: Int) {
            val (delay, assertions) = steps[index]
            frame.postDelayed({
                assertions()
                if (index + 1 < steps.size) runStep(index + 1)
            }, delay)
        }
        runStep(0)
    }

    private fun verifyHook() {
        val qq = activity.packageManager.getResourcesForApplication(Target.PACKAGE)
        for ((id, resource) in mapOf(Target.TAB_FRAME to "3go", Target.TAB_DRAG_FRAME to "b9o",
            Target.TABS to "3gm", Target.TAB_PAGER to "3hc", Target.TAB_BLUR to "kmr",
            Target.TAB_OVERLAY to "x_4", Target.TAB_BADGE to "khc")
        ) check(qq.getResourceEntryName(id) == resource)
        val app = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val source = (listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator)
        val loader = PathClassLoader(source, ClassLoader.getSystemClassLoader())
        var registered = false
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && !registered)
                check(method.declaringClass.name == "${Target.PACKAGE}.tab.TabFrameLayout")
                check(method.name == "onFinishInflate" && method.parameterCount == 0)
                registered = true
            }
            override fun beforeKey(method: Executable, callback: (Activity, KeyEvent) -> Boolean) =
                error("Unexpected key hook")
        }
        HomeRailHook(bridge, loader) { styles }.install()
        check(registered)
        Log.i("QD3Probe", "PASS QQ adaptive navigation resources and hook signatures")
    }
}
