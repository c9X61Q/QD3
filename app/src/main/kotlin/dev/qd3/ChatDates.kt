package dev.qd3

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import java.util.WeakHashMap

internal class ChatDates(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val dates = ChatDateStyles()

    fun install() {
        val type = loader.loadClass("${Target.PACKAGE}.aio.msglist.holder.component.timestamp.AIOTimestampComponent")
        val data = loader.loadClass("com.tencent.aio.data.msglist.a")
        val item = loader.loadClass("${Target.PACKAGE}.aio.msg.AIOMsgItem")
        val hasDate = item.getMethod("J0")
        val customTone = item.getMethod("A")
        val dateLabel = type.getMethod("Q1")
        val bind = type.getDeclaredMethod("P1", Integer.TYPE, data, List::class.java)
        var logged = false
        bridge.after(bind, 1) { component, message, result ->
            if (item.isInstance(message)) attempt {
                val label = dateLabel.invoke(component) as? TextView ?: return@attempt
                val shown = hasDate.invoke(message) == true && label.visibility == View.VISIBLE
                val suppliedTone = if (shown) customTone.invoke(message) as? ColorStateList else null
                if (dates.apply(label, styles(), shown, suppliedTone) && !logged) {
                    logged = true
                    Log.i("QD3", "NT date separator styled")
                }
            }
            result
        }
    }
}

/** A decorative date label. The host continues to format and announce the date. */
internal class ChatDateStyles {
    private data class Original(
        val background: Drawable?,
        val start: Int, val top: Int, val end: Int, val bottom: Int,
        val typeface: Typeface?, val size: Float, val text: ColorStateList,
        var palette: Palette
    )

    private val originals = WeakHashMap<TextView, Original>()

    fun apply(label: TextView, styles: Styles, shown: Boolean, customTone: ColorStateList?): Boolean {
        var state = originals[label]
        if (!shown || customTone != null) {
            if (state != null) {
                with(styles) { label.paint(state.background) }
                label.setPaddingRelative(state.start, state.top, state.end, state.bottom)
                label.typeface = state.typeface
                label.setTextSize(TypedValue.COMPLEX_UNIT_PX, state.size)
                label.setTextColor(customTone ?: state.text)
                originals.remove(label)
            }
            return false
        }
        val p = styles.p
        val replaceSurface = state == null || state.palette !== p
        if (state == null) {
            state = Original(label.background, label.paddingStart, label.paddingTop,
                label.paddingEnd, label.paddingBottom, label.typeface, label.textSize, label.textColors, p)
            originals[label] = state
        }
        if (replaceSurface) {
            with(styles) { label.paint(shape(p.container, 16)) }
            label.setPaddingRelative(maxOf(state.start, p.dp(12)), maxOf(state.top, p.dp(4)),
                maxOf(state.end, p.dp(12)), maxOf(state.bottom, p.dp(4)))
            state.palette = p
        }
        if (label.typeface !== ContactStyles.medium) label.typeface = ContactStyles.medium
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        if (label.currentTextColor != p.muted) label.setTextColor(p.muted)
        return true
    }
}
