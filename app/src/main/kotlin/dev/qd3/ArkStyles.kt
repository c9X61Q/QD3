package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

internal enum class ArkPlaceholder { LOADING, FAILURE, OFFLINE }

internal class ArkStyles(private val styles: () -> Styles) {
    private val backgrounds = ViewStyle(View::getBackground) { v, d: Drawable? ->
        with(styles()) { v.paint(d) }
    }
    private val tints = ViewStyle(View::getBackgroundTintList, View::setBackgroundTintList)
    private val textColors = ViewStyle(TextView::getTextColors, TextView::setTextColor)
    private val sizes = ViewStyle(TextView::getTextSize) { v, px ->
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px)
    }
    private val fonts = ViewStyle(TextView::getTypeface, TextView::setTypeface)
    private val icons = ViewStyle(ImageView::getImageTintList, ImageView::setImageTintList)
    private val providers = ViewStyle(View::getOutlineProvider, View::setOutlineProvider)
    private val clips = ViewStyle(View::getClipToOutline, View::setClipToOutline)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun placeholder(panel: View, state: ArkPlaceholder, hasModel: Boolean = false): Boolean {
        if (panel.id != Target.AIO_ARK_PLACEHOLDER || panel.visibility != View.VISIBLE) return false
        val group = panel.findViewById<LinearLayout>(Target.AIO_ARK_CONTENT) ?: return false
        val icon = group.findViewById<ImageView>(Target.AIO_ARK_ICON) ?: return false
        val label = group.findViewById<TextView>(Target.AIO_ARK_LABEL) ?: return false
        val s = styles()
        val p = s.p
        // A recycled Android View can stay clickable after its listener was cleared.
        val retry = state != ArkPlaceholder.LOADING && hasModel && panel.isClickable && panel.hasOnClickListeners()
        val fill = s.shape(arkFill(p, state), ARK_RADIUS)
        if (state != ArkPlaceholder.LOADING) fill.setStroke(p.dp(1), p.divider)
        val bg = if (!retry) fill else RippleDrawable(
            available((p.primary and 0xffffff) or 0x1f000000, Color.TRANSPARENT), fill, null
        )
        backgrounds.set(panel, bg)
        if (panel.backgroundTintList != null) tints.set(panel, null)

        val offline = state == ArkPlaceholder.OFFLINE
        val orientation = if (offline) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        if (group.orientation != orientation) group.orientation = orientation
        val side = p.dp(if (offline) 24 else 28)
        val iconParams = icon.layoutParams as? LinearLayout.LayoutParams
        if (iconParams != null && (iconParams.width != side || iconParams.height != side)) {
            iconParams.width = side
            iconParams.height = side
            icon.layoutParams = iconParams
        }
        // Loading does not reset these when a holder has previously shown the compact offline row.
        val gap = p.dp(8)
        val labelParams = label.layoutParams as? LinearLayout.LayoutParams
        if (labelParams != null) {
            labelParams.leftMargin = 0
            labelParams.rightMargin = 0
            labelParams.marginStart = if (offline) gap else 0
            labelParams.marginEnd = 0
            labelParams.topMargin = if (offline) 0 else gap
            label.layoutParams = labelParams
        }
        sizes.set(label, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, label.resources.displayMetrics))
        fonts.set(label, if (retry) medium else Typeface.DEFAULT)
        textColors.set(label, ColorStateList.valueOf(if (retry && panel.isEnabled) p.primary else p.muted))
        if (state == ArkPlaceholder.LOADING) icons.restore(icon)
        else icons.set(icon, ColorStateList.valueOf(when {
            retry && panel.isEnabled -> p.primary
            state == ArkPlaceholder.FAILURE && !retry -> p.error
            else -> p.muted
        }))
        return true
    }

    fun restorePlaceholder(panel: View) {
        backgrounds.restore(panel)
        tints.restore(panel)
        panel.findViewById<TextView>(Target.AIO_ARK_LABEL)?.let {
            textColors.restore(it)
            sizes.restore(it)
            fonts.restore(it)
        }
        panel.findViewById<ImageView>(Target.AIO_ARK_ICON)?.let(icons::restore)
    }

    fun frame(view: View, round: Boolean): Boolean {
        if (view.id != Target.AIO_ARK_VIEW) return false
        if (!round) {
            clips.restore(view)
            providers.restore(view)
            return false
        }
        val radius = styles().p.dp(ARK_RADIUS)
        if ((view.outlineProvider as? ArkOutline)?.radius != radius) providers.set(view, ArkOutline(radius))
        clips.set(view, true)
        return true
    }

    private class ArkOutline(val radius: Int) : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val size = minOf(view.width, view.height)
            if (size > 0) outline.setRoundRect(0, 0, view.width, view.height, minOf(radius.toFloat(), size / 2f))
        }
    }
}

private const val ARK_RADIUS = 12
internal fun arkFill(p: Palette, state: ArkPlaceholder) = if (state == ArkPlaceholder.LOADING) p.high else p.surface
private fun available(value: Int, disabled: Int) = ColorStateList(
    arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()), intArrayOf(disabled, value)
)
