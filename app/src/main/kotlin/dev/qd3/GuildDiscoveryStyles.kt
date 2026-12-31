package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.TextView

internal class GuildDiscoveryStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun fab(wrapper: View): Boolean {
        if (wrapper.id != Target.DISCOVERY_FAB_WRAPPER) return false
        val button = wrapper.findViewById<View>(Target.DISCOVERY_FAB) ?: return false
        val icon = button.findViewById<ImageView>(Target.DISCOVERY_FAB_ICON) ?: return false
        val fill = styles.shape(p.primaryContainer, 16).apply {
            color = ColorStateList(enabled, intArrayOf(mix(p.surface, p.text, .12f), p.primaryContainer))
        }
        if ((button.background as? Feedback)?.palette !== p) with(styles) {
            button.backgroundTintList = null
            button.paint(Feedback(p, p.onPrimaryContainer, fill, null))
        }
        button.layoutParams?.let {
            if (it.width == p.dp(52) && it.height == p.dp(52)) {
                it.width = p.dp(56)
                it.height = p.dp(56)
                button.layoutParams = it
            }
        }
        icon.layoutParams?.let {
            if (it.width == p.dp(28) && it.height == p.dp(28)) {
                it.width = p.dp(24)
                it.height = p.dp(24)
                icon.layoutParams = it
            }
        }
        icon.isDuplicateParentStateEnabled = true
        val ink = ColorStateList(enabled, intArrayOf(mix(p.surface, p.text, .38f), p.onPrimaryContainer))
        if (icon.imageTintList != ink) icon.imageTintList = ink
        return true
    }

    fun guideAction(action: View): Boolean {
        if (action.id != Target.DISCOVERY_GUIDE_ACTION) return false
        val title = action.findViewById<TextView>(Target.DISCOVERY_GUIDE_TITLE) ?: return false
        val summary = action.findViewById<TextView>(Target.DISCOVERY_GUIDE_SUMMARY) ?: return false
        // QQ runs its own width measurement after this. Leave its fixed line boxes and image intact.
        ink(title, p.text)
        ink(summary, p.muted)
        if (title.typeface != medium) title.typeface = medium
        feedback(action, 12)
        return true
    }

    fun hotCard(card: View): Boolean {
        val title = card.findViewById<TextView>(Target.TITLE) ?: return false
        val summary = card.findViewById<TextView>(Target.DISCOVERY_HOT_SUMMARY) ?: return false
        val image = card.findViewById<ImageView>(Target.DISCOVERY_HOT_ART) ?: return false
        val nativeBackground = card.background
        if (image.visibility != View.VISIBLE) with(styles) {
            if ((nativeBackground as? FilledCard)?.palette !== p)
                card.paint(FilledCard(p))
        } else when (nativeBackground) {
            is GradientDrawable -> radius(nativeBackground)
            is LayerDrawable -> {
                val layers = nativeBackground.mutate() as LayerDrawable
                for (index in 0 until layers.numberOfLayers) {
                    (layers.getDrawable(index) as? GradientDrawable)?.let(::radius)
                }
            }
        }
        type(title, 14f, p.text, mediumWeight = true)
        type(summary, 12f, p.muted)
        val cardHeight = card.layoutParams?.height ?: 0
        if (cardHeight == p.dp(82)) {
            // dv_ fixes the height and anchors the summary to the bottom.
            val roomForTitle = cardHeight - p.dp(20) - summary.lineHeight
            val titleLine = maxOf(title.lineHeight, title.paint.fontMetricsInt.let { it.bottom - it.top })
            val lines = if (titleLine * 2 <= roomForTitle) 2 else 1
            if (title.maxLines != lines) title.maxLines = lines
        }
        card.findViewById<ImageView>(Target.DISCOVERY_HOT_ICON)?.let {
            val colors = ColorStateList.valueOf(p.muted)
            if (it.imageTintList != colors) it.imageTintList = colors
        }
        feedback(card, 12)
        return true
    }

    private fun radius(drawable: GradientDrawable) {
        val radius = p.dp(12).toFloat()
        if (drawable.cornerRadius != radius) (drawable.mutate() as GradientDrawable).cornerRadius = radius
    }

    private fun type(view: TextView, sp: Float, color: Int, mediumWeight: Boolean = false) {
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics)
        if (view.textSize != px) view.textSize = sp
        if (mediumWeight && view.typeface != medium) view.typeface = medium
        ink(view, color)
    }

    private fun ink(view: TextView, color: Int) {
        if (view.textColors.isStateful || view.currentTextColor != color) view.setTextColor(color)
    }

    private fun feedback(view: View, radius: Int) {
        val current = view.foreground
        if (current == null || (current is Feedback && current.palette !== p))
            view.foreground = Feedback(p, p.text, null, styles.shape(Color.WHITE, radius))
    }

    private class FilledCard(val palette: Palette) : GradientDrawable() {
        init {
            setColor(palette.container)
            cornerRadius = palette.dp(12).toFloat()
        }
    }

    private class Feedback(val palette: Palette, ink: Int, fill: Drawable?, mask: Drawable?) :
        RippleDrawable(ColorStateList(
            arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_focused),
                intArrayOf(attr.state_hovered), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, (ink and 0xffffff) or 0x1f000000,
                (ink and 0xffffff) or 0x14000000, (ink and 0xffffff) or 0x1a000000)
        ), fill, mask)

    private companion object {
        val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
    }
}
