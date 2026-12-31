package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/** Presentation shared by the real QQ views and the standalone fixture. */
internal class MyGuildStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun standaloneBar(bar: View, title: TextView?, back: View?, create: ImageView?) {
        val ui = SecondaryStyles(styles)
        ui.surface(bar)
        title?.let {
            ui.title(it)
            if (Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading = true
        }
        // The original vectors carry the back and create actions. Scope tinting to this app bar.
        back?.background?.mutate()?.colorFilter = PorterDuffColorFilter(p.text, PorterDuff.Mode.SRC_IN)
        create?.drawable?.mutate()?.colorFilter = PorterDuffColorFilter(p.primary, PorterDuff.Mode.SRC_IN)
    }

    fun skeleton(view: ImageView): Boolean {
        val native = view.drawable ?: return false
        if ((native as? Skeleton)?.palette !== p) {
            if (native.intrinsicWidth <= 0 || native.intrinsicHeight <= 0) return false
            view.setImageDrawable(Skeleton(p, native.intrinsicWidth, native.intrinsicHeight))
        }
        return true
    }

    fun state(row: View, offline: Boolean): TextView? {
        val image = row.findViewById<View>(Target.MY_GUILD_STATE_IMAGE) as? ImageView ?: return null
        val panel = image.parent as? LinearLayout ?: return null
        val title = panel.findViewById<View>(Target.MY_GUILD_STATE_TITLE) as? TextView ?: return null
        val description = panel.findViewById<View>(Target.MY_GUILD_STATE_DESCRIPTION) as? TextView ?: return null
        val carrier = if (offline) mix(p.container, p.error, .14f) else p.secondaryContainer
        plate(panel, p.low, 28)
        padding(panel, 24, 20, 24, 20)
        image.scaleType = ImageView.ScaleType.FIT_CENTER
        plate(image, carrier, 28)
        padding(image, 8, 8, 8, 8)
        box(image, p.dp(72), p.dp(72), 0)
        text(title, 22, 28, p.text)
        title.gravity = Gravity.CENTER
        if (Build.VERSION.SDK_INT >= 28 && !title.isAccessibilityHeading) title.isAccessibilityHeading = true
        box(title, WRAP_CONTENT, WRAP_CONTENT, 12)
        text(description, 14, 20, p.muted)
        description.gravity = Gravity.CENTER
        box(description, WRAP_CONTENT, WRAP_CONTENT, 4)

        // QQ rebinds the row to either MATCH_PARENT or a 250dp exact height.
        // Use its compact height as a floor so wrapped large text can grow the item.
        val params = row.layoutParams
        if (params != null && params.height > 0) {
            if (row.minimumHeight != params.height) row.minimumHeight = params.height
            params.height = WRAP_CONTENT
            row.layoutParams = params
        } else if (params != null && params.height != WRAP_CONTENT && row.minimumHeight != 0) {
            row.minimumHeight = 0
        }

        if (!offline) return null
        val retry = panel.findViewById<View>(Target.MY_GUILD_RETRY) as? TextView ?: return null
        box(retry, WRAP_CONTENT, WRAP_CONTENT, 12)
        retry(retry)
        return retry
    }

    fun retry(view: TextView) {
        val colors = ColorStateList(
            enabled, intArrayOf(mix(p.low, p.text, .38f), p.onPrimary)
        )
        text(view, 14, 20, p.onPrimary, medium = true, colors = colors)
        view.gravity = Gravity.CENTER
        if (view.minHeight != p.dp(48)) view.minHeight = p.dp(48)
        if (view.minWidth != p.dp(80)) view.minWidth = p.dp(80)
        padding(view, 20, 10, 20, 10)
        view.backgroundTintList = null
        view.stateListAnimator = null
        view.elevation = 0f
        if ((view.background as? RetryFeedback)?.palette !== p) {
            fun fill(color: Int) = InsetDrawable(styles.shape(color, 999), 0, p.dp(4), 0, p.dp(4))
            with(styles) {
                view.paint(RetryFeedback(p, fill(p.primary), fill(mix(p.low, p.text, .12f))))
            }
        }
    }

