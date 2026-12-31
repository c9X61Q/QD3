package dev.qd3

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** Uses QQ's own click, a11y and pager state and supplies the view and indicator geometry. */
internal class GuildDiscoveryTabs(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val nativeFontScale = WeakHashMap<TextView, Float>()
    private val nativeIndicator = WeakHashMap<View, ColorStateList>()
    private var logged = false

    fun install() {
        val base = loader.loadClass("com.tencent.biz.qui.quipagetabbar.QUIPageTabBar")
        val type = loader.loadClass(Target.PACKAGE + ".guild.discoveryv2.widget.GuildDiscoveryTitleTabBar")
        val color = ColorStateList::class.java
        val int = Integer.TYPE
        val bool = java.lang.Boolean.TYPE
        val container = base.getDeclaredField("mTabContainer").apply { isAccessible = true }
        val position = base.getMethod("getCurrentPosition")
        val indicator = base.getDeclaredField("mUnderlineColor").apply { isAccessible = true }
        val checked = base.getDeclaredField("mCheckedTextColor").apply { isAccessible = true }
        val animating = base.getDeclaredField("mIsAnim").apply { isAccessible = true }
        val startX = base.getDeclaredField("mAnimationStartX").apply { isAccessible = true }
        val swipeWidth = type.getDeclaredField("n").apply { isAccessible = true }
        val immersive = type.getDeclaredField("m").apply { isAccessible = true }
        val shadow = loader.loadClass(Target.PACKAGE + ".guild.component.shadow.d")

        fun isBar(receiver: Any) =
            receiver is HorizontalScrollView && type.isInstance(receiver) && receiver.id == Target.DISCOVERY_TAB_BAR

        fun strip(bar: HorizontalScrollView) = container.get(bar) as ViewGroup
        fun show(bar: HorizontalScrollView, measure: Boolean = false, align: Boolean = false) {
            val ui = GuildDiscoveryTabStyles(styles())
            val child = strip(bar)
            val active = position.invoke(bar) as Int
            val reveal = immersive.getFloat(bar)
            val hostColor = (checked.get(bar) as ColorStateList).defaultColor
            if (measure) ui.layout(bar, child) {
                nativeFontScale.getOrPut(it) {
                    val sp17 = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP, 17f, it.resources.displayMetrics)
                    if (sp17 > 0f) it.textSize / sp17 else 1f
                }
            }
            ui.appearance(child, active, reveal, hostColor)
            val hostIndicator = nativeIndicator.getOrPut(bar) { indicator.get(bar) as ColorStateList }
            val fill = ui.indicatorColor(hostIndicator.defaultColor, reveal)
            if ((indicator.get(bar) as ColorStateList).defaultColor != fill) {
                indicator.set(bar, ColorStateList.valueOf(fill))
                bar.invalidate()
            }
            // After layout, realign a settled indicator if the measured labels changed width.
            if (align && !animating.getBoolean(bar) && swipeWidth.getInt(bar) == -1) {
                val tab = if (active in 0 until child.childCount) child.getChildAt(active) as? TextView else null
                val left = tab?.let { ui.indicator(it, bar.height)?.get(0) }
                if (left != null && startX.getInt(bar) != left) {
                    startX.setInt(bar, left)
                    bar.invalidate()
                }
            }
            if (!logged && child.childCount > 0) {
                logged = true
                Log.i("QD3", "Guild discovery categories styled")
            }
        }

        fun after(method: Executable, apply: (HorizontalScrollView, Any?) -> Unit) {
            bridge.after(method) { receiver, arg, old ->
                if (isBar(receiver)) attempt { apply(receiver as HorizontalScrollView, arg) }
                old
            }
        }

        after(base.getDeclaredMethod("notifyDataSetChanged")) { bar, _ -> show(bar, measure = true) }
        after(type.getDeclaredMethod("updateTextColor", int)) { bar, _ -> show(bar) }
        after(type.getDeclaredMethod("onLayout", bool, int, int, int, int)) { bar, _ ->
            show(bar, measure = true, align = true)
        }
        after(type.getDeclaredMethod("setTabTextShadow", shadow, java.lang.Float.TYPE)) { bar, _ -> show(bar) }
        after(base.getDeclaredMethod("setUnderlineColor", color)) { bar, arg ->
            if (arg is ColorStateList) nativeIndicator[bar] = arg
            show(bar)
        }
        after(base.getDeclaredMethod("onConfigurationChanged", Configuration::class.java)) { bar, _ ->
            // Fresh system metrics are used after the configuration callbacks have returned.
            bar.post { attempt { show(bar, measure = true) } }
        }

        bridge.after(type.getDeclaredMethod("getUnderLineRect", int)) { receiver, arg, old ->
            if (!isBar(receiver) || arg !is Int) old else attempt {
                val bar = receiver as HorizontalScrollView
                val label = strip(bar).getChildAt(arg) as? TextView
                label?.let { GuildDiscoveryTabStyles(styles()).indicator(it, bar.height) }
            } ?: old
        }
    }
}
