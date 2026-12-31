package dev.qd3

import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/** Identity is used in memory during binding only. No conversation or sender data is recorded. */
internal data class ChatGroupEntry(
    val chatType: Int, val peer: String, val sender: String, val outgoing: Boolean,
    val seconds: Long, val sequence: Long, val text: Boolean, val startsWithDate: Boolean
)

internal enum class ChatRowPresentation { ORIGINAL, PRIVATE, GROUP_CONTINUATION }

internal fun chatPresentation(
    current: ChatGroupEntry, left: ChatGroupEntry?, right: ChatGroupEntry?
): ChatRowPresentation {
    if (current.chatType == 1) return ChatRowPresentation.PRIVATE
    if (current.chatType != 2 || !current.text || current.startsWithDate ||
        current.peer.isBlank() || current.sender.isBlank() || current.seconds <= 0
    ) return ChatRowPresentation.ORIGINAL
    val older = listOfNotNull(left, right).filter {
        it.seconds in 1 until current.seconds ||
            it.seconds == current.seconds && it.sequence in 1 until current.sequence
    }.singleOrNull() ?: return ChatRowPresentation.ORIGINAL
    return if (older.text && older.chatType == current.chatType && older.peer == current.peer &&
        older.sender == current.sender && older.outgoing == current.outgoing
    ) ChatRowPresentation.GROUP_CONTINUATION else ChatRowPresentation.ORIGINAL
}

internal class ChatGroupLayout {
    private data class Slot(val oldVisibility: Int, val oldHeight: Int?, val appliedVisibility: Int, val mode: ChatRowPresentation)
    private data class Spacing(val old: Int, val applied: Int)
    private val hidden = WeakHashMap<View, Slot>()
    private val tightened = WeakHashMap<View, Spacing>()

    fun apply(root: View, avatar: View, nick: View?, mode: ChatRowPresentation, palette: Palette) {
        if (mode == ChatRowPresentation.ORIGINAL) restoreSlot(avatar)
        else hide(avatar, mode, if (mode == ChatRowPresentation.PRIVATE) View.GONE else View.INVISIBLE)
        nick?.let {
            if (mode == ChatRowPresentation.GROUP_CONTINUATION) hide(it, mode, View.GONE) else restoreSlot(it)
        }
        val prior = tightened[root]
        if (mode == ChatRowPresentation.GROUP_CONTINUATION) {
            val params = root.layoutParams as? ViewGroup.MarginLayoutParams
            if (params != null) {
                val host = if (prior?.applied == params.topMargin) prior.old else params.topMargin
                val next = host.coerceAtMost(palette.dp(2))
                tightened[root] = Spacing(host, next)
                if (next != params.topMargin) {
                    params.topMargin = next
                    root.layoutParams = params
                }
            }
        } else if (prior != null) restoreRow(root)
        syncCorners(root, mode == ChatRowPresentation.GROUP_CONTINUATION)
    }

    fun restore(root: View) {
        restoreRow(root)
        visit(root) { restoreSlot(it) }
        syncCorners(root, false)
    }

    private fun hide(view: View, mode: ChatRowPresentation, visibility: Int) {
        if (hidden[view]?.mode != mode) restoreSlot(view)
        if (view.visibility == View.GONE && hidden[view] == null) return
        val params = view.layoutParams
        val shrink = mode == ChatRowPresentation.GROUP_CONTINUATION && visibility == View.INVISIBLE &&
            params != null && params.height > 1
        val original = hidden[view]
        if (original == null || view.visibility != visibility || shrink) {
            hidden[view] = Slot(
                if (original == null || view.visibility != visibility) view.visibility else original.oldVisibility,
                if (shrink) params.height else original?.oldHeight, visibility, mode
            )
        }
        if (shrink) {
            params.height = 1 // Keep the group gutter without a full-height invisible avatar.
            view.layoutParams = params
        }
        if (view.visibility != visibility) view.visibility = visibility
    }

    private fun restoreRow(root: View) {
        val prior = tightened.remove(root) ?: return
        val params = root.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (params.topMargin == prior.applied && prior.old != prior.applied) {
            params.topMargin = prior.old
            root.layoutParams = params
        }
    }

    private fun restoreSlot(view: View) {
        val prior = hidden.remove(view) ?: return
        if (view.visibility == prior.appliedVisibility) view.visibility = prior.oldVisibility
        prior.oldHeight?.let {
            val params = view.layoutParams
            if (params?.height == 1) {
                params.height = it
                view.layoutParams = params
            }
        }
    }

    private fun syncCorners(root: View, continuation: Boolean) {
        visit(root) { (it.background as? TextBubble)?.setContinuation(continuation) }
    }

    private fun visit(view: View, depth: Int = 0, action: (View) -> Unit) {
        action(view)
        if (view is ViewGroup && depth < 8) {
            for (i in 0 until view.childCount) visit(view.getChildAt(i), depth + 1, action)
        }
    }
}

