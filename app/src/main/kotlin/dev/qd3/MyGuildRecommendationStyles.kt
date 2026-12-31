package dev.qd3

import android.R.attr
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

internal class MyGuildRecommendationStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun header(row: FrameLayout): Boolean {
        val more = row.findViewById<View>(Target.MY_GUILD_RECOMMEND_MORE) as? FrameLayout ?: return false
        var content = row.children().filterIsInstance<RecommendationHeader>().singleOrNull()
        if (content == null) {
            val title = row.children().filterIsInstance<TextView>().singleOrNull() ?: return false
            val label = more.children().filterIsInstance<TextView>().singleOrNull() ?: return false
            val arrow = more.children().filterIsInstance<ImageView>().singleOrNull() ?: return false
            val divider = row.children().filterIsInstance<ImageView>().singleOrNull() ?: return false
            more.removeView(label)
            more.removeView(arrow)
            val action = LinearLayout(more.context).apply {
                gravity = Gravity.CENTER
                setPaddingRelative(p.dp(12), 0, p.dp(12), 0)
                addView(label, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
                addView(arrow, LinearLayout.LayoutParams(p.dp(16), p.dp(16)).apply { marginStart = p.dp(4) })
            }
            more.addView(action, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
            more.setPadding(0, 0, 0, 0)
            more.minimumHeight = p.dp(48)
            row.removeView(title)
            row.removeView(more)
            content = RecommendationHeader(row.context, title, label, arrow).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(p.dp(24), p.dp(8), p.dp(16), p.dp(4))
                addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = p.dp(8) })
                addView(more, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            }
            row.addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_VERTICAL))
            divider.imageTintList = ColorStateList.valueOf(p.divider)
            divider.backgroundTintList = ColorStateList.valueOf(p.divider)
        }
        content.title.let {
            type(it, 22, 28, p.text)
            it.setPadding(0, 0, 0, 0)
            it.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            multiline(it, 2)
            if (Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading = true
        }
        type(content.label, 14, 20, p.primary, medium = true)
        content.arrow.imageTintList = ColorStateList.valueOf(p.primary)
        content.arrow.drawable?.isAutoMirrored = true
        content.arrow.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        if ((more.background as? ActionFeedback)?.palette !== p)
            with(styles) { more.paint(ActionFeedback(p, -1, p.primary, null, shape(Color.WHITE, 999))) }
        return true
    }

    fun item(row: FrameLayout): Pair<ImageView, TextView>? {
        val cover = row.findViewById<View>(Target.MY_GUILD_RECOMMEND_COVER) as? ImageView ?: return null
        val details = row.findViewById<View>(Target.MY_GUILD_RECOMMEND_DETAILS) as? LinearLayout ?: return null
        val name = details.findViewById<View>(Target.MY_GUILD_RECOMMEND_NAME) as? TextView ?: return null
        val summary = details.findViewById<View>(Target.MY_GUILD_RECOMMEND_SUMMARY) as? TextView ?: return null
        val tags = details.findViewById<View>(Target.MY_GUILD_RECOMMEND_TAGS) as? LinearLayout ?: return null
        val action = row.findViewById<View>(Target.MY_GUILD_RECOMMEND_ACTION) as? TextView ?: return null
        if (cover.parent === row && details.parent === row && action.parent === row) {
            row.removeView(cover)
            row.removeView(details)
            row.removeView(action)
            row.addView(RecommendationRow(row.context, p, cover, details, action),
                FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        detailMargin(name, 0)
        detailMargin(summary, p.dp(2))
        detailMargin(tags, p.dp(4))
        multiline(name, 2)
        multiline(summary, 2)
        type(name, 16, 24, p.text, medium = true)
        type(summary, 14, 20, p.muted)
        name.gravity = Gravity.START
        summary.gravity = Gravity.START
        cover.clipToOutline = true
        if ((cover.background as? Cover)?.palette !== p) with(styles) { cover.paint(Cover(p)) }
        if ((row.background as? CardFeedback)?.palette !== p) with(styles) {
            row.paint(CardFeedback(p, InsetDrawable(shape(p.container, 12), p.dp(12), p.dp(3), p.dp(12), p.dp(3))))
        }
        if (tags.visibility == View.VISIBLE && tags.childCount > 0) {
            val flow = tags.getChildAt(0) as? WrappingTags ?: WrappingTags(tags.context, p).also { body ->
                for (view in tags.children()) {
                    tags.removeView(view)
                    body.addView(view, ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
                }
                tags.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
            for (tag in flow.children()) decorateTag(tag)
        }
        return cover to action
    }

    fun action(view: TextView, join: Boolean) {
        val variant = if (join) 1 else 2
        val color = if (join) p.onSecondaryContainer else p.primary
        val text = ColorStateList(enabled, intArrayOf(mix(p.container, p.text, .38f), color))
        type(view, 14, 20, color, medium = true, colors = text)
        multiline(view, 2)
        view.gravity = Gravity.CENTER
        if (view.minHeight != p.dp(48)) view.minHeight = p.dp(48)
        if (view.minWidth != p.dp(64)) view.minWidth = p.dp(64)
        if (view.paddingStart != p.dp(14) || view.paddingEnd != p.dp(14) ||
            view.paddingTop != p.dp(9) || view.paddingBottom != p.dp(9))
            view.setPaddingRelative(p.dp(14), p.dp(9), p.dp(14), p.dp(9))
        view.backgroundTintList = null
        view.stateListAnimator = null
        if (view.elevation != 0f) view.elevation = 0f
        val current = view.background as? ActionFeedback
        if (current?.palette !== p || current.variant != variant) with(styles) {
            val shape = shape(if (join) p.secondaryContainer else Color.TRANSPARENT, 999)
            if (join) {
                shape.color = ColorStateList(enabled,
                    intArrayOf(mix(p.container, p.text, .12f), p.secondaryContainer))
            } else {
                shape.setStroke(p.dp(1), ColorStateList(enabled, intArrayOf(p.divider, p.outline)))
            }
            view.paint(ActionFeedback(p, variant, color, InsetDrawable(shape, 0, p.dp(4), 0, p.dp(4)), null))
        }
    }

    private fun decorateTag(tag: View) {
        // The verified QUITagView uses one relative-layout child containing its icon and label.
        val content = (tag as? ViewGroup)?.getChildAt(0) as? LinearLayout ?: return
        val label = content.children().filterIsInstance<TextView>().singleOrNull() ?: return
        type(label, 12, 16, p.onSecondaryContainer, medium = true)
        val lp = content.layoutParams ?: return
        if (lp.height != WRAP_CONTENT) {
            lp.height = WRAP_CONTENT
            content.layoutParams = lp
        }
        content.minimumHeight = p.dp(24)
        content.setPaddingRelative(p.dp(8), p.dp(2), p.dp(8), p.dp(2))
        if ((tag.background as? TagFill)?.palette !== p) with(styles) { tag.paint(TagFill(p)) }
    }

    private fun detailMargin(view: View, top: Int) {
        val lp = view.layoutParams as? LinearLayout.LayoutParams ?: return
        if (lp.topMargin == top) return
        lp.topMargin = top
        view.layoutParams = lp
    }

    private fun type(view: TextView, size: Int, line: Int, color: Int, medium: Boolean = false,
                     colors: ColorStateList = ColorStateList.valueOf(color)) {
        fun px(sp: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), view.resources.displayMetrics)
        if (view.textSize != px(size)) view.textSize = size.toFloat()
        val font = if (medium) mediumFace else Typeface.DEFAULT
        if (view.typeface != font) view.typeface = font
        if (view.lineHeight != px(line).toInt()) {
            if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(px(line).toInt())
            else view.setLineSpacing(px(line) - view.paint.getFontMetricsInt(null), 1f)
        }
        if (view.textColors != colors) view.setTextColor(colors)
    }

    private fun multiline(view: TextView, lines: Int) {
        // setSingleLine(false) removes the horizontal scrolling introduced by native single-line labels.
        if (view.maxLines != lines) {
            view.setSingleLine(false)
            view.maxLines = lines
        }
        if (view.ellipsize != TextUtils.TruncateAt.END) view.ellipsize = TextUtils.TruncateAt.END
    }

    private class RecommendationHeader(context: Context, val title: TextView,
                                       val label: TextView, val arrow: ImageView) : LinearLayout(context)

    private class ActionFeedback(val palette: Palette, val variant: Int, ink: Int, fill: Drawable?, mask: Drawable?) :
        RippleDrawable(ColorStateList(
            arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_focused), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, (ink and 0xffffff) or 0x1f000000, (ink and 0xffffff) or 0x1a000000)
        ), fill, mask)

    private class CardFeedback(val palette: Palette, fill: Drawable) :
        RippleDrawable(ColorStateList.valueOf((palette.text and 0xffffff) or 0x1a000000), fill, null)

    private class Cover(val palette: Palette) : GradientDrawable() {
        init { setColor(palette.high); cornerRadius = palette.dp(12).toFloat() }
    }

    private class TagFill(val palette: Palette) : GradientDrawable() {
        init { setColor(palette.secondaryContainer); cornerRadius = palette.dp(8).toFloat() }
    }

    private companion object {
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
        val mediumFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}

private fun ViewGroup.children(): List<View> = List(childCount, ::getChildAt)

/** Allocates separate space for the details and action during measure. */
@SuppressLint("ViewConstructor") // Created with QQ views in code.
private class RecommendationRow(context: Context, private val p: Palette,
                                private val cover: ImageView, private val details: View, private val action: View) :
    ViewGroup(context) {
    private var stacked = false
    private var upperHeight = 0
    private val gap = p.dp(12)
    private val inset = p.dp(24)
    private val vertical = p.dp(14)

    init {
        for (view in listOf(cover, details, action)) addView(view, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val area = (width - inset * 2).coerceAtLeast(0)
        val noHeightLimit = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val coverWidth = minOf(area, p.dp(48))
        cover.measure(exact(coverWidth), exact(coverWidth))
        val actionMax = minOf(area, p.dp(152), maxOf(p.dp(96), area * 45 / 100))
        action.measure(MeasureSpec.makeMeasureSpec(actionMax, MeasureSpec.AT_MOST), noHeightLimit)
        val detailsStart = coverWidth + gap
        val sideWidth = area - detailsStart - action.measuredWidth - gap
        stacked = action.visibility != GONE && sideWidth < p.dp(128)
        val detailsWidth = when {
            action.visibility == GONE || stacked -> area - detailsStart
            else -> sideWidth
        }
        details.measure(exact(detailsWidth.coerceAtLeast(0)), noHeightLimit)
        val firstLine = maxOf(cover.measuredHeight, details.measuredHeight)
        upperHeight = if (stacked || action.visibility == GONE) firstLine else maxOf(firstLine, action.measuredHeight)
        val height = vertical * 2 + upperHeight + if (stacked) gap + action.measuredHeight else 0
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(maxOf(p.dp(76), height), heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        place(cover, inset, vertical + (upperHeight - cover.measuredHeight) / 2)
        place(details, inset + cover.measuredWidth + gap, vertical + (upperHeight - details.measuredHeight) / 2)
        if (action.visibility != GONE) {
            val y = if (stacked) vertical + upperHeight + gap else vertical + (upperHeight - action.measuredHeight) / 2
            place(action, width - inset - action.measuredWidth, y)
        }
    }

    private fun place(view: View, start: Int, y: Int) {
        val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - start - view.measuredWidth else start
        view.layout(x, y, x + view.measuredWidth, y + view.measuredHeight)
    }

    private fun exact(px: Int) = MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY)
}

/** Reflows native, noninteractive labels without changing their text or visibility. */
@SuppressLint("ViewConstructor") // Created from the bound tag list in code.
internal class WrappingTags(context: Context, p: Palette) : ViewGroup(context) {
    private val horizontal = p.dp(6)
    private val vertical = p.dp(4)

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        val max = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST)
        val unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (view in children()) if (view.visibility != GONE) {
            view.measure(max, unlimited)
            // The native RelativeLayout resolves its centered children using the measure spec in RTL.
            view.measure(MeasureSpec.makeMeasureSpec(view.measuredWidth, MeasureSpec.EXACTLY), unlimited)
        }
        val height = flow(width, false)
        setMeasuredDimension(resolveSize(width, w), resolveSize(height, h))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        flow(r - l, true)
    }

    private fun flow(width: Int, layout: Boolean): Int {
        var used = 0
        var y = 0
        var rowHeight = 0
        for (view in children()) {
            if (view.visibility == GONE) continue
            val w = view.measuredWidth
            if (used > 0 && used + horizontal + w > width) {
                y += rowHeight + vertical
                used = 0
                rowHeight = 0
            }
            val start = if (used == 0) 0 else used + horizontal
            if (layout) {
                val left = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - start - w else start
                view.layout(left, y, left + w, y + view.measuredHeight)
            }
            rowHeight = maxOf(rowHeight, view.measuredHeight)
            used = start + w
        }
        return y + rowHeight
    }
}
