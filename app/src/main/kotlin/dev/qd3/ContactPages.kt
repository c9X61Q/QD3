package dev.qd3

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import java.util.WeakHashMap

/** Group tab inside Contacts. Styling stays on the host's row, header and footer views. */
internal class ContactPages(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val pkg = Target.PACKAGE + ".activity.contacts.troop."
    private val int = Integer.TYPE
    private val bool = java.lang.Boolean.TYPE
    private val ui = ContactStyles(styles)
    private val logged = mutableSetOf<String>()

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    /** Styles both the legacy and Compose-backed recommendation controller. */
    fun installRecommendations() {
        val controller = loader.loadClass(Target.PACKAGE + ".activity.contacts.topentry.b")
        val adapter = loader.loadClass(Target.PACKAGE + ".activity.contacts.topentry.MayknowRecommendsAdapter")
        bridge.after(controller.getDeclaredMethod("j", View::class.java)) { _, arg, result ->
            if (arg is View) attempt {
                ui.recommendation(arg)
                seen("Contacts recommendation container")
            }
            result
        }
        bridge.after(adapter.getDeclaredMethod(
            "getView", int, View::class.java, ViewGroup::class.java
        )) { _, _, result ->
            if (result is View) attempt {
                ui.recommendationRow(result)
                seen("Contacts recommendation rows")
            }
            result
        }
    }

    fun installTroopRows() {
        val adapter = loader.loadClass(pkg + "ContactsTroopAdapter")
        val label = loader.loadClass(Target.SINGLE_LINE)
        val simpleLabel = loader.loadClass(Target.PACKAGE + ".activity.contacts.friend.SimpleTextView")
        val setSize = label.getMethod("setTextSize", java.lang.Float.TYPE)
        val setFace = label.getMethod("setTypeface", Typeface::class.java)
        val setCountColor = simpleLabel.getMethod("setTextColor", int)
        val painted = WeakHashMap<View, Palette>()
        fun header(view: View, pinned: Boolean) {
            if (view.visibility != View.VISIBLE || view.layoutParams?.height == 1) return
            val title = view.findViewById<View>(Target.CONTACT_TROOP_GROUP_NAME) ?: return
            if (!label.isInstance(title)) return
            val p = styles().p
            ui.groupHeader(view, pinned)
            if (painted[title] !== p) {
                setSize.invoke(title, 14f)
                setFace.invoke(title, ContactStyles.medium)
                painted[title] = p
            }
            // The custom title uses spans for parts of the group name. Keep those spans.
            view.findViewById<View>(Target.CONTACT_TROOP_GROUP_COUNT)?.takeIf(simpleLabel::isInstance)?.let {
                setCountColor.invoke(it, p.muted)
            }
            seen("Contacts group heading")
        }
        bridge.after(adapter.getDeclaredMethod("getGroupView", int, bool, View::class.java, ViewGroup::class.java)) { _, _, result ->
            if (result is View) attempt { header(result, pinned = false) }
            result
        }
        bridge.after(adapter.getDeclaredMethod("configHeaderView", View::class.java, int)) { _, arg, result ->
            if (arg is View) attempt { header(arg, pinned = true) }
            result
        }
        bridge.after(adapter.getDeclaredMethod("getChildView", int, int, bool, View::class.java, ViewGroup::class.java)) { _, _, result ->
            if (result is View) attempt {
                val body = (result.findViewById<View>(Target.CONTACT_TROOP_AVATAR_FRAME)?.parent as? RelativeLayout)
                if (body != null) {
                    val title = body.findViewById<View>(Target.CONTACT_NAME) as? TextView ?: return@attempt
                    ui.groupRow(body, title, body.findViewById<View>(Target.CONTACT_SUMMARY) as? TextView)
                    seen("Contacts group row")
                } else {
                    val more = result.findViewById<View>(Target.CONTACT_TROOP_MORE) as? TextView ?: return@attempt
                    ui.more(result, more)
                }
            }
            result
        }
    }

    fun installFriendGroupHeadings() {
        val adapter = loader.loadClass(Target.PACKAGE + ".friend.group.GroupListAdapter")
        val title = loader.loadClass(Target.SINGLE_LINE)
        val count = loader.loadClass(Target.PACKAGE + ".activity.contacts.friend.SimpleTextView")
        val size = title.getMethod("setTextSize", java.lang.Float.TYPE)
        val face = title.getMethod("setTypeface", Typeface::class.java)
        val countColor = count.getMethod("setTextColor", int)
        val group = adapter.getDeclaredMethod("getGroupView", int, bool, View::class.java, ViewGroup::class.java)
        val pinned = adapter.getDeclaredMethod("configHeaderView", View::class.java, int)
        fun style(row: View, isPinned: Boolean) {
            val heading = row.findViewById<View>(Target.CONTACT_TROOP_GROUP_NAME) ?: return
            if (!title.isInstance(heading)) return
            ui.friendGroupHeading(row, isPinned)
            size.invoke(heading, 16f)
            face.invoke(heading, ContactStyles.medium)
            row.findViewById<View>(Target.CONTACT_TROOP_GROUP_COUNT)?.takeIf(count::isInstance)?.let {
                countColor.invoke(it, styles().p.muted)
            }
            seen("Contacts friend group headings")
        }
        bridge.after(group) { _, _, result ->
            if (result is View) attempt { style(result, false) }
            result
        }
        bridge.after(pinned) { _, arg, result ->
            if (arg is View) attempt { style(arg, true) }
            result
        }
    }

    fun installTroopPage() {
        val fragment = loader.loadClass(pkg + "TroopFragment")
        val emptyClass = loader.loadClass("com.tencent.biz.qui.quiemptystate.QUIEmptyState")
        val emptyAction = emptyClass.getMethod("getButton")
        val rootField = fragment.getDeclaredField("W").apply { isAccessible = true }
        val emptyField = fragment.getDeclaredField("Y").apply { isAccessible = true }
        val linkField = fragment.getDeclaredField("Z").apply { isAccessible = true }
        fun apply(host: Any, root: View) {
            if (root !is FrameLayout || root.findViewById<View>(Target.CONTACT_TROOP_LIST) == null) return
            val style = styles()
            SecondaryStyles(style).surface(root)
            val empty = emptyField.get(host)
            if (empty is View && emptyClass.isInstance(empty)) {
                ui.empty(empty, emptyAction.invoke(empty) as? TextView)
            }
            (linkField.get(host) as? TextView)?.let(ui::footer)
            seen("Contacts group page")
        }
        bridge.after(fragment.getDeclaredMethod("If", LayoutInflater::class.java, Bundle::class.java)) { host, _, result ->
            if (result is View) attempt { apply(host, result) }
            result
        }
        for (method in listOf(fragment.getDeclaredMethod("Mf", bool, int), fragment.getDeclaredMethod("Xf"))) {
            bridge.after(method) { host, _, result ->
                attempt { (rootField.get(host) as? View)?.let { apply(host, it) } }
                result
            }
        }
    }
}

