package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.TextView

internal class SecondaryStyles(private val styles: Styles) {
    val p get() = styles.p

    fun surface(view: View, color: Int = p.surface) {
        if ((view.background as? ColorDrawable)?.color != color) with(styles) {
            view.paint(ColorDrawable(color))
        }
    }

    fun title(view: TextView) = type(view, 22f, p.text, medium)
    fun settingsTitle(view: TextView) = type(view, 16f, p.text)
    fun settingsDetail(view: TextView) = type(view, 14f, p.muted)
    fun errorLabel(view: TextView) = type(view, 14f, p.error)

    private fun type(view: TextView, sp: Float, color: Int, face: Typeface? = null) {
        if (view.currentTextColor != color) view.setTextColor(color)
        size(view, sp, face)
    }

    private fun size(view: TextView, sp: Float, face: Typeface?) {
        val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics)
        if (view.textSize != size) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (face != null && view.typeface != face) view.typeface = face
    }

    fun search(bar: View) {
        val field = bar.findViewById<View>(Target.SEARCH_BG) ?: return
        if ((field.background as? SearchPill)?.palette !== p) with(styles) {
            field.paint(SearchPill(p))
        }
        (bar.findViewById<View>(Target.SEARCH_INPUT) as? TextView)?.apply {
            type(this, 16f, p.text)
            setHintTextColor(p.muted)
            highlightColor = p.press
            if (android.os.Build.VERSION.SDK_INT >= 29)
                textCursorDrawable?.mutate()?.setTint(p.primary)
        }
        (bar.findViewById<View>(Target.SEARCH_CANCEL) as? TextView)?.let(::textAction)
        for (id in intArrayOf(Target.SEARCH_BACK, Target.SEARCH_CLEAR)) {
            (bar.findViewById<View>(id) as? ImageView)?.imageTintList = ColorStateList.valueOf(p.muted)
        }
    }

    fun textAction(button: TextView) = button(button, ActionStyle.TEXT)
    fun dangerAction(button: TextView) = button(button, ActionStyle.DANGER)

    fun profileAction(button: TextView, primary: Boolean, mode: Int) =
        button(button, if (primary) ActionStyle.FILLED else ActionStyle.TONAL, mode)

    private fun button(view: TextView, role: ActionStyle, mode: Int = 0) {
        val bg = view.background as? ActionBackground
        if (bg?.palette !== p || bg.role != role || bg.mode != mode) with(styles) {
            view.backgroundTintList = null
            view.stateListAnimator = null
            view.paint(ActionBackground(p, role, mode))
        }
        val fg = when (role) {
            ActionStyle.FILLED -> p.onPrimary
            ActionStyle.TONAL -> p.onSecondaryContainer
            ActionStyle.TEXT -> p.primary
            ActionStyle.DANGER -> p.error
        }
        size(view, 14f, medium)
        val normal = if (mode == 2) p.muted else fg
        val colors = view.textColors
        if (!colors.isStateful || colors.getDefaultColor() != normal ||
            colors.getColorForState(intArrayOf(-attr.state_enabled), fg) != p.muted) {
            view.setTextColor(ColorStateList(enabledStates, intArrayOf(p.muted, normal)))
        }
    }

    fun settingsTile(view: View, top: Boolean, bottom: Boolean) {
        val bg = view.background as? SettingsTile
        if (bg?.palette !== p || bg.top != top || bg.bottom != bottom) with(styles) {
            view.paint(SettingsTile(p, top, bottom))
        }
    }

    companion object {
        private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}

private val enabledStates = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())

private class SearchPill(val palette: Palette) : GradientDrawable() {
    init {
        cornerRadius = palette.dp(28).toFloat()
        setColor(ColorStateList(
            arrayOf(intArrayOf(attr.state_activated), intArrayOf()),
            intArrayOf(palette.high, palette.container)
        ))
    }
}

private enum class ActionStyle { TEXT, TONAL, FILLED, DANGER }

