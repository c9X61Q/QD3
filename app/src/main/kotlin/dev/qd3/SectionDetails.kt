package dev.qd3

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** Explicit roots and native binding points of Guild search and Qzone details. */
internal class SectionDetails(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val guild = Target.PACKAGE + ".guild."
    private val qzone = "com.qzone.reborn."
    private val ui = SectionDetailsStyles(styles)
    private val logged = mutableSetOf<String>()
    private val searchObserved = WeakHashMap<View, Unit>()
    private val int = Integer.TYPE

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    private fun after(method: Executable, apply: (Any, Any?, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { apply(receiver, arg, result) }
            result
        }
    }

    private fun fragmentRoot(type: Class<*>, apply: (View) -> Unit) {
        after(type.getDeclaredMethod("onCreateView", LayoutInflater::class.java,
            ViewGroup::class.java, Bundle::class.java)) { _, _, result -> (result as? View)?.let(apply) }
    }

    private fun searchBar(bar: View) {
        if (bar.findViewById<View>(Target.SEARCH_BG) == null ||
            bar.findViewById<View>(Target.SEARCH_INPUT) == null) return
        SecondaryStyles(styles()).search(bar)
        if (searchObserved.put(bar, Unit) == null) trackSearchFocus(bar) { SecondaryStyles(styles()).search(it) }
    }

    fun installGuildSearch() {
        val quick = loader.loadClass(guild + "quicksearch.GuildQuickSearchFragment")
        fragmentRoot(quick) { root ->
            val wrapper = root.findViewById<View>(Target.GUILD_QUICK_SEARCH_WRAPPER) ?: return@fragmentRoot
            val bar = wrapper.findViewById<View>(Target.GUILD_QUICK_SEARCH_BAR) ?: return@fragmentRoot
            ui.quickSearch(root, wrapper)
            searchBar(bar)
            seen("Guild quick search")
        }
        val full = loader.loadClass(guild + "fullsearch.result.GuildFullSearchResultFragment")
        fun fullSearch(root: View) {
            val bar = root.findViewById<View>(Target.GUILD_FULL_SEARCH_BAR) ?: return
            ui.fullSearch(root)
            searchBar(bar)
            seen("Guild full search")
        }
        fragmentRoot(full, ::fullSearch)
        val view = full.getMethod("getView")
        after(full.getDeclaredMethod("onPostThemeChanged")) { receiver, _, _ ->
            (view.invoke(receiver) as? View)?.let(::fullSearch)
        }
    }

    fun installGuildHistory() {
        val prefix = guild + "quicksearch.resultview.history."
        val type = loader.loadClass(prefix + "GuildQuickSearchHistoryView")
        val callback = loader.loadClass(prefix + "j")
        for (method in listOf(type.getDeclaredMethod("d", callback, String::class.java),
            type.getDeclaredMethod("g", java.lang.Boolean.TYPE))) {
            after(method) { receiver, _, _ ->
                ui.guildHistory(receiver as View)
                seen("Guild search history")
            }
        }
        val adapter = loader.loadClass(prefix + "i")
        after(adapter.getDeclaredMethod("getView", int, View::class.java, ViewGroup::class.java)) { _, _, result ->
            if (result is View) result.findViewById<View>(Target.GUILD_HISTORY_TERM)?.let {
                if (it is TextView) ui.historyTerm(result, it)
            }
        }
    }

    fun installGuildSearchTabs() {
        val base = loader.loadClass("com.tencent.biz.qui.quipagetabbar.QUIPageTabBar")
        val type = loader.loadClass(guild + "fullsearch.result.views.GuildSearchResultPageTabBar")
        val strip = base.getDeclaredField("mTabContainer").apply { isAccessible = true }
        val active = base.getMethod("getCurrentPosition")
        val underline = base.getMethod("setUnderlineColor", ColorStateList::class.java)
        val checked = base.getMethod("setCheckedColor", ColorStateList::class.java)
        val unchecked = base.getMethod("setUncheckedColor", ColorStateList::class.java)
        fun tabs(receiver: Any, index: Int?) {
            if (!type.isInstance(receiver) || (receiver as View).id != Target.GUILD_SEARCH_RESULT_TABS) return
            val stripView = strip.get(receiver) as? ViewGroup ?: return
            val p = styles().p
            underline.invoke(receiver, ColorStateList.valueOf(p.primary))
            checked.invoke(receiver, ColorStateList.valueOf(p.primary))
            unchecked.invoke(receiver, ColorStateList.valueOf(p.muted))
            ui.searchTabs(receiver, stripView, index ?: active.invoke(receiver) as Int)
            receiver.invalidate()
            seen("Guild search result tabs")
        }
        after(base.getDeclaredMethod("notifyDataSetChanged")) { receiver, _, _ -> tabs(receiver, null) }
        after(type.getDeclaredMethod("updateTextColor", int)) { receiver, index, _ -> tabs(receiver, index as? Int) }
    }

    fun installQzoneDetails() {
        for (path in listOf("feedpro.fragment.QzoneFeedProDetailFragment", "feedx.fragment.QZoneFeedXDetailFragment")) {
            val type = loader.loadClass(qzone + path)
            after(type.getDeclaredMethod("onViewCreatedAfterPartInit", View::class.java, Bundle::class.java)) { _, arg, _ ->
                if (arg is View && ui.detail(arg)) seen(if (path.startsWith("feedpro")) "FeedPro detail" else "FeedX detail")
            }
        }
    }

    fun installQzoneSheet() {
        val host = loader.loadClass(Target.PACKAGE + ".widget.qus.QUSHalfScreenImmersiveFloatingView")
        val corner = loader.loadClass(Target.PACKAGE + ".widget.qus.FloatingRoundCorneredLayout")
        val radius = corner.getMethod("setCornerRadius", java.lang.Float.TYPE)
        // The wrapper is created lazily and captures the host radius when it attaches the content.
        after(host.getDeclaredMethod("o", View::class.java)) { _, argument, result ->
            if (argument is View && argument.id == Target.QZONE_COMMENT_SHEET) {
                if (corner.isInstance(result)) radius.invoke(result, styles().p.dp(28).toFloat())
                ui.commentSheet(argument)
                seen("FeedPro comment sheet")
            }
        }
        val blank = loader.loadClass(qzone + "widget.QZoneBlankStateView")
        val empty = loader.loadClass("com.tencent.biz.qui.quiemptystate.QUIEmptyState")
        val getButton = empty.getMethod("getButton")
        for (name in listOf("s0", "t0")) after(blank.getDeclaredMethod(name)) { receiver, _, result ->
            val v = receiver as View
            if (v.id != Target.QZONE_COMMENT_SHEET_EMPTY || result != true) return@after
            // Only restyle the empty-state child QQ just created. Its action and visibility stay intact.
            val title = v.findViewById<View>(Target.CONTACT_EMPTY_TITLE) ?: return@after
            val emptyView = generateSequence(title) { it.parent as? View }.firstOrNull(empty::isInstance) ?: return@after
            ui.commentEmpty(emptyView, getButton.invoke(emptyView) as? TextView)
        }
    }

    fun installQzoneComposer() {
        val panel = loader.loadClass(qzone + "comment.fragment.QZoneCommentPanelFragment")
        val button = loader.loadClass(Target.QUI_BUTTON)
        val mode = button.getDeclaredField("f").apply { isAccessible = true }
        after(panel.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) { _, arg, _ ->
            if (arg !is View) return@after
            val toolbar = arg.findViewById<View>(Target.QZONE_COMMENT_COMPOSER) ?: return@after
            ui.commentComposer(toolbar)
            val send = toolbar.findViewById<View>(Target.QZONE_COMMENT_SEND)
            if (send is TextView && button.isInstance(send)) ui.commentSend(send, mode.getInt(send))
            seen("Qzone native comment composer")
        }
        after(button.getDeclaredMethod("m")) { receiver, _, _ ->
            val send = receiver as TextView
            if (send.id != Target.QZONE_COMMENT_SEND) return@after
            ui.commentSend(send, mode.getInt(send))
        }
    }

    fun installLegacyQzoneComments() {
        val screen = loader.loadClass("com.qzone.detail.ui.activity.QzoneCommentDetailActivity")
        val list = loader.loadClass("com.qzone.widget.QZonePullToRefreshListView")
        val background = list.getMethod("setContentBackground", Drawable::class.java)
        after(screen.getDeclaredMethod("onCreate", Bundle::class.java)) { receiver, _, _ ->
            val root = (receiver as Activity).findViewById<View>(Target.QZONE_LEGACY_COMMENT_ROOT) ?: return@after
            val container = root.findViewById<View>(Target.QZONE_LEGACY_COMMENT_LIST)
            if (list.isInstance(container)) background.invoke(container, ColorDrawable(styles().p.surface))
            ui.legacyComments(root)
            seen("Qzone legacy comments")
        }
    }
}
