package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import java.util.WeakHashMap

/** Restore an adapter's prior appearance only while the current value still belongs to QD3. */
internal class ViewStyle<K : Any, T>(
    private val get: (K) -> T,
    private val set: (K, T) -> Unit
) {
    private data class Applied<T>(val original: T, val styled: T)
    private val values = WeakHashMap<K, Applied<T>>()

    fun set(view: K, value: T) {
        val current = get(view)
        val previous = values[view]
        val original = if (previous != null && current == previous.styled) previous.original else current
        if (current != value) set.invoke(view, value)
        values[view] = Applied(original, value)
    }

    fun restore(view: K) {
        val old = values.remove(view) ?: return
        if (get(view) == old.styled && old.original != old.styled) set.invoke(view, old.original)
    }
}

internal class MediaStyles(private val styles: () -> Styles) {
    private val backgrounds = ViewStyle(View::getBackground) { view, drawable: Drawable? ->
        with(styles()) { view.paint(drawable) }
    }
    private val text = ViewStyle(TextView::getTextColors, TextView::setTextColor)
    private val image = ViewStyle(ImageView::getImageTintList, ImageView::setImageTintList)
    private val progress = ViewStyle(ProgressBar::getProgressTintList, ProgressBar::setProgressTintList)
    private val track = ViewStyle(ProgressBar::getProgressBackgroundTintList, ProgressBar::setProgressBackgroundTintList)
    private val outline = ViewStyle(View::getOutlineProvider, View::setOutlineProvider)

    fun panel(view: View, outgoing: Boolean?, voice: Boolean = false) {
        if (outgoing == null) {
            backgrounds.restore(view)
            return
        }
        val p = styles().p
        val old = view.background
        if (old is Animatable) return
        val rtl = view.layoutDirection == View.LAYOUT_DIRECTION_RTL
        if (old is MediaPanel && old.palette === p && old.outgoing == outgoing &&
            old.rtl == rtl && old.voice == voice) return
        backgrounds.set(view, MediaPanel(old, p, outgoing, rtl, voice))
    }

    fun counter(view: TextView, themed: Boolean) {
        if (!themed) {
            backgrounds.restore(view)
            text.restore(view)
            return
        }
        val p = styles().p
        val old = view.background as? MediaCounter
        if (old?.palette !== p) backgrounds.set(view, MediaCounter(p))
        text.set(view, ColorStateList.valueOf(p.onSecondaryContainer))
    }

    fun fileLabels(title: TextView?, detail: TextView?, outgoing: Boolean?) {
        val p = styles().p
        val foreground = outgoing?.let { if (it) p.onPrimaryContainer else p.text }
        val secondary = outgoing?.let { if (it) mix(p.onPrimaryContainer, p.primaryContainer, .19f) else p.muted }
        title?.let { if (foreground == null) text.restore(it) else text.set(it, ColorStateList.valueOf(foreground)) }
        detail?.let { if (secondary == null) text.restore(it) else text.set(it, ColorStateList.valueOf(secondary)) }
    }

    fun progress(view: ProgressBar, outgoing: Boolean?) {
        if (outgoing == null) {
            progress.restore(view)
            track.restore(view)
        } else {
            val p = styles().p
            progress.set(view, ColorStateList.valueOf(if (outgoing) p.onPrimaryContainer else p.primary))
            track.set(view, ColorStateList.valueOf(p.divider))
        }
    }

    fun voiceLabel(view: TextView, color: Int?) {
        if (color == null) text.restore(view)
        else text.set(view, ColorStateList.valueOf(color))
    }

    fun voiceIcon(view: ImageView, color: Int?) {
        if (color == null) image.restore(view)
        else image.set(view, ColorStateList.valueOf(color))
    }

    fun color(outgoing: Boolean) = if (outgoing) styles().p.onPrimaryContainer else styles().p.text

    // BaseVideoView already clips these two layers. Keep QQ's clipping flags and renderer.
    fun videoLayer(view: View, themed: Boolean) {
        if (!themed) {
            outline.restore(view)
        } else if (view.clipToOutline) {
            val radius = styles().p.dp(20).toFloat()
            if ((view.outlineProvider as? VideoOutline)?.radius != radius)
                outline.set(view, VideoOutline(radius))
        }
    }

    fun pictureRadii(view: View, outgoing: Boolean): FloatArray {
        val p = styles().p
        return bubbleCorners(p.dp(20).toFloat(), p.dp(8).toFloat(), outgoing,
            view.layoutDirection == View.LAYOUT_DIRECTION_RTL)
    }
}

private class VideoOutline(val radius: Float) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        if (view.width > 0 && view.height > 0)
            outline.setRoundRect(0, 0, view.width, view.height, radius)
    }
}

internal class MediaPanel(
    old: Drawable?,
    val palette: Palette,
    val outgoing: Boolean,
    val rtl: Boolean,
    val voice: Boolean
) : GradientDrawable() {
    private val width = old?.intrinsicWidth ?: -1
    private val height = old?.intrinsicHeight ?: -1
    private val minW = old?.minimumWidth ?: 0
    private val minH = old?.minimumHeight ?: 0
    private val insets = android.graphics.Rect()
    private val padded = old?.getPadding(insets) == true

    init {
        val fill = if (outgoing) palette.primaryContainer else palette.high
        val ink = if (outgoing) palette.onPrimaryContainer else palette.text
        cornerRadii = bubbleCorners(palette.dp(if (voice) 24 else 20).toFloat(),
            palette.dp(if (voice) 10 else 8).toFloat(), outgoing, rtl)
        color = ColorStateList(
            arrayOf(intArrayOf(attr.state_pressed), intArrayOf(attr.state_focused), intArrayOf()),
            intArrayOf(mix(fill, ink, .12f), mix(fill, ink, .10f), fill)
        )
        alpha = old?.alpha ?: 255
    }

    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    override fun getMinimumWidth() = minW
    override fun getMinimumHeight() = minH
    override fun getPadding(padding: android.graphics.Rect): Boolean {
        padding.set(insets)
        return padded
    }
}

private class MediaCounter(val palette: Palette) : GradientDrawable() {
    init {
        cornerRadius = palette.dp(24).toFloat()
        setColor(palette.secondaryContainer)
    }
}

internal class ThumbnailBorder(
    val palette: Palette,
    radii: FloatArray
) : GradientDrawable() {
    private val shape = radii.copyOf()

    init {
        setColor(Color.TRANSPARENT)
        cornerRadii = shape
        setStroke(palette.dp(1).coerceAtLeast(1), palette.divider)
    }

    fun matches(p: Palette, radii: FloatArray) = palette === p && shape.contentEquals(radii)
}
