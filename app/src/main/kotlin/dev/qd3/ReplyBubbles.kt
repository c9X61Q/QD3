package dev.qd3

import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import java.lang.reflect.Executable

internal class ReplyBubbles(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    styles: () -> Styles
) {
    private val ui = ReplyStyles(styles)
    private val aio = Target.PACKAGE + ".aio."
    private val component = aio + "msglist.holder.component."

    fun installQuotes() {
        val holder = loader.loadClass(component + "reply.AIOReplyComponent")
        val item = loader.loadClass(aio + "msg.AIOMsgItem")
        val reply = loader.loadClass(aio + "msg.af")
        val replyElement = loader.loadClass("com.tencent.qqnt.kernel.nativeinterface.ReplyElement")
        val msgRecord = loader.loadClass("com.tencent.qqnt.kernel.nativeinterface.MsgRecord")
        val binding = holder.getDeclaredField("z").apply { isAccessible = true }
        val source = binding.type.getMethod("e")
        val bound = loader.loadClass(component + "BaseContentComponent").getDeclaredMethod("f2")
            .apply { isAccessible = true }
        val mixed = loader.loadClass(aio + "msglist.holder.base.BaseMixContentComponent")
        val textViews = mixed.getDeclaredMethod("C2").apply { isAccessible = true }
        val overlay = mixed.getDeclaredMethod("z2").apply { isAccessible = true }
        val textView = loader.loadClass("com.tencent.fastertextview.wrapper.a").getMethod("g")
        val bubble = holder.getDeclaredMethod("i3").apply { isAccessible = true }
        ui.faster = ReplyFasterText(loader.loadClass("android.widget.FasterTextView"))
        ui.blend = ReplyBlendText(loader.loadClass("com.tencent.biz.qui.blend.QUIBlendTextView"))
        val utils = loader.loadClass(aio + "utils.o")
        val tokenOwner = utils.getField("a")
        val usesToken = utils.getMethod("c", item)
        val isSelf = item.getMethod("isSelf")
        val skin = loader.loadClass(aio + "msglist.holder.skin.AIOBubbleSkinInfo")
        val interfaceItem = loader.loadClass("com.tencent.aio.data.msglist.a")
        var seen = false
        fun body(receiver: Any): List<View> =
            (textViews.invoke(receiver) as? List<*>).orEmpty().mapNotNull { wrapper ->
                if (wrapper == null) null else textView.invoke(wrapper) as? View
            }

        fun render(receiver: Any, expected: Any?) {
            val msg = bound.invoke(receiver) ?: return
            if (!reply.isInstance(msg) || (expected != null && msg !== expected)) return
            val refs = binding.get(receiver) ?: return
            val card = source.invoke(refs) as? View ?: return
            val panel = bubble.invoke(receiver) as? View ?: return
            val front = overlay.invoke(receiver) as? View ?: return
            if (card.parent !== panel) return
            val direction = isSelf.invoke(msg) == true
            val decorated = usesToken.invoke(tokenOwner.get(null), msg) != true
            val styled = ui.message(panel, front, body(receiver), direction, decorated)
            val styledCard = ui.quote(card, direction)
            if ((styled || styledCard) && !seen) {
                seen = true
                Log.i("QD3", "NT reply surface styled")
            }
        }

        val bind = holder.getDeclaredMethod("P1", Integer.TYPE, interfaceItem, List::class.java)
        val calls = listOf(
            bind to 1,
            holder.getDeclaredMethod("M2", skin) to -1,
            holder.getDeclaredMethod("F2", Drawable::class.java, Integer.TYPE, Integer.TYPE) to -1,
            holder.getDeclaredMethod("G2", ColorStateList::class.java) to -1,
            holder.getDeclaredMethod("H2", Integer.TYPE) to -1,
            holder.getDeclaredMethod("I2", ColorStateList::class.java) to -1,
            holder.getDeclaredMethod("u3", reply, replyElement, msgRecord) to 0,
            holder.getDeclaredMethod("x3", reply, replyElement, String::class.java) to 0
        )
        bridge.before(bind) { receiver, _ ->
            if (receiver == null) return@before
            attempt {
                val refs = binding.get(receiver) ?: return@attempt
                val card = source.invoke(refs) as? View ?: return@attempt
                val panel = card.parent as? View ?: return@attempt
                val front = overlay.invoke(receiver) as? View ?: return@attempt
                ui.restoreQuote(card)
                ui.restoreMessage(panel, front, body(receiver))
            }
        }
        for ((method, index) in calls) {
            after(method, index.coerceAtLeast(0)) { receiver, argument, _ ->
                render(receiver, if (index < 0) null else argument)
            }
        }
    }

    fun installQuickReply() {
        val type = loader.loadClass(component + "msgreply.AIOMsgItemReplyComponent")
        var seen = false
        after(type.getDeclaredMethod("Q1"), 0) { _, _, result ->
            if (result is View && ui.action(result) && !seen) {
                seen = true
                Log.i("QD3", "NT quick reply action styled")
            }
        }
    }

    fun installComposerQuote() {
        val type = loader.loadClass(aio + "input.reply.InputReplyBarView")
        val preview = type.getDeclaredField("d").apply { isAccessible = true }
        val close = type.getDeclaredField("e").apply { isAccessible = true }
        check(TextView::class.java.isAssignableFrom(preview.type) && ImageView::class.java.isAssignableFrom(close.type))
        var seen = false
        after(type.getDeclaredMethod("a", CharSequence::class.java), 0) { receiver, _, _ ->
            val root = receiver as View
            val label = preview.get(receiver) as? TextView ?: return@after
            val button = close.get(receiver) as? ImageView ?: return@after
            if (ui.composer(root, label, button) && !seen) {
                seen = true
                Log.i("QD3", "NT composer quote styled")
            }
        }
    }

    private fun after(method: Executable, index: Int, apply: (Any, Any?, Any?) -> Unit) {
        bridge.after(method, index) { receiver, argument, result ->
            attempt { apply(receiver, argument, result) }
            result
        }
    }
}

