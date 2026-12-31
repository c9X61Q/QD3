package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import kotlin.math.roundToInt

internal class GuildRecommendStyles(private val styles: Styles) {
    val p get() = styles.p
    private val secondary = SecondaryStyles(styles)

    fun shell(shell: View, content: View) {
        secondary.surface(shell)
        secondary.surface(content)
        content.findViewById<View>(Target.GUILD_RECOMMEND_SPLIT)?.let { secondary.surface(it) }
        content.findViewById<View>(Target.GUILD_RECOMMEND_CATEGORIES)?.let { secondary.surface(it, p.low) }
        val bar = shell.findViewById<View>(Target.GUILD_SETTINGS_BAR) ?: return
        secondary.surface(bar)
        val title = bar.findViewById<TextView>(Target.GUILD_SETTINGS_TITLE) ?: return
        val back = bar.findViewById<View>(Target.GUILD_SETTINGS_BACK)
        val altIcon = bar.findViewById<View>(Target.GUILD_RECOMMEND_ALT_BACK_ICON)
        val altText = bar.findViewById<TextView>(Target.GUILD_RECOMMEND_ALT_BACK_TEXT)
        back?.let(::backIcon)
        altIcon?.let(::backIcon)
        altText?.takeIf { it.visibility == View.VISIBLE }?.let {
            type(it, 14, 20, p.text, medium)
            feedback(it, 20, 2)
            if (it.minHeight != p.dp(48)) it.minHeight = p.dp(48)
            val lp = it.layoutParams as? RelativeLayout.LayoutParams
            if (lp != null && altIcon != null && lp.getRule(RelativeLayout.END_OF) != altIcon.id) {
                lp.removeRule(RelativeLayout.RIGHT_OF)
                lp.addRule(RelativeLayout.END_OF, altIcon.id)
                lp.marginStart = p.dp(4)
                it.layoutParams = lp
            }
        }
        type(title, 22, 28, p.text, Typeface.DEFAULT)
        if (Build.VERSION.SDK_INT >= 28 && !title.isAccessibilityHeading) title.isAccessibilityHeading = true
        if (title.maxLines != 2) {
            title.isSingleLine = false
            title.maxLines = 2
        }
        if (title.ellipsize != TextUtils.TruncateAt.END) title.ellipsize = TextUtils.TruncateAt.END
        if (title.gravity != Gravity.START or Gravity.CENTER_VERTICAL)
            title.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        val leading = listOfNotNull(altText, altIcon, back)
            .firstOrNull { it.visibility == View.VISIBLE && (it.background != null || it === altText) }?.id
        (title.layoutParams as? RelativeLayout.LayoutParams)?.let {
            if (it.getRule(RelativeLayout.CENTER_IN_PARENT) != 0 || it.width != MATCH_PARENT ||
                it.getRule(RelativeLayout.END_OF) != (leading ?: 0) ||
                it.getRule(RelativeLayout.ALIGN_PARENT_END) == 0 || it.marginEnd != p.dp(16)) {
                it.removeRule(RelativeLayout.CENTER_IN_PARENT)
                if (leading == null) {
                    it.removeRule(RelativeLayout.END_OF)
                    it.addRule(RelativeLayout.ALIGN_PARENT_START)
                } else {
                    it.removeRule(RelativeLayout.ALIGN_PARENT_START)
                    it.addRule(RelativeLayout.END_OF, leading)
                }
                it.addRule(RelativeLayout.ALIGN_PARENT_END)
                it.addRule(RelativeLayout.CENTER_VERTICAL)
                it.width = MATCH_PARENT
                it.height = MATCH_PARENT
                it.marginStart = p.dp(if (leading == null) 16 else 4)
                it.marginEnd = p.dp(16)
                title.layoutParams = it
            }
        }
        val line = sp(title, 28).roundToInt()
        val scaled = title.resources.configuration.fontScale >= 1.5f
        height(bar, maxOf(p.dp(64), if (scaled) line * 2 + p.dp(12) else line + p.dp(24)))
    }

    private fun backIcon(view: View) {
        val glyph = view.background ?: return // QQ can deliberately hide the back glyph.
        val lp = view.layoutParams as? RelativeLayout.LayoutParams ?: return
        if (lp.width != p.dp(48) || lp.height != p.dp(48) ||
            lp.getRule(RelativeLayout.ALIGN_PARENT_START) == 0 || lp.marginStart != p.dp(4)) {
            lp.width = p.dp(48)
            lp.height = p.dp(48)
            lp.removeRule(RelativeLayout.ALIGN_PARENT_LEFT)
            lp.addRule(RelativeLayout.ALIGN_PARENT_START)
            lp.marginStart = p.dp(4)
            view.layoutParams = lp
        }
        if ((glyph as? BackGlyph)?.palette !== p) with(styles) {
            view.paint(BackGlyph(p, BackArrow(p.text, p.dp(24))))
        }
        if (view.stateListAnimator != null) view.stateListAnimator = null
        feedback(view, 24, 4)
    }

