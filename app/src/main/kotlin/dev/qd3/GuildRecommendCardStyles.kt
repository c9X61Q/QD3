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
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Wrap the original card's views inside the original RecyclerView item. */
internal class GuildRecommendCardStyles(private val styles: Styles, private val constraints: GuildCardConstraints) {
    private val p get() = styles.p

    fun card(row: ViewGroup): GuildRecommendCardBody? {
        if (!constraints.accepts(row)) return null
        val current = row.getChildAt(0) as? GuildRecommendCardBody
        val body = current ?: mount(row) ?: return null
        body.palette = p
        padding(row, 16, 16)
        val bg = row.background as? CardFeedback
        if (bg?.palette !== p) with(styles) {
            row.backgroundTintList = null
            row.paint(CardFeedback(p, InsetDrawable(shape(p.container, 12), p.dp(4))))
        }
        if ((body.cover.background as? Surface)?.palette !== p) with(styles) {
            body.cover.paint(Surface(p, p.high, 12))
        }
        body.cover.clipToOutline = true
        text(body.title, 16, 24, p.text, lines = 4, medium = true)
        text(body.summary, 14, 20, p.muted, lines = 4)
        for (tag in body.labels) {
            text(tag, 12, 16, p.onSecondaryContainer, lines = 4, medium = true)
            if ((tag.background as? Surface)?.palette !== p) with(styles) {
                tag.backgroundTintList = null
                tag.paint(Surface(p, p.secondaryContainer, 8))
            }
            padding(tag, 8, 4)
        }
        return body
    }

    private fun mount(row: ViewGroup): GuildRecommendCardBody? {
        if (row.childCount != 5) return null
        val cover = row.findViewById<ImageView>(Target.MY_GUILD_RECOMMEND_COVER) ?: return null
        val title = row.findViewById<TextView>(Target.MY_GUILD_RECOMMEND_NAME) ?: return null
        val summary = row.findViewById<TextView>(Target.GUILD_RECOMMEND_CARD_SUMMARY) ?: return null
        val action = row.findViewById<TextView>(Target.GUILD_RECOMMEND_CARD_ACTION) ?: return null
        val label = row.findViewById<TextView>(Target.GUILD_RECOMMEND_CARD_LABEL) ?: return null
        val other = row.findViewById<TextView>(Target.GUILD_RECOMMEND_CARD_LABEL_ALT) ?: return null
        val tagOwner = label.parent as? LinearLayout ?: return null
        if (other.parent !== tagOwner || tagOwner.childCount != 2 ||
            listOf(cover, title, summary, action, tagOwner).any { it.parent !== row }) return null
        val params = constraints.bodyParams()
        val flow = WrappingTags(row.context, p)
        for (view in listOf(label, other)) {
            tagOwner.removeView(view)
            flow.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        row.removeAllViews()
        return GuildRecommendCardBody(row.context, p, cover, title, summary, action, flow, listOf(label, other)).also {
            row.addView(it, params)
        }
    }

    fun action(view: TextView, member: Boolean) {
        val ink = if (member) p.primary else p.onSecondaryContainer
        val disabled = mix(p.container, p.text, .38f)
        text(view, 14, 20, ink, lines = 3, medium = true,
            colors = ColorStateList(enabled, intArrayOf(disabled, ink)))
        if (view.gravity != Gravity.CENTER) view.gravity = Gravity.CENTER
        if (view.minWidth != p.dp(64)) view.minWidth = p.dp(64)
        if (view.minHeight != p.dp(48)) view.minHeight = p.dp(48)
        if (view.backgroundTintList != null) view.backgroundTintList = null
        if (view.stateListAnimator != null) view.stateListAnimator = null
        if (view.elevation != 0f) view.elevation = 0f
        val bg = view.background as? MembershipFeedback
        if (bg?.palette !== p || bg.member != member) with(styles) {
            fun fill(active: Boolean): Drawable {
                val tone = when {
                    member -> Color.TRANSPARENT
                    active -> p.secondaryContainer
                    else -> mix(p.container, p.text, .12f)
                }
                return InsetDrawable(shape(tone, 999).apply {
                    if (member) setStroke(p.dp(1), if (active) p.outline else p.divider)
                }, 0, p.dp(4), 0, p.dp(4))
            }
            val mask = InsetDrawable(shape(Color.WHITE, 999), 0, p.dp(4), 0, p.dp(4))
            view.paint(MembershipFeedback(p, member, fill(true), fill(false), mask, ink))
        }
        padding(view, 16, 8)
    }

    private fun padding(view: View, horizontal: Int, vertical: Int) {
        val x = p.dp(horizontal)
        val y = p.dp(vertical)
        if (view.paddingStart != x || view.paddingEnd != x || view.paddingTop != y || view.paddingBottom != y)
            view.setPaddingRelative(x, y, x, y)
    }

    fun text(view: TextView, size: Int, line: Int, ink: Int, lines: Int, medium: Boolean = false,
                     colors: ColorStateList = ColorStateList.valueOf(ink)) {
        fun sp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value.toFloat(), view.resources.displayMetrics)
        if (view.maxLines != lines) {
            view.setSingleLine(false)
            view.maxLines = lines
        }
        if (view.ellipsize != TextUtils.TruncateAt.END) view.ellipsize = TextUtils.TruncateAt.END
        if (view.textSize != sp(size)) view.textSize = size.toFloat()
        val face = if (medium) mediumFace else Typeface.DEFAULT
        if (view.typeface != face) view.typeface = face
        val linePx = sp(line).toInt()
        if (view.lineHeight != linePx) {
            if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(linePx)
            else view.setLineSpacing(linePx - view.paint.getFontMetricsInt(null).toFloat(), 1f)
        }
        if (view.textColors != colors) view.setTextColor(colors)
    }

