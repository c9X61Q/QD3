package dev.qd3

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.animation.Interpolator
import android.R.attr
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// Damped spring, zero starting velocity. ValueAnimator respects the system duration scale.
internal val spring = Interpolator { t ->
    if (t >= 1f) 1f else 1f - exp(-7f * t) * (cos(9f * t) + 7f / 9f * sin(9f * t))
}

internal class Selection(
    val palette: Palette,
    private val fullWidth: Boolean = false,
    private val maxWidthDp: Int = 64
) : GradientDrawable() {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private var progress = 0f
    private var selected = false
    private var animation: ValueAnimator? = null
    private var pressed = false
    private var iconCenter: Float? = null
    private var iconAreaBottom: Int? = null

    fun alignToIcon(centerY: Float, areaBottom: Int) {
        if (iconCenter == centerY && iconAreaBottom == areaBottom) return
        iconCenter = centerY
        iconAreaBottom = areaBottom
        invalidateSelf()
    }

    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        pressed = attr.state_pressed in state
        val enabled = attr.state_selected in state || attr.state_activated in state
        if (enabled != selected) {
            selected = enabled
            animation?.cancel()
            val target = if (enabled) 1f else 0f
            if (bounds.isEmpty || !ValueAnimator.areAnimatorsEnabled()) progress = target
            else animation = ValueAnimator.ofFloat(progress, target).apply {
                duration = if (enabled) 380 else 180
                interpolator = spring
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }
        invalidateSelf()
        return true
    }
    override fun draw(canvas: Canvas) {
        if (progress <= 0f && !pressed) return
        val p = palette
        val limit = if (fullWidth) bounds.width() - p.dp(16) else p.dp(maxWidthDp)
        val width = minOf(limit, bounds.width() - p.dp(4)).coerceAtLeast(0)
        val half = width * (.27f + .23f * progress)
        val height = (iconAreaBottom ?: bounds.height()).coerceIn(0, bounds.height())
        val h = if (fullWidth) (height - p.dp(8)).coerceAtLeast(0).toFloat()
            else minOf(p.dp(32), height).toFloat()
        val available = (height - h).coerceAtLeast(0f)
        val top = bounds.top + if (fullWidth) available / 2f else
            iconCenter?.minus(h / 2)?.coerceIn(0f, available) ?: (available * .24f)
        val x = bounds.exactCenterX()
        ink.color = if (pressed) mix(p.secondaryContainer, p.primary, .16f) else p.secondaryContainer
        ink.alpha = if (pressed) 255 else (255 * progress).toInt().coerceIn(0,255)
        canvas.drawRoundRect(x-half, top, x+half, top+h, h/2, h/2, ink)
    }
}

internal class PressShape(private val p: Palette) : GradientDrawable() {
    private var down = false
    private var animation: ValueAnimator? = null
    init { cornerRadius = p.dp(24).toFloat() }
    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        val changed = super.onStateChange(state)
        val next = attr.state_pressed in state && attr.state_enabled in state
        if (next == down) return changed
        down = next
        animation?.cancel()
        val end = p.dp(if (down) 12 else 24).toFloat()
        if (!ValueAnimator.areAnimatorsEnabled()) cornerRadius = end
        else animation = ValueAnimator.ofFloat(cornerRadius, end).apply {
            duration = if (next) 140 else 380
            interpolator = spring
            addUpdateListener { cornerRadius = it.animatedValue as Float }
            start()
        }
        return true
    }
}