    fun search(entry: View): Int {
        val switcher = entry.findViewById<View>(Target.GUILD_RECOMMEND_SEARCH_SWITCHER) ?: return 0
        val dp = maxOf(p.dp(56), sp(entry, 24).roundToInt() + p.dp(16))
        height(entry, dp)
        height(switcher, dp)
        if ((switcher.background as? ChromeRipple)?.palette !== p) with(styles) {
            switcher.backgroundTintList = null
            switcher.paint(ChromeRipple(p, p.text, shape(p.container, 28), shape(Color.WHITE, 28)))
        }
        if (switcher.stateListAnimator != null) switcher.stateListAnimator = null
        // The hint pager can replace its children on theme or data changes.
        if (switcher is ViewGroup) for (i in 0 until switcher.childCount)
            searchHint(switcher.getChildAt(i))
        return dp
    }

    fun searchHint(row: View) {
        val label = row.findViewById<TextView>(Target.GUILD_RECOMMEND_SEARCH_WORD) ?: return
        val icon = row.findViewById<ImageView>(Target.GUILD_RECOMMEND_SEARCH_ICON) ?: return
        val line = label.parent as? LinearLayout ?: return
        if (icon.parent !== line) return
        type(label, 16, 24, p.muted, Typeface.DEFAULT)
        if (label.maxLines != 1) label.isSingleLine = true
        if (label.ellipsize != TextUtils.TruncateAt.END) label.ellipsize = TextUtils.TruncateAt.END
        val labelLp = label.layoutParams as? LinearLayout.LayoutParams
        if (labelLp != null && (labelLp.width != 0 || labelLp.weight != 1f || labelLp.marginEnd != p.dp(16))) {
            labelLp.width = 0
            labelLp.weight = 1f
            labelLp.marginEnd = p.dp(16)
            label.layoutParams = labelLp
        }
        val iconLp = icon.layoutParams as? ViewGroup.MarginLayoutParams
        if (iconLp != null && (iconLp.width != p.dp(24) || iconLp.height != p.dp(24) ||
                iconLp.marginStart != p.dp(16) || iconLp.marginEnd != p.dp(12))) {
            iconLp.width = p.dp(24)
            iconLp.height = p.dp(24)
            iconLp.marginStart = p.dp(16)
            iconLp.marginEnd = p.dp(12)
            icon.layoutParams = iconLp
        }
        val color = ColorStateList.valueOf(p.muted)
        if (icon.imageTintList != color) icon.imageTintList = color
    }

    fun categoryWidth(content: View) {
        val rail = content.findViewById<View>(Target.GUILD_RECOMMEND_CATEGORIES) ?: return
        val available = if (content.width > 0) content.width else p.dp(content.resources.configuration.screenWidthDp)
        val natural = (sp(rail, 14) * 4).roundToInt() + p.dp(28)
        val limit = maxOf(p.dp(72), (available * .38f).roundToInt()).coerceAtMost(p.dp(144))
        val target = maxOf(p.dp(96), natural).coerceAtMost(limit)
        val params = rail.layoutParams ?: return
        if (params.width != target) {
            params.width = target
            rail.layoutParams = params
        }
    }

    fun category(row: View): Boolean {
        val label = row.findViewById<TextView>(Target.GUILD_RECOMMEND_CATEGORY_LABEL) ?: return false
        val marker = row.findViewById<View>(Target.GUILD_RECOMMEND_CATEGORY_MARK) ?: return false
        val group = label.parent as? LinearLayout ?: return false
        if (marker.parent !== group || group.parent !== row) return false
        val rowLp = row.layoutParams ?: return false
        if (rowLp.height != WRAP_CONTENT) {
            rowLp.height = WRAP_CONTENT
            row.layoutParams = rowLp
        }
        if (row.minimumHeight != p.dp(56)) row.minimumHeight = p.dp(56)
        if (row.paddingTop != p.dp(8) || row.paddingStart != p.dp(12) || row.paddingEnd != p.dp(12))
            row.setPaddingRelative(p.dp(12), p.dp(8), p.dp(12), p.dp(8))
        val groupLp = group.layoutParams
        if (groupLp.width != MATCH_PARENT) {
            groupLp.width = MATCH_PARENT
            group.layoutParams = groupLp
        }
        if (group.minimumHeight != p.dp(40)) group.minimumHeight = p.dp(40)
        categoryInk(row)
        type(label, 14, 20, face = if (row.isSelected) medium else Typeface.DEFAULT)
        val lines = if (label.resources.configuration.fontScale >= 1.5f) 4 else 3
        if (label.maxLines != lines) {
            label.isSingleLine = false
            label.maxLines = lines
        }
        if (label.ellipsize != TextUtils.TruncateAt.END) label.ellipsize = TextUtils.TruncateAt.END
        label.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        val labelLp = label.layoutParams as LinearLayout.LayoutParams
        if (labelLp.width != 0 || labelLp.weight != 1f) {
            labelLp.width = 0
            labelLp.weight = 1f
            label.layoutParams = labelLp
        }
        val markerLp = marker.layoutParams as LinearLayout.LayoutParams
        if (markerLp.width != p.dp(3) || markerLp.height != p.dp(20) || markerLp.marginEnd != p.dp(6)) {
            markerLp.width = p.dp(3)
            markerLp.height = p.dp(20)
            markerLp.marginEnd = p.dp(6)
            marker.layoutParams = markerLp
        }
        secondary.surface(marker, p.primary)
        marker.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        if ((row.background as? CategoryBackground)?.palette !== p) with(styles) {
            row.backgroundTintList = null
            row.paint(CategoryBackground(p, categoryRipple()))
        }
        return true
    }