    private class Surface(val palette: Palette, color: Int, corners: Int) : GradientDrawable() {
        init { setColor(color); cornerRadius = palette.dp(corners).toFloat() }
    }

    private class CardFeedback(val palette: Palette, fill: Drawable) :
        RippleDrawable(ripple(palette.text), fill, null)

    private class MembershipFeedback(val palette: Palette, val member: Boolean,
                                     fill: Drawable, disabled: Drawable, mask: Drawable, ink: Int) : StateListDrawable() {
        init {
            addState(enabled[0], disabled)
            addState(enabled[1], RippleDrawable(ripple(ink), fill, mask))
        }
    }

    private companion object {
        val mediumFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
        fun ripple(ink: Int) = ColorStateList(
            arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_focused), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, (ink and 0xffffff) or 0x1f000000, (ink and 0xffffff) or 0x1a000000)
        )
    }
}

/** The measured column keeps the card title readable without shrinking the 48dp cover. */
@SuppressLint("ViewConstructor") // Wraps the original, already-bound views.
internal class GuildRecommendCardBody(context: Context, var palette: Palette, val cover: ImageView,
                                      val title: TextView, val summary: TextView, val action: TextView,
                                      val flow: WrappingTags, val labels: List<TextView>) : ViewGroup(context) {
    private var stacked = false
    private var titleStart = 0
    private var titleTop = 0
    private var labelsTop = 0
    private var summaryTop = 0
    private var actionTop = 0

    init {
        for (child in listOf(cover, title, flow, summary, action))
            addView(child, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    override fun onMeasure(w: Int, h: Int) {
        val p = palette
        val width = MeasureSpec.getSize(w)
        val available = width.coerceAtLeast(0)
        val unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val photo = minOf(p.dp(48), width)
        val coverGap = if (cover.visibility == GONE) 0 else photo + p.dp(12)
        val titleMin = if (resources.configuration.fontScale > 1.3f) p.dp(124) else p.dp(92)
        stacked = title.visibility != GONE && coverGap > 0 && available - coverGap < titleMin
        if (cover.visibility != GONE) cover.measure(exact(photo), exact(photo))
        titleStart = if (stacked) 0 else coverGap
        if (title.visibility != GONE) title.measure(exact(available - titleStart), unlimited)
        val coverHeight = if (cover.visibility == GONE) 0 else cover.measuredHeight
        val titleHeight = if (title.visibility == GONE) 0 else title.measuredHeight
        titleTop = if (stacked) coverHeight + p.dp(8) else ((coverHeight - titleHeight) / 2).coerceAtLeast(0)
        var bottom = maxOf(coverHeight, titleTop + titleHeight)
        labelsTop = bottom
        flow.measure(exact(width), unlimited)
        if (flow.measuredHeight > 0) {
            labelsTop += p.dp(8)
            bottom = labelsTop + flow.measuredHeight
        }
        summaryTop = bottom
        if (summary.visibility != GONE) {
            summaryTop += p.dp(8)
            summary.measure(exact(width), unlimited)
            bottom = summaryTop + summary.measuredHeight
        }
        actionTop = bottom
        if (action.visibility != GONE) {
            actionTop += p.dp(8)
            action.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), unlimited)
            bottom = actionTop + action.measuredHeight
        }
        setMeasuredDimension(resolveSize(width, w), resolveSize(bottom, h))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        place(cover, 0, if (stacked || title.visibility == GONE) 0
            else ((title.measuredHeight - cover.measuredHeight) / 2).coerceAtLeast(0))
        place(title, titleStart, titleTop)
        place(flow, 0, labelsTop)
        place(summary, 0, summaryTop)
        place(action, width - action.measuredWidth, actionTop)
    }

    private fun place(view: View, start: Int, top: Int) {
        if (view.visibility == GONE) return
        val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - start - view.measuredWidth else start
        view.layout(x, top, x + view.measuredWidth, top + view.measuredHeight)
    }

    private fun exact(px: Int) = MeasureSpec.makeMeasureSpec(px.coerceAtLeast(0), MeasureSpec.EXACTLY)
}

internal class GuildCardConstraints(loader: ClassLoader) {
    private val host = loader.loadClass("androidx.constraintlayout.widget.ConstraintLayout")
    private val type = loader.loadClass(host.name + "\$LayoutParams")
    private val constructor = type.getConstructor(Integer.TYPE, Integer.TYPE)
    private val parentStart = type.getField("startToStart")
    private val parentEnd = type.getField("endToEnd")
    private val parentTop = type.getField("topToTop")

    fun accepts(row: ViewGroup) = host.isInstance(row)

    fun bodyParams(): ViewGroup.LayoutParams =
        (constructor.newInstance(0, ViewGroup.LayoutParams.WRAP_CONTENT) as ViewGroup.LayoutParams).apply {
            parentStart.setInt(this, 0)
            parentEnd.setInt(this, 0)
            parentTop.setInt(this, 0)
        }
}
