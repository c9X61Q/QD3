package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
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
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable
import kotlin.math.roundToInt

internal class GuildSpecialActivityProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val component = GuildSpecialActivityStyles()
    private fun dp(value: Int) = p.dp(value)

    fun show(root: LinearLayout, narrow: Boolean) {
        val failure = verifyTargets()
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        root.addView(ScrollView(activity).apply { addView(content) }, -1, -1)
        val wide = minOf(dp(384), activity.resources.displayMetrics.widthPixels - dp(32))
        val width = if (narrow) minOf(dp(248), wide) else wide
        val ltr = Section(width, false, narrow, failure)
        val rtl = Section(width, true, true, failure)
        content.addView(ltr.root, width, -2)
        content.addView(rtl.root, LinearLayout.LayoutParams(width, -2).apply { topMargin = dp(24) })
        root.post {
            for (section in listOf(ltr, rtl)) {
                check(section.heading.isAccessibilityHeading)
                check(section.heading.height >= section.heading.lineHeight)
                section.checkCards()
            }
            root.post {
                for (section in listOf(ltr, rtl)) {
                    section.checkTaps()
                    section.repeatBind()
                }
                val config = activity.resources.configuration
                Log.i("QD3Probe", "PASS Guild special activities narrow=$narrow night=${p.night} font=${config.fontScale}")
            }
        }
    }

    private fun verifyTargets(): Int {
        val pm = activity.packageManager
        val res = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(Target.DISCOVERY_SPECIAL_ROW to "67", Target.TITLE to "title",
            Target.DISCOVERY_SPECIAL_COVER to "bat", Target.DISCOVERY_SPECIAL_TITLE to "f5e",
            Target.DISCOVERY_SPECIAL_COVER_FAILURE to "k8", 0x7f0d0966 to "dgy", 0x7f0d0971 to "dh9")
        ids.forEach { (id, name) -> check(res.getResourceEntryName(id) == name) }
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val hooks = mutableListOf<String>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(method.parameterCount == 0)
                hooks += method.declaringClass.simpleName + "." + method.name
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        GuildSpecialActivities(bridge, loader) { styles }.install()
        check(hooks == listOf("SpecialActivityCardLinearLayout.a"))
        Log.i("QD3Probe", "PASS Guild special activities targets ${ids.size} resources and ${hooks.size} hook")
        return res.getColor(Target.DISCOVERY_SPECIAL_COVER_FAILURE, null)
    }

    private inner class Section(width: Int, rtl: Boolean, compact: Boolean, failure: Int) {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val heading = TextView(activity).apply {
            id = Target.TITLE
            text = if (rtl) "فعاليات مميزة" else "特色活动"
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
        }
        val row = LinearLayout(activity).apply {
            id = Target.DISCOVERY_SPECIAL_ROW
            gravity = Gravity.CENTER_VERTICAL
        }
        private val count = if (compact) 4 else 2
        private val factor = width / (count * (if (compact) 87f else 190f) + (count - 1) * 16f)
        private val tileWidth = ((if (compact) 87 else 190) * factor).toInt()
        private val stockHeight = (87f * factor).toInt()
        private val gap = (16f * factor).toInt()
        private val cards = List(count) { index ->
            val label = when {
                rtl -> listOf("ليالي النجوم", "أمسية للرسم والألوان", "", "فعالية اليوم")[index]
                compact -> listOf("周末观星", "插画作品分享交流会", "", "摄影散步")[index]
                else -> listOf("周末观星计划", "插画作品分享交流会")[index]
            }
            Card(label, when (index) {
                0 -> art()
                1 -> ColorDrawable(failure)
                2 -> null
                else -> GradientDrawable(GradientDrawable.Orientation.TR_BL, intArrayOf(0xffdaa0d3.toInt(), 0xff623f7e.toInt()))
            }, index != 3)
        }
        private val failureColor = failure

        init {
            root.addView(heading, -1, dp(24))
            root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            cards.forEachIndexed { index, card ->
                row.addView(card.root, LinearLayout.LayoutParams(tileWidth, stockHeight).apply {
                    if (index > 0) leftMargin = gap
                })
            }
            check(update())
        }

        private fun update() = component.update(row, styles, failureColor) { candidate ->
            cards.any { it.root === candidate }
        }

        fun checkCards() {
            val item = cards.first()
            val missing = cards[1]
            check(contrast(p.text, p.high) >= 4.5)
            for (card in cards) {
                check(card.root.width == tileWidth)
                check(card.root.width >= dp(48) && card.root.height >= dp(48))
                check(card.cover.height >= dp(48) && card.root.foreground is RippleDrawable)
                check((card.root.background as GradientDrawable).cornerRadius == dp(12).toFloat())
                if (card.title.text.isNotBlank()) {
                    val layout = checkNotNull(card.title.layout)
                    check(card.cover.bottom == card.title.top && card.title.bottom == card.root.height)
                    check(layout.height <= card.title.height - card.title.paddingTop - card.title.paddingBottom)
                    check(layout.lineCount in 1..2)
                } else check(card.cover.height == card.root.height)
                check(card.cover.drawable === card.source)
            }
            val ordered = cards.map { it.root }.sortedBy { it.left }
            check(ordered.zipWithNext().all { (a, b) -> b.left - a.right == gap })
            check(item.cover.pixel() != missing.cover.pixel())
            check(missing.cover.pixel() == p.container)
            cards.getOrNull(2)?.let { check(it.cover.pixel() == p.container) }
            val loadedLater = art()
            missing.cover.setImageDrawable(loadedLater)
            check(missing.cover.pixel() != p.container && missing.cover.drawable === loadedLater)
            missing.cover.setImageDrawable(missing.source)

            item.root.dispatchTap()
            if (count == 4) cards.last().root.dispatchTap()
        }

        fun checkTaps() {
            check(cards.first().taps == 1)
            if (count == 4) check(cards.last().taps == 0 && !cards.last().root.isEnabled)
        }

        fun repeatBind() {
            val item = cards.first()
            val oldForeground = item.root.foreground
            val oldHeight = item.root.layoutParams.height
            val oldTitle = item.title.text
            check(update())
            check(item.root.foreground === oldForeground && item.root.layoutParams.height == oldHeight)
            row.visibility = View.GONE
            check(update() && row.visibility == View.GONE)
            row.visibility = View.VISIBLE
            val second = cards[1]
            second.root.visibility = View.GONE
            item.title.text = ""
            check(update() && second.root.visibility == View.GONE)
            check(item.cover.layoutParams.height == item.root.layoutParams.height)
            item.title.text = oldTitle
            second.root.visibility = View.VISIBLE
            check(update() && item.root.layoutParams.height == oldHeight)
            check(item.cover.layoutParams.height < item.root.layoutParams.height)
            check(item.title.ellipsize == TextUtils.TruncateAt.END && item.title.text === oldTitle)
        }
    }

    private inner class Card(label: String, val source: Drawable?, enabled: Boolean) {
        var taps = 0
        val cover = ImageView(activity).apply {
            id = Target.DISCOVERY_SPECIAL_COVER
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageDrawable(source)
        }
        val title = TextView(activity).apply {
            id = Target.DISCOVERY_SPECIAL_TITLE
            text = label
            isSingleLine = true
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f)
        }
        val root = FrameLayout(activity).apply {
            addView(cover, FrameLayout.LayoutParams(-1, -1))
            addView(title, FrameLayout.LayoutParams(-2, dp(20), Gravity.BOTTOM).apply { bottomMargin = dp(6) })
            setOnClickListener { taps++ }
            isEnabled = enabled
        }
    }

    private fun art() = GradientDrawable(
        GradientDrawable.Orientation.TL_BR, intArrayOf(0xff333564.toInt(), 0xff6d86ba.toInt(), 0xffc2cde4.toInt()))

    private fun ImageView.pixel(): Int {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            draw(Canvas(bitmap))
            bitmap.getPixel(dp(4), (height * .25).roundToInt())
        } finally {
            bitmap.recycle()
        }
    }

    private fun View.dispatchTap() {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, width / 2f, height / 2f, 0)
            try { dispatchTouchEvent(event) } finally { event.recycle() }
        }
    }

    private fun contrast(a: Int, b: Int): Double {
        val x = Color.luminance(a)
        val y = Color.luminance(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
}
