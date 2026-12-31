package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Spannable
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

internal class RequestDetailStyles(private val styles: Styles) {
    private val p = styles.p
    private val secondary = SecondaryStyles(styles)
    private val friend = FriendRequestStyles(styles)

    fun blockedPage(content: View): Boolean {
        val list = content.findViewById<View>(Target.REQUEST_BLOCKED_LIST) ?: return false
        val note = content.findViewById<TextView>(Target.REQUEST_BLOCKED_NOTE) ?: return false
        val empty = content.findViewById<TextView>(Target.REQUEST_BLOCKED_EMPTY) ?: return false
        secondary.surface(content)
        secondary.surface(list)
        secondary.settingsTitle(empty)
        textPanel(note)
        return true
    }

    private fun textPanel(note: TextView) {
        secondary.settingsDetail(note)
        note.setLinkTextColor(p.primary)
        note.highlightColor = p.press
        if ((note.background as? NotePanel)?.palette !== p) with(styles) {
            note.paint(NotePanel(p))
        }
        if (note.paddingStart < p.dp(16) || note.paddingTop < p.dp(12) ||
            note.paddingEnd < p.dp(16) || note.paddingBottom < p.dp(12)) {
            note.setPaddingRelative(maxOf(note.paddingStart, p.dp(16)), maxOf(note.paddingTop, p.dp(12)),
                maxOf(note.paddingEnd, p.dp(16)), maxOf(note.paddingBottom, p.dp(12)))
        }
        val text = note.text as? Spannable ?: return
        // QQ sets a literal color on the same range as its link, overriding textColorLink.
        // Leave the text object, link callback, selection and other spans in place.
        for (link in text.getSpans(0, text.length, ClickableSpan::class.java)) {
            val start = text.getSpanStart(link)
            val end = text.getSpanEnd(link)
            if (start < 0 || end <= start) continue
            for (color in text.getSpans(start, end, ForegroundColorSpan::class.java)) {
                if (text.getSpanStart(color) != start || text.getSpanEnd(color) != end ||
                    (color !is LinkColor && color.foregroundColor != STOCK_LINK_COLOR) ||
                    color.foregroundColor == p.primary) continue
                val flags = text.getSpanFlags(color)
                text.removeSpan(color)
                text.setSpan(LinkColor(p.primary), start, end, flags)
                note.invalidate()
            }
        }
    }

    fun blockedRow(row: View, unread: Boolean): Boolean {
        if (row.id != Target.NEW_FRIEND_ROW) return false
        val avatar = row.findViewById<ImageView>(Target.NEW_FRIEND_AVATAR) ?: return false
        val name = row.findViewById<TextView>(Target.NEW_FRIEND_NAME) ?: return false
        val tile = row.background as? RequestTile
        if (tile?.palette !== p || tile.unread != unread) with(styles) {
            row.paint(RequestTile(p, unread))
        }
        if (row.minimumHeight < p.dp(92)) row.minimumHeight = p.dp(92)
        friend.avatar(avatar)
        secondary.settingsTitle(name)
        val font = if (unread) medium else Typeface.DEFAULT
        if (name.typeface !== font) name.typeface = font
        for (id in intArrayOf(Target.NEW_FRIEND_DESCRIPTION, Target.NEW_FRIEND_NOTE)) {
            row.findViewById<TextView>(id)?.let(secondary::settingsDetail)
        }
        row.findViewById<TextView>(Target.REQUEST_ROW_AGE)?.let(::age)
        return true
    }

    fun historyRow(root: View): Boolean {
        if (!friend.row(root)) return false
        val row = root.findViewById<View>(Target.NEW_FRIEND_ROW) ?: return false
        row.findViewById<TextView>(Target.REQUEST_ROW_AGE)?.let(::age)
        for (id in intArrayOf(Target.REQUEST_HISTORY_HINT, Target.REQUEST_HISTORY_EXTRA)) {
            row.findViewById<TextView>(id)?.let(secondary::settingsDetail)
        }
        // The trailing status icon and swipe actions keep their host-owned drawables and listeners.
        return true
    }

    fun rowAction(button: TextView, mode: Int) {
        friend.action(button, mode)
        if (button.minimumHeight < p.dp(48)) button.minimumHeight = p.dp(48)
        if (button.minimumWidth < p.dp(48)) button.minimumWidth = p.dp(48)
        if (button.paddingStart < p.dp(12) || button.paddingEnd < p.dp(12))
            button.setPaddingRelative(maxOf(button.paddingStart, p.dp(12)), button.paddingTop,
                maxOf(button.paddingEnd, p.dp(12)), button.paddingBottom)
    }

    private fun age(label: TextView) = with(styles) {
        if ((label.background as? AgePill)?.palette !== p) label.paint(AgePill(p))
        if (label.currentTextColor != p.onSecondaryContainer) label.setTextColor(p.onSecondaryContainer)
        label.compoundDrawableTintList = ColorStateList.valueOf(p.onSecondaryContainer)
        val params = label.layoutParams
        if (params != null && params.height > 0 && params.height < p.dp(20)) {
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT
            label.layoutParams = params
        }
        if (label.minimumHeight < p.dp(20)) label.minimumHeight = p.dp(20)
        if (label.paddingStart < p.dp(6) || label.paddingEnd < p.dp(6)) label.setPaddingRelative(
            maxOf(p.dp(6), label.paddingStart), label.paddingTop, maxOf(p.dp(6), label.paddingEnd), label.paddingBottom)
    }

    private class NotePanel(val palette: Palette) : GradientDrawable() {
        init { cornerRadius = palette.dp(12).toFloat(); setColor(palette.high) }
    }
    private class AgePill(val palette: Palette) : GradientDrawable() {
        init { cornerRadius = palette.dp(12).toFloat(); setColor(palette.secondaryContainer) }
    }
    private class LinkColor(color: Int) : ForegroundColorSpan(color)
    private class RequestTile(val palette: Palette, val unread: Boolean) : InsetDrawable(
        RippleDrawable(
            ColorStateList(arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()),
                intArrayOf(Color.TRANSPARENT, palette.press)),
            GradientDrawable().apply { cornerRadius = palette.dp(12).toFloat(); setColor(blockedRowFill(palette, unread)) },
            null
        ), palette.dp(8), palette.dp(2), palette.dp(8), palette.dp(2)
    )

    private companion object {
        val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        const val STOCK_LINK_COLOR = 0xff4d94ff.toInt()
    }
}

internal fun blockedRowFill(p: Palette, unread: Boolean) = if (unread) p.primaryContainer else p.container