private class ActionBackground(val palette: Palette, val role: ActionStyle, val mode: Int) : InsetDrawable(
    RippleDrawable(
        ColorStateList.valueOf(
            ((when (role) {
                ActionStyle.FILLED -> palette.onPrimary
                ActionStyle.DANGER -> palette.error
                else -> palette.text
            }) and 0xffffff) or 0x1f000000
        ),
        GradientDrawable().apply {
            cornerRadius = palette.dp(28).toFloat()
            val fill = when (role) {
                ActionStyle.TEXT, ActionStyle.DANGER -> android.graphics.Color.TRANSPARENT
                ActionStyle.FILLED -> palette.primary
                ActionStyle.TONAL -> palette.secondaryContainer
            }
            val ink = if (role == ActionStyle.FILLED) palette.onPrimary else palette.text
            val textAction = role == ActionStyle.TEXT || role == ActionStyle.DANGER
            val disabled = if (textAction) android.graphics.Color.TRANSPARENT else palette.high
            color = ColorStateList(enabledStates, intArrayOf(disabled, when (mode) {
                1 -> if (textAction) fill else mix(fill, ink, .12f)
                2 -> disabled
                else -> fill
            }))
        },
        GradientDrawable().apply {
            cornerRadius = palette.dp(28).toFloat()
            setColor(android.graphics.Color.WHITE)
        }
    ), 0, 0, 0, 0
)

internal class SettingsTile(val palette: Palette, val top: Boolean, val bottom: Boolean) : InsetDrawable(
    RippleDrawable(ColorStateList.valueOf(palette.press), GradientDrawable().apply {
        val t = palette.dp(if (top) 20 else 4).toFloat()
        val b = palette.dp(if (bottom) 20 else 4).toFloat()
        cornerRadii = floatArrayOf(t, t, t, t, b, b, b, b)
        setColor(palette.container)
    }, null), palette.dp(8), palette.dp(1), palette.dp(8), palette.dp(1)
) {
    override fun getPadding(padding: Rect): Boolean {
        padding.setEmpty()
        return false
    }
}

/** The host measures and drags these two drawables using their original geometry. */
internal class SwitchPart(old: Drawable, val palette: Palette, private val thumb: Boolean) : Drawable() {
    private val width = old.intrinsicWidth
    private val height = old.intrinsicHeight
    private val padding = Rect()
    private val padded = old.getPadding(padding)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity = 255

    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    override fun getPadding(out: Rect): Boolean {
        out.set(padding)
        return padded
    }
    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        invalidateSelf()
        return true
    }
    override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { ink.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Opacity is determined by the canvas")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val checked = attr.state_checked in state
        val pressed = attr.state_pressed in state
        val enabled = attr.state_enabled in state
        val p = palette
        fun paint(color: Int) {
            ink.color = color
            ink.alpha = opacity
        }
        if (thumb) {
            val margin = minOf(p.dp(4), b.width() / 4)
            val d = minOf(b.width() - margin, b.height(), p.dp(if (pressed || checked) 24 else 16))
            paint(if (enabled && checked) p.onPrimary else p.outline)
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), d / 2f, ink)
        } else {
            val h = minOf(b.height(), p.dp(32)).toFloat()
            val top = b.exactCenterY() - h / 2f
            val bottom = top + h
            paint(if (!enabled) p.container else if (checked) p.primary else p.high)
            canvas.drawRoundRect(b.left.toFloat(), top, b.right.toFloat(), bottom, h / 2, h / 2, ink)
            if (!checked || !enabled) {
                val inset = minOf(p.dp(1).toFloat(), h / 4f, b.width() / 4f)
                paint(if (enabled) p.outline else p.divider)
                ink.strokeWidth = inset * 2f
                ink.style = Paint.Style.STROKE
                canvas.drawRoundRect(b.left + inset, top + inset, b.right - inset, bottom - inset,
                    h / 2 - inset, h / 2 - inset, ink)
                ink.style = Paint.Style.FILL
            }
        }
    }
}

internal fun trackSearchFocus(bar: View, onAttach: (View) -> Unit = {}) {
    val input = bar.findViewById<View>(Target.SEARCH_INPUT) ?: return
    val field = bar.findViewById<View>(Target.SEARCH_BG) ?: return
    val listener = object : View.OnAttachStateChangeListener {
        private var observer: ViewTreeObserver? = null
        private val focus = ViewTreeObserver.OnGlobalFocusChangeListener { _, new ->
            field.isActivated = new === input
        }
        override fun onViewAttachedToWindow(v: View) {
            field.isActivated = input.isFocused
            observer = v.viewTreeObserver.also { it.addOnGlobalFocusChangeListener(focus) }
            attempt { onAttach(v) }
        }
        override fun onViewDetachedFromWindow(v: View) {
            observer?.takeIf { it.isAlive }?.removeOnGlobalFocusChangeListener(focus)
            observer = null
        }
    }
    bar.addOnAttachStateChangeListener(listener)
    if (bar.isAttachedToWindow) listener.onViewAttachedToWindow(bar)
}
