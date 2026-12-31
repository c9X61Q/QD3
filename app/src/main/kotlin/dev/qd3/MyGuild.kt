package dev.qd3

import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.util.WeakHashMap

/** QQ 17600 discovery. Only lists belonging to the MyGuildFragment layout are registered. */
internal class MyGuild(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val lists = WeakHashMap<View, Unit>()
    private val skeletons = WeakHashMap<ImageView, Palette?>()
    private val rows = WeakHashMap<View, Boolean>()
    private val panels = WeakHashMap<View, Boolean>()
    private val retries = WeakHashMap<TextView, Unit>()
    private val footers = WeakHashMap<View, Unit>()
    private val recommendations = WeakHashMap<View, Unit>()
    private val recommendationActions = WeakHashMap<TextView, Unit>()
    private val roundedCovers = WeakHashMap<ImageView, Int>()
    private var logged = false
    private var standaloneBar: ((Any) -> Unit)? = null

    private val fragment get() = loader.loadClass("$MY_GUILD.MyGuildFragment")
    private val holder get() = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder")
    private val itemView get() = holder.getField("itemView")

    fun installPage() {
        val type = fragment
        val binding = type.getMethod("Xf")
        val rootView = binding.returnType.getMethod("getRoot")
        val scanning = loader.loadClass(Target.PACKAGE + ".guild.component.animator.ScanningLightView")
        val pair = arrayOf(Integer.TYPE, Integer.TYPE)
        val baseColor = scanning.getMethod("setSkeletonColor", *pair)
        val lightColor = scanning.getMethod("setLightColor", *pair)

        fun apply(scan: ImageView) {
            val current = styles()
            if (skeletons[scan] !== current.p) {
                baseColor.invoke(scan, current.p.high, current.p.high)
                val light = mix(current.p.high, current.p.text, .14f)
                lightColor.invoke(scan, light, light)
                skeletons[scan] = current.p
            }
            MyGuildStyles(current).skeleton(scan)
        }

        bridge.after(type.getDeclaredMethod("doOnCreateView",
            LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)) { receiver, _, old ->
            attempt {
                val content = binding.invoke(receiver)?.let { rootView.invoke(it) as? View }
                val list = content?.findViewById<View>(Target.MY_GUILD_LIST)
                val scan = content?.findViewById<View>(Target.MY_GUILD_LOADING) as? ImageView
                if (list != null && scan != null && scanning.isInstance(scan)) {
                    lists[list] = Unit
                    skeletons[scan] = null
                    content.setBackgroundColor(styles().p.surface)
                    if (scan.visibility == View.VISIBLE) apply(scan)
                    if (!logged) {
                        logged = true
                        Log.i("QD3", "My Guild states attached")
                    }
                }
                standaloneBar?.invoke(receiver)
            }
            old
        }
        bridge.after(scanning.getDeclaredMethod("onVisibilityAggregated", java.lang.Boolean.TYPE)) { view, visible, old ->
            if (visible == true && view is ImageView && skeletons.containsKey(view)) attempt { apply(view) }
            old
        }
        bridge.after(scanning.getDeclaredMethod("onThemeChanged")) { view, _, old ->
            if (view is ImageView && skeletons.containsKey(view)) attempt { apply(view) }
            old
        }
    }

    fun installStandaloneChrome() {
        val type = fragment
        val arguments = type.getMethod("getArguments")
        val titleBar = type.getMethod("getTitleBarView")
        val nav = loader.loadClass(Target.PACKAGE + ".guild.widget.GuildDefaultThemeNavBarCommon")
        val titleLabel = nav.getMethod("e")
        val refreshHeader = type.getDeclaredMethod("gg", Boolean::class.javaPrimitiveType)
        val theme = type.getDeclaredMethod("Gf")
        val paint: (Any) -> Unit = { instance ->
            attempt {
                val args = arguments.invoke(instance) as? Bundle
                if (args?.getBoolean("inGuildTab") != true && args?.getBoolean("hide_title") != true) {
                    val bar = titleBar.invoke(instance) as? View
                    if (nav.isInstance(bar)) {
                        val active = bar ?: return@attempt
                        MyGuildStyles(styles()).standaloneBar(
                            active, titleLabel.invoke(active) as? TextView,
                            active.findViewById(Target.MY_GUILD_STANDALONE_BACK),
                            active.findViewById(Target.MY_GUILD_STANDALONE_CREATE)
                        )
                    }
                }
            }
        }
        val update: After = { instance, _, result ->
            paint(instance)
            result
        }
        for (method in listOf(theme, refreshHeader)) bridge.after(method, callback = update)
        standaloneBar = paint
    }

    fun installEmpty() = installState("MyGuildEmptyDelegate", false)

    fun installOffline() = installState("MyGuildNoNetworkDelegate", true)

    private fun installState(className: String, offline: Boolean) {
        val delegate = loader.loadClass("$MY_GUILD.$className")
        val field = itemView
        fun apply(row: View) {
            val retry = MyGuildStyles(styles()).state(row, offline)
            if (retry != null) retries[retry] = Unit
            (row.findViewById<View>(Target.MY_GUILD_STATE_IMAGE)?.parent as? View)?.let { body ->
                (body.parent as? View)?.let { panels[it] = offline }
            }
        }

        bridge.after(delegate.getDeclaredMethod("c", ViewGroup::class.java)) { _, parent, result ->
            if (parent is View && lists.containsKey(parent) && result != null) attempt {
                (field.get(result) as? View)?.let { rows[it] = offline }
            }
            result
        }
        bridge.after(delegate.getDeclaredMethod("h", Any::class.java, holder, List::class.java), 1) { _, arg, old ->
            if (arg != null) attempt {
                val row = field.get(arg) as? View
                if (row != null && rows[row] == offline) apply(row)
            }
            old
        }
    }

    fun installStateTheme() {
        val button = loader.loadClass("com.tencent.biz.qui.quibutton.QUIButton")
        for (name in arrayOf("com.tencent.biz.qui.quiemptystate.QUIEmptyState",
            Target.PACKAGE + ".guild.component.GuildQUIEmptyState")) {
            val host = loader.loadClass(name)
            bridge.after(host.getDeclaredMethod("onThemeChanged")) { view, _, old ->
                if (view is View) panels[view]?.let { offline ->
                    val row = view.parent as? View
                    if (row != null && rows[row] == offline) attempt {
                        MyGuildStyles(styles()).state(row, offline)?.let { retries[it] = Unit }
                    }
                }
                old
            }
        }
        // QUI writes a new background here for its pressed/default/disabled and skin transitions.
        bridge.after(button.getDeclaredMethod("m")) { view, _, old ->
            if (view is TextView) attempt {
                when {
                    retries.containsKey(view) -> MyGuildStyles(styles()).retry(view)
                    recommendationActions.containsKey(view) -> styleRecommendationAction(view)
                }
            }
            old
        }
    }

    fun installRecommendationHeader() {
        installRecommendationBinding("MyGuildRecommendTitleDelegate") { row ->
            MyGuildRecommendationStyles(styles()).header(row)
        }
    }

    fun installRecommendationItem() {
        val coverType = loader.loadClass(Target.PACKAGE + ".guild.component.RoundImageView")
        val radius = coverType.getMethod("setRadius", Integer.TYPE)
        installRecommendationBinding("MyGuildRecommendItemDelegate") { row ->
            val current = styles()
            MyGuildRecommendationStyles(current).item(row)?.let { (cover, action) ->
                val px = current.p.dp(12)
                if (roundedCovers[cover] != px && coverType.isInstance(cover)) {
                    radius.invoke(cover, px)
                    roundedCovers[cover] = px
                }
                recommendationActions[action] = Unit
                styleRecommendationAction(action)
            }
        }
    }

    fun installRecommendationActionUpdates() {
        val delegate = loader.loadClass("$MY_GUILD.MyGuildRecommendItemDelegate")
        val button = loader.loadClass("com.tencent.biz.qui.quibutton.QUIButton")
        bridge.after(delegate.getDeclaredMethod("p", java.lang.Boolean.TYPE, button), 1) { _, arg, old ->
            if (arg is TextView && recommendationActions.containsKey(arg)) attempt { styleRecommendationAction(arg) }
            old
        }
    }

    private fun styleRecommendationAction(view: TextView) {
        val join = TextUtils.equals(view.text, view.resources.getText(Target.MY_GUILD_JOIN_LABEL))
        MyGuildRecommendationStyles(styles()).action(view, join)
    }

    private fun installRecommendationBinding(className: String, apply: (FrameLayout) -> Unit) {
        val delegate = loader.loadClass("$MY_GUILD.$className")
        val field = itemView
        bridge.after(delegate.getDeclaredMethod("c", ViewGroup::class.java)) { _, parent, result ->
            if (parent is View && lists.containsKey(parent) && result != null) attempt {
                (field.get(result) as? FrameLayout)?.let { recommendations[it] = Unit }
            }
            result
        }
        bridge.after(delegate.getDeclaredMethod("i", Any::class.java, holder, List::class.java, Integer.TYPE), 1) { _, arg, old ->
            if (arg != null) attempt {
                val row = field.get(arg) as? FrameLayout
                if (row != null && recommendations.containsKey(row)) apply(row)
            }
            old
        }
    }

    fun installFooter() {
        val adapter = loader.loadClass(Target.PACKAGE + ".guild.discoveryv2.content.base.h")
        val field = itemView
        bridge.after(adapter.getDeclaredMethod("onCreateViewHolder", ViewGroup::class.java, Integer.TYPE)) { _, parent, result ->
            if (parent is View && lists.containsKey(parent) && result != null) attempt {
                (field.get(result) as? View)?.let { footers[it] = Unit }
            }
            result
        }
        bridge.after(adapter.getDeclaredMethod("onBindViewHolder", holder, Integer.TYPE)) { _, arg, old ->
            if (arg != null) attempt {
                val row = field.get(arg) as? View
                if (row != null && footers.containsKey(row)) MyGuildStyles(styles()).footer(row)
            }
            old
        }
    }

    private companion object {
        const val MY_GUILD = Target.PACKAGE + ".guild.discoveryv2.myguild"
    }
}
