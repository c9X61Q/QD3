package dev.qd3

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** Keeps the standalone recommendation page's network and visibility state with QQ. */
internal class GuildRecommendStatus(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    private val roots = WeakHashMap<View, Unit>()

    fun install() {
        val guild = Target.PACKAGE + ".guild."
        val part = loader.loadClass(guild + "discovery.guildblockdetail.newrecommend.GuildRecommendDetailLoadingPart")
        val state = loader.loadClass(guild + "discovery.widget.GDiscoveryStatusView")
        val scanning = loader.loadClass(guild + "component.animator.ScanningLightView")
        val empty = loader.loadClass("com.tencent.biz.qui.quiemptystate.QUIEmptyState")
        val button = loader.loadClass("com.tencent.biz.qui.quibutton.QUIButton")
        val buttonGetter = empty.getMethod("getButton")
        val colors = arrayOf(Integer.TYPE, Integer.TYPE)
        val baseColor = scanning.getMethod("setSkeletonColor", *colors)
        val lightColor = scanning.getMethod("setLightColor", *colors)

        fun scan(view: ImageView, applyColors: Boolean) {
            if (view.visibility != View.VISIBLE || view.drawable == null) return
            val current = styles()
            if (applyColors) {
                baseColor.invoke(view, current.p.high, current.p.high)
                val light = mix(current.p.high, current.p.text, .16f)
                lightColor.invoke(view, light, light)
            }
            GuildRecommendStatusStyles(current).skeleton(view)
        }

        fun panel(list: ViewGroup): View? = list.findViewById<ViewGroup>(Target.GUILD_RECOMMEND_FAILURE)
            ?.getChildAt(0)?.takeIf(empty::isInstance)

        fun apply(root: ViewGroup) {
            if (!roots.containsKey(root) || root.visibility != View.VISIBLE) return
            val current = styles()
            SecondaryStyles(current).surface(root)
            panel(root)?.let {
                GuildRecommendStatusStyles(current).failure(it, buttonGetter.invoke(it) as? TextView)
            }
            val image = root.findViewById<View>(Target.GUILD_RECOMMEND_SKELETON)
            if (image is ImageView && scanning.isInstance(image)) scan(image, applyColors = true)
        }

        after(part.getDeclaredMethod("onInitView", View::class.java)) { _, arg ->
            val root = (arg as? View)?.findViewById<ViewGroup>(Target.GUILD_RECOMMEND_STATUS) ?: return@after
            val column = root.parent as? ViewGroup ?: return@after
            val pane = column.parent as? View ?: return@after
            if (pane.id != Target.GUILD_RECOMMEND_SPLIT ||
                column.findViewById<View>(Target.GUILD_RECOMMEND_CONTENT)?.parent !== column ||
                !state.isInstance(root)) return@after
            roots[root] = Unit
            apply(root)
        }
        // d is a static Kotlin default-argument bridge. Its first argument owns the views.
        val show = state.getDeclaredMethod("d", state, java.lang.Boolean.TYPE, String::class.java,
            java.lang.Boolean.TYPE, Integer.TYPE, Any::class.java)
        check(show.staticReceiver() === state)
        after(show) { _, arg -> if (arg is ViewGroup) apply(arg) }
        after(state.getDeclaredMethod("c")) { receiver, _ -> if (receiver is ViewGroup) apply(receiver) }
        after(scanning.getDeclaredMethod("onVisibilityAggregated", java.lang.Boolean.TYPE)) { receiver, visible ->
            if (visible == true && receiver is ImageView && inScope(receiver, Target.GUILD_RECOMMEND_SKELETON)) {
                // The host has restored the image resource. Use its scan lifecycle and shader.
                scan(receiver, applyColors = false)
            }
        }
        after(button.getDeclaredMethod("m")) { receiver, _ ->
            if (receiver is TextView && (receiver.id == Target.MY_GUILD_RETRY ||
                    receiver.id == Target.QUI_EMPTY_RETRY_MEDIUM)) {
                ancestor(receiver, Target.GUILD_RECOMMEND_FAILURE)?.let { container ->
                    val child = (container as? ViewGroup)?.getChildAt(0)
                    if (child != null && empty.isInstance(child) && buttonGetter.invoke(child) === receiver &&
                        inScope(container, Target.GUILD_RECOMMEND_FAILURE)) {
                        GuildRecommendStatusStyles(styles()).retry(receiver)
                    }
                }
            }
        }
    }

    private fun inScope(view: View, id: Int): Boolean =
        view.id == id && ancestor(view, Target.GUILD_RECOMMEND_STATUS)?.let(roots::containsKey) == true

    private fun ancestor(view: View, id: Int): View? {
        var parent = view.parent as? View
        while (parent != null) {
            if (parent.id == id) return parent
            parent = parent.parent as? View
        }
        return null
    }

    private fun after(method: Executable, apply: (Any, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { apply(receiver, arg) }
            result
        }
    }
}
