package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.WeakHashMap
import kotlin.math.roundToInt

internal class GuildSpecialActivityStyles {
    private data class Dimensions(val width: Int, val originalHeight: Int, val appliedHeight: Int, val gap: Int)
    private data class Card(
        val root: FrameLayout, val cover: ImageView, val title: TextView, val nativeHeight: Int, val gap: Int
    )

    private val dimensions = WeakHashMap<FrameLayout, Dimensions>()

    fun update(row: LinearLayout, styles: Styles, failureColor: Int, isHostCard: (View) -> Boolean): Boolean {
        if (row.id != Target.DISCOVERY_SPECIAL_ROW) return false
        val section = row.parent as? LinearLayout ?: return false
        val heading = section.findViewById<TextView>(Target.TITLE) ?: return false
        if (heading.parent !== section) return false
        val p = styles.p
        type(heading, 16, 24)
        if (heading.currentTextColor != p.text || heading.textColors.isStateful) heading.setTextColor(p.text)
        val headingHeight = textPx(heading, 24).roundToInt()
        if (heading.minHeight != headingHeight) heading.minHeight = headingHeight
        if (Build.VERSION.SDK_INT >= 28 && !heading.isAccessibilityHeading) heading.isAccessibilityHeading = true
        heading.layoutParams?.let {
            if (it.height != WRAP_CONTENT) {
                it.height = WRAP_CONTENT
                heading.layoutParams = it
            }
        }
        if (row.visibility != View.VISIBLE) return true

        val cards = (0 until row.childCount).mapNotNull { index ->
            val view = row.getChildAt(index) as? FrameLayout ?: return@mapNotNull null
            val lp = view.layoutParams as? LinearLayout.LayoutParams ?: return@mapNotNull null
            if (view.visibility != View.VISIBLE || !isHostCard(view) || lp.width <= 0 || lp.height <= 0)
                return@mapNotNull null
            val cover = view.findViewById<ImageView>(Target.DISCOVERY_SPECIAL_COVER) ?: return@mapNotNull null
            val title = view.findViewById<TextView>(Target.DISCOVERY_SPECIAL_TITLE) ?: return@mapNotNull null
            if (cover.parent !== view || title.parent !== view) return@mapNotNull null
            val previous = dimensions[view]
            val nativeHeight = if (previous?.width == lp.width && lp.height == previous.appliedHeight)
                previous.originalHeight else lp.height
            // QQ writes leftMargin for the inter-card gap. On a width change it writes
            // a fresh physical margin, even for previously resolved RTL parameters.
            val gap = if (previous?.width == lp.width) previous.gap else lp.leftMargin
            Card(view, cover, title, nativeHeight, gap)
        }
        if (cards.isEmpty()) return true

        var titleBand = 0
        for ((root, _, title) in cards) {
            val nativeHidden = title.visibility != View.VISIBLE
            val empty = nativeHidden || title.text.isBlank()
            title(title, p, empty)
            if (empty) continue
            title.measure(View.MeasureSpec.makeMeasureSpec(root.layoutParams.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            titleBand = maxOf(titleBand, title.measuredHeight)
        }
        val height = maxOf(cards.maxOf { it.nativeHeight }, titleBand + p.dp(48))
        for ((root, cover, title, nativeHeight, gap) in cards) {
            val lp = root.layoutParams as LinearLayout.LayoutParams
            dimensions[root] = Dimensions(lp.width, nativeHeight, height, gap)
            if (lp.height != height || !lp.isMarginRelative || lp.marginStart != gap || lp.marginEnd != 0) {
                lp.height = height
                lp.marginStart = gap
                lp.marginEnd = 0
                root.layoutParams = lp
            }
            // Leave cover loading, crop and the click target with QQ. The media and title get
            // distinct space so a bright photograph never sits behind the text.
            val hasTitle = title.visibility == View.VISIBLE && !title.text.isBlank()
            frame(cover, if (hasTitle) height - titleBand else height, Gravity.TOP)
            frame(title, if (hasTitle) titleBand else WRAP_CONTENT, Gravity.BOTTOM)
            surface(root, cover, styles, failureColor)
        }
        return true
    }

    private fun title(title: TextView, p: Palette, empty: Boolean) {
        val marker = title.background as? TitleSurface
        if (marker?.palette !== p || marker.empty != empty)
            title.background = TitleSurface(p, empty)
        if (title.maxLines != 2) {
            title.isSingleLine = false
            title.maxLines = 2
        }
        if (title.ellipsize != TextUtils.TruncateAt.END) title.ellipsize = TextUtils.TruncateAt.END
        val gravity = Gravity.START or Gravity.CENTER_VERTICAL
        if (title.gravity != gravity) title.gravity = gravity
        title.isDuplicateParentStateEnabled = true
        val ink = ColorStateList(enabled, intArrayOf(mix(p.high, p.text, .38f), p.text))
        if (title.textColors != ink) title.setTextColor(ink)
        type(title, 14, 20)
        val h = p.dp(8)
        val v = if (empty) 0 else p.dp(6)
        if (title.paddingStart != h || title.paddingEnd != h || title.paddingTop != v || title.paddingBottom != v)
            title.setPaddingRelative(h, v, h, v)
    }

    private fun textPx(view: TextView, sp: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), view.resources.displayMetrics)

    private fun type(view: TextView, sp: Int, lineSp: Int) {
        if (view.textSize != textPx(view, sp)) view.textSize = sp.toFloat()
        if (view.typeface != medium) view.typeface = medium
        if (view.includeFontPadding) view.includeFontPadding = false
        val line = maxOf(textPx(view, lineSp).roundToInt(), view.paint.fontMetricsInt.let { it.descent - it.ascent })
        if (view.lineHeight != line) {
            if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(line)
            else view.setLineSpacing((line - view.paint.fontMetricsInt.let { it.descent - it.ascent }).toFloat(), 1f)
        }
        val tracking = if (sp == 14) .1f / sp else .15f / sp
        if (view.letterSpacing != tracking) view.letterSpacing = tracking
    }

    private fun frame(view: View, height: Int, gravity: Int) {
        val old = view.layoutParams as? FrameLayout.LayoutParams ?: return
        if (old.width != MATCH_PARENT || old.height != height || old.gravity != gravity ||
            old.leftMargin != 0 || old.rightMargin != 0 || old.topMargin != 0 || old.bottomMargin != 0 ||
            old.marginStart != 0 || old.marginEnd != 0) {
            view.layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, height, gravity)
        }
    }

