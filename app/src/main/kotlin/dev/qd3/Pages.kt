package dev.qd3

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.util.TypedValue
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.util.WeakHashMap

/** QQ 9.5.5 page and adapter entry points found in the target APK. */
internal class Pages(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val logged = mutableSetOf<String>()
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val int = Integer.TYPE
    private val pkg = Target.PACKAGE

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    private fun View.surface(role: (Palette) -> Int): Boolean {
        if (this is android.webkit.WebView) return false
        val style = styles()
        val color = role(style.p)
        if ((background as? ColorDrawable)?.color != color) {
            with(style) { paint(ColorDrawable(color)) }
        }
        return true
    }

    private fun attach(name: String, style: (View) -> Unit) {
        val type = loader.loadClass(name).asSubclass(View::class.java)
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { attempt { style(v) } }
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        for (ctor in type.declaredConstructors) {
            bridge.after(ctor) { receiver, _, result ->
                val v = receiver as View
                v.removeOnAttachStateChangeListener(listener)
                v.addOnAttachStateChangeListener(listener)
                result
            }
        }
    }

    private fun fragmentView(name: String, style: (View) -> Unit) {
        val method = loader.loadClass(name).getDeclaredMethod("onCreateView",
            LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)
        bridge.after(method) { _, _, result ->
            if (result is View) attempt { style(result) }
            result
        }
    }

    fun installContacts() {
        val fragment = loader.loadClass("$pkg.friend.contact.ContactsFragment")
        val ui = ContactStyles(styles)
        val label = loader.loadClass(Target.SINGLE_LINE)
        val textSize = label.getMethod("setTextSize", java.lang.Float.TYPE)
        val face = label.getMethod("setTypeface", Typeface::class.java)
        val textColor = label.getMethod("setTextColor", int)
        fun apply(root: View) {
            val pane = root.findViewById<View>(Target.CONTACT_ROOT) ?: return
            pane.surface { it.surface }
            ui.home(pane)
            pane.findViewById<View>(Target.CONTACT_ACTIVITY_TITLE)?.takeIf(label::isInstance)?.let {
                textSize.invoke(it, 16f)
                textColor.invoke(it, styles().p.text)
            }
            seen("Contacts page")
        }
        bridge.after(fragment.getDeclaredMethod("onCreateView",
            LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)) { _, _, result ->
            if (result is View) attempt {
                result.findViewById<ViewGroup>(Target.CONTACT_HEADER)?.let(ui::prioritizeContactActions)
                apply(result)
            }
            result
        }
        val getView = fragment.getMethod("getView")
        bridge.after(fragment.getDeclaredMethod("onPostThemeChanged", int)) { receiver, _, result ->
            attempt { (getView.invoke(receiver) as? View)?.let(::apply) }
            result
        }

        val row = loader.loadClass("$pkg.activity.contacts.friend.FriendItemLayout")
        val paintedLabels = WeakHashMap<View, Palette>()
        for (name in listOf("alphabet.l", "group.GroupListFriend", "device.a")) attempt {
            val binder = loader.loadClass("$pkg.friend.$name")
            val method = binder.getDeclaredMethod("a", int, int, View::class.java,
                ViewGroup::class.java, View.OnClickListener::class.java)
            bridge.after(method) { _, _, result ->
                if (result is View) attempt {
                    val title = result.findViewById<View>(Target.CONTACT_NAME) ?: return@attempt
                    val body = generateSequence(title) { if (it === result) null else it.parent as? View }
                        .firstOrNull(row::isInstance) ?: return@attempt
                    val panel = result.findViewById<View>(Target.CONTACT_ROW_SURFACE) ?: body
                    val style = styles()
                    with(style) {
                        if ((panel.background as? SectionTile)?.palette !== p)
                            panel.paint(SectionTile(p, p.container, 18, 8, 2))
                    }
                    for ((id, size) in listOf(Target.CONTACT_NAME to 16f, Target.CONTACT_SUMMARY to 14f)) {
                        val text = body.findViewById<View>(id) ?: continue
                        if (label.isInstance(text) && paintedLabels[text] !== style.p) {
                            textSize.invoke(text, size)
                            if (id == Target.CONTACT_NAME) face.invoke(text, medium)
                            paintedLabels[text] = style.p
                        }
                    }
                    seen("Contact rows")
                }
                result
            }
        }
    }

    fun installPageTabs() {
        val base = loader.loadClass("com.tencent.biz.qui.quipagetabbar.QUIPageTabBar")
        val guild = loader.loadClass("$pkg.guild.component.GuildQUIPageTabBar")
        val container = base.getDeclaredField("mTabContainer").apply { isAccessible = true }
        val position = base.getMethod("getCurrentPosition")
        val underline = base.getMethod("setUnderlineColor", ColorStateList::class.java)
        val split = base.getMethod("setSplitLine", java.lang.Boolean.TYPE)
        val transparent = ColorStateList.valueOf(Color.TRANSPARENT)
        val contactStyles = ContactStyles(styles)
        fun apply(view: View) {
            val contacts = view.id == Target.CONTACT_TABS
            if (!contacts && view.id != Target.GUILD_HOME_TABS) return
            val strip = container.get(view) as? ViewGroup ?: return
            if (strip.childCount == 0) return
            val active = position.invoke(view) as Int
            val style = styles()
            val p = style.p
            view.surface { it.surface }
            split.invoke(view, false)
            if (contacts) {
                // QQ already slides the underline on selection, and scrolls the active label into view.
                underline.invoke(view, ColorStateList.valueOf(p.primary))
                contactStyles.tabs(view, strip, active)
                seen("Contacts tabs")
                return
            }
            underline.invoke(view, transparent)
            for (i in 0 until strip.childCount) {
                val item = strip.getChildAt(i)
                val fill = if (i == active) p.secondaryContainer else p.surface
                val bg = item.background as? SectionTile
                val outlined = i != active
                if (bg?.palette !== p || bg.fill != fill || bg.outlined != outlined) with(style) {
                    item.paint(SectionTile(
                        p, fill, 24, 3, 4,
                        stroke = if (outlined) p.outline else 0
                    ))
                }
                // Guild allows composite custom tabs. Their own drawing and badges stay in place.
                if (item is TextView) {
                    val color = if (i == active) p.onSecondaryContainer else p.muted
                    if (item.currentTextColor != color) item.setTextColor(color)
                }
            }
            seen("Guild tabs")
        }
        for (type in listOf(base, guild)) for (method in type.declaredMethods) {
            if (method.name == "notifyDataSetChanged" && method.parameterCount == 0 ||
                method.name == "updateTextColor" && method.parameterTypes.contentEquals(arrayOf(int))) {
                bridge.after(method) { receiver, _, result ->
                    attempt { apply(receiver as View) }
                    result
                }
            }
        }
    }

    fun installGuild() {
        val home = "$pkg.guild.homev2."
        for ((path, log) in listOf(
            "discoveryv2.fragment.GuildFrameFragment" to "Guild discovery frame",
            "mainframe.GuildMainFragment" to "Guild server frame",
            "mainframe.GuildWaitGProMainFragment" to "Guild loading page"
        )) attempt {
            fragmentView("$pkg.guild.$path") { root ->
                root.surface { it.surface }
                if (path.endsWith("GuildWaitGProMainFragment")) {
                    val p = styles().p
                    val message = root.findViewById<View>(Target.GUILD_WAIT_TEXT)
                        ?: root.findViewById<View>(Target.GUILD_WAIT_FALLBACK)
                    (message as? TextView)?.apply {
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTextColor(p.muted)
                    }
                }
                seen(log)
            }
        }
        attempt {
            val discovery = loader.loadClass("$pkg.guild.discoveryv2.fragment.DiscoveryMultiTabFragment")
            bridge.after(discovery.getDeclaredMethod("onViewCreatedBeforePartInit",
                View::class.java, Bundle::class.java)) { _, arg, result ->
                if (arg is View) attempt {
                    if (arg.surface { it.surface }) seen("Guild discovery tabs frame")
                }
                result
            }
        }
        val screen = loader.loadClass(home + "fragments.GuildHomeV2Fragment")
        bridge.after(screen.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) { _, arg, result ->
            if (arg is View) attempt {
                if (arg.surface { it.surface }) seen("Guild home")
            }
            result
        }
        attach(home + "views.GuildHomeV2ContentLayout") { root ->
            if (root.surface { it.surface }) seen("Guild home content")
        }
        attach(home + "parts.title.view.GuildHomeV2TitleLayout") { title ->
            title.surface { it.low }
        }
        attach("$pkg.guild.main.channellist.view.GuildContentView") { root ->
            if (root.surface { it.surface }) seen("Guild channel panel")
        }
        attach("$pkg.adapter.QQGuildChannelItemView") { row ->
            val style = styles()
            with(style) { row.paint(SectionTile(p, p.container, 16, 6, 2, select = true)) }
        }
    }

    fun installDynamic() {
        val frame = loader.loadClass("$pkg.leba.Leba")
        bridge.after(frame.getDeclaredMethod("notifyCreateView", LayoutInflater::class.java)) { _, _, result ->
            if (result is View) attempt {
                result.surface { it.surface }
                result.findViewById<View>(Target.DYNAMIC_TITLE)?.surface { it.low }
                seen("Dynamics page")
            }
            result
        }
        val holder = loader.loadClass("$pkg.leba.list.LebaPluginListAdapter\$PluginItemHolder")
        val itemView = holder.getField("itemView")
        val refresh = holder.getDeclaredMethod("o")
        val bind = holder.declaredMethods.single { it.name == "n" && it.parameterCount == 2 }
        for (method in listOf(refresh, bind)) bridge.after(method) { receiver, _, result ->
            attempt {
                val root = itemView.get(receiver) as View
                val style = styles()
                val p = style.p
                val card = root.findViewById<View>(Target.DYNAMIC_CARD) ?: return@attempt
                if ((card.background as? SectionTile)?.palette !== p) with(style) {
                    card.paint(SectionTile(p, p.container, 20, 6, 3))
                }
                root.findViewById<View>(Target.DYNAMIC_CARD_DETAIL)?.surface { it.low }
                (root.findViewById<View>(Target.DYNAMIC_CARD_TITLE) as? TextView)?.apply {
                    if (currentTextColor != p.text) setTextColor(p.text)
                    if (typeface != medium) typeface = medium
                }
                seen("Dynamics cards")
            }
            result
        }
    }

    fun installQzone() {
        for (path in listOf("feedpro.itemview.QzoneBaseFeedProItemView",
            "feedx.itemview.QZoneBaseFeedItemView")) attempt {
            val card = loader.loadClass("com.qzone.reborn.$path")
            var replacing = false
            bridge.after(card.getDeclaredMethod("setBackground", Drawable::class.java)) { receiver, arg, result ->
                if (!replacing && arg is ColorDrawable) attempt {
                    replacing = true
                    try {
                        val style = styles()
                        // Set through the host override so it retains ownership of the cover alpha.
                        with(style) {
                            (receiver as View).paint(SectionTile(p, p.container, 24, 8, 3))
                        }
                        seen(if (path.startsWith("feedpro")) "Qzone FeedPro cards" else "Qzone FeedX cards")
                    } finally {
                        replacing = false
                    }
                }
                result
            }
        }
        for (path in listOf("feedpro.fragment.QzoneFriendFeedProFragment",
            "feedx.fragment.QZoneFriendFeedXFragment")) attempt {
            val screen = loader.loadClass("com.qzone.reborn.$path")
            bridge.after(screen.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) { _, arg, result ->
                if (arg is View) attempt {
                    if (arg.surface { it.surface }) seen("Qzone feed page")
                }
                result
            }
        }
        val frame = loader.loadClass("$pkg.activity.leba.QzoneFrame")
        bridge.after(frame.getDeclaredMethod("notifyCreateView", LayoutInflater::class.java)) { _, _, result ->
            if (result is View) attempt {
                result.surface { it.surface }
                result.findViewById<View>(Target.QZONE_TITLE)?.surface { it.low }
                seen("Qzone frame")
            }
            result
        }
    }
}

internal class SectionTile(
    val palette: Palette,
    val fill: Int,
    radius: Int,
    gutter: Int,
    gap: Int,
    select: Boolean = false,
    val stroke: Int = 0
) : InsetDrawable(
    RippleDrawable(ColorStateList.valueOf(palette.press),
        GradientDrawable().apply {
            cornerRadius = palette.dp(radius).toFloat()
            setColor(fill)
            if (stroke != 0) setStroke(palette.dp(1), stroke)
            if (select) color = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf(android.R.attr.state_activated), intArrayOf()),
                intArrayOf(palette.secondaryContainer, palette.secondaryContainer, fill)
            )
        }, null),
    palette.dp(gutter), palette.dp(gap), palette.dp(gutter), palette.dp(gap)
) {
    val outlined: Boolean get() = stroke != 0

    override fun getPadding(padding: android.graphics.Rect): Boolean {
        padding.setEmpty()
        return false
    }
}