internal class ChatGrouping(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    fun install() {
        val path = "com.tencent.aio.part.root.panel.content.firstLevel.msglist.mvx.vb.ui.adapter"
        val adapter = loader.loadClass("$path.a")
        val holder = loader.loadClass("$path.holder.a")
        val viewHolder = holder.superclass.superclass
        val itemView = viewHolder.getField("itemView")
        val position = viewHolder.getMethod("getAdapterPosition")
        val vb = loader.loadClass("${Target.PACKAGE}.aio.msglist.holder.AIOBubbleMsgItemVB")
        val base = loader.loadClass("${Target.PACKAGE}.aio.msg.AIOMsgItem")
        val text = loader.loadClass("${Target.PACKAGE}.aio.msg.as")
        val avatarTemplate = loader.loadClass("${Target.PACKAGE}.aio.msglist.holder.template.o")
        val known = setOf("${Target.PACKAGE}.aio.msglist.holder.template.g", "${Target.PACKAGE}.aio.msglist.holder.template.l")
        val nickname = listOf("nick.slot.AIONickComponentV4", "nick.pit.AIONickComponentV2").associate {
            val type = loader.loadClass("${Target.PACKAGE}.aio.msglist.holder.component.$it")
            type to type.getMethod("Q1")
        }
        val templateOf = vb.getDeclaredField("d").apply { isAccessible = true }
        val modelOf = vb.getDeclaredField("m").apply { isAccessible = true }
        val indexOf = vb.getDeclaredField("n").apply { isAccessible = true }
        val components = vb.getDeclaredField("v").apply { isAccessible = true }
        val getVb = holder.getMethod("m")
        val avatarOf = avatarTemplate.getMethod("a")
        val date = base.getMethod("J0")
        val self = base.getMethod("isSelf")
        val record = base.getMethod("getMsgRecord")
        val fields = listOf("chatType", "peerUid", "senderUid", "msgTime", "msgSeq").map {
            record.returnType.getField(it)
        }
        val differ = adapter.getMethod("d0")
        val list = differ.returnType.getMethod("t")
        val offset = adapter.getMethod("g0")
        val rows = WeakHashMap<Any, WeakReference<Any>>()
        val observed = WeakHashMap<View, WeakReference<Any>>()
        val layout = ChatGroupLayout()

        fun entry(item: Any?): ChatGroupEntry? {
            if (!base.isInstance(item)) return null
            val data = record.invoke(item)
            return ChatGroupEntry(fields[0].getInt(data), fields[1].get(data) as? String ?: "",
                fields[2].get(data) as? String ?: "", self.invoke(item) == true, fields[3].getLong(data),
                fields[4].getLong(data), text.isInstance(item), date.invoke(item) == true)
        }
        fun models(owner: Any) = list.invoke(differ.invoke(owner)) as? List<*>

        fun apply(holderObject: Any, owner: Any, models: List<*>) {
            val binder = getVb.invoke(holderObject)
            if (!vb.isInstance(binder)) return
            val root = itemView.get(holderObject) as? View ?: return
            val template = templateOf.get(binder)
            if (template.javaClass.name !in known) return
            val avatar = avatarOf.invoke(template) as? View ?: return
            val item = modelOf.get(binder)
            val current = entry(item) ?: return
            val bindingIndex = (position.invoke(holderObject) as Int).takeIf { it >= 0 }
            val index = bindingIndex?.minus(offset.invoke(owner) as Int) ?: indexOf.getInt(binder)
            val matched = models.getOrNull(index) === item
            val mode = chatPresentation(current,
                if (matched) entry(models.getOrNull(index - 1)) else null,
                if (matched) entry(models.getOrNull(index + 1)) else null)
            val nick = (components.get(binder) as? List<*>)?.firstNotNullOfOrNull {
                nickname[it?.javaClass]?.invoke(it) as? View
            }
            layout.apply(root, avatar, nick, mode, styles().p)
        }
        fun observe(root: View, owner: Any) {
            val parent = root.parent as? View ?: return
            val previous = observed[parent]
            if (previous?.get() === owner) return
            observed[parent] = WeakReference(owner)
            if (previous != null) return
            // A differ can insert or remove a neighbor without rebinding this holder.
            // Reconcile attached rows only when its published list changes.
            val listener = object : ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
                private var observer: ViewTreeObserver? = null
                private var snapshot: WeakReference<List<*>>? = null
                override fun onViewAttachedToWindow(v: View) {
                    observer = v.viewTreeObserver.also { it.addOnPreDrawListener(this) }
                    snapshot = null
                }
                override fun onViewDetachedFromWindow(v: View) {
                    observer?.takeIf(ViewTreeObserver::isAlive)?.removeOnPreDrawListener(this)
                    observer = null
                    snapshot = null
                }
                override fun onPreDraw(): Boolean {
                    attempt {
                        val live = observed[parent]?.get() ?: return@attempt
                        val current = models(live) ?: return@attempt
                        if (snapshot?.get() === current) return@attempt
                        snapshot = WeakReference(current)
                        for ((holder, adapter) in rows.entries.toList()) {
                            val row = itemView.get(holder) as? View
                            if (adapter.get() === live && row?.parent === parent && row.isAttachedToWindow) {
                                attempt { apply(holder, live, current) }
                            }
                        }
                    }
                    return true
                }
            }
            parent.addOnAttachStateChangeListener(listener)
            if (parent.isAttachedToWindow) listener.onViewAttachedToWindow(parent)
        }
        val bind = adapter.getDeclaredMethod("onBindViewHolder", viewHolder, Integer.TYPE, List::class.java)
        bridge.beforeBind(bind) { row ->
            if (holder.isInstance(row) && row != null) attempt {
                (itemView.get(row) as? View)?.let(layout::restore)
            }
        }
        bridge.after(bind) { owner, row, result ->
            if (holder.isInstance(row) && row != null) attempt {
                rows[row] = WeakReference(owner)
                models(owner)?.let { apply(row, owner, it) }
                (itemView.get(row) as? View)?.let { root ->
                    // On first bind RecyclerView may not have attached the row yet.
                    if (root.parent != null) observe(root, owner) else root.post { attempt { observe(root, owner) } }
                }
            }
            result
        }
        bridge.after(adapter.getDeclaredMethod("onViewRecycled", viewHolder)) { _, row, result ->
            if (holder.isInstance(row) && row != null) attempt {
                rows.remove(row)
                (itemView.get(row) as? View)?.let(layout::restore)
            }
            result
        }
    }
}
