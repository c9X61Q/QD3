package dev.qd3

import android.graphics.Paint
import android.util.Log
import android.view.View
import android.view.ViewGroup
import java.lang.reflect.Executable

internal class QzoneComments(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val feed = "com.qzone.reborn.feedpro."
    private val widgets = feed + "widget.comment."
    private val bool = java.lang.Boolean.TYPE
    private val int = Integer.TYPE
    private val logged = mutableSetOf<String>()

    private fun after(method: Executable, apply: (Any, Any?, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { apply(receiver, arg, result) }
            result
        }
    }

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    fun installRows() {
        val item = loader.loadClass(feed + "bean.e")
        val animation = loader.loadClass(feed + "widget.QzoneLottieEffectImageView")
        // This is the host's selected-rendering flag. It is also used when an animation completes.
        val selected = animation.getDeclaredField("e").apply { isAccessible = true }
        val cell = loader.loadClass("com.qzone.proxy.feedcomponent.text.CellTextView")
        val paint = cell.getMethod("getPaint")
        val color = cell.getMethod("setTextColor", int)
        val size = cell.getMethod("getTextSize")
        val resize = cell.getMethod("setTextSize", int, java.lang.Float.TYPE)
        fun liked(root: View): Boolean {
            val icon = root.findViewById<View>(Target.QZONE_COMMENT_LIKE_ICON)
            return animation.isInstance(icon) && selected.getBoolean(icon)
        }
        fun rich(root: View, id: Int, name: Boolean, ui: QzoneCommentStyles) {
            val view = root.findViewById<View>(id) ?: return
            if (!cell.isInstance(view)) return
            val ink = paint.invoke(view) as? Paint ?: return
            val customized = !name && root.findViewById<View>(Target.QZONE_COMMENT_CUSTOM_CONTENT)?.background != null
            val defaults = if (name) intArrayOf(0xff56699d.toInt(), root.context.getColor(Target.QZONE_COMMENT_DEFAULT_NAME))
                else intArrayOf(root.context.getColor(Target.QZONE_COMMENT_DEFAULT_TEXT))
            ui.richText(view.resources.displayMetrics, ink, defaults, name, customized,
                size.invoke(view) as Float, { color.invoke(view, it) }, { unit, sp -> resize.invoke(view, unit, sp) })
        }
        for (reply in listOf(false, true)) {
            val type = loader.loadClass(widgets + if (reply) "QzoneFeedProDetailReplyItemView"
                else "QzoneFeedProDetailCommentItemView")
            after(type.getDeclaredMethod("t0", item, int)) { receiver, _, _ ->
                val row = receiver as View
                val ui = QzoneCommentStyles(styles())
                if (ui.row(row, reply, liked(row))) {
                    rich(row, if (reply) Target.QZONE_REPLY_NAME else Target.QZONE_COMMENT_NAME, true, ui)
                    rich(row, Target.QZONE_COMMENT_BODY, false, ui)
                    seen(if (reply) "FeedPro reply row" else "FeedPro comment row")
                }
            }
            after(type.getDeclaredMethod("s0", bool, bool)) { receiver, _, _ ->
                val row = receiver as View
                QzoneCommentStyles(styles()).like(row, liked(row))
            }
        }
    }

    fun installReplyActions() {
        val type = loader.loadClass(widgets + "QzoneFeedProDetailMoreReplyShrinkItemView")
        for (method in listOf(type.getDeclaredMethod("bindData", Any::class.java, int),
            type.getDeclaredMethod("s0", bool))) {
            after(method) { receiver, _, _ ->
                if (QzoneCommentStyles(styles()).more(receiver as View)) seen("FeedPro reply actions")
            }
        }
    }

    fun installFooter() {
        val adapter = loader.loadClass("com.qzone.reborn.feedx.block.af")
        val sheetAdapter = loader.loadClass(feed + "part.halfcomment.ab")
        val holder = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder")
        val itemView = holder.getField("itemView")
        val current = adapter.getMethod("h0")
        fun footer(value: Any?) {
            if (!holder.isInstance(value)) return
            val view = itemView.get(value) as? View ?: return
            QzoneCommentStyles(styles()).footer(view)
            seen("FeedPro comments pagination")
        }
        after(adapter.getDeclaredMethod("onCreateViewHolder", ViewGroup::class.java, int)) { receiver, _, result ->
            if (sheetAdapter.isInstance(receiver)) footer(result)
        }
        after(adapter.getDeclaredMethod("onLoadMoreStart")) { receiver, _, _ ->
            if (sheetAdapter.isInstance(receiver)) footer(current.invoke(receiver))
        }
        after(sheetAdapter.getDeclaredMethod("onLoadMoreEnd", bool)) { receiver, _, _ ->
            footer(current.invoke(receiver))
        }
    }
}
