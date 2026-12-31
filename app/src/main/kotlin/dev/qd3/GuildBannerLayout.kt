package dev.qd3

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import java.util.WeakHashMap

/** Adapts e4p in place. QQ keeps references to its RelativeLayout and all of its children. */
internal class GuildBannerLayout {
    private val observed = WeakHashMap<View, Unit>()

    fun bind(row: ViewGroup, style: Styles, type: GuildRecommendCardStyles,
             statusContent: (View) -> Pair<View, TextView>?): TextView? {
        if (row.id != Target.GUILD_BANNER_ROW) return null
        val frame = row.findViewById<RelativeLayout>(Target.GUILD_BANNER_CONTAINER) ?: return null
        val cover = frame.findViewById<ImageView>(Target.GUILD_BANNER_COVER) ?: return null
        val scrim = frame.findViewById<View>(Target.GUILD_BANNER_SCRIM) ?: return null
        val label = frame.findViewById<TextView>(Target.GUILD_BANNER_LABEL) ?: return null
        val icon = frame.findViewById<View>(Target.GUILD_BANNER_ICON_FRAME) ?: return null
        val heading = frame.findViewById<LinearLayout>(Target.GUILD_BANNER_HEADING) ?: return null
        val title = heading.findViewById<TextView>(Target.GUILD_BANNER_NAME) ?: return null
        val relationship = frame.findViewById<TextView>(Target.GUILD_BANNER_RELATION) ?: return null
        val details = frame.findViewById<LinearLayout>(Target.GUILD_BANNER_DETAILS) ?: return null
        val profile = details.findViewById<TextView>(Target.GUILD_BANNER_PROFILE) ?: return null
        val action = frame.findViewById<TextView>(Target.GUILD_BANNER_ACTION) ?: return null
        if (frame.parent !== row || listOf(cover, scrim, label, icon, heading, relationship, details, action).any {
            it.parent !== frame || it.layoutParams !is RelativeLayout.LayoutParams
        }) return null

        val p = style.p
        size(row, height = ViewGroup.LayoutParams.WRAP_CONTENT)
        size(frame, height = ViewGroup.LayoutParams.WRAP_CONTENT)
        padding(frame, 0, 0, 0, p.dp(8))
        if ((frame.background as? BannerSurface)?.palette !== p) with(style) {
            frame.paint(BannerSurface(p, p.container, 16))
        }
        frame.clipToOutline = true
        // Let the media fill the card on all widths and leave QQ's cover, scrim and badge intact.
        val mediaHeight = p.dp(88)
        size(cover, height = mediaHeight)
        size(scrim, height = mediaHeight)
        cover.scaleType = ImageView.ScaleType.CENTER_CROP
        if ((cover.background as? BannerSurface)?.palette !== p) with(style) {
            cover.paint(BannerSurface(p, p.high, 0))
        }
        size(icon, width = p.dp(52), height = p.dp(52))
        position(icon, top = -p.dp(24), side = 0)
        if ((icon.background as? BannerSurface)?.palette !== p) with(style) {
            icon.paint(BannerSurface(p, p.high, 16))
        }
        position(heading, top = p.dp(8), side = p.dp(12))
        type.text(title, 16, 24, p.text, lines = 3, medium = true)
        type.text(relationship, 12, 16, p.primary, lines = 2, medium = true)
        size(relationship, height = ViewGroup.LayoutParams.WRAP_CONTENT)
        position(relationship, top = p.dp(4), side = p.dp(12))
        type.text(profile, 14, 20, p.muted, lines = 3)
        position(details, top = p.dp(4), side = p.dp(12))
        details.findViewById<View>(Target.GUILD_BANNER_STATUS)?.let { status ->
            statusContent(status)?.let { (container, text) ->
                for (view in listOf(status, container, text)) size(view, height = ViewGroup.LayoutParams.WRAP_CONTENT)
                type.text(text, 12, 16, p.primary, lines = 2, medium = true)
            }
        }
        for (id in intArrayOf(Target.GUILD_BANNER_TAG, Target.GUILD_BANNER_SECOND_TAG)) {
            val tag = details.findViewById<TextView>(id) ?: continue
            size(tag, height = ViewGroup.LayoutParams.WRAP_CONTENT)
            type.text(tag, 12, 16, p.onSecondaryContainer, lines = 2, medium = true)
            padding(tag, p.dp(6), p.dp(2), p.dp(6), p.dp(2))
            if ((tag.background as? BannerSurface)?.palette !== p) with(style) {
                tag.paint(BannerSurface(p, p.secondaryContainer, 8))
            }
        }
        type.text(label, 12, 16, p.onSecondaryContainer, lines = 2, medium = true)
        size(label, height = ViewGroup.LayoutParams.WRAP_CONTENT)
        position(label, top = p.dp(8), side = p.dp(8))
        padding(label, p.dp(8), p.dp(4), p.dp(8), p.dp(4))
        if ((label.background as? BannerSurface)?.palette !== p) with(style) {
            label.paint(BannerSurface(p, p.secondaryContainer, 8))
        }
        size(action, height = ViewGroup.LayoutParams.WRAP_CONTENT)
        position(action, top = p.dp(8), side = p.dp(12), below = details.id)

        fun reflow(width: Int) {
            val large = frame.resources.configuration.fontScale >= 1.3f
            val stacked = large || (width > 0 && width < p.dp(220))
            val orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            if (details.orientation != orientation) details.orientation = orientation
            // The state artwork and status label are managed by the existing channel widget.
            for (index in 0 until details.childCount) {
                val child = details.getChildAt(index)
                val lp = child.layoutParams as? LinearLayout.LayoutParams ?: continue
                val start = if (!stacked && index > 0) p.dp(4) else 0
                val top = if (stacked && index > 0) p.dp(2) else 0
                if (lp.marginStart != start || lp.marginEnd != 0 || lp.topMargin != top) {
                    lp.setMargins(0, top, 0, lp.bottomMargin)
                    lp.marginStart = start
                    lp.marginEnd = 0
                    child.layoutParams = lp
                }
            }
        }
        reflow(frame.width)
        if (!observed.containsKey(frame)) {
            observed[frame] = Unit
            frame.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                if (right - left != oldRight - oldLeft) reflow(right - left)
            }
        }
        return action
    }

    private fun size(view: View, width: Int? = null, height: Int) {
        val lp = view.layoutParams ?: return
        if (lp.height == height && (width == null || width == lp.width)) return
        lp.height = height
        if (width != null) lp.width = width
        view.layoutParams = lp
    }

    private fun padding(view: View, start: Int, top: Int, end: Int, bottom: Int) {
        if (view.paddingStart != start || view.paddingTop != top || view.paddingEnd != end || view.paddingBottom != bottom)
            view.setPaddingRelative(start, top, end, bottom)
    }

    private fun position(view: View, top: Int, side: Int, below: Int = View.NO_ID) {
        val lp = view.layoutParams as RelativeLayout.LayoutParams
        val anchorChanged = below != View.NO_ID &&
            (lp.getRule(RelativeLayout.BELOW) != below || lp.getRule(RelativeLayout.ALIGN_PARENT_BOTTOM) != 0)
        if (!anchorChanged && lp.topMargin == top && lp.marginStart == side && lp.marginEnd == side) return
        if (anchorChanged) {
            lp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            lp.addRule(RelativeLayout.BELOW, below)
        }
        lp.setMargins(side, top, side, 0)
        lp.marginStart = side
        lp.marginEnd = side
        view.layoutParams = lp
    }

    private class BannerSurface(val palette: Palette, fill: Int, corners: Int) : GradientDrawable() {
        init { setColor(fill); cornerRadius = palette.dp(corners).toFloat() }
    }
}
