package dev.qd3

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** QQ 9.5.5 channel settings. Shared QUI methods only restyle rows from these two binders. */
internal class GuildSettings(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val guild = Target.PACKAGE + ".guild."
    private val settings = guild + "channel.managev2."
    private val observed = WeakHashMap<View, Unit>()
    private val logged = mutableSetOf<String>()

    private fun after(method: Executable, apply: (Any, Any?) -> Unit) {
        bridge.after(method) { receiver, _, result ->
            attempt { apply(receiver, result) }
            result
        }
    }

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    fun installPage() {
        val type = loader.loadClass(settings + "ChannelSettingFragment")
        val base = loader.loadClass(guild + "base.QQGuildCustomTitleBarFragment")
        val root = base.getDeclaredField("G").apply { isAccessible = true }
        val page = base.getDeclaredField("H").apply { isAccessible = true }
        after(type.getDeclaredMethod("doOnCreateView", LayoutInflater::class.java,
            ViewGroup::class.java, Bundle::class.java)) { receiver, _ ->
            val view = root.get(receiver) as? View ?: return@after
            GuildSettingStyles(styles()).screen(view, page.get(receiver) as? View)
            seen("Guild channel settings")
        }
    }

    fun installRows() {
        val base = loader.loadClass(Target.PACKAGE + ".widget.listitem.QUIListItem")
        val single = loader.loadClass(Target.PACKAGE + ".widget.listitem.QUISingleLineListItem")
        val config = loader.loadClass(Target.PACKAGE + ".widget.listitem.x")
        val params = loader.loadClass("com.tencent.mvi.api.help.a")
        val shape = base.getDeclaredField("d").apply { isAccessible = true }
        val left = base.getMethod("o")
        val right = base.getMethod("p")
        val title = left.returnType.getMethod("l")
        val detail = right.returnType.getMethod("p")
        val arrow = right.returnType.getMethod("f")
        fun apply(tile: View) {
            if (!observed.containsKey(tile)) return
            val r = right.invoke(tile)
            GuildSettingStyles(styles()).row(tile, title.invoke(left.invoke(tile)) as? TextView,
                detail.invoke(r) as? TextView, arrow.invoke(r) as? ImageView,
                (shape.get(tile) as? Enum<*>)?.name)
        }
        val attach = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { attempt { apply(v) } }
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        for (path in listOf("arrowform.g", "audioactivity.e")) {
            val binder = loader.loadClass(settings + "item." + path)
            after(binder.getDeclaredMethod("onCreateView", params)) { _, result ->
                val wrapper = result as? View ?: return@after
                val tile = wrapper.findViewById<View>(Target.GUILD_SETTINGS_ITEM) ?: return@after
                if (!single.isInstance(tile)) return@after
                if (observed.put(tile, Unit) == null) tile.addOnAttachStateChangeListener(attach)
                apply(tile)
                GuildSettingStyles(styles()).tips(wrapper)
                seen("Guild channel settings rows")
            }
        }
        after(single.getDeclaredMethod("setConfig", config)) { receiver, _ -> apply(receiver as View) }
        after(base.getDeclaredMethod("s")) { receiver, _ -> apply(receiver as View) }
        val divider = loader.loadClass(settings + "item.divider.b")
        after(divider.getDeclaredMethod("onCreateView", params)) { _, result ->
            (result as? View)?.let { GuildSettingStyles(styles()).gap(it) }
        }
        val delete = loader.loadClass(settings + "item.delete.b")
        after(delete.getDeclaredMethod("onCreateView", params)) { _, result ->
            (result as? View)?.findViewById<TextView>(Target.GUILD_SETTINGS_DELETE)
                ?.let { GuildSettingStyles(styles()).dangerRow(it) }
        }
    }

    fun installMissionSheet() {
        val type = loader.loadClass(settings + "item.delete.MissionChannelDeleteConfirmFragment")
        after(type.getDeclaredMethod("onCreateView", LayoutInflater::class.java,
            ViewGroup::class.java, Bundle::class.java)) { _, result ->
            if (result is View && GuildSettingStyles(styles()).missionSheet(result))
                seen("Guild task channel confirmation")
        }
    }
}
