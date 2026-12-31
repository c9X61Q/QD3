package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import kotlin.math.roundToInt

/** Native FeedPro comment layouts. The host owns text spans, avatars, attachments and actions. */
internal class QzoneCommentStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun row(root: View, reply: Boolean, liked: Boolean): Boolean {
        val panel = root.findViewById<View>(
            if (reply) Target.QZONE_REPLY_ROW else Target.QZONE_COMMENT_ROW
        ) ?: return false
        if (panel.findViewById<View>(Target.QZONE_COMMENT_BODY) == null) return false
        surface(panel, if (reply) Role.REPLY else Role.COMMENT)
        padAtLeast(panel, 12, 8)
        panel.label(Target.QZONE_COMMENT_TIME)?.let { text(it, 12f, p.muted) }
        like(root, liked)
        return true
    }

    fun like(root: View, selected: Boolean) {
        val action = root.findViewById<View>(Target.QZONE_COMMENT_LIKE) ?: return
        surface(action, if (selected) Role.LIKED else Role.LIKE)
        action.label(Target.QZONE_COMMENT_LIKE_COUNT)?.let {
            text(it, 12f, if (selected) p.onSecondaryContainer else p.muted)
        }
    }

    fun more(root: View): Boolean {
        val expand = root.findViewById<View>(Target.QZONE_REPLY_EXPAND) ?: return false
        val collapse = root.findViewById<ViewGroup>(Target.QZONE_REPLY_COLLAPSE) ?: return false
        for (action in listOf(expand, collapse)) {
            surface(action, Role.ACTION)
            if (action.minimumHeight < p.dp(48)) action.minimumHeight = p.dp(48)
            padAtLeast(action, 16, 0)
        }
        expand.label(Target.QZONE_REPLY_EXPAND_LABEL)?.let { text(it, 14f, p.onSecondaryContainer, medium) }
        (collapse.getChildAt(0) as? TextView)?.let { text(it, 14f, p.onSecondaryContainer, medium) }
        for (id in intArrayOf(Target.QZONE_REPLY_EXPAND_ICON, Target.QZONE_REPLY_COLLAPSE_ICON)) {
            val icon = root.findViewById<View>(id) as? ImageView ?: continue
            val tint = ColorStateList.valueOf(p.onSecondaryContainer)
            if (icon.imageTintList != tint) icon.imageTintList = tint
        }
        return true
    }

    fun footer(root: View) {
        val label = root.label(Target.QZONE_COMMENT_FOOTER_LABEL) ?: return
        val progress = root.findViewById<View>(Target.QZONE_COMMENT_FOOTER_PROGRESS) as? ProgressBar ?: return
        val tint = ColorStateList.valueOf(p.primary)
        if (progress.indeterminateTintList != tint) progress.indeterminateTintList = tint
        text(label, 12f, p.muted, medium)
        root.findViewById<View>(Target.QZONE_COMMENT_FOOTER_CONTENT)?.let { surface(it, Role.FOOTER) }
        val secondary = SecondaryStyles(styles)
        for (id in intArrayOf(Target.QZONE_COMMENT_DIVIDER_START, Target.QZONE_COMMENT_DIVIDER_END)) {
            root.findViewById<View>(id)?.let { secondary.surface(it, p.divider) }
        }
    }

    // Only standard colors and ordinary typefaces are eligible for replacement.
    fun richText(display: DisplayMetrics, paint: Paint, defaults: IntArray, name: Boolean, custom: Boolean,
                 currentSize: Float, setColor: (Int) -> Unit, setSize: (Int, Float) -> Unit) {
        val targetColor = if (name) p.primary else p.text
        val ordinaryFace = paint.typeface == null || paint.typeface == Typeface.DEFAULT ||
            (name && paint.typeface == Typeface.DEFAULT_BOLD)
        if (custom || paint.shader != null || !ordinaryFace ||
            (paint.color != targetColor && paint.color !in defaults)) return
        // CellTextView reads the 14dp/15dp XML text size with getDimensionPixelSize.
        val nominal = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, if (name) 14f else 15f, display)
        val sp = if (name) 14f else 16f
        val targetSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, display)
        if (currentSize == nominal.roundToInt().toFloat() && currentSize != targetSize)
            setSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (paint.color != targetColor) setColor(targetColor)
    }

    private fun padAtLeast(view: View, sideDp: Int, verticalDp: Int) {
        val side = p.dp(sideDp)
        val vertical = p.dp(verticalDp)
        val start = maxOf(side, view.paddingStart)
        val end = maxOf(side, view.paddingEnd)
        val top = maxOf(vertical, view.paddingTop)
        val bottom = maxOf(vertical, view.paddingBottom)
        if (start != view.paddingStart || end != view.paddingEnd || top != view.paddingTop || bottom != view.paddingBottom) {
            if (view.isPaddingRelative) view.setPaddingRelative(start, top, end, bottom)
            else view.setPadding(maxOf(side, view.paddingLeft), top, maxOf(side, view.paddingRight), bottom)
        }
    }

    private fun surface(view: View, role: Role) {
        val old = view.background as? CommentSurface
        if (old?.palette !== p || old.role != role) with(styles) {
            view.paint(CommentSurface(p, role))
        }
    }

    private fun View.label(id: Int) = findViewById<View>(id) as? TextView

    private fun text(view: TextView, sp: Float, color: Int, face: Typeface? = null) {
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics)
        if (view.textSize != px) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (face != null && view.typeface != face) view.typeface = face
        if (view.textColors.defaultColor != color) view.setTextColor(color)
    }

    private enum class Role { COMMENT, REPLY, LIKE, LIKED, ACTION, FOOTER }

    private class CommentSurface(val palette: Palette, val role: Role) : InsetDrawable(
        makeRipple(palette, role),
        palette.dp(if (role == Role.COMMENT || role == Role.FOOTER) 8 else 0),
        palette.dp(if (role == Role.COMMENT || role == Role.REPLY) 2 else 0),
        palette.dp(if (role == Role.COMMENT || role == Role.REPLY || role == Role.FOOTER) 8 else 0),
        palette.dp(if (role == Role.COMMENT || role == Role.REPLY) 2 else 0)
    ) {
        override fun getPadding(out: android.graphics.Rect): Boolean {
            out.setEmpty()
            return false
        }
    }

    private companion object {
        val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        fun makeRipple(p: Palette, role: Role): Drawable {
            val fill = when (role) {
                Role.COMMENT -> p.low
                Role.REPLY, Role.FOOTER -> p.container
                Role.LIKE -> Color.TRANSPARENT
                Role.LIKED, Role.ACTION -> p.secondaryContainer
            }
            val radius = p.dp(when (role) {
                Role.COMMENT -> 16
                Role.REPLY, Role.FOOTER -> 12
                Role.LIKE, Role.LIKED, Role.ACTION -> 28
            }).toFloat()
            val shape = GradientDrawable().apply { cornerRadius = radius; setColor(fill) }
            if (role == Role.FOOTER) return shape
            val ripple = ColorStateList(
                arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()),
                intArrayOf(Color.TRANSPARENT, p.press)
            )
            return RippleDrawable(ripple, shape, GradientDrawable().apply {
                cornerRadius = radius
                setColor(Color.WHITE)
            })
        }
    }
}
