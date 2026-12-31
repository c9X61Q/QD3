package dev.qd3

import android.graphics.*
import android.graphics.drawable.Drawable
import android.R.attr

internal enum class Mark { CHAT, PEOPLE, EXPLORE, PROFILE, FORUM, SEARCH, BACK, MORE, ADD, CLOSE, VIDEO, PHONE, FACE, PIN, EXPAND_MORE, NAV_RAIL, NAV_BOTTOM }

/** Canvas glyphs avoid importing any drawable IDs from the module into QQ's Resources. */
internal class Symbol(
    private val mark: Mark, private val normal: Int, private val active: Int = normal,
    private val width: Int, private val height: Int = width, private val filled: Boolean = false,
    private val maximumSize: Int = Int.MAX_VALUE
) : Drawable() {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private var opacity = 255
    override fun getIntrinsicWidth() = width
    override fun getIntrinsicHeight() = height
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
    override fun getColorFilter(): ColorFilter? = ink.colorFilter
    override fun setColorFilter(filter: ColorFilter?) { ink.colorFilter = filter; invalidateSelf() }
    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean { invalidateSelf(); return true }
    override fun draw(c: Canvas) {
        val selected = filled || attr.state_selected in state || attr.state_activated in state
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = if (selected) 2.25f else 1.85f
        ink.color = if (selected) active else normal
        ink.alpha = opacity
        val size = minOf(bounds.width(), bounds.height(), maximumSize)
        val save = c.save()
        c.translate(bounds.exactCenterX() - size/2f, bounds.exactCenterY() - size/2f)
        c.scale(size/24f, size/24f)
        path.rewind()
        fun line(a: Float,b: Float,x: Float,y: Float) = c.drawLine(a,b,x,y,ink)
        fun dot(a: Float,b: Float,r: Float) {
            ink.style = Paint.Style.FILL
            c.drawCircle(a,b,r,ink)
            ink.style = Paint.Style.STROKE
        }
        when (mark) {
            Mark.NAV_RAIL, Mark.NAV_BOTTOM -> {
                c.drawRoundRect(3f, 4f, 21f, 20f, 2f, 2f, ink)
                if (mark == Mark.NAV_RAIL) {
                    val x = if (layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) 15f else 9f
                    line(x, 4f, x, 20f)
                } else line(3f, 14f, 21f, 14f)
            }
            Mark.EXPAND_MORE -> {
                path.moveTo(6f, 9f)
                path.lineTo(12f, 15f)
                path.lineTo(18f, 9f)
                c.drawPath(path, ink)
            }
            Mark.CHAT -> {
                path.moveTo(3f,21f)
                path.lineTo(3f,6f)
                path.quadTo(3f,3f,6f,3f)
                path.lineTo(18f,3f)
                path.quadTo(21f,3f,21f,6f)
                path.lineTo(21f,15f)
                path.quadTo(21f,18f,18f,18f)
                path.lineTo(7f,18f)
                path.close()
                if (selected) {
                    path.fillType = Path.FillType.EVEN_ODD
                    path.addRoundRect(7f,7f,17f,9f,1f,1f,Path.Direction.CW)
                    path.addRoundRect(7f,11.5f,14f,13.5f,1f,1f,Path.Direction.CW)
                    ink.style = Paint.Style.FILL
                } else {
                    line(8f,8f,16f,8f)
                    line(8f,12.5f,13f,12.5f)
                }
                c.drawPath(path,ink)
            }
            Mark.PEOPLE, Mark.PROFILE -> {
                val x = if (mark == Mark.PROFILE) 12f else 9f
                if (selected) dot(x,8f,4f) else c.drawCircle(x,8f,3.25f,ink)
                path.moveTo(x-7,20f)
                path.cubicTo(x-7,12f,x+7,12f,x+7,20f)
                path.close()
                if (selected) ink.style = Paint.Style.FILL
                c.drawPath(path,ink)
                if (mark == Mark.PEOPLE) {
                    ink.style = Paint.Style.STROKE
                    c.drawArc(12.5f,4.8f,19f,11.2f,-75f,150f,false,ink)
                    c.drawArc(11f,14.5f,22f,23f,-67f,72f,false,ink)
                }
            }
            Mark.EXPLORE -> {
                c.drawCircle(12f,12f,9f,ink)
                path.moveTo(17f,7f)
                path.lineTo(14f,14f)
                path.lineTo(7f,17f)
                path.lineTo(10f,10f)
                path.close()
                ink.style = Paint.Style.FILL
                c.drawPath(path,ink)
            }
            Mark.FORUM -> {
                c.drawRoundRect(3f, 3f, 16f, 13f, 2f, 2f, ink)
                path.moveTo(19f, 7f)
                path.lineTo(20f, 7f)
                path.quadTo(22f, 7f, 22f, 9f)
                path.lineTo(22f, 20f)
                path.lineTo(18f, 17f)
                path.lineTo(10f, 17f)
                c.drawPath(path, ink)
            }
            Mark.SEARCH -> { c.drawCircle(10f,10f,6.6f,ink); line(15f,15f,21f,21f) }
            Mark.BACK -> { line(4f,12f,20f,12f); line(4f,12f,11f,5f); line(4f,12f,11f,19f) }
            Mark.MORE -> { for (y in 5..19 step 7) dot(12f,y.toFloat(),1.8f) }
            Mark.ADD -> { line(5f,12f,19f,12f); line(12f,5f,12f,19f) }
            Mark.CLOSE -> { line(6f,6f,18f,18f); line(18f,6f,6f,18f) }
            Mark.PHONE -> {
                path.moveTo(4f,3f)
                path.lineTo(8f,3f); path.lineTo(9f,8f); path.lineTo(7f,10f)
                path.quadTo(9f,15f,14f,17f)
                path.lineTo(16f,15f); path.lineTo(21f,16f); path.lineTo(21f,20f)
                path.quadTo(21f,22f,17f,21f); path.quadTo(5f,18f,3f,6f)
                path.close()
                c.drawPath(path,ink)
            }
            Mark.VIDEO -> {
                c.drawRoundRect(2f,6f,15f,18f,2f,2f,ink)
                line(15f,11f,21f,7f); line(21f,7f,21f,17f); line(21f,17f,15f,13f)
            }
            Mark.FACE -> {
                c.drawCircle(12f,12f,9f,ink)
                dot(9f,10f,1.2f); dot(15f,10f,1.2f)
                c.drawArc(8f,10f,16f,16f,20f,140f,false,ink)
            }
            Mark.PIN -> {
                c.rotate(35f,12f,12f)
                line(12f,14f,12f,21f)
                path.moveTo(6f,3f); path.lineTo(18f,3f); path.lineTo(16f,5f)
                path.lineTo(16f,10f); path.lineTo(19f,14f); path.lineTo(5f,14f)
                path.lineTo(8f,10f); path.lineTo(8f,5f); path.close()
                ink.style = Paint.Style.FILL
                c.drawPath(path,ink)
            }
        }
        c.restoreToCount(save)
    }
}
