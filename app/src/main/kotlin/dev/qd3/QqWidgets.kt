package dev.qd3

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import java.util.WeakHashMap

internal class QqWidgets(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private var rowSeen = false
    private var badgeSeen = false
    private var tabsSeen = false

    fun installConversations() {
        val cache = loader.loadClass(Target.ROW_COLORS)
        for ((name, pinned) in listOf("b" to false, "c" to true)) {
            bridge.after(cache.getMethod(name, Context::class.java)) { _, _, old ->
                if (old is Drawable) ConversationTile(styles().p, pinned) else old
            }
        }
        attempt {
            val processor = loader.loadClass("com.tencent.qqnt.chats.core.itempart.background.b")
            val item = loader.loadClass("com.tencent.qqnt.chats.core.adapter.itemdata.j")
            val update = processor.getDeclaredMethod("a", item, View::class.java)
            bridge.after(update, 1) { _, arg, old ->
                val panel = arg as? View
                if (panel?.id == Target.CONTENT) {
                    val row = panel.parent as? View
                    if (row?.id == Target.ROW && row.isAttachedToWindow)
                        attempt { styleConversation(row, styles()) }
                }
                old
            }
        }

        val adapter = loader.loadClass(Target.ROW_ADAPTER)
        val holder = loader.loadClass(Target.ROW_HOLDER)
        val itemView = holder.getField("itemView")
        val customLabel = loader.loadClass(Target.SINGLE_LINE)
        val color = customLabel.getMethod("setTextColor", Int::class.javaPrimitiveType)
        val textSize = customLabel.getMethod("setTextSize", Float::class.javaPrimitiveType)
        val face = customLabel.getMethod("setTypeface", Typeface::class.java)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val labels = WeakHashMap<View, Palette>()
        val full = adapter.getDeclaredMethod("O0", holder, Integer.TYPE)
        val partial = adapter.getDeclaredMethod("P0", holder, Integer.TYPE, List::class.java)
        for (method in listOf(full, partial)) {
            bridge.after(method) { _, arg, old ->
                if (arg != null && Looper.myLooper() == Looper.getMainLooper()) attempt {
                    val row = itemView.get(arg) as? View
                    if (row != null && row.id == Target.ROW && row.findViewById<View>(Target.CONTENT) != null) {
                        val style = styles()
                        styleConversation(row, style)
                        row.findViewById<View>(Target.TITLE)?.takeIf(customLabel::isInstance)?.let {
                            color.invoke(it, style.p.text)
                            if (labels[it] !== style.p) {
                                textSize.invoke(it, 16f)
                                face.invoke(it, medium)
                                labels[it] = style.p
                            }
                        }
                        if (!rowSeen) {
                            rowSeen = true
                            Log.i("QD3", "Conversation adapter row styled")
                        }
                    }
                }
                old
            }
        }
    }

    fun installBadges() {
        val badge = loader.loadClass(Target.BADGE_VIEW)
        val kind = badge.getMethod("getViewType")
        val fill = badge.getDeclaredField("mBgPaint").apply { isAccessible = true }
        val label = badge.getDeclaredField("mTextPaint").apply { isAccessible = true }
        for (name in listOf("initPaint", "setPaintColorAndValidate")) {
            bridge.after(badge.getDeclaredMethod(name)) { receiver, _, old ->
                val view = receiver as View
                if (view.id == Target.BADGE || view.id == Target.TAB_BADGE) attempt {
                    val p = styles().p
                    when (kind.invoke(receiver) as Int) {
                        0, 2, 4 -> {
                            (fill.get(receiver) as Paint).color = p.error
                            (label.get(receiver) as Paint).color = p.onError
                        }
                        1, 3, 5 -> {
                            (fill.get(receiver) as Paint).color = p.secondaryContainer
                            (label.get(receiver) as Paint).color = p.onSecondaryContainer
                        }
                    }
                    if (!badgeSeen) {
                        badgeSeen = true
                        Log.i("QD3", "Home badge paint styled")
                    }
                }
                old
            }
        }
    }

    fun installTabs() {
        val type = loader.loadClass(Target.TAB_DRAWABLE)
        val config = type.declaredMethods.single { it.name == "setTabDrawable" && it.parameterCount == 10 }
        val simpleIcon = type.getDeclaredField("m").apply { isAccessible = true }
        val enableLottie = type.getMethod("setEnableLottie", java.lang.Boolean.TYPE)
        val usesLottie = type.getDeclaredField("w0").apply { isAccessible = true }
        val state = loader.loadClass(Target.PACKAGE + ".widget.TabLottieHelper\$STATE")
        data class Icons(val mark: Mark, val p: Palette, val originalLottie: Boolean) {
            val normal = Symbol(mark, p.muted, width = p.dp(24), maximumSize = p.dp(24))
            val selected = Symbol(mark, p.onSecondaryContainer, width = p.dp(24), filled = true, maximumSize = p.dp(24))
        }
        val tabs = WeakHashMap<View, Icons>()
        bridge.after(config, 1) { receiver, arg, old ->
            val view = receiver as View
            if (view.id == Target.TAB_ICON) attempt {
                val mark = Surfaces.tabMark(view.resources, arg as Int)
                    ?: Surfaces.tabMark(view.resources, simpleIcon.getInt(view))
                if (mark != null) {
                    val originalLottie = tabs[view]?.originalLottie ?: usesLottie.getBoolean(view)
                    tabs[view] = Icons(mark, styles().p, originalLottie)
                    // QQ pre-translates the canvas for its Lottie asset, then passes absolute
                    // bounds. A drawable that honors its bounds uses QQ's static-icon path.
                    enableLottie.invoke(view, false)
                    view.invalidate()
                } else {
                    tabs.remove(view)?.let { enableLottie.invoke(view, it.originalLottie) }
                }
            }
            old
        }
        for ((name, selected) in listOf("l" to false, "m" to true)) {
            bridge.after(type.getDeclaredMethod(name, state)) { receiver, _, old ->
                val view = receiver as View
                var icons = tabs[view] ?: return@after old
                val palette = styles().p
                if (icons.p !== palette) {
                    icons = Icons(icons.mark, palette, icons.originalLottie)
                    tabs[view] = icons
                }
                if (!tabsSeen) {
                    tabsSeen = true
                    Log.i("QD3", "Home tab icon styled")
                }
                if (selected) icons.selected else icons.normal
            }
        }
    }

    fun installSettingsRows() {
        // The original QUIListItem applies its surface on the outer view via s().
        val type = loader.loadClass(Target.QUI_LIST_ITEMS.first())
        bridge.after(type.getDeclaredMethod("s")) { receiver, _, old ->
            attempt { styles().settingsRow(receiver as View) }
            old
        }
        for (constructor in type.declaredConstructors) {
            bridge.after(constructor) { receiver, _, old ->
                val view = receiver as View
                view.removeOnAttachStateChangeListener(settingsAttachment)
                view.addOnAttachStateChangeListener(settingsAttachment)
                old
            }
        }
    }

    private val settingsAttachment = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            attempt { styles().settingsRow(v) }
        }

        override fun onViewDetachedFromWindow(v: View) = Unit
    }
}

internal fun styleConversation(row: View, styles: Styles) {
    val parent = row.parent as? ViewGroup
    val index = parent?.indexOfChild(row) ?: -1
    val first = index < 0 || if (index == 0) {
        parent?.canScrollVertically(-1) != true
    } else {
        parent?.getChildAt(index - 1)?.id != Target.ROW
    }
    val last = index < 0 || if (index == (parent?.childCount ?: 0) - 1) {
        parent?.canScrollVertically(1) != true
    } else {
        parent?.getChildAt(index + 1)?.id != Target.ROW
    }
    styles.row(row, first, last)
}
