package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.abs

/** Styles the host's quote and response views while keeping their content, click regions and state. */
internal class ReplyStyles(private val styles: () -> Styles) {
    var faster: ReplyFasterText? = null
    var blend: ReplyBlendText? = null
    private val backgrounds = ViewStyle(View::getBackground) { view, drawable: Drawable? ->
        with(styles()) { view.paint(drawable) }
    }
    private val backgroundTint = ViewStyle(View::getBackgroundTintList, View::setBackgroundTintList)
    private val minWidth = ViewStyle(View::getMinimumWidth, View::setMinimumWidth)
    private val minHeight = ViewStyle(View::getMinimumHeight, View::setMinimumHeight)
    private val colors = ViewStyle(TextView::getTextColors, TextView::setTextColor)
    private val links = ViewStyle(TextView::getLinkTextColors, TextView::setLinkTextColor)
    private val typeface = ViewStyle(TextView::getTypeface, TextView::setTypeface)
    private val sizes = ViewStyle(TextView::getTextSize) { view, size ->
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }
    private val images = ViewStyle(ImageView::getImageTintList, ImageView::setImageTintList)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun message(bubble: View, overlay: View, body: List<View>, outgoing: Boolean, decorated: Boolean): Boolean {
        if (bubble.id != Target.AIO_REPLY_BUBBLE) return false
        val previous = bubble.background
        val palette = styles().p
        // The overlay is solely the skin's foreground. The parent still owns press and selection.
        backgrounds.set(overlay, null)
        if (previous == null || previous.alpha == 0) {
            for (label in body) restoreBody(label)
            return false
        }
        val rtl = bubble.layoutDirection == View.LAYOUT_DIRECTION_RTL
        if (bubble.backgroundTintList != null) backgroundTint.set(bubble, null)
        if (previous !is TextBubble || previous.palette !== palette || previous.outgoing != outgoing || previous.rtl != rtl) {
            backgrounds.set(bubble, TextBubble(previous, palette, outgoing, rtl, !decorated))
        }
        if (decorated) {
            minWidth.set(bubble, 0)
            minHeight.set(bubble, 0)
        }
        val foreground = ColorStateList.valueOf(bubbleTextColor(palette, outgoing))
        for (label in body) {
            if (label is TextView) {
                blend?.disable(label)
                colors.set(label, foreground)
                links.set(label, foreground)
            } else {
                faster?.paint(label, foreground)
            }
        }
        return true
    }

    fun restoreMessage(bubble: View, overlay: View, body: List<View>) {
        if (bubble.id != Target.AIO_REPLY_BUBBLE) return
        backgrounds.restore(bubble)
        backgroundTint.restore(bubble)
        minWidth.restore(bubble)
        minHeight.restore(bubble)
        backgrounds.restore(overlay)
        for (label in body) restoreBody(label)
    }

    private fun restoreBody(label: View) {
        if (label is TextView) {
            colors.restore(label)
            links.restore(label)
            blend?.restore(label)
        } else faster?.restore(label)
    }

    fun quote(card: View, outgoing: Boolean?): Boolean {
        if (!isQuote(card)) return false
        val p = styles().p
        val previous = card.background
        if (outgoing == null || card.visibility == View.GONE || previous == null) {
            restoreQuote(card)
            return false
        }
        if (card.backgroundTintList != null) backgroundTint.set(card, null)
        if (previous !is QuoteSurface || previous.p !== p || previous.outgoing != outgoing) {
            backgrounds.set(card, QuoteSurface(previous, p, outgoing))
        }

        for (id in labels) {
            val label = card.findViewById<View>(id) as? TextView ?: continue
            blend?.disable(label)
            val foreground = when (id) {
                Target.AIO_QUOTE_AUTHOR -> p.primary
                Target.AIO_QUOTE_TEXT -> p.text
                else -> p.muted
            }
            colors.set(label, ColorStateList.valueOf(foreground))
            if (id == Target.AIO_QUOTE_TEXT || id == Target.AIO_QUOTE_SUMMARY)
                links.set(label, ColorStateList.valueOf(p.primary))
            if (id == Target.AIO_QUOTE_AUTHOR || id == Target.AIO_QUOTE_TEXT) {
                val sp = if (id == Target.AIO_QUOTE_AUTHOR) 13f else 14f
                resizeStock(label, 13f, sp)
                if (id == Target.AIO_QUOTE_AUTHOR) useMedium(label)
            }
        }
        (card.findViewById<View>(Target.AIO_QUOTE_JUMP) as? ImageView)?.let {
            images.set(it, ColorStateList.valueOf(p.primary))
        }
        return true
    }

    fun restoreQuote(card: View) {
        if (!isQuote(card)) return
        backgrounds.restore(card)
        backgroundTint.restore(card)
        for (id in labels) {
            val label = card.findViewById<View>(id) as? TextView ?: continue
            colors.restore(label)
            links.restore(label)
            typeface.restore(label)
            sizes.restore(label)
            blend?.restore(label)
        }
        (card.findViewById<View>(Target.AIO_QUOTE_JUMP) as? ImageView)?.let(images::restore)
    }

    private fun isQuote(card: View) =
        card.id == Target.AIO_QUOTE && card.findViewById<View>(Target.AIO_QUOTE_INFO) != null