/** The target's non-platform FasterTextView owns its text and link state lists separately. */
internal class ReplyFasterText(private val type: Class<*>) {
    private val readText = type.getMethod("getTextColors")
    private val writeText = type.getMethod("setTextColor", ColorStateList::class.java)
    private val readLinks = type.getDeclaredField("mLinkTextColor").apply { isAccessible = true }
    private val writeLinks = type.getMethod("setLinkTextColor", ColorStateList::class.java)
    private val text = ViewStyle(
        { view: View -> readText.invoke(view) as? ColorStateList },
        { view, value -> writeText.invoke(view, value) }
    )
    private val links = ViewStyle(
        { view: View -> readLinks.get(view) as? ColorStateList },
        { view, value -> writeLinks.invoke(view, value) }
    )

    fun paint(view: View, color: ColorStateList) {
        if (type.isInstance(view)) {
            text.set(view, color)
            links.set(view, color)
        }
    }

    fun restore(view: View) {
        if (type.isInstance(view)) {
            text.restore(view)
            links.restore(view)
        }
    }
}

/** QQ's blend pass can override text colors when its background artwork is in use. */
internal class ReplyBlendText(private val type: Class<*>) {
    private val isEnabled = type.getMethod("s")
    private val enable = type.getMethod("setBlendEnable", Boolean::class.javaPrimitiveType)
    private val blend = ViewStyle(
        { view: TextView -> isEnabled.invoke(view) == true },
        { view, value -> enable.invoke(view, value) }
    )

    fun disable(view: TextView) {
        if (type.isInstance(view)) blend.set(view, false)
    }

    fun restore(view: TextView) {
        if (type.isInstance(view)) blend.restore(view)
    }
}
