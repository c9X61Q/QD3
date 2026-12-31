package dev.qd3

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

internal class FriendRequests(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val prefix = Target.PACKAGE + ".newfriend.ui."
    private val filteredPage = Target.PACKAGE + ".activity.contact.newfriend.NewFriendMoreSysMsgSuspiciousFragment"
    private val blockedPage = prefix + "fragment.NewFriendVerifyBlockedListFragment"
    private val historyBars = WeakHashMap<View, Unit>()
    private val actions = WeakHashMap<View, Boolean>()
    private val logged = mutableSetOf<String>()

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    private fun after(method: Executable, apply: (Any, Any?, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { apply(receiver, arg, result) }
            result
        }
    }

    private fun navigation(): (View) -> Unit {
        val nav = loader.loadClass("com.tencent.biz.qui.quisecnavbar.QUISecNavBar")
        val action = loader.loadClass("com.tencent.biz.qui.quisecnavbar.BaseAction")
        val byAction = nav.getMethod("g", action)
        val values = requireNotNull(action.enumConstants).associateBy { (it as Enum<*>).name }
        val title = values.getValue("ACTION_CENTER_TEXT")
        val back = values.getValue("ACTION_LEFT_BUTTON")
        val right = values["ACTION_RIGHT_TEXT"]
        return bar@ { view ->
            if ((view.id != Target.NEW_FRIEND_NAV && view.id != Target.NEW_FRIEND_FILTER_NAV) ||
                !nav.isInstance(view)) return@bar
            FriendRequestStyles(styles()).appBar(view, byAction.invoke(view, title) as? TextView,
                byAction.invoke(view, back) as? ImageView, right?.let { byAction.invoke(view, it) } as? TextView,
                dangerous = historyBars.containsKey(view))
        }
    }

    fun installPage() {
        val fragment = loader.loadClass(prefix + "fragment.NewFriendFragment")
        val nav = loader.loadClass("com.tencent.biz.qui.quisecnavbar.QUISecNavBar")
        val bar = navigation()
        after(fragment.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) { _, arg, _ ->
            val page = arg as? View ?: return@after
            val header = page.findViewById<View>(Target.NEW_FRIEND_NAV) ?: return@after
            FriendRequestStyles(styles()).page(page)
            bar(header)
            seen("New friend page")
        }
        val filtered = loader.loadClass(filteredPage)
        after(filtered.getDeclaredMethod("onCreateView", LayoutInflater::class.java,
            ViewGroup::class.java, Bundle::class.java)) { _, _, result ->
            val page = result as? View ?: return@after
            val header = page.findViewById<View>(Target.NEW_FRIEND_FILTER_NAV) ?: return@after
            FriendRequestStyles(styles()).filtered(page)
            bar(header)
            seen("New friend filtered page")
        }
        for (method in listOf(nav.getDeclaredMethod("onThemeChanged"),
            nav.getDeclaredMethod("setCenterText", CharSequence::class.java))) {
            after(method) { receiver, _, _ -> bar(receiver as View) }
        }
    }

    fun installHistoryPage() {
        val activity = loader.loadClass(prefix + "activity.NewFriendMoreSysMsgActivity")
        val bar = navigation()
        fun render(receiver: Any) {
            val window = (receiver as Activity).window ?: return
            val root = window.findViewById<View>(Target.REQUEST_HISTORY_ROOT) ?: return
            val header = root.findViewById<View>(Target.NEW_FRIEND_FILTER_NAV) ?: return
            if (root.findViewById<View>(Target.NEW_FRIEND_FILTER_LIST) == null) return
            historyBars[header] = Unit
            FriendRequestStyles(styles()).filtered(root)
            bar(header)
            seen("New friend request history page")
        }
        after(activity.getDeclaredMethod("doOnCreate", Bundle::class.java)) { receiver, _, result ->
            if (result == true) render(receiver)
        }
        after(activity.getDeclaredMethod("onConfigurationChanged", Configuration::class.java)) { receiver, _, _ ->
            render(receiver)
        }
    }

    fun installBlockedPage() {
        val type = loader.loadClass(blockedPage)
        val base = loader.loadClass(Target.PACKAGE + ".fragment.QIphoneTitleBarFragment")
        val content = base.getDeclaredField("mContentView").apply { isAccessible = true }
        val root = base.getField("titleRoot")
        val title = base.getField("centerView")
        val back = base.getDeclaredField("mLeftBackIcon").apply { isAccessible = true }
        val clear = base.getField("rightViewText")
        val create = type.getDeclaredMethod("doOnCreateView", LayoutInflater::class.java,
            ViewGroup::class.java, Bundle::class.java)
        val resume = type.getDeclaredMethod("onResume")
        for (method in listOf(create, resume)) after(method) { receiver, _, _ ->
            val page = content.get(receiver) as? View ?: return@after
            if (!RequestDetailStyles(styles()).blockedPage(page)) return@after
            val frame = root.get(receiver) as? View
            if (frame?.id == Target.REQUEST_BLOCKED_TITLE_ROOT) {
                frame.findViewById<View>(Target.REQUEST_BLOCKED_BAR)?.let {
                    FriendRequestStyles(styles()).appBar(it, title.get(receiver) as? TextView,
                        back.get(receiver) as? ImageView, clear.get(receiver) as? TextView, dangerous = true)
                }
            }
            seen("New friend blocked notices page")
        }
    }

    fun installList() {
        val list = loader.loadClass(prefix + "view.SystemMsgListView")
        val owner = loader.loadClass(prefix + "view.BaseNewFriendView\$a")
        val init = list.getDeclaredMethod("h", Intent::class.java, owner)
        val visibility = list.getDeclaredMethod("l")
        for (method in listOf(init, visibility)) after(method) { receiver, _, _ ->
            FriendRequestStyles(styles()).list(receiver as View)
        }
    }

    fun installRows() {
        val adapter = loader.loadClass(prefix + "adapter.SystemMsgListAdapter")
        val button = loader.loadClass(Target.QUI_BUTTON)
        val mode = button.getDeclaredField("f").apply { isAccessible = true }
        val render = button.getDeclaredMethod("m")
        val getView = adapter.getDeclaredMethod("getView", Integer.TYPE, View::class.java, ViewGroup::class.java)
        fun action(view: View?, ui: FriendRequestStyles) {
            if (view is TextView && button.isInstance(view)) {
                actions[view] = false
                ui.action(view, mode.getInt(view))
            }
        }
        val filteredAdapter = loader.loadClass(filteredPage + "\$SysMsgSuspiciousAdapter")
        val filteredGetView = filteredAdapter.getDeclaredMethod("getView", Integer.TYPE, View::class.java, ViewGroup::class.java)
        after(filteredGetView) { _, _, result ->
            val item = result as? View ?: return@after
            val ui = FriendRequestStyles(styles())
            if (ui.row(item)) {
                action(item.findViewById(Target.NEW_FRIEND_ACTION), ui)
                seen("New friend filtered request row")
            }
        }
        after(getView) { _, _, result ->
            val row = result as? View ?: return@after
            val ui = FriendRequestStyles(styles())
            when {
                ui.row(row) -> {
                    action(row.findViewById(Target.NEW_FRIEND_ACTION), ui)
                    seen("New friend request row")
                }
                ui.section(row) -> seen("New friend request heading")
                ui.history(row) -> seen("New friend history entry")
                ui.guide(row) -> {
                    action(row.findViewById(Target.NEW_FRIEND_GUIDE_BUTTON), ui)
                    seen("New friend contacts guide")
                }
            }
        }
        after(render) { receiver, _, _ ->
            if (receiver !is TextView) return@after
            val detail = actions[receiver] ?: return@after
            val value = mode.getInt(receiver)
            if (detail) RequestDetailStyles(styles()).rowAction(receiver, value)
            else FriendRequestStyles(styles()).action(receiver, value)
        }
    }

    fun installHistoryRows() {
        val adapter = loader.loadClass(prefix + "adapter.NewFriendMoreSysMsgAdapter")
        val render = detailActionRenderer()
        after(adapter.getDeclaredMethod("getView", Integer.TYPE, View::class.java, ViewGroup::class.java)) { receiver, _, result ->
            // A branded recommendation adapter inherits this binding but has a distinct page.
            if (receiver.javaClass != adapter || Looper.myLooper() != Looper.getMainLooper()) return@after
            val row = result as? View ?: return@after
            val ui = RequestDetailStyles(styles())
            if (ui.historyRow(row)) {
                render(row, ui)
                seen("New friend history rows")
            }
        }
    }

    fun installBlockedRows() {
        val adapter = loader.loadClass(blockedPage + "\$e")
        val holder = loader.loadClass(blockedPage + "\$e\$a")
        val presentation = holder.getField("a").apply { isAccessible = true }
        val isRead = presentation.type.getField("n")
        check(isRead.type == Boolean::class.javaPrimitiveType)
        val render = detailActionRenderer()
        after(adapter.getDeclaredMethod("getView", Integer.TYPE, View::class.java, ViewGroup::class.java)) { _, _, result ->
            if (Looper.myLooper() != Looper.getMainLooper()) return@after
            val row = result as? View ?: return@after
            if (row.id != Target.NEW_FRIEND_ROW || !holder.isInstance(row.tag)) return@after
            // This is the boolean QQ uses to choose the row surface. Do not inspect its data fields.
            val state = presentation.get(row.tag) ?: return@after
            val ui = RequestDetailStyles(styles())
            if (ui.blockedRow(row, !isRead.getBoolean(state))) {
                render(row, ui)
                seen("New friend blocked notice rows")
            }
        }
    }

    private fun detailActionRenderer(): (View, RequestDetailStyles) -> Unit {
        val button = loader.loadClass(Target.QUI_BUTTON)
        val mode = button.getDeclaredField("f").apply { isAccessible = true }
        return action@ { row, ui ->
            val view = row.findViewById<View>(Target.NEW_FRIEND_ACTION)
            if (view !is TextView || !button.isInstance(view)) return@action
            actions[view] = true
            ui.rowAction(view, mode.getInt(view))
        }
    }
}
