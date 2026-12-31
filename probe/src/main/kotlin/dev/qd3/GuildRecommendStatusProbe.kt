package dev.qd3

import android.app.Activity
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class GuildRecommendStatusProbe(private val activity: Activity, private val styles: Styles) {
    private val ui = GuildRecommendStatusStyles(styles)
    private val p = styles.p
    private fun dp(value: Int) = p.dp(value)

    fun show(root: LinearLayout, mode: String) {
        val narrow = mode == "offline"
        val source = verifyTargets()
        val narrowWidth = dp(256)
        val page = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (narrow) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            isFocusableInTouchMode = true
        }
        root.addView(page, LinearLayout.LayoutParams(if (narrow) narrowWidth else -1, -1).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        page.addView(TextView(activity).apply {
            text = if (narrow) "اكتشف القنوات" else "发现频道"
            setTextColor(p.text)
            textSize = 22f
            setPaddingRelative(dp(16), dp(16), dp(16), dp(16))
        }, -1, -2)
        val split = LinearLayout(activity)
        page.addView(split, LinearLayout.LayoutParams(-1, 0, 1f))
        split.addView(TextView(activity).apply {
            setBackgroundColor(p.low)
            setTextColor(p.onSecondaryContainer)
            setPadding(dp(8), dp(16), dp(8), 0)
            text = if (narrow) "قنوات" else "为你推荐"
            textSize = 14f
        }, dp(if (narrow) 92 else 88), -1)
        val column = FrameLayout(activity)
        split.addView(column, LinearLayout.LayoutParams(0, -1, 1f))
        val content = TextView(activity).apply {
            id = Target.GUILD_RECOMMEND_CONTENT
            text = "示例结果"
        }
        column.addView(content, -1, -1)
        val state = FrameLayout(activity).apply { id = Target.GUILD_RECOMMEND_STATUS }
        column.addView(state, -1, -1)
        val host = FrameLayout(activity)
        state.addView(host, -1, -1)
        val failure = FrameLayout(activity).apply { id = Target.GUILD_RECOMMEND_FAILURE }
        host.addView(failure, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER).apply { bottomMargin = dp(36) })
        val scan = ImageView(activity).apply { id = Target.GUILD_RECOMMEND_SKELETON }
        host.addView(scan, -1, -1)
        var retries = 0
        var online = false
        var panel: Panel? = null

        fun loading() {
            state.visibility = View.VISIBLE
            failure.removeAllViews()
            scan.visibility = View.VISIBLE
            scan.setImageDrawable(source())
            val size = scan.drawable.intrinsicWidth to scan.drawable.intrinsicHeight
            SecondaryStyles(styles).surface(state)
            check(ui.skeleton(scan))
            val themed = scan.drawable
            check(themed.intrinsicWidth to themed.intrinsicHeight == size)
            check(ui.skeleton(scan) && scan.drawable === themed && scan.scaleType == ImageView.ScaleType.FIT_XY)
        }
        fun failed(withRetry: Boolean, medium: Boolean): Panel {
            state.visibility = View.VISIBLE
            scan.visibility = View.GONE
            scan.setImageDrawable(null)
            failure.removeAllViews()
            val created = Panel(narrow, withRetry, medium)
            panel = created
            created.button.setOnClickListener {
                retries++
                if (online) loading() else failed(true, !medium)
            }
            failure.addView(created.state, -2, -2)
            check(ui.failure(created.state, created.button))
            return created
        }
        fun ready() {
            failure.removeAllViews()
            scan.visibility = View.GONE
            scan.setImageDrawable(null)
            state.visibility = View.GONE
        }

        loading()
        root.afterLayout {
            check(scan.width == column.width && scan.height == column.height && scan.width > 0) {
                "Scan ${scan.width}×${scan.height}, column ${column.width}×${column.height}"
            }
            check(scan.visibility == View.VISIBLE && failure.childCount == 0)
            // An aggregated visibility change clears then restores the original QQ image.
            val previous = scan.drawable
            scan.setImageDrawable(null)
            check(!ui.skeleton(scan))
            scan.setImageDrawable(source())
            check(ui.skeleton(scan) && scan.drawable !== previous)
            val server = failed(withRetry = false, medium = true)
            root.afterLayout {
                check(server.button.visibility == View.GONE && scan.drawable == null)
                check(server.title.text == text(narrow))
                assertPanel(server, column.width)
                val offline = failed(withRetry = true, medium = false)
                root.afterLayout {
                    assertPanel(offline, column.width)
                    offline.button.isEnabled = false
                    offline.button.tap()
                    check(retries == 0 && panel === offline)
                    offline.button.isEnabled = true
                    offline.button.tap()
                    root.post {
                        // QQ may recreate the panel instead of reusing an item.
                        val other = checkNotNull(panel)
                        check(retries == 1 && other !== offline && other.button.id == Target.QUI_EMPTY_RETRY_MEDIUM)
                        root.afterLayout {
                            assertPanel(other, column.width)
                            val activeFill = renderedFill(other.button)
                            check(activeFill == p.primary) {
                                "Enabled retry fill=${activeFill.toUInt().toString(16)} expected=${p.primary.toUInt().toString(16)} " +
                                    "view=${other.button.drawableState.contentToString()}"
                            }
                            other.button.isEnabled = false
                            check(renderedFill(other.button) == mix(p.low, p.text, .12f)) {
                                "Disabled retry is missing its disabled fill"
                            }
                            other.button.isEnabled = true
                            check(renderedFill(other.button) == p.primary)
                            val label = other.button.text
                            other.button.setTextColor(Color.MAGENTA)
                            other.button.background = null
                            other.image.setImageAlpha(240)
                            check(ui.failure(other.state, other.button))
                            check(other.button.background.current is RippleDrawable && other.button.currentTextColor == p.onPrimary)
                            check(other.button.text === label && other.image.imageAlpha == 240)
                            online = true
                            other.button.tap()
                            root.post {
                                check(retries == 2 && scan.drawable != null)
                                check(failure.childCount == 0)
                                ready()
                                check(state.visibility == View.GONE && scan.drawable == null && content.isShown)
                                when (mode) {
                                    "loading" -> loading()
                                    "error" -> failed(false, true)
                                    "offline" -> failed(true, true)
                                    else -> error("Unknown state: $mode")
                                }
                                page.requestFocus()
                                root.afterLayout {
                                    if (mode != "loading") assertPanel(checkNotNull(panel), column.width)
                                    Log.i("QD3Probe", "PASS Guild recommendation state=$mode night=${p.night} font=${activity.resources.configuration.fontScale}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun assertPanel(panel: Panel, width: Int) {
        check(panel.state.width <= width && panel.title.isAccessibilityHeading)
        check(panel.title.currentTextColor == p.text && panel.image.width == dp(56))
        check(panel.title.layout.height <= panel.title.height)
        check(panel.title.right <= panel.body.width)
        if (panel.button.visibility == View.VISIBLE) {
            check(panel.button.height >= dp(48) && panel.button.width >= dp(48))
            check(panel.button.right <= panel.body.width)
            check(panel.button.layout.height + panel.button.paddingTop + panel.button.paddingBottom <= panel.button.height)
        }
    }

    private fun text(narrow: Boolean) = if (narrow) "تعذر تحميل القنوات" else "暂时无法加载推荐频道"

    private fun renderedFill(button: TextView): Int {
        val bitmap = Bitmap.createBitmap(button.width, button.height, Bitmap.Config.ARGB_8888)
        return try {
            val drawable = button.background
            drawable.setBounds(0, 0, button.width, button.height)
            drawable.jumpToCurrentState()
            drawable.draw(Canvas(bitmap))
            bitmap.getPixel(button.width / 2, button.height / 2)
        } finally {
            bitmap.recycle()
        }
    }

    private inner class Panel(narrow: Boolean, retry: Boolean, medium: Boolean) {
        val state = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val title = TextView(activity).apply { id = Target.MY_GUILD_STATE_TITLE; text = text(narrow) }
        val image = ImageView(activity).apply {
            id = Target.MY_GUILD_STATE_IMAGE
            setImageDrawable(Symbol(Mark.SEARCH, p.onSecondaryContainer, width = dp(32)))
        }
        val button = TextView(activity).apply {
            id = if (medium) Target.QUI_EMPTY_RETRY_MEDIUM else Target.MY_GUILD_RETRY
            text = if (narrow) "إعادة المحاولة" else "重试"
            visibility = if (retry) View.VISIBLE else View.GONE
            minWidth = dp(if (medium) 88 else 168)
            setSingleLine(true)
            isFocusable = true
        }
        init {
            state.addView(body, LinearLayout.LayoutParams(-2, -2))
            body.addView(image, LinearLayout.LayoutParams(dp(80), dp(80)))
            body.addView(title, LinearLayout.LayoutParams(-2, -2))
            body.addView(TextView(activity).apply {
                id = Target.MY_GUILD_STATE_DESCRIPTION
                visibility = View.GONE
            }, LinearLayout.LayoutParams(-2, -2))
            body.addView(button, LinearLayout.LayoutParams(-2, dp(36)))
        }
    }

    @SuppressLint("ResourceType") // Drawable ID verified against the target APK's resource table.
    private fun verifyTargets(): () -> GradientDrawable {
        val pm = activity.packageManager
        val r = pm.getResourcesForApplication(Target.PACKAGE)
        val resources = mapOf(
            Target.GUILD_RECOMMEND_STATUS to "34h", Target.GUILD_RECOMMEND_SKELETON to "t_e",
            Target.GUILD_RECOMMEND_FAILURE to "s__", Target.MY_GUILD_STATE_IMAGE to "q5z",
            Target.MY_GUILD_STATE_TITLE to "q64", Target.MY_GUILD_STATE_DESCRIPTION to "q5y",
            Target.MY_GUILD_RETRY to "q60", Target.QUI_EMPTY_RETRY_MEDIUM to "q62",
            0x7f0d097b to "dhi", 0x7f0d0658 to "cyl", 0x7f081a12 to "guild_recommend_cards_loading"
        )
        resources.forEach { (id, name) -> check(r.getResourceEntryName(id) == name) }
        val native = r.getDrawable(0x7f081a12, null)
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val loader = PathClassLoader((listOf(info.sourceDir) + info.splitSourceDirs.orEmpty())
            .joinToString(File.pathSeparator), ClassLoader.getSystemClassLoader())
        val hooks = linkedSetOf<String>()
        GuildRecommendStatus(object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check((method.staticReceiver() != null) == (method.name == "d"))
                check(hooks.add(method.declaringClass.simpleName + "." + method.name))
                if (method.name == "d") {
                    val owner = checkNotNull(method.staticReceiver())
                    val other = FrameLayout(activity).apply { id = Target.GUILD_RECOMMEND_STATUS }
                    val background = other.background
                    val sentinel = Any()
                    check(callback(owner, other, sentinel) === sentinel && other.background === background)
                }
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }, loader) { styles }.install()
        check(hooks == setOf("GuildRecommendDetailLoadingPart.onInitView", "GDiscoveryStatusView.d",
            "GDiscoveryStatusView.c", "ScanningLightView.onVisibilityAggregated", "QUIButton.m"))
        Log.i("QD3Probe", "PASS Guild recommendation status targets ${resources.size} resources and ${hooks.size} hooks")
        return { GradientDrawable().apply { setSize(native.intrinsicWidth, native.intrinsicHeight); setColor(Color.MAGENTA) } }
    }

    private fun View.afterLayout(run: () -> Unit) {
        viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                viewTreeObserver.removeOnPreDrawListener(this)
                post(run)
                return true
            }
        })
        invalidate()
    }

    private fun View.tap() {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, width / 2f, height / 2f, 0)
            try { dispatchTouchEvent(event) } finally { event.recycle() }
        }
    }
}
