package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView

internal class SectionDetailsStyles(private val styles: () -> Styles) {
    private val p get() = styles().p
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val secondary get() = SecondaryStyles(styles())

    fun quickSearch(root: View, wrapper: View) {
        secondary.surface(root)
        secondary.surface(wrapper)
        (wrapper.findViewById<View>(Target.GUILD_QUICK_SEARCH_BACK) as? ImageView)?.tint(p.text)
    }

    fun fullSearch(root: View) {
        secondary.surface(root)
        root.findViewById<View>(Target.GUILD_SEARCH_RESULT_PANE)?.let { secondary.surface(it) }
    }

    fun searchTabs(view: View, strip: ViewGroup, active: Int) {
        val p = p
        secondary.surface(view)
        for (i in 0 until strip.childCount) {
            val child = strip.getChildAt(i) as? TextView ?: continue
            text(child, 14f, if (i == active) p.primary else p.muted, medium)
        }
    }

    fun guildHistory(history: View) {
        val p = p
        secondary.surface(history)
        val heading = history.findViewById<ViewGroup>(Target.GUILD_HISTORY_HEADER)
        if (heading != null) for (i in 0 until heading.childCount) {
            val child = heading.getChildAt(i)
            if (child is TextView && child.id != Target.GUILD_HISTORY_DELETE) text(child, 16f, p.text, medium)
        }
        // The delete button supplies its own glyph and confirmation. Tint the stock glyph.
        history.findViewById<View>(Target.GUILD_HISTORY_DELETE)?.let {
            val tint = ColorStateList.valueOf(p.muted)
            if (it.backgroundTintList != tint) it.backgroundTintList = tint
        }
        history.text(Target.GUILD_HISTORY_METHODS_TITLE)?.let { text(it, 16f, p.text, medium) }
        for (id in Target.GUILD_HISTORY_METHODS) history.text(id)?.let {
            pill(it, PillRole.OPTION)
            text(it, 14f, p.onSecondaryContainer, medium)
            it.compoundDrawableTintList = ColorStateList.valueOf(p.onSecondaryContainer)
        }
    }

    fun historyTerm(container: View, label: TextView) {
        pill(container, PillRole.HISTORY)
        text(label, 14f, p.text, medium)
    }

    fun detail(root: View): Boolean {
        val title = root.findViewById<View>(Target.QZONE_DETAIL_TITLE_BAR) ?: return false
        secondary.surface(root)
        secondary.surface(title, p.low)
        title.text(Target.QZONE_DETAIL_TITLE)?.let { text(it, 22f, p.text) }
        title.text(Target.QZONE_DETAIL_SUBTITLE)?.let { text(it, 12f, p.muted) }
        (title.findViewById<View>(Target.QZONE_DETAIL_BACK) as? ImageView)?.tint(p.text)
        val quick = root.findViewById<View>(Target.QZONE_FEEDPRO_REPLY_BAR)
            ?: root.findViewById<View>(Target.QZONE_FEEDX_REPLY_BAR)
        if (quick != null) {
            secondary.surface(quick, p.low)
            quick.findViewById<View>(Target.QZONE_DETAIL_REPLY_FIELD)?.let { pill(it, PillRole.HISTORY) }
            quick.text(Target.QZONE_DETAIL_REPLY_LABEL)?.let { text(it, 14f, p.muted) }
        }
        return true
    }

    fun commentSheet(panel: View) {
        val p = p
        if ((panel.background as? CommentSheetBackground)?.palette !== p) with(styles()) {
            panel.paint(CommentSheetBackground(p))
        }
        panel.findViewById<View>(Target.QZONE_COMMENT_HANDLE)?.let { pill(it, PillRole.HANDLE) }
        panel.text(Target.QZONE_COMMENT_SHEET_TITLE)?.let { text(it, 22f, p.text) }
        panel.findViewById<View>(Target.QZONE_COMMENT_SORT)?.let { pill(it, PillRole.OPTION) }
        panel.text(Target.QZONE_COMMENT_SORT_TEXT)?.let { text(it, 14f, p.onSecondaryContainer, medium) }
        (panel.findViewById<View>(Target.QZONE_COMMENT_SORT_ICON) as? ImageView)?.tint(p.onSecondaryContainer)
    }

    fun commentEmpty(view: View, button: TextView?) {
        view.text(Target.CONTACT_EMPTY_TITLE)?.let { text(it, 20f, p.text) }
        view.text(Target.CONTACT_EMPTY_DETAIL)?.let { text(it, 14f, p.muted) }
        button?.let(secondary::textAction)
    }

    fun commentComposer(toolbar: View) {
        secondary.surface(toolbar, p.low)
        (toolbar.text(Target.QZONE_COMMENT_EDIT) as? EditText)?.let {
            pill(it, PillRole.EDIT)
            // Qzone may apply text color and effects to part of the draft. Keep that rendering.
            it.setHintTextColor(p.muted)
            it.highlightColor = p.press
        }
    }

    fun commentSend(view: TextView, mode: Int) = secondary.profileAction(view, primary = true, mode)

    fun legacyComments(root: View) {
        secondary.surface(root)
        root.findViewById<View>(Target.QZONE_LEGACY_REPLY_BAR)?.let { secondary.surface(it, p.low) }
        root.text(Target.QZONE_LEGACY_REPLY_LABEL)?.let {
            pill(it, PillRole.HISTORY)
            text(it, 14f, p.muted)
        }
    }

    private fun View.text(id: Int) = findViewById<View>(id) as? TextView

    private fun ImageView.tint(color: Int) {
        val tint = ColorStateList.valueOf(color)
        if (imageTintList != tint) imageTintList = tint
    }

    private fun text(view: TextView, sp: Float, color: Int, face: Typeface? = null) {
        val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics)
        if (view.textSize != size) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (view.textColors.defaultColor != color) view.setTextColor(color)
        if (face != null && view.typeface != face) view.typeface = face
    }

    private fun pill(view: View, role: PillRole) {
        val p = p
        val old = view.background as? DetailPill
        if (old?.palette !== p || old.role != role) with(styles()) {
            view.paint(DetailPill(p, role))
        }
    }
}

private enum class PillRole { HISTORY, OPTION, EDIT, HANDLE }

private class DetailPill(val palette: Palette, val role: PillRole) : RippleDrawable(
    ColorStateList.valueOf(if (role == PillRole.HANDLE) Color.TRANSPARENT else palette.press),
    GradientDrawable().apply {
        cornerRadius = palette.dp(28).toFloat()
        color = if (role == PillRole.EDIT) {
            ColorStateList(arrayOf(intArrayOf(attr.state_focused), intArrayOf()), intArrayOf(palette.high, palette.container))
        } else ColorStateList.valueOf(when (role) {
            PillRole.HISTORY -> palette.container
            PillRole.OPTION -> palette.secondaryContainer
            PillRole.HANDLE -> palette.outline
            PillRole.EDIT -> palette.container
        })
    }, null
)

private class CommentSheetBackground(val palette: Palette) : GradientDrawable() {
    init {
        val radius = palette.dp(28).toFloat()
        cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
        setColor(palette.low)
    }
}
