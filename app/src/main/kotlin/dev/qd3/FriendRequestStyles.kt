package dev.qd3

import android.content.res.ColorStateList
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.TextView

/** New Friend layouts tied to resource IDs in QQ 9.5.5. */
internal class FriendRequestStyles(private val styles: Styles) {
    private val p get() = styles.p
    private val secondary = SecondaryStyles(styles)

    fun page(root: View) {
        secondary.surface(root)
        root.findViewById<View>(Target.NEW_FRIEND_CONTAINER)?.let { secondary.surface(it) }
    }

    fun appBar(bar: View, title: TextView?, back: ImageView?, more: TextView?, dangerous: Boolean = false) {
        secondary.surface(bar)
        title?.let {
            secondary.title(it)
            if (Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading = true
        }
        if (back != null) back.imageTintList = ColorStateList.valueOf(p.text)
        if (dangerous) more?.let(secondary::dangerAction) else more?.let(secondary::textAction)
    }

    fun list(root: View) {
        val list = root.findViewById<View>(Target.NEW_FRIEND_LIST) ?: return
        secondary.surface(root)
        secondary.surface(list)
        root.findViewById<View>(Target.NEW_FRIEND_LIST_BODY)?.let { secondary.surface(it) }
        val empty = root.findViewById<ViewGroup>(Target.NEW_FRIEND_EMPTY) ?: return
        // The target layout has a static illustration and one text child. QQ owns their visibility.
        (empty.getChildAt(1) as? TextView)?.let(secondary::settingsTitle)
    }

    fun filtered(root: View) {
        secondary.surface(root)
        root.findViewById<View>(Target.NEW_FRIEND_FILTER_LIST)?.let { secondary.surface(it) }
        root.findViewById<View>(Target.NEW_FRIEND_EMPTY)
            ?.findViewById<TextView>(Target.NEW_FRIEND_FILTER_EMPTY_TEXT)
            ?.let(secondary::settingsTitle)
    }

    fun row(root: View): Boolean {
        val panel = root.findViewById<View>(Target.NEW_FRIEND_ROW) ?: return false
        val name = panel.findViewById<TextView>(Target.NEW_FRIEND_NAME) ?: return false
        if (panel.findViewById<View>(Target.NEW_FRIEND_AVATAR) == null) return false
        secondary.settingsTile(panel, true, true)
        secondary.settingsTitle(name)
        for (id in intArrayOf(Target.NEW_FRIEND_DESCRIPTION, Target.NEW_FRIEND_NOTE)) {
            panel.findViewById<TextView>(id)?.let(secondary::settingsDetail)
        }
        panel.findViewById<TextView>(Target.NEW_FRIEND_STATE)?.let(::status)
        panel.findViewById<View>(Target.NEW_FRIEND_AVATAR)?.let(::avatar)
        return true
    }

    fun avatar(view: View) {
        if (view.outlineProvider !== avatarOutline) view.outlineProvider = avatarOutline
        if (!view.clipToOutline) view.clipToOutline = true
    }

    fun section(root: View): Boolean {
        val section = root.findViewById<View>(Target.NEW_FRIEND_REQUEST_SECTION) ?: return false
        val title = section.findViewById<TextView>(Target.NEW_FRIEND_GENERIC_TITLE) ?: return false
        secondary.settingsTile(section, true, true)
        heading(title)
        section.findViewById<TextView>(Target.NEW_FRIEND_FILTER)?.let(secondary::textAction)
        return true
    }

    fun history(root: View): Boolean {
        val button = root.findViewById<View>(Target.NEW_FRIEND_HISTORY) ?: return false
        val text = button.findViewById<TextView>(Target.NEW_FRIEND_HISTORY_TEXT) ?: return false
        secondary.settingsTile(button, true, true)
        secondary.textAction(text)
        return true
    }

    fun guide(root: View): Boolean {
        val panel = root.findViewById<View>(Target.NEW_FRIEND_GUIDE) ?: return false
        val title = panel.findViewById<TextView>(Target.NEW_FRIEND_GENERIC_TITLE) ?: return false
        secondary.settingsTile(panel, true, true)
        secondary.settingsTitle(title)
        panel.findViewById<ImageView>(Target.NEW_FRIEND_GUIDE_CLOSE)?.imageTintList =
            ColorStateList.valueOf(p.muted)
        return true
    }

    fun action(button: TextView, mode: Int) = secondary.profileAction(button, primary = false, mode = mode)

    private fun heading(title: TextView) {
        val tint = ColorStateList.valueOf(p.primary)
        if (title.textColors != tint) title.setTextColor(tint)
        if (title.typeface != headingFace) title.typeface = headingFace
        if (Build.VERSION.SDK_INT >= 28) title.isAccessibilityHeading = true
    }

    private fun status(view: TextView) {
        if ((view.background as? RequestStatus)?.palette !== p) with(styles) {
            view.paint(RequestStatus(p))
        }
        if (view.currentTextColor != p.onSecondaryContainer) view.setTextColor(p.onSecondaryContainer)
        val start = maxOf(p.dp(10), view.paddingStart)
        val end = maxOf(p.dp(10), view.paddingEnd)
        val top = maxOf(p.dp(4), view.paddingTop)
        val bottom = maxOf(p.dp(4), view.paddingBottom)
        if (start != view.paddingStart || end != view.paddingEnd || top != view.paddingTop || bottom != view.paddingBottom)
            view.setPaddingRelative(start, top, end, bottom)
    }

    private class RequestStatus(val palette: Palette) : GradientDrawable() {
        init {
            cornerRadius = palette.dp(16).toFloat()
            setColor(palette.secondaryContainer)
        }
    }

    private companion object {
        val headingFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val avatarOutline = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
    }
}
