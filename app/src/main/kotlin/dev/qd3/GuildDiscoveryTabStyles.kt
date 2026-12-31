package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TextView
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Primary scrollable tabs over the discovery header, including its translucent reveal states. */
internal class GuildDiscoveryTabStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun layout(bar: HorizontalScrollView, strip: ViewGroup, fontScale: (TextView) -> Float) {
        val displayWidth = bar.resources.displayMetrics.widthPixels
        // This bar wraps its content and QQ reserves space for actions on both sides.
        val header = (bar.parent as? View)?.takeIf { it.id == Target.DISCOVERY_TAB_HEADER }
        val host = (header?.parent as? View)?.takeIf { it.id == Target.DISCOVERY_TAB_HOST }
        val margins = header?.layoutParams as? ViewGroup.MarginLayoutParams
        val free = host?.width?.minus((margins?.leftMargin ?: 0) + (margins?.rightMargin ?: 0))
        val available = free?.takeIf { it > 0 } ?: (displayWidth * .6f).toInt()
        val maxWidth = available.coerceIn(p.dp(64), p.dp(264))
        var height = p.dp(48)
        for (i in 0 until strip.childCount) {
            val tab = strip.getChildAt(i) as? TextView ?: continue
            val label = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, tab.resources.displayMetrics)
            // A larger native QQ font also reaches here in raw pixels.
            val px = label * fontScale(tab).coerceAtLeast(1f)
            if (tab.textSize != px) tab.setTextSize(TypedValue.COMPLEX_UNIT_PX, px)
            if (tab.typeface != medium) tab.typeface = medium
            if (tab.letterSpacing != .007f) tab.letterSpacing = .007f
            if (tab.gravity != Gravity.CENTER) tab.gravity = Gravity.CENTER
            if (tab.ellipsize != TextUtils.TruncateAt.END) tab.ellipsize = TextUtils.TruncateAt.END
            if (tab.minWidth != p.dp(48)) tab.minWidth = p.dp(48)
            if (tab.maxWidth != maxWidth) tab.maxWidth = maxWidth
            val inset = p.dp(12)
            if (tab.paddingStart != inset || tab.paddingEnd != inset)
                tab.setPaddingRelative(inset, tab.paddingTop, inset, tab.paddingBottom)
            val font = tab.paint.fontMetricsInt
            height = maxOf(height, font.bottom - font.top + p.dp(22))
        }
        if (bar.minimumHeight != height) bar.minimumHeight = height
        bar.layoutParams?.let {
            if (it.height > 0 && it.height != height) {
                it.height = height
                bar.layoutParams = it
            }
        }
    }

    fun appearance(strip: ViewGroup, active: Int, reveal: Float, nativeInk: Int) {
        val activeInk = foreground(p.primary, nativeInk, reveal)
        val normalInk = foreground(p.muted, nativeInk, reveal)
        val disabled = foreground(mix(p.surface, p.text, .38f), nativeInk, reveal)
        val activeColors = ColorStateList(enabled, intArrayOf(disabled, activeInk))
        val normalColors = ColorStateList(enabled, intArrayOf(disabled, normalInk))
        val rippleInk = if (reveal > .5f) nativeInk else p.text
        for (i in 0 until strip.childCount) {
            val tab = strip.getChildAt(i) as? TextView ?: continue
            val colors = if (i == active) activeColors else normalColors
            val before = tab.textColors
            if (before.defaultColor != colors.defaultColor ||
                before.getColorForState(enabled[0], before.defaultColor) != disabled)
                tab.setTextColor(colors)
            // QQ manages selection and replaces the selected label's weight on page changes.
            if (tab.typeface != medium) tab.typeface = medium
            val current = tab.foreground
            if (current == null || (current is TabFeedback && (current.palette !== p || current.ink != rippleInk))) {
                val mask = InsetDrawable(styles.shape(Color.WHITE, 12), p.dp(2), p.dp(4), p.dp(2), p.dp(4))
                tab.foreground = TabFeedback(p, rippleInk, mask)
            }
        }
    }

    fun indicatorColor(native: Int, reveal: Float): Int = foreground(p.primary, native, reveal)

    fun indicator(tab: TextView, rowHeight: Int): IntArray? {
        val line = tab.layout ?: return null
        if (line.lineCount == 0 || rowHeight < p.dp(3)) return null
        val inside = tab.width - tab.compoundPaddingLeft - tab.compoundPaddingRight
        if (inside < 1) return null
        val width = ceil(line.getLineWidth(0)).toInt().coerceIn(minOf(inside, p.dp(24)), inside)
        val left = (tab.left + tab.compoundPaddingLeft + (inside - width) / 2f).roundToInt()
        return intArrayOf(left, rowHeight - p.dp(3), left + width, rowHeight)
    }

    private fun foreground(settled: Int, overlay: Int, reveal: Float): Int = when {
        reveal <= 0f || !reveal.isFinite() -> settled
        reveal >= 1f -> overlay
        else -> mix(settled, overlay, reveal)
    }

    private class TabFeedback(val palette: Palette, val ink: Int, mask: InsetDrawable) :
        RippleDrawable(ColorStateList(
            arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_focused),
                intArrayOf(attr.state_hovered), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, (ink and 0xffffff) or 0x1f000000,
                (ink and 0xffffff) or 0x14000000, (ink and 0xffffff) or 0x1a000000)
        ), null, mask)

    private companion object {
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
        val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}