    fun action(view: View): Boolean {
        val label = view.findViewById<View>(Target.AIO_QUICK_REPLY_LABEL) as? TextView ?: return false
        val icon = view.findViewById<View>(Target.AIO_QUOTE_PLAY) as? ImageView ?: return false
        val p = styles().p
        if ((view.background as? QuickReplySurface)?.p !== p) backgrounds.set(view, QuickReplySurface(p))
        if (view.backgroundTintList != null) backgroundTint.set(view, null)
        val params = view.layoutParams
        if (params != null && params.height in 1 until p.dp(48)) {
            params.height = p.dp(48)
            view.layoutParams = params
        }
        if (view.minimumHeight < p.dp(48)) view.minimumHeight = p.dp(48)
        val enabled = view.isEnabled
        colors.set(label, ColorStateList.valueOf(if (enabled) p.onSecondaryContainer else p.muted))
        images.set(icon, ColorStateList.valueOf(if (enabled) p.onSecondaryContainer else p.muted))
        useMedium(label)
        if (label.textSize < textPx(label, 14f)) sizes.set(label, textPx(label, 14f))
        return true
    }

    fun composer(root: View, label: TextView, close: ImageView): Boolean {
        if (label.parent !== root || close.parent !== root) return false
        val style = styles()
        val p = style.p
        if ((root.background as? ComposerQuoteSurface)?.p !== p)
            backgrounds.set(root, ComposerQuoteSurface(p))
        if (root.backgroundTintList != null) backgroundTint.set(root, null)
        colors.set(label, ColorStateList.valueOf(p.text))
        links.set(label, ColorStateList.valueOf(p.primary))

        // The editor's full-screen path reserves a fixed 36dp height for this bar.
        // Widen the close action while letting QQ keep the vertical constraints and editor offsets.
        val params = close.layoutParams
        if (params != null && params.width in 1 until p.dp(48)) {
            params.width = p.dp(48)
            close.layoutParams = params
        }
        if ((close.background as? ComposerCloseSurface)?.p !== p) {
            backgrounds.set(close, ComposerCloseSurface(p))
            close.setImageDrawable(Symbol(Mark.CLOSE, p.muted, width = p.dp(18)))
            close.imageTintList = null
            close.scaleType = ImageView.ScaleType.CENTER
            close.setPadding(0, 0, 0, 0)
        }
        return true
    }

    private fun resizeStock(view: TextView, originalSp: Float, targetSp: Float) {
        if (abs(view.textSize - textPx(view, originalSp)) <= .51f && targetSp != originalSp)
            sizes.set(view, textPx(view, targetSp))
    }

    private fun textPx(view: TextView, sp: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics)

    private fun useMedium(view: TextView) {
        if (view.typeface == null || view.typeface == Typeface.DEFAULT || view.typeface == Typeface.DEFAULT_BOLD)
            typeface.set(view, medium)
    }

    private companion object {
        val labels = intArrayOf(Target.AIO_QUOTE_AUTHOR, Target.AIO_QUOTE_META, Target.AIO_QUOTE_TEXT,
            Target.AIO_QUOTE_SUMMARY, Target.AIO_QUOTE_STATUS)
    }
}

/** The nested card keeps the original constraints for its text and thumbnail. */
private open class ReplySurface(previous: Drawable) : GradientDrawable() {
    private val padding = Rect().also { previous.getPadding(it) }
    private val width = previous.intrinsicWidth
    private val height = previous.intrinsicHeight
    private val minWidth = previous.minimumWidth
    private val minHeight = previous.minimumHeight

    override fun getPadding(out: Rect): Boolean {
        out.set(padding)
        return (padding.left or padding.top or padding.right or padding.bottom) != 0
    }

    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    override fun getMinimumWidth() = minWidth
    override fun getMinimumHeight() = minHeight
}

internal fun quoteFill(p: Palette, outgoing: Boolean) = if (outgoing) p.high else p.low

internal fun replyStateColors(fill: Int, ink: Int) = ColorStateList(
    arrayOf(intArrayOf(attr.state_pressed), intArrayOf(attr.state_focused), intArrayOf()),
    intArrayOf(mix(fill, ink, .12f), mix(fill, ink, .10f), fill)
)

private class QuoteSurface(previous: Drawable, val p: Palette, val outgoing: Boolean) : ReplySurface(previous) {
    init {
        cornerRadius = p.dp(12).toFloat()
        color = replyStateColors(quoteFill(p, outgoing), p.text)
        setStroke(p.dp(1), p.divider)
    }
}

private class ComposerQuoteSurface(val p: Palette) : GradientDrawable() {
    init {
        cornerRadius = p.dp(12).toFloat()
        color = replyStateColors(p.container, p.text)
    }
}

private class ComposerCloseSurface(val p: Palette) : RippleDrawable(
    ColorStateList.valueOf(p.press), null,
    GradientDrawable().apply { cornerRadius = p.dp(12).toFloat(); setColor(Color.WHITE) }
)

private class QuickReplySurface(val p: Palette) : InsetDrawable(
    RippleDrawable(
        ColorStateList(arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()),
            intArrayOf(Color.TRANSPARENT, p.press)),
        GradientDrawable().apply {
            cornerRadius = p.dp(24).toFloat()
            color = ColorStateList(arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()),
                intArrayOf(p.container, p.secondaryContainer))
        },
        GradientDrawable().apply { cornerRadius = p.dp(24).toFloat(); setColor(Color.WHITE) }
    ), 0, p.dp(4), 0, p.dp(4)
) {
    override fun getPadding(out: Rect): Boolean {
        out.setEmpty()
        return false
    }
}