    fun footer(row: View) {
        if (row.id != Target.MY_GUILD_FOOTER) return
        val progress = row.findViewById<View>(Target.MY_GUILD_FOOTER_PROGRESS) as? ProgressBar ?: return
        val caption = row.findViewById<View>(Target.MY_GUILD_FOOTER_LABEL) as? TextView ?: return
        padding(row, 16, 16, 16, 24)
        val tint = ColorStateList.valueOf(p.primary)
        if (progress.indeterminateTintList != tint) progress.indeterminateTintList = tint
        box(progress, p.dp(24), p.dp(24))
        text(caption, 14, 20, p.muted, medium = true)
        for (id in intArrayOf(Target.MY_GUILD_FOOTER_LINE_START, Target.MY_GUILD_FOOTER_LINE_END)) {
            val rule = row.findViewById<View>(id) ?: continue
            val color = ColorStateList.valueOf(p.divider)
            if (rule.backgroundTintList != color) rule.backgroundTintList = color
            box(rule, p.dp(24), p.dp(1))
        }
    }

    private fun text(view: TextView, sp: Int, lineSp: Int, color: Int, medium: Boolean = false,
                     colors: ColorStateList = ColorStateList.valueOf(color)) {
        fun pixels(value: Int) = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, value.toFloat(), view.resources.displayMetrics
        )
        if (view.textSize != pixels(sp)) view.textSize = sp.toFloat()
        val family = if (medium) mediumFace else Typeface.DEFAULT
        if (view.typeface != family) view.typeface = family
        val line = pixels(lineSp).toInt()
        if (view.lineHeight != line) {
            if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(line)
            else view.setLineSpacing(line - view.paint.getFontMetricsInt(null).toFloat(), 1f)
        }
        if (view.textColors != colors) view.setTextColor(colors)
    }

    private fun box(view: View, width: Int, height: Int, gap: Int? = null) {
        val lp = view.layoutParams ?: return
        val margins = lp as? ViewGroup.MarginLayoutParams
        val top = gap?.let(p::dp)
        if (lp.width == width && lp.height == height &&
            (top == null || margins == null || margins.topMargin == top)) return
        lp.width = width
        lp.height = height
        if (top != null && margins != null) margins.topMargin = top
        view.layoutParams = lp
    }

    private fun padding(view: View, start: Int, top: Int, end: Int, bottom: Int) {
        val a = p.dp(start)
        val b = p.dp(top)
        val c = p.dp(end)
        val d = p.dp(bottom)
        if (view.paddingStart != a || view.paddingTop != b || view.paddingEnd != c || view.paddingBottom != d)
            view.setPaddingRelative(a, b, c, d)
    }

    private fun plate(view: View, color: Int, radius: Int) {
        val current = view.background as? Plate
        if (current?.tone != color || current.radiusDp != radius) with(styles) {
            view.backgroundTintList = null
            view.paint(Plate(color, radius, p.dp(radius).toFloat()))
        }
    }

    private class Plate(val tone: Int, val radiusDp: Int, radiusPx: Float) : GradientDrawable() {
        init { setColor(tone); cornerRadius = radiusPx }
    }

    private class RetryFeedback(val palette: Palette, active: Drawable, inactive: Drawable) : StateListDrawable() {
        init {
            addState(enabled[0], inactive)
            addState(enabled[1], RippleDrawable(ColorStateList(
                arrayOf(intArrayOf(attr.state_focused), intArrayOf()),
                intArrayOf((palette.onPrimary and 0xffffff) or 0x1f000000,
                    (palette.onPrimary and 0xffffff) or 0x1a000000)
            ), active, null))
        }
    }

    /** Alpha mask for QQ's existing visibility-controlled scan. No independent animator. */
    private class Skeleton(val palette: Palette, private val width: Int, private val height: Int) : Drawable() {
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.high }
        override fun getIntrinsicWidth() = width
        override fun getIntrinsicHeight() = height
        override fun setAlpha(alpha: Int) { ink.alpha = alpha; invalidateSelf() }
        override fun setColorFilter(colorFilter: ColorFilter?) { ink.colorFilter = colorFilter; invalidateSelf() }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT

        override fun draw(canvas: Canvas) {
            val save = canvas.save()
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            canvas.scale(bounds.width() / 428f, bounds.height() / 480f)
            for (i in 0 until 5) {
                val y = 24f + i * 88f
                canvas.drawRoundRect(20f, y + 8, 68f, y + 56, 16f, 16f, ink)
                canvas.drawRoundRect(84f, y + 13, 250f + (i % 3) * 27, y + 29, 8f, 8f, ink)
                canvas.drawRoundRect(84f, y + 39, 190f + (i % 2) * 28, y + 51, 6f, 6f, ink)
                canvas.drawRoundRect(344f, y + 16, 408f, y + 48, 16f, 16f, ink)
            }
            canvas.restoreToCount(save)
        }
    }

    private companion object {
        val mediumFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
    }
}
