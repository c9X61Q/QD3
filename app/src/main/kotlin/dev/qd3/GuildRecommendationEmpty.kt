package dev.qd3

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference
import java.lang.reflect.Executable
import java.util.WeakHashMap

internal fun showEmptyRecommendation(success: Boolean, lastPage: Boolean, noItems: Boolean) =
    success && lastPage && noItems

/** Reuses the existing footer holder when QQ hides both of its native footer views. */
internal class GuildRecommendationEmpty(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    private class State {
        var completedEmpty = false
        var footer: WeakReference<FrameLayout>? = null
    }

    private val states = WeakHashMap<View, State>()

    fun install() {
        val prefix = "com.tencent.biz.richframework.part.block."
        val host = loader.loadClass(prefix + "BlockContainer")
        val merger = loader.loadClass(prefix + "BlockMerger")
        val blockOfMerger = merger.getMethod("getBlockContainer")
        val mergerOfBlock = host.getMethod("getBlockMerger")
        val itemCount = merger.getMethod("getCount")
        val adapter = loader.loadClass(prefix + "base.PullLoadMoreAdapter")
        val holder = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder")
        val itemView = holder.getField("itemView")
        val detail = Target.PACKAGE + ".guild.discovery.guildblockdetail."
        val content = loader.loadClass(detail + "newrecommend.GuildRecommendContent")
        val blockOfContent = content.getMethod("getBlockContainer")
        val observer = loader.loadClass(content.name + "\$onInitView\$2")
        val receiverField = observer.getDeclaredField("this\$0").apply { isAccessible = true }
        val response = loader.loadClass(detail + "GuildRecommendDetailViewModel\$b")
        val serverPayload = response.getMethod("c")
        val endOfResults = serverPayload.returnType.getMethod("getIsEnd")
        val mergedItems = response.getMethod("d")
        val resultStatus = response.getMethod("e")
        val succeeded = resultStatus.returnType.getMethod("c")
        val fragment = loader.loadClass(detail + "newrecommend.GuildNewRecommendFragment")
        val shell = loader.loadClass(Target.PACKAGE + ".guild.base.QQGuildCustomTitleBarFragment").getField("G")
        val status = loader.loadClass(Target.PACKAGE + ".guild.discovery.widget.GDiscoveryStatusView")

        fun owned(view: Any?): View? {
            val block = view as? View ?: return null
            val pane = block.parent as? FrameLayout ?: return null
            val statusView = pane.findViewById<View>(Target.GUILD_RECOMMEND_STATUS)
            if (!host.isInstance(block) || block.id != Target.GUILD_RECOMMEND_CONTENT ||
                (pane.parent as? View)?.id != Target.GUILD_RECOMMEND_SPLIT ||
                statusView?.parent !== pane || !status.isInstance(statusView)) return null
            return block
        }

        fun update(block: View, state: State) {
            val footer = state.footer?.get() ?: return
            val actualMerger = if (state.completedEmpty) mergerOfBlock.invoke(block) else null
            // getCount omits the refresh and progress rows. The native diff may still be applying.
            val empty = state.completedEmpty && merger.isInstance(actualMerger) &&
                itemCount.invoke(actualMerger) == 0
            val resources = footer.resources
            GuildRecommendationEmptyStyles(styles()).show(footer,
                if (empty) resources.getText(Target.GUILD_RECOMMEND_EMPTY_TITLE) else null,
                if (empty) resources.getText(Target.GUILD_RECOMMEND_REFRESH_HINT) else null)
        }

        fun clear(block: View?) {
            block ?: return
            val state = states[block] ?: return
            state.completedEmpty = false
            update(block, state)
        }

        after(observer.getDeclaredMethod("invoke", response)) { receiver, value ->
            val block = owned(blockOfContent.invoke(receiverField.get(receiver))) ?: return@after
            if (value == null) return@after
            val items = mergedItems.invoke(value) as? List<*> ?: return@after
            val accepted = succeeded.invoke(resultStatus.invoke(value)) == true
            val last = accepted && endOfResults.invoke(serverPayload.invoke(value)) == true
            val state = states.getOrPut(block, ::State)
            state.completedEmpty = showEmptyRecommendation(accepted, last, items.isEmpty())
            update(block, state)
        }
        after(adapter.getDeclaredMethod("onBindProgressViewHolder", holder, Integer.TYPE)) { receiver, arg ->
            if (arg == null || !merger.isInstance(receiver)) return@after
            val block = owned(blockOfMerger.invoke(receiver)) ?: return@after
            val row = itemView.get(arg) as? FrameLayout ?: return@after
            val state = states.getOrPut(block, ::State)
            state.footer = WeakReference(row)
            update(block, state)
        }
        after(merger.getDeclaredMethod("onRefresh")) { receiver, _ ->
            clear(owned(blockOfMerger.invoke(receiver)))
        }
        after(content.getDeclaredMethod("handleBroadcastMessage", String::class.java, Any::class.java)) { receiver, event ->
            if (event == "SELECT_POSITION") clear(owned(blockOfContent.invoke(receiver)))
        }
        after(status.getDeclaredMethod("d", status, java.lang.Boolean.TYPE, String::class.java,
            java.lang.Boolean.TYPE, Integer.TYPE, Any::class.java)) { _, stateView ->
            val view = stateView as? View ?: return@after
            if (view.id != Target.GUILD_RECOMMEND_STATUS || view.visibility != View.VISIBLE) return@after
            val pane = view.parent as? FrameLayout ?: return@after
            clear(owned(pane.findViewById<View>(Target.GUILD_RECOMMEND_CONTENT)))
        }
        after(fragment.getDeclaredMethod("onPostThemeChanged")) { receiver, _ ->
            val root = shell.get(receiver) as? View ?: return@after
            val block = owned(root.findViewById<View>(Target.GUILD_RECOMMEND_CONTENT)) ?: return@after
            states[block]?.let { update(block, it) }
        }
    }

    private fun after(method: Executable, apply: (Any, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { apply(receiver, arg) }
            result
        }
    }
}

internal class GuildRecommendationEmptyStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun show(row: FrameLayout, title: CharSequence?, hint: CharSequence?): Boolean {
        val progress = row.findViewById<View>(Target.GUILD_RECOMMEND_PROGRESS_BODY)
        val end = row.findViewById<View>(Target.GUILD_RECOMMEND_PROGRESS_END)
        if (progress?.parent !== row || end?.parent !== row) return false
        val current = (0 until row.childCount).firstNotNullOfOrNull { row.getChildAt(it) as? EmptyPanel }
        // The host owns the loading, failure caption, and nonempty terminal branches.
        if (title == null || progress.visibility != View.GONE || end.visibility != View.GONE) {
            current?.let(row::removeView)
            return false
        }
        val panel = current ?: EmptyPanel(row.context).also {
            row.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                marginStart = p.dp(12)
                marginEnd = p.dp(12)
                topMargin = p.dp(16)
                bottomMargin = p.dp(12)
            })
        }
        if (panel.palette !== p) {
            panel.palette = p
            panel.background = styles.shape(p.container, 28)
            panel.setPaddingRelative(p.dp(16), p.dp(24), p.dp(16), p.dp(24))
            val iconParams = panel.icon.layoutParams as LinearLayout.LayoutParams
            iconParams.width = p.dp(40)
            iconParams.height = p.dp(40)
            iconParams.bottomMargin = p.dp(12)
            panel.icon.layoutParams = iconParams
            panel.icon.background = styles.shape(p.secondaryContainer, 999)
            panel.icon.setImageDrawable(Symbol(Mark.EXPLORE, p.onSecondaryContainer, width = p.dp(24)))
            val hintParams = panel.hint.layoutParams as LinearLayout.LayoutParams
            hintParams.topMargin = p.dp(4)
            panel.hint.layoutParams = hintParams
            text(panel.title, 16f, 24f, p.text, true)
            text(panel.hint, 14f, 20f, p.muted, false)
        }
        if (panel.title.text != title) panel.title.text = title
        if (panel.hint.text != hint) panel.hint.text = hint
        panel.hint.visibility = if (hint.isNullOrBlank()) View.GONE else View.VISIBLE
        return true
    }

    private fun text(view: TextView, size: Float, line: Float, color: Int, medium: Boolean) {
        view.textSize = size
        view.typeface = if (medium) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.DEFAULT
        view.setTextColor(color)
        val linePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, line, view.resources.displayMetrics).toInt()
        if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(linePx)
        else view.setLineSpacing(linePx - view.paint.getFontMetricsInt(null).toFloat(), 1f)
    }

    private class EmptyPanel(context: Context) : LinearLayout(context) {
        var palette: Palette? = null
        val icon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val title = TextView(context).apply {
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        val hint = TextView(context).apply { gravity = Gravity.CENTER }

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(icon, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            addView(title, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(hint, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }
}
