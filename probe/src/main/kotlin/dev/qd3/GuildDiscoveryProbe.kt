package dev.qd3

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class GuildDiscoveryProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = GuildDiscoveryStyles(styles)
    private fun dp(n: Int) = p.dp(n)

    private fun verifyTargets() {
        val pm = activity.packageManager
        val r = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(
            Target.DISCOVERY_FAB_WRAPPER to "pp6", Target.DISCOVERY_FAB to "pp4",
            Target.DISCOVERY_FAB_ICON to "pp5", Target.DISCOVERY_GUIDE_TITLE to "ya2",
            Target.DISCOVERY_GUIDE_ART to "ya3", Target.DISCOVERY_GUIDE_BACKGROUND to "ya4",
            Target.DISCOVERY_GUIDE_ACTION to "ya5", Target.DISCOVERY_GUIDE_SUMMARY to "ya6",
            Target.TITLE to "title", Target.DISCOVERY_HOT_SUMMARY to "qja",
            Target.DISCOVERY_HOT_ART to "qko", Target.DISCOVERY_HOT_ICON to "o_i",
            0x7f0612da to "qui_common_bg_top_light", 0x7f0612de to "qui_common_border_light",
            0x7f0d096c to "dh4", 0x7f0d096d to "dh5", 0x7f0d096e to "dh6",
            0x7f0d097e to "dhl", 0x7f0d0b78 to "dv_"
        )
        ids.forEach { (id, name) -> check(r.getResourceEntryName(id) == name) }
        val tokens = QqTokens(r) { p }
        check(tokens.color(r, 0x7f0612da) == p.low)
        check(tokens.color(r, 0x7f0612de) == p.divider)
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val hooks = linkedSetOf<String>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(hooks.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        GuildDiscovery(bridge, loader) { styles }.apply {
            installFab()
            installGuide()
            installGuideShape()
            installHotCards()
        }
        check(hooks == setOf("DiscoverPublishFabPart.onInitView", "PublishGuidePopoverPart.oa",
            "PublishGuidePopoverBgView.c", "ViewHolder.m"))
        Log.i("QD3Probe", "PASS Guild discovery targets " + ids.size + " resources and " + hooks.size + " hooks")
    }

    private fun text(label: String, size: Float, viewId: Int = View.NO_ID) = TextView(activity).apply {
        id = viewId
        text = label
        textSize = size
        setTextColor(p.text)
    }

    private fun image(viewId: Int, color: Int) = ImageView(activity).apply {
        id = viewId
        setImageDrawable(styles.shape(color, 8))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun tap(view: View) {
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            MotionEvent.obtain(time, SystemClock.uptimeMillis(), action,
                view.width / 2f, view.height / 2f, 0).also {
                view.dispatchTouchEvent(it)
                it.recycle()
            }
        }
    }

    private inner class Guide(end: Boolean) {
        var taps = 0
        private val title = line("发布你的第一条帖子", 16f, Target.DISCOVERY_GUIDE_TITLE)
        private val summary = line(if (end) "" else "和频道里的伙伴分享想法", 14f, Target.DISCOVERY_GUIDE_SUMMARY)
        private fun line(label: String, size: Float, id: Int) = text(label, size, id).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, size)
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        private val arrow = object : View(activity) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val path = Path()
            override fun onDraw(canvas: Canvas) {
                path.rewind()
                val tip = dp(8).toFloat()
                val right = width.toFloat() - if (end) tip else 0f
                val bottom = height.toFloat() - if (end) 0f else tip
                val center = if (end) bottom / 2 else right * .78f
                path.addRoundRect(RectF(1f, 1f, right - 1, bottom - 1),
                    dp(12).toFloat(), dp(12).toFloat(), Path.Direction.CW)
                if (end) {
                    path.moveTo(right - 2, center - tip)
                    path.lineTo(width.toFloat(), center)
                    path.lineTo(right - 2, center + tip)
                } else {
                    path.moveTo(center + tip, bottom - 2)
                    path.lineTo(center, height.toFloat())
                    path.lineTo(center - tip, bottom - 2)
                }
                path.close()
                paint.color = p.low
                canvas.drawPath(path, paint)
            }
        }.apply { id = Target.DISCOVERY_GUIDE_BACKGROUND }
        val action = LinearLayout(activity).apply {
            id = Target.DISCOVERY_GUIDE_ACTION
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = if (end) "打开发布引导" else "发布你的第一条帖子，和频道里的伙伴分享想法"
            setPaddingRelative(dp(12), 0, dp(12), 0)
            if (!end) addView(image(Target.DISCOVERY_GUIDE_ART, p.tertiaryContainer), dp(38), dp(38))
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(if (end) 0 else dp(10), 0, 0, 0)
                addView(title)
                addView(summary.apply { visibility = if (end) View.GONE else View.VISIBLE })
            })
            setOnClickListener { taps++ }
        }
        val panel = FrameLayout(activity).apply {
            addView(arrow, -1, -1)
            addView(action, FrameLayout.LayoutParams(-1, dp(60)).apply {
                if (end) marginEnd = dp(8)
            })
        }
        init {
            val description = action.contentDescription
            check(ui.guideAction(action))
            check(panel.findViewById<View>(Target.DISCOVERY_GUIDE_BACKGROUND) === arrow)
            check(arrow.background == null && action.contentDescription == description)
            check(summary.visibility == if (end) View.GONE else View.VISIBLE)
            check(title.currentTextColor == p.text && summary.currentTextColor == p.muted)
            check(action.foreground is RippleDrawable)
            val overlay = action.foreground
            check(ui.guideAction(action) && action.foreground === overlay)
        }
    }

    private inner class Card(text: String, picture: Boolean, gradient: Boolean) {
        var taps = 0
        private val photo = image(Target.DISCOVERY_HOT_ART, p.secondaryContainer)
        private val title = text(text, 14f, Target.TITLE).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        private val subtitle = text("活动 · 示例频道", 12f, Target.DISCOVERY_HOT_SUMMARY).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-2, dp(82))
            setPaddingRelative(dp(12), dp(8), dp(12), dp(8))
            addView(LinearLayout(activity).apply {
                addView(title, LinearLayout.LayoutParams(0, -2, 1f))
                addView(photo, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginStart = dp(6) })
            }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(subtitle)
            setOnClickListener { taps++ }
        }
        init {
            bind(!picture, !gradient)
            bind(picture, gradient)
        }
        private fun bind(picture: Boolean, gradient: Boolean) {
            val photoArt = photo.drawable
            val primary = styles.shape(p.container, 8)
            val accent = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(if (p.night) 0xff413130.toInt() else 0xfffff4ee.toInt(), p.container))
            val native = if (gradient) LayerDrawable(arrayOf(primary, accent)) else primary
            card.background = native
            photo.visibility = if (picture) View.VISIBLE else View.GONE
            val content = subtitle.text
            check(ui.hotCard(card))
            check(subtitle.text === content && subtitle.ellipsize == TextUtils.TruncateAt.END)
            check(card.paddingStart == dp(12) && photo.drawable === photoArt)
            check(title.typeface == Typeface.create("sans-serif-medium", Typeface.NORMAL))
            if (activity.resources.configuration.fontScale >= 1.5f) check(title.maxLines == 1)
            if (picture) {
                check(card.background === native)
                if (native is LayerDrawable) {
                    val base = native.getDrawable(0) as GradientDrawable
                    val overlay = native.getDrawable(1) as GradientDrawable
                    check(base.cornerRadius == dp(12).toFloat())
                    check(overlay.cornerRadius == dp(12).toFloat() && overlay.colors?.contentEquals(accent.colors) == true)
                } else check((native as GradientDrawable).cornerRadius == dp(12).toFloat())
            } else {
                check(card.background !== native)
                val fill = card.background as GradientDrawable
                check(fill.color?.defaultColor == p.container && fill.cornerRadius == dp(12).toFloat())
            }
            check(card.foreground is RippleDrawable)
        }
    }

    fun show(screen: LinearLayout) {
        verifyTargets()
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(16), 0, dp(16), 0)
        }
        screen.addView(root, -1, -2)
        root.addView(text("频道发现", 28f).apply {
            setPadding(0, dp(12), 0, dp(24))
            isAccessibilityHeading = true
        })
        root.addView(text("热门活动", 16f), -1, dp(40))
        val first = Card("周末城市徒步", true, true)
        val second = Card("春日摄影交流", false, false)
        root.addView(LinearLayout(activity).apply {
            addView(first.card, LinearLayout.LayoutParams(0, dp(82), 1f).apply { marginEnd = dp(8) })
            addView(second.card, LinearLayout.LayoutParams(0, dp(82), 1f))
        }, -1, dp(82))

        val below = Guide(false)
        val beside = Guide(true)
        val fab = FrameLayout(activity).apply {
            id = Target.DISCOVERY_FAB
            contentDescription = "发布器"
            isFocusable = true
            addView(ImageView(activity).apply {
                id = Target.DISCOVERY_FAB_ICON
                setImageDrawable(Symbol(Mark.ADD, p.onPrimaryContainer, width = dp(24)))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
        }
        var fabTaps = 0
        fab.setOnClickListener { fabTaps++ }
        val wrapping = FrameLayout(activity).apply {
            id = Target.DISCOVERY_FAB_WRAPPER
            setPadding(dp(6), dp(6), dp(6), dp(6))
            translationX = dp(3).toFloat()
            elevation = dp(6).toFloat()
            addView(fab, FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER))
        }
        val stage = FrameLayout(activity)
        root.addView(stage, -1, dp(250))
        stage.addView(below.panel, FrameLayout.LayoutParams(dp(276), dp(68), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(40)
            marginEnd = dp(16)
        })
        stage.addView(beside.panel, FrameLayout.LayoutParams(dp(244), dp(60), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(146)
            marginEnd = dp(72)
        })
        stage.addView(wrapping, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(144)
        })
        wrapping.visibility = View.INVISIBLE
        val originalGlyph = fab.findViewById<ImageView>(Target.DISCOVERY_FAB_ICON).drawable
        check(ui.fab(wrapping))
        check(wrapping.visibility == View.INVISIBLE && wrapping.translationX == dp(3).toFloat())
        check(wrapping.paddingStart == dp(6) && fab.contentDescription == "发布器")
        wrapping.visibility = View.VISIBLE
        val ripple = fab.background as RippleDrawable
        val fill = ripple.getDrawable(0) as GradientDrawable
        check(fill.color?.defaultColor == p.primaryContainer)
        check(ui.fab(wrapping) && fab.background === ripple)
        check(fab.findViewById<ImageView>(Target.DISCOVERY_FAB_ICON).drawable === originalGlyph)
        stage.post {
            check(fab.width == dp(56) && fab.height == dp(56))
            check(fab.performClick() && fabTaps == 1)
            fab.isEnabled = false
            tap(fab)
            check(fill.color?.getColorForState(fab.drawableState, 0) != p.primaryContainer)
            fab.isEnabled = true
            tap(below.action)
            tap(beside.action)
            tap(first.card)
            tap(second.card)
            stage.post {
                check(fabTaps == 1 && below.taps == 1 && beside.taps == 1 && first.taps == 1 && second.taps == 1)
                Log.i("QD3Probe", "PASS Guild discovery controls night=${p.night}")
            }
        }
    }
}