internal class ContactStyles(private val styles: () -> Styles) {
    private val p get() = styles().p
    private val appBar = ContactsAppBar(styles)

    fun prioritizeContactActions(header: ViewGroup) {
        val recommendation = header.findViewById<View>(Target.CONTACT_RECOMMEND_ROOT)
        val newFriends = header.findViewById<View>(Target.CONTACT_NEW_FRIENDS)
        val separator = header.findViewById<View>(Target.CONTACT_ENTRY_SEPARATOR)
        val groupActivity = header.findViewById<View>(Target.CONTACT_ACTIVITY)
        if (recommendation?.parent !== header || newFriends?.parent !== header ||
            separator?.parent !== header || groupActivity?.parent !== header || header.isAttachedToWindow
        ) return
        if (header.indexOfChild(newFriends) < header.indexOfChild(recommendation)) return
        for (item in listOf(newFriends, separator, groupActivity)) {
            val params = item.layoutParams
            header.removeView(item)
            header.addView(item, header.indexOfChild(recommendation), params)
        }
    }

    fun home(pane: View) {
        pane.findViewById<View>(Target.CONTACT_HEADER)?.let { fill(it, p.surface) }
        pane.findViewById<View>(Target.CONTACT_TABS_FRAME)?.let { fill(it, p.surface) }
        appBar.bind(pane)
        (pane.findViewById<View>(Target.CONTACT_NEW_FRIENDS_TITLE) as? TextView)?.let { label(it, 16f, p.text) }
        pane.findViewById<View>(Target.CONTACT_ACTIVITY_DIVIDER)?.let { fill(it, Color.TRANSPARENT) }
        pane.findViewById<View>(Target.CONTACT_NEW_FRIENDS)?.let { actionSegment(it, Mark.PROFILE, first = true) }
        pane.findViewById<View>(Target.CONTACT_ACTIVITY)?.let { actionSegment(it, Mark.FORUM, first = false) }
        pane.findViewById<View>(Target.CONTACT_SEARCH)?.let { search ->
            styles().search(search)
            (search.findViewById<View>(Target.SEARCH_INPUT) as? TextView)?.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                textAlignment = View.TEXT_ALIGNMENT_GRAVITY
                size(this, 16f, null)
            }
        }
        recommendation(pane)
    }

    fun tabs(bar: View, strip: ViewGroup, active: Int) {
        fill(bar, p.surface)
        for (index in 0 until strip.childCount) {
            val item = strip.getChildAt(index) as? TextView ?: continue
            item.minimumWidth = p.dp(48)
            item.isSelected = index == active
            label(item, 14f, if (item.isSelected) p.primary else p.muted, if (item.isSelected) emphasized else medium)
            rowSurface(item, Color.TRANSPARENT)
        }
    }

    fun friendGroupHeading(row: View, pinned: Boolean) =
        rowSurface(row, if (pinned) p.container else p.surface)

    fun groupRow(row: View, title: TextView, count: TextView?) {
        tile(row, p.container, 16, 2)
        label(title, 16f, p.text, medium)
        count?.let { label(it, 14f, p.muted) }
    }

    fun groupHeader(view: View, pinned: Boolean) {
        val p = p
        if (pinned) {
            // An opaque pinned heading keeps moving child labels from showing through.
            if ((view.background as? PinnedContactHeading)?.palette !== p) with(styles()) {
                view.paint(PinnedContactHeading(p))
            }
        } else tile(view, p.low, 12, 2)
    }

    fun more(row: View, text: TextView) {
        tile(row, p.low, 16, 3)
        // QQ updates this label's color during its existing touch handling.
        size(text, 14f, medium)
    }

    fun footer(text: TextView) = label(text, 14f, p.primary, medium)

    fun empty(view: View, action: TextView?) {
        val p = p
        SecondaryStyles(styles()).surface(view, p.surface)
        (view.findViewById<View>(Target.CONTACT_EMPTY_TITLE) as? TextView)?.let { label(it, 22f, p.text) }
        (view.findViewById<View>(Target.CONTACT_EMPTY_DETAIL) as? TextView)?.let { label(it, 14f, p.muted) }
        action?.let { SecondaryStyles(styles()).profileAction(it, primary = true, mode = 0) }
    }

    fun recommendation(root: View) {
        val p = p
        val block = root.findViewById<View>(Target.CONTACT_RECOMMEND_ROOT) ?: return
        with(styles()) {
            if ((block.background as? ContactRecommendationSurface)?.palette !== p) {
                block.paint(ContactRecommendationSurface(p))
            }
        }
        val frame = block.findViewById<View>(Target.CONTACT_RECOMMEND_HEADER_FRAME)
        val list = block.findViewById<View>(Target.CONTACT_RECOMMEND_LIST)
        val entry = block.findViewById<View>(Target.CONTACT_RECOMMEND_HEADER)
        if (frame != null && list != null) {
            resizeHeaderFrame(frame, list, p.dp(48))
            fill(frame, Color.TRANSPARENT)
        }
        list?.let {
            fill(list, Color.TRANSPARENT)
            if (list is android.widget.ListView) {
                list.divider = null
                list.setSelector(ColorDrawable(Color.TRANSPARENT))
                list.clipToPadding = false
            }
        }
        entry?.let { header ->
            rowSurface(header, Color.TRANSPARENT)
            header.minimumHeight = p.dp(48)
            val params = header.layoutParams
            if (params.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                params.width = ViewGroup.LayoutParams.MATCH_PARENT
                header.layoutParams = params
            }
            if (header.paddingTop != 0) header.setPaddingRelative(header.paddingStart, 0, header.paddingEnd, header.paddingBottom)
            (header.findViewById<View>(Target.CONTACT_RECOMMEND_TITLE) as? TextView)?.let {
                label(it, 14f, p.muted, medium)
            }
            (header.findViewById<View>(Target.CONTACT_RECOMMEND_ARROW) as? ImageView)?.apply {
                imageTintList = ColorStateList.valueOf(p.muted)
            }
        }
        if (block is FrameLayout && frame is FrameLayout && entry != null && list != null) {
            ContactRecommendationPreview.bind(block, frame, entry, list, styles())
        }
    }

    private fun resizeHeaderFrame(frame: View, list: View, height: Int) {
        val headerParams = frame.layoutParams ?: return
        val listParams = list.layoutParams as? FrameLayout.LayoutParams ?: return
        if (headerParams.height != height) frame.layoutParams = headerParams.apply { this.height = height }
        if (list.parent === frame.parent && listParams.topMargin != height) {
            list.layoutParams = listParams.apply { topMargin = height }
        }
    }

    fun recommendationRow(view: View) {
        val p = p
        val card = view.findViewById<View>(Target.CONTACT_RECOMMEND_ROW) ?: view
        rowSurface(card, Color.TRANSPARENT)
        (view.findViewById<View>(Target.CONTACT_RECOMMEND_NAME) as? TextView)?.let {
            label(it, 16f, p.text, medium)
        }
        (view.findViewById<View>(Target.CONTACT_RECOMMEND_SUMMARY) as? TextView)?.let {
            label(it, 14f, p.muted)
        }
        (view.findViewById<View>(Target.CONTACT_RECOMMEND_STATUS) as? TextView)?.let {
            label(it, 14f, p.muted)
        }
        (view.findViewById<View>(Target.CONTACT_RECOMMEND_ADD) as? TextView)?.let(::outlinedAction)
        (view.findViewById<View>(Target.CONTACT_RECOMMEND_CLOSE) as? ImageView)?.apply {
            setImageDrawable(Symbol(Mark.CLOSE, p.muted, width = p.dp(24)))
            imageTintList = null
            minimumWidth = p.dp(40)
            minimumHeight = p.dp(40)
        }
    }

    private fun outlinedAction(button: TextView) {
        val p = p
        button.backgroundTintList = null
        button.stateListAnimator = null
        with(styles()) { button.paint(OutlinedContactButton(p)) }
        size(button, 14f, medium)
        button.setTextColor(ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(p.muted, p.primary)
        ))
        button.minWidth = p.dp(64)
        button.minHeight = p.dp(40)
    }

    private fun tile(view: View, fill: Int, radius: Int, gap: Int) {
        val p = p
        val previous = view.background as? SectionTile
        if (previous?.palette !== p || previous.fill != fill) with(styles()) {
            view.paint(SectionTile(p, fill, radius, 8, gap))
        }
    }

    private fun rowSurface(view: View, color: Int) {
        val old = view.background as? ContactStateLayer
        if (old?.palette === p && old.fill == color) return
        with(styles()) { view.paint(ContactStateLayer(p, color)) }
    }

    private fun actionSegment(row: View, icon: Mark, first: Boolean) {
        val p = p
        if ((row.background as? ContactActionSegment)?.palette !== p) {
            with(styles()) { row.paint(ContactActionSegment(p, icon, first)) }
        }
        // The stock QQ rows already reserve 16dp before their nested titles.
        // A text-only row needs the entire slot to clear the icon.
        val start = p.dp(if (row is TextView) 64 else 48)
        if (row.paddingStart < start) row.setPaddingRelative(start, row.paddingTop, row.paddingEnd, row.paddingBottom)
        row.minimumHeight = p.dp(48)
    }

    private fun fill(view: View, color: Int) {
        if ((view.background as? ColorDrawable)?.color != color) {
            with(styles()) { view.paint(ColorDrawable(color)) }
        }
    }

    private fun label(view: TextView, sp: Float, color: Int, face: Typeface? = null) {
        size(view, sp, face)
        if (view.textColors.defaultColor != color) view.setTextColor(color)
    }

    private fun size(view: TextView, sp: Float, face: Typeface?) {
        val pixels = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics)
        if (view.textSize != pixels) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (face != null && view.typeface != face) view.typeface = face
    }

    companion object {
        val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val emphasized: Typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false) else medium
    }
}

