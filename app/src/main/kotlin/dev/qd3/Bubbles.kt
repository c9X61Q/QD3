package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Rect
import android.text.TextPaint
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.View
import android.widget.TextView

/** The NT text renderer applies the skin after a RecyclerView holder is bound. */
internal class Bubbles(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    fun installText() {
        val root = Target.PACKAGE + ".aio."
        val content = loader.loadClass(root + "msg.TextMsgContent")
        val item = loader.loadClass(root + "msg.as")
        val itemBase = loader.loadClass(root + "msg.AIOMsgItem")
        val self = itemBase.getMethod("isSelf")
        val foreground = content.getDeclaredField("b").apply { isAccessible = true }
        val extensions = content.getDeclaredField("d").apply { isAccessible = true }
        val textView = content.getMethod("i")
        val utils = loader.loadClass(root + "utils.o")
        val tokenOwner = utils.getField("a")
        val usesToken = utils.getMethod("c", itemBase)
        val customText = loader.loadClass("com.tencent.qqnt.aio.widget.SelectableFasterTextView")
        val setText = customText.getMethod("setTextColor", Integer.TYPE)
        val setLink = customText.getMethod("setLinkTextColor", ColorStateList::class.java)
        val customSpacing = attempt { CustomBubbleSpacing(customText) }
        val seen = BooleanArray(2)

        fun apply(receiver: Any, msg: Any) {
            val text = textView.invoke(receiver) as? View ?: return
            if (text !is TextView && !customText.isInstance(text)) return
            val outer = foreground.get(receiver) as View
            val extension = extensions.get(receiver) as? View
            val outgoing = self.invoke(msg) == true
            val style = styles()
            val p = style.p
            val nativeDecoration = usesToken.invoke(tokenOwner.get(null), msg) != true
            if (!TextBubbleSurface.apply(style, text, extension, outer, outgoing, nativeDecoration)) return
            val color = bubbleTextColor(p, outgoing)
            // Keep clickable spans and the host text object. A link stays underlined.
            if (text is TextView) {
                styleBubbleText(text, p, outgoing)
            } else {
                setText.invoke(text, color)
                setLink.invoke(text, ColorStateList.valueOf(color))
                customSpacing?.applyTo(text)
            }
            val index = if (outgoing) 1 else 0
            if (!seen[index]) {
                seen[index] = true
                Log.i("QD3", if (outgoing) "Outgoing text bubble styled" else "Incoming text bubble styled")
            }
        }

        val bind = content.getDeclaredMethod("v", item)
        val add = content.getDeclaredMethod("r", View::class.java, item, Integer.TYPE)
        val remove = content.getDeclaredMethod("l", View::class.java, item)
        for ((method, index) in listOf(bind to 0, add to 1, remove to 1)) {
            bridge.after(method, index) { receiver, msg, result ->
                if (msg != null) attempt { apply(receiver, msg) }
                result
            }
        }
    }
}

/** Only the three background slots owned by TextMsgContent are changed. */
internal object TextBubbleSurface {
    fun apply(
        styles: Styles, text: View, extension: View?, outer: View, outgoing: Boolean, nativeDecoration: Boolean
    ): Boolean {
        val slots = listOfNotNull(extension, text, outer).distinct()
        val panel = slots.firstOrNull { it.background?.alpha != 0 && it.background != null }
            ?: return false // A renderer without a bubble remains flat.
        val previous = panel.background ?: return false
        val p = styles.p
        val rtl = panel.layoutDirection == View.LAYOUT_DIRECTION_RTL
        if (previous !is TextBubble || previous.palette !== p || previous.outgoing != outgoing || previous.rtl != rtl) {
            with(styles) { panel.paint(TextBubble(previous, p, outgoing, rtl, !nativeDecoration)) }
        }
        panel.backgroundTintList = null
        for (slot in slots) if (slot !== panel && slot.background != null) {
            // The outer skin can keep drawing separately over the text/extension surface.
            with(styles) { slot.paint(null) }
        }
        if (nativeDecoration) {
            panel.minimumWidth = 0
            panel.minimumHeight = 0
        }
        return true
    }
}