    private fun categoryRipple(): Drawable {
        val fill = styles.shape(p.secondaryContainer, 24).apply {
            color = ColorStateList(
                arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_selected), intArrayOf()),
                intArrayOf(Color.TRANSPARENT, p.secondaryContainer, Color.TRANSPARENT))
        }
        val mask = styles.shape(Color.WHITE, 24)
        val ink = ColorStateList(states, intArrayOf(Color.TRANSPARENT, alpha(p.primary, 31), alpha(p.text, 20), alpha(p.text, 26)))
        return RippleDrawable(ink, fill, mask)
    }

    fun categoryInk(row: View) {
        val label = row.findViewById<TextView>(Target.GUILD_RECOMMEND_CATEGORY_LABEL) ?: return
        val color = when {
            !row.isEnabled -> mix(p.low, p.text, .38f)
            row.isSelected -> p.onSecondaryContainer
            else -> p.muted
        }
        if (label.textColors.isStateful || label.currentTextColor != color) label.setTextColor(color)
    }

    private fun feedback(v: View, radius: Int, inset: Int) {
        val current = v.foreground
        if (current == null || (current as? Feedback)?.palette?.let { it !== p } == true)
            v.foreground = Feedback(p, ChromeRipple(p, p.text, null, styles.shape(Color.WHITE, radius)), p.dp(inset))
    }

    private fun height(view: View, pixels: Int) {
        val params = view.layoutParams ?: return
        if (params.height != pixels) {
            params.height = pixels
            view.layoutParams = params
        }
    }

    private fun type(v: TextView, size: Int, line: Int, color: Int? = null, face: Typeface) {
        if (color != null && (v.textColors.isStateful || v.currentTextColor != color)) v.setTextColor(color)
        if (v.textSize != sp(v, size)) v.textSize = size.toFloat()
        if (v.typeface != face) v.typeface = face
        if (v.includeFontPadding) v.includeFontPadding = false
        val linePx = maxOf(sp(v, line).roundToInt(), v.paint.fontMetricsInt.let { it.descent - it.ascent })
        if (v.lineHeight != linePx) {
            if (Build.VERSION.SDK_INT >= 28) v.setLineHeight(linePx)
            else v.setLineSpacing((linePx - v.paint.fontMetricsInt.let { it.descent - it.ascent }).toFloat(), 1f)
        }
    }

    private fun sp(v: View, size: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.toFloat(), v.resources.displayMetrics)

    private class CategoryBackground(val palette: Palette, entry: Drawable) : InsetDrawable(entry,
        palette.dp(4), palette.dp(3), palette.dp(4), palette.dp(3))
    private class Feedback(val palette: Palette, ripple: Drawable, inset: Int) : InsetDrawable(ripple, inset)
    private class BackGlyph(val palette: Palette, arrow: Drawable) : InsetDrawable(arrow, palette.dp(12))
    private class BackArrow(color: Int, size: Int) : android.graphics.drawable.DrawableWrapper(
        Symbol(Mark.BACK, color, width = size)
    ) {
        override fun draw(canvas: android.graphics.Canvas) {
            if (layoutDirection != View.LAYOUT_DIRECTION_RTL) {
                super.draw(canvas)
                return
            }
            val save = canvas.save()
            canvas.scale(-1f, 1f, bounds.exactCenterX(), bounds.exactCenterY())
            super.draw(canvas)
            canvas.restoreToCount(save)
        }
    }
    private class ChromeRipple(val palette: Palette, ink: Int, fill: Drawable?, mask: Drawable) :
        RippleDrawable(ColorStateList(states, intArrayOf(Color.TRANSPARENT, alpha(ink, 31), alpha(ink, 20), alpha(ink, 26))),
            fill, mask)

    private companion object {
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val states = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_focused),
            intArrayOf(attr.state_hovered), intArrayOf())
        fun alpha(color: Int, a: Int) = (color and 0xffffff) or (a shl 24)
        const val MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