private class ContactActionSegment(val palette: Palette, icon: Mark, first: Boolean) : InsetDrawable(
    RippleDrawable(ColorStateList.valueOf(palette.press), LayerDrawable(arrayOf(
        GradientDrawable().apply {
            setColor(palette.low)
            val top = palette.dp(if (first) 16 else 4).toFloat()
            val bottom = palette.dp(if (first) 4 else 16).toFloat()
            cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
        },
        Symbol(icon, palette.muted, width = palette.dp(24))
    )).apply {
        setLayerSize(1, palette.dp(24), palette.dp(24))
        setLayerGravity(1, Gravity.START or Gravity.CENTER_VERTICAL)
        setLayerInsetStart(1, palette.dp(12))
    }, null), palette.dp(16), palette.dp(1), palette.dp(16), palette.dp(1)
) {
    override fun getPadding(out: android.graphics.Rect): Boolean {
        out.setEmpty()
        return false
    }
}

private class ContactStateLayer(val palette: Palette, val fill: Int) : RippleDrawable(
    ColorStateList.valueOf(palette.press), ColorDrawable(fill), ColorDrawable(Color.WHITE)
)

private class ContactRecommendationSurface(val palette: Palette) : GradientDrawable() {
    init {
        setColor(palette.low)
        cornerRadius = palette.dp(12).toFloat()
    }
}

private class PinnedContactHeading(val palette: Palette) : RippleDrawable(
    ColorStateList.valueOf(palette.press), ColorDrawable(palette.low), null
)

private class OutlinedContactButton(val palette: Palette) : InsetDrawable(
    RippleDrawable(
        ColorStateList.valueOf(palette.press),
        GradientDrawable().apply {
            cornerRadius = palette.dp(20).toFloat()
            setColor(Color.TRANSPARENT)
            setStroke(palette.dp(1), palette.outline)
        }, null
    ), 0, 0, 0, 0
)