internal fun styleBubbleText(text: TextView, palette: Palette, outgoing: Boolean) {
    val color = bubbleTextColor(palette, outgoing)
    if (text.currentTextColor != color) text.setTextColor(color)
    text.setLinkTextColor(color)
    if (text.lineSpacingMultiplier != 1f) return
    val extra = bubbleLineExtra(
        text.resources.displayMetrics, text.textSize, text.paint.fontSpacing, text.lineSpacingExtra
    )
    if (extra != text.lineSpacingExtra) text.setLineSpacing(extra, 1f)
}

/** QQ uses FasterTextView for selectable text, with its own layout and paint. */
internal class CustomBubbleSpacing(type: Class<*>) {
    private val getPaint = type.getMethod("getPaint")
    private val getExtra = type.getMethod("getLineSpacingExtra")
    private val getMultiplier = type.getMethod("getLineSpacingMultiplier")
    private val setSpacing = type.getMethod("setLineSpacing", Float::class.javaPrimitiveType, Float::class.javaPrimitiveType)

    fun applyTo(view: View) {
        if (getMultiplier.invoke(view) != 1f) return
        val paint = getPaint.invoke(view) as? TextPaint ?: return
        val previous = getExtra.invoke(view) as Float
        // Use the same font metric as the host renderer and retain larger emoji spacing.
        val extra = bubbleLineExtra(
            view.resources.displayMetrics, paint.textSize, paint.getFontMetricsInt(null).toFloat(), previous
        )
        if (extra != previous) setSpacing.invoke(view, extra, 1f)
    }
}

internal fun bubbleLineExtra(metrics: DisplayMetrics, textSize: Float, natural: Float, previous: Float): Float {
    val minimum = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 24f, metrics)
    return maxOf(previous, maxOf(minimum, textSize * 1.4f) - natural, 0f)
}

internal fun bubbleCorners(edge: Float, tail: Float, outgoing: Boolean, rtl: Boolean): FloatArray {
    val tailOnRight = outgoing != rtl
    val left = if (tailOnRight) edge else tail
    val right = if (tailOnRight) tail else edge
    return floatArrayOf(edge, edge, edge, edge, right, right, left, left)
}

internal fun bubbleFill(p: Palette, outgoing: Boolean) = if (outgoing) p.primaryContainer else p.high

internal fun bubbleTextColor(p: Palette, outgoing: Boolean) = if (outgoing) p.onPrimaryContainer else p.text

internal class TextBubble(
    previous: Drawable,
    val palette: Palette,
    val outgoing: Boolean,
    val rtl: Boolean,
    keepDrawableDimensions: Boolean = true
) : GradientDrawable() {
    private val padding = Rect().also { previous.getPadding(it) }
    private val width = if (keepDrawableDimensions) previous.intrinsicWidth else -1
    private val height = if (keepDrawableDimensions) previous.intrinsicHeight else -1
    private val minWidth = if (keepDrawableDimensions) previous.minimumWidth else 0
    private val minHeight = if (keepDrawableDimensions) previous.minimumHeight else 0

    init {
        alpha = previous.alpha
        val fill = bubbleFill(palette, outgoing)
        val onFill = bubbleTextColor(palette, outgoing)
        color = ColorStateList(
            arrayOf(intArrayOf(attr.state_pressed), intArrayOf(attr.state_activated), intArrayOf()),
            intArrayOf(mix(fill, onFill, .10f), mix(fill, onFill, .08f), fill)
        )
        cornerRadii = bubbleCorners(palette.dp(24).toFloat(), palette.dp(8).toFloat(), outgoing, rtl)
    }

    private var continuation = false

    fun setContinuation(value: Boolean) {
        if (continuation == value) return
        continuation = value
        val wide = palette.dp(24).toFloat()
        val narrow = palette.dp(8).toFloat()
        val corners = bubbleCorners(wide, narrow, outgoing, rtl)
        if (value) {
            val index = if (outgoing != rtl) 2 else 0
            corners[index] = narrow
            corners[index + 1] = narrow
        }
        cornerRadii = corners
    }

    override fun getPadding(out: Rect): Boolean {
        out.set(padding)
        return (out.left or out.top or out.right or out.bottom) != 0
    }
    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    override fun getMinimumWidth() = minWidth
    override fun getMinimumHeight() = minHeight
}
