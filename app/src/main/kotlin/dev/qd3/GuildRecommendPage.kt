package dev.qd3

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** Bind to the standalone recommendation Fragment and its own adapters in QQ 17600. */
internal class GuildRecommendPage(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    private val observedPages = WeakHashMap<View, Unit>()
    private val searchEntries = WeakHashMap<View, Unit>()
    private val searchAdapters = WeakHashMap<Any, Unit>()
    private val categoryRows = WeakHashMap<View, Unit>()
    private val logged = mutableSetOf<String>()
    private val holder get() = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder")

    fun installPage() {
        val fragment = loader.loadClass(PREFIX + "GuildNewRecommendFragment")
        val base = loader.loadClass(Target.PACKAGE + ".guild.base.QQGuildCustomTitleBarFragment")
        val hostRoot = base.getField("G")
        val contentRoot = base.getDeclaredField("H").apply { isAccessible = true }
        val entryType = loader.loadClass(Target.PACKAGE + ".guild.discovery.search.GuildSearchEntryView")
        val controller = entryType.getDeclaredField("f").apply { isAccessible = true }
        val adapter = controller.type.getDeclaredField("e").apply { isAccessible = true }
        val constraint = RecommendPaneConstraints(loader)

        val onLayout = View.OnLayoutChangeListener { view, l, _, r, _, oldL, _, oldR, _ ->
            if (r - l != oldR - oldL) attempt {
                GuildRecommendStyles(styles()).categoryWidth(view)
            }
        }

        fun page(receiver: Any) {
            val shell = hostRoot.get(receiver) as? View ?: return
            val content = contentRoot.get(receiver) as? View ?: return
            val entry = content.findViewById<View>(Target.GUILD_RECOMMEND_SEARCH) ?: return
            val pane = content.findViewById<View>(Target.GUILD_RECOMMEND_SPLIT) ?: return
            if (entry.parent !== content || pane.parent !== content || !entryType.isInstance(entry)) return
            searchEntries[entry] = Unit
            adapter.get(controller.get(entry))?.let { searchAdapters[it] = Unit }
            val ui = GuildRecommendStyles(styles())
            ui.shell(shell, content)
            val searchHeight = ui.search(entry)
            constraint.position(pane, entry.id, ui.p.dp(8))
            ui.categoryWidth(content)
            if (observedPages.put(content, Unit) == null) content.addOnLayoutChangeListener(onLayout)
            if (searchHeight > 0) seen("Guild recommendation page")
        }
        after(fragment.getDeclaredMethod("doOnCreateView", LayoutInflater::class.java,
            ViewGroup::class.java, Bundle::class.java)) { receiver, _ -> page(receiver) }
        after(fragment.getDeclaredMethod("onPostThemeChanged")) { receiver, _ -> page(receiver) }
        for (name in listOf("f", "onThemeChanged")) {
            after(entryType.getDeclaredMethod(name)) { receiver, _ ->
                if (receiver is View && searchEntries.containsKey(receiver))
                    GuildRecommendStyles(styles()).search(receiver)
            }
        }
    }

    fun installSearchHints() {
        val type = loader.loadClass(Target.PACKAGE + ".guild.discover.input.a\$b")
        val itemView = holder.getField("itemView")
        after(type.getDeclaredMethod("onBindViewHolder", holder, Integer.TYPE)) { receiver, arg ->
            if (arg != null && searchAdapters.containsKey(receiver)) {
                (itemView.get(arg) as? View)?.let { GuildRecommendStyles(styles()).searchHint(it) }
            }
        }
    }

    fun installCategories() {
        val itemView = holder.getField("itemView")
        val type = loader.loadClass(PREFIX + "GuildRecommendListPart")
        val categoryAdapter = loader.loadClass(type.name + "\$CategoryItemAdapter")
        val decoration = type.getDeclaredField("h").apply { isAccessible = true }
        val listGetter = type.getDeclaredMethod("fa").apply { isAccessible = true }
        val remove = listGetter.returnType.getMethod("removeItemDecoration",
            loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ItemDecoration"))
        after(type.getDeclaredMethod("onInitView", View::class.java)) { receiver, _ ->
            val list = listGetter.invoke(receiver) as? View ?: return@after
            if (list.id != Target.GUILD_RECOMMEND_CATEGORIES) return@after
            // The native decoration only paints opaque backgrounds and corner joins.
            // Its removal preserves the original LayoutManager, ordering and scroll state.
            remove.invoke(list, decoration.get(receiver))
            SecondaryStyles(styles()).surface(list, styles().p.low)
        }

        after(categoryAdapter.getDeclaredMethod("onBindViewHolder", holder, Integer.TYPE)) { _, arg ->
            if (arg == null) return@after
            val row = itemView.get(arg) as? View ?: return@after
            if (GuildRecommendStyles(styles()).category(row)) {
                categoryRows[row] = Unit
                seen("Guild recommendation category rows")
            }
        }
        val touch = loader.loadClass(PREFIX + "r")
        after(touch.getDeclaredMethod("onTouch", View::class.java, MotionEvent::class.java)) { _, arg ->
            if (arg is View && categoryRows.containsKey(arg))
                GuildRecommendStyles(styles()).categoryInk(arg)
        }
    }

    private fun seen(label: String) { if (logged.add(label)) Log.i("QD3", "$label styled") }

    private fun after(method: Executable, action: (Any, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { action(receiver, arg) }
            result
        }
    }

    private companion object {
        const val PREFIX = Target.PACKAGE + ".guild.discovery.guildblockdetail.newrecommend."
    }
}

/** Give the existing constraint pane the space between the search bar and the screen bottom. */
internal class RecommendPaneConstraints(loader: ClassLoader) {
    private val lp = loader.loadClass("androidx.constraintlayout.widget.ConstraintLayout\$LayoutParams")
    private val topToTop = lp.getField("topToTop")
    private val topToBottom = lp.getField("topToBottom")
    private val bottomToTop = lp.getField("bottomToTop")
    private val bottomToBottom = lp.getField("bottomToBottom")

    fun position(pane: View, searchId: Int, gap: Int): Boolean {
        val params = pane.layoutParams as? ViewGroup.MarginLayoutParams ?: return false
        if (!lp.isInstance(params)) return false
        if (params.height != 0 || params.topMargin != gap ||
            topToTop.getInt(params) != -1 || topToBottom.getInt(params) != searchId ||
            bottomToTop.getInt(params) != -1 || bottomToBottom.getInt(params) != 0) {
            params.height = 0
            params.topMargin = gap
            topToTop.setInt(params, -1)
            topToBottom.setInt(params, searchId)
            bottomToTop.setInt(params, -1)
            bottomToBottom.setInt(params, 0)
            pane.layoutParams = params
        }
        return true
    }
}