    private fun surface(card: FrameLayout, cover: ImageView, styles: Styles, failureColor: Int) {
        val p = styles.p
        if ((card.background as? FilledCard)?.palette !== p) with(styles) {
            card.backgroundTintList = null
            card.paint(FilledCard(p))
            card.clipToOutline = true
        }
        if (card.foreground == null || (card.foreground as? Feedback)?.let { it.palette !== p } == true)
            card.foreground = Feedback(p, styles.shape(Color.WHITE, 12))
        if (cover.foreground == null || (cover.foreground as? CoverFallback)?.let { it.palette !== p } == true)
            cover.foreground = CoverFallback(p, cover, failureColor)
    }

    private class TitleSurface(val palette: Palette, val empty: Boolean) :
        ColorDrawable(if (empty) Color.TRANSPARENT else palette.high)

    private class FilledCard(val palette: Palette) : GradientDrawable() {
        init {
            setColor(palette.high)
            cornerRadius = palette.dp(12).toFloat()
        }
    }

    private class Feedback(val palette: Palette, mask: GradientDrawable) : RippleDrawable(
        ColorStateList(
            arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_focused),
                intArrayOf(attr.state_hovered), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, (palette.text and 0xffffff) or 0x1f000000,
                (palette.text and 0xffffff) or 0x14000000, (palette.text and 0xffffff) or 0x1a000000)
        ), null, mask
    )

    // Draw only over this layout's host failure color or an empty cover. Leave the actual
    // image drawable and its identity intact as the host replaces it asynchronously.
    private class CoverFallback(val palette: Palette, private val cover: ImageView, private val failureColor: Int) :
        Drawable() {
        private val fill = Paint().apply { color = palette.container }
        private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.muted
            style = Paint.Style.STROKE
            strokeWidth = palette.dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
        }

        override fun draw(canvas: Canvas) {
            val image = cover.drawable
            if (image != null && (image !is ColorDrawable || image.color != failureColor)) return
            canvas.drawRect(bounds, fill)
            if (bounds.width() < palette.dp(36) || bounds.height() < palette.dp(36)) return
            val x = bounds.exactCenterX()
            val y = bounds.exactCenterY()
            val r = palette.dp(9).toFloat()
            val dot = palette.dp(2).toFloat()
            canvas.drawRoundRect(x - r, y - r, x + r, y + r, dot, dot, brush)
            canvas.drawLine(x - r, y + r * .6f, x, y - r * .3f, brush)
            canvas.drawLine(x, y - r * .3f, x + r, y + r * .6f, brush)
            canvas.drawPoint(x + r * .45f, y - r * .48f, brush)
        }

        override fun setAlpha(alpha: Int) {
            fill.alpha = alpha
            brush.alpha = alpha
            invalidateSelf()
        }
        override fun setColorFilter(filter: ColorFilter?) {
            fill.colorFilter = filter
            brush.colorFilter = filter
            invalidateSelf()
        }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private companion object {
        const val MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT
        val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
    }
}
