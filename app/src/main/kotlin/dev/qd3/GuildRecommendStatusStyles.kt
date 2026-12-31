package dev.qd3

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min

internal class GuildRecommendStatusStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun skeleton(view: ImageView): Boolean {
        val native = view.drawable ?: return false
        if (native.intrinsicWidth <= 0 || native.intrinsicHeight <= 0) return false
        if (view.scaleType != ImageView.ScaleType.FIT_XY) view.scaleType = ImageView.ScaleType.FIT_XY
        if ((native as? Skeleton)?.palette !== p) {
            view.setImageDrawable(Skeleton(p, native.intrinsicWidth, native.intrinsicHeight))
        }
        return true
    }

    fun failure(state: View, retry: TextView?): Boolean {
        val image = state.findViewById<ImageView>(Target.MY_GUILD_STATE_IMAGE) ?: return false
        val body = image.parent as? LinearLayout ?: return false
        val title = body.findViewById<TextView>(Target.MY_GUILD_STATE_TITLE) ?: return false
        val description = body.findViewById<TextView>(Target.MY_GUILD_STATE_DESCRIPTION) ?: return false

        SecondaryStyles(styles).surface(state)
        padding(state, 8, 8)
        plate(body, p.container, 28)
        padding(body, 12, 16)
        box(image, p.dp(56), p.dp(56), 0)
        if (image.scaleType != ImageView.ScaleType.FIT_CENTER) image.scaleType = ImageView.ScaleType.FIT_CENTER
        plate(image, p.secondaryContainer, 999)
        padding(image, 6, 6)
        text(title, 16, 24, p.text)
        box(title, WRAP_CONTENT, WRAP_CONTENT, 8)
        if (Build.VERSION.SDK_INT >= 28 && !title.isAccessibilityHeading) title.isAccessibilityHeading = true
        text(description, 14, 20, p.muted)
        box(description, WRAP_CONTENT, WRAP_CONTENT, 4)
        if (retry != null && retry.parent === body) retry(retry)
        return true
    }

    fun retry(view: TextView) {
        // QUI styles can include an exact height and a 168dp minimum. Allow narrow split panes
        // and larger fonts to measure content inside the existing FrameLayout.
        box(view, WRAP_CONTENT, WRAP_CONTENT, 12)
        if (view.maxLines != Int.MAX_VALUE) view.setSingleLine(false)
        MyGuildStyles(styles).retry(view)
    }

    private fun text(view: TextView, size: Int, line: Int, ink: Int) {
        fun sp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
            value.toFloat(), view.resources.displayMetrics)
        if (view.textSize != sp(size)) view.textSize = size.toFloat()
        if (view.typeface != Typeface.DEFAULT) view.typeface = Typeface.DEFAULT
        if (view.lineHeight != sp(line).toInt()) {
            if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(sp(line).toInt())
            else view.setLineSpacing(sp(line) - view.paint.getFontMetricsInt(null), 1f)
        }
        if (view.currentTextColor != ink || view.textColors.isStateful) view.setTextColor(ink)
        if (view.gravity != Gravity.CENTER) view.gravity = Gravity.CENTER
    }

    private fun box(view: View, width: Int, height: Int, top: Int) {
        val params = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (params.width == width && params.height == height && params.topMargin == p.dp(top)) return
        params.width = width
        params.height = height
        params.topMargin = p.dp(top)
        view.layoutParams = params
    }

    private fun plate(view: View, tone: Int, dp: Int) {
        val current = view.background as? Plate
        val radius = p.dp(dp)
        if (current?.tone != tone || current.radius != radius) with(styles) {
            view.backgroundTintList = null
            view.paint(Plate(tone, radius))
        }
    }

    private fun padding(view: View, inline: Int, block: Int) {
        val x = p.dp(inline)
        val y = p.dp(block)
        if (view.paddingStart != x || view.paddingEnd != x || view.paddingTop != y || view.paddingBottom != y) {
            view.setPaddingRelative(x, y, x, y)
        }
    }

    private class Plate(val tone: Int, val radius: Int) : GradientDrawable() {
        init { setColor(tone); cornerRadius = radius.toFloat() }
    }

    /** Card-shaped alpha mask for the host shader. All spacing follows available pane width. */
    private class Skeleton(val palette: Palette, private val width: Int, private val height: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var opacity = 255

        override fun getIntrinsicWidth() = width
        override fun getIntrinsicHeight() = height
        override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity() = PixelFormat.TRANSLUCENT

        override fun draw(canvas: Canvas) {
            fun dp(dim: Int) = palette.dp(dim).toFloat()
            val pad = dp(8)
            val cardWidth = min(bounds.width() - 2 * pad, dp(560))
            if (cardWidth <= 2 * pad) return
            val x = (bounds.width() - cardWidth) / 2
            val saved = canvas.save()
            canvas.clipRect(bounds)
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            if (layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                canvas.translate(bounds.width().toFloat(), 0f)
                canvas.scale(-1f, 1f)
            }
            fun rect(l: Float, t: Float, r: Float, b: Float, radius: Int, color: Int) {
                paint.color = color
                paint.alpha = opacity
                canvas.drawRoundRect(l, t, r, b, dp(radius), dp(radius), paint)
            }
            val compact = cardWidth < dp(172)
            val cardHeight = dp(if (compact) 162 else 116)
            var y = dp(8)
            while (y < bounds.height()) {
                rect(x, y, x + cardWidth, y + cardHeight, 12, palette.low)
                val l = x + pad
                val t = y + pad
                val contentWidth = cardWidth - 2 * pad
                val cover = min(dp(48), contentWidth)
                rect(l, t, l + cover, t + cover, 12, palette.high)
                val end = l + contentWidth
                val start = if (compact) l else l + cover + pad
                val line = if (compact) t + cover + pad else t + dp(18)
                val textWidth = end - start
                rect(start, line, start + textWidth * .80f, line + dp(12), 4, palette.high)
                val meta = y + dp(if (compact) 86 else 62)
                rect(l, meta, l + contentWidth * .42f, meta + dp(14), 6, palette.high)
                val edge = y + cardHeight - dp(12)
                rect(end - min(dp(64), contentWidth * .6f), edge - dp(24), end, edge, 999, palette.high)
                y += cardHeight + pad
            }
            canvas.restoreToCount(saved)
        }
    }
}
