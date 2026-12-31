package dev.qd3

import android.text.TextUtils
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** The e4t card uses a different delegate and image view from the embedded My Guild list. */
internal class GuildRecommendCards(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    private val rows = WeakHashMap<ViewGroup, Unit>()
    private val actions = WeakHashMap<TextView, Boolean>()
    private var logged = false

    fun installCards() {
        val holder = loader.loadClass(PREFIX + "GuildRecommendGuildNewCardDelegate\$MyViewHolder")
        val baseHolder = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder")
        val itemView = baseHolder.getField("itemView")
        val item = loader.loadClass(GUILD + "discovery.avblockdetail.model.GuildRecommendCardItem")
        val coverType = loader.loadClass(GUILD + "discovery.widget.RoundImageView")
        val radius = coverType.getMethod("setRadius", java.lang.Float.TYPE)
        val radiusValue = coverType.getMethod("a")
        val actionType = loader.loadClass("com.tencent.biz.qui.quibutton.QUIButton")
        val constraints = GuildCardConstraints(loader)
        val fragment = loader.loadClass(PREFIX + "GuildNewRecommendFragment")
        val hostRoot = loader.loadClass(GUILD + "base.QQGuildCustomTitleBarFragment").getField("G")

        fun restyle(row: ViewGroup, joined: Boolean? = null) {
            val current = styles()
            val ui = GuildRecommendCardStyles(current, constraints)
            val card = ui.card(row) ?: return
            if (coverType.isInstance(card.cover)) {
                val dp = current.p.dp(12).toFloat()
                if (radiusValue.invoke(card.cover) != dp) {
                    radius.invoke(card.cover, dp)
                    card.cover.invalidateOutline()
                }
            }
            val member = joined ?: TextUtils.equals(card.action.text,
                card.action.resources.getText(Target.GUILD_RECOMMEND_GO_LABEL))
            actions[card.action] = member
            ui.action(card.action, member)
            rows[row] = Unit
            if (!logged) {
                logged = true
                Log.i("QD3", "Guild recommendation channel cards styled")
            }
        }

        after(holder.getDeclaredMethod("q", item)) { receiver, _ ->
            (itemView.get(receiver) as? ViewGroup)?.let { restyle(it) }
        }
        after(holder.getDeclaredMethod("t", java.lang.Boolean.TYPE)) { receiver, needsJoin ->
            val row = itemView.get(receiver) as? ViewGroup ?: return@after
            val action = row.findViewById<View>(Target.GUILD_RECOMMEND_CARD_ACTION) as? TextView ?: return@after
            if (actions.containsKey(action) && needsJoin is Boolean) {
                actions[action] = !needsJoin
                GuildRecommendCardStyles(styles(), constraints).action(action, !needsJoin)
            }
        }
        after(actionType.getDeclaredMethod("m")) { receiver, _ ->
            if (receiver is TextView) actions[receiver]?.let {
                GuildRecommendCardStyles(styles(), constraints).action(receiver, it)
            }
        }
        after(fragment.getDeclaredMethod("onPostThemeChanged")) { receiver, _ ->
            val root = hostRoot.get(receiver) as? View ?: return@after
            for (row in rows.keys.toList()) if (isBelow(row, root)) restyle(row)
        }
    }

    fun installList() {
        val content = loader.loadClass(PREFIX + "GuildRecommendContent")
        val host = loader.loadClass("com.tencent.biz.richframework.part.block.BlockContainer")
        val list = host.getMethod("getRecyclerView")
        val type = loader.loadClass("androidx.recyclerview.widget.RecyclerView")
        val decorationType = loader.loadClass(type.name + "\$ItemDecoration")
        val nativeDivider = loader.loadClass(content.name + "\$b")
        val count = type.getMethod("getItemDecorationCount")
        val decoration = type.getMethod("getItemDecorationAt", Integer.TYPE)
        val remove = type.getMethod("removeItemDecoration", decorationType)
        after(content.getDeclaredMethod("onInitView", View::class.java)) { _, arg ->
            val block = (arg as? View)?.findViewById<View>(Target.GUILD_RECOMMEND_CONTENT) ?: return@after
            if (!host.isInstance(block)) return@after
            val recycler = list.invoke(block) as? View ?: return@after
            val number = count.invoke(recycler) as Int
            // Keep the BlockMerger's decorator, which also owns the paging ornaments.
            for (index in (number - 1) downTo 0) {
                val candidate = decoration.invoke(recycler, index)
                if (nativeDivider.isInstance(candidate)) remove.invoke(recycler, candidate)
            }
        }
    }

    fun installBannerCards() {
        val delegate = loader.loadClass(GUILD + "discovery.guildblockdetail.delegates.GuildRecommendGuildCardDelegate")
        val holder = loader.loadClass(delegate.name + "\$RecommendGuildViewHolder")
        val appearance = loader.loadClass(delegate.name + "\$Styles")
        val item = loader.loadClass(GUILD + "discovery.avblockdetail.model.GuildRecommendCardItem")
        val shadow = loader.loadClass(GUILD + "widget.shadow.GuildShadowLayout")
        val shadowSize = shadow.getMethod("setShadowLayoutAttrs", Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType, Float::class.javaPrimitiveType)
        val itemView = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder").getField("itemView")
        val layout = GuildBannerLayout()
        val constraints = GuildCardConstraints(loader)
        val status = loader.loadClass(GUILD + "main.topchannel.widget.ChannelStatusView")
        val statusContainer = status.getMethod("c")
        val statusLabel = status.getMethod("d")
        val attachedRows = WeakHashMap<ViewGroup, Unit>()
        var seen = false

        fun restyle(root: ViewGroup, member: Boolean? = null) {
            if (root.id != Target.GUILD_BANNER_ROW || !shadow.isInstance(root)) return
            val style = styles()
            val typography = GuildRecommendCardStyles(style, constraints)
            val action = layout.bind(root, style, typography) { view ->
                if (status.isInstance(view))
                    (statusContainer.invoke(view) as View) to (statusLabel.invoke(view) as TextView)
                else null
            } ?: return
            if (member != null) actions[action] = member
            val currentMember = actions[action]
                ?: TextUtils.equals(action.text, action.resources.getText(Target.GUILD_RECOMMEND_GO_LABEL))
            actions[action] = currentMember
            typography.action(action, currentMember)
            shadowSize.invoke(root, 0f, 0f, 0f)
            attachedRows[root] = Unit
            if (!seen) {
                seen = true
                Log.i("QD3", "Guild recommendation banner cards styled")
            }
        }
        fun render(owner: Any, member: Boolean? = null) {
            (itemView.get(owner) as? ViewGroup)?.let { restyle(it, member) }
        }

        // The first argument identifies the same holder after the asynchronous name/tag fit.
        after(holder.getDeclaredMethod("w", holder, item, appearance, Float::class.javaPrimitiveType,
            Integer.TYPE, Any::class.java)) { _, owner ->
            if (owner != null) render(owner)
        }
        after(holder.getDeclaredMethod("u", holder, Integer.TYPE, List::class.java, String::class.java,
            Integer.TYPE, appearance)) { _, owner ->
            if (owner != null) render(owner)
        }
        bridge.after(holder.getDeclaredMethod("x", item, Boolean::class.javaPrimitiveType, appearance), 1) { owner, member, result ->
            attempt { render(owner, member as? Boolean) }
            result
        }
        val fragment = loader.loadClass(PREFIX + "GuildNewRecommendFragment")
        val hostRoot = loader.loadClass(GUILD + "base.QQGuildCustomTitleBarFragment").getField("G")
        after(fragment.getDeclaredMethod("onPostThemeChanged")) { receiver, _ ->
            val root = hostRoot.get(receiver) as? View ?: return@after
            for (row in attachedRows.keys.toList()) if (isBelow(row, root)) restyle(row)
        }
    }

    private fun isBelow(child: View, root: View): Boolean {
        var parent = child.parent as? View
        while (parent != null) {
            if (parent === root) return true
            parent = parent.parent as? View
        }
        return false
    }

    private fun after(method: Executable, apply: (Any, Any?) -> Unit) {
        bridge.after(method) { receiver, argument, result ->
            attempt { apply(receiver, argument) }
            result
        }
    }

    private companion object {
        const val GUILD = Target.PACKAGE + ".guild."
        const val PREFIX = GUILD + "discovery.guildblockdetail.newrecommend."
    }
}
