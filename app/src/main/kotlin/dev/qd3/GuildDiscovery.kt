package dev.qd3

import android.content.res.ColorStateList
import android.util.Log
import android.view.View

/** Native Views inside DiscoveryMultiTabFragment on QQ 9.5.5. No feed models are read. */
internal class GuildDiscovery(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val discovery = Target.PACKAGE + ".guild.discoveryv2."
    private val logged = mutableSetOf<String>()

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "Guild discovery $name styled")
    }

    fun installFab() {
        val type = loader.loadClass(discovery + "parts.DiscoverPublishFabPart")
        val shadow = loader.loadClass(Target.PACKAGE + ".guild.widget.shadow.GuildShadowLayout")
        val corner = shadow.getDeclaredField("o").apply {
            check(this.type == java.lang.Float.TYPE)
            isAccessible = true
        }
        val shadowColor = shadow.getDeclaredField("d").apply {
            check(this.type == ColorStateList::class.java)
            isAccessible = true
        }
        val shadowFill = shadow.getDeclaredField("f").apply {
            check(this.type == ColorStateList::class.java)
            isAccessible = true
        }
        bridge.after(type.getDeclaredMethod("onInitView", View::class.java)) { _, arg, old ->
            attempt {
                (arg as? View)?.findViewById<View>(Target.DISCOVERY_FAB_WRAPPER)?.let {
                    val theme = styles()
                    if (shadow.isInstance(it) && GuildDiscoveryStyles(theme).fab(it)) {
                        // The outer View both draws the shadow and clips the real button.
                        corner.setFloat(it, theme.p.dp(16).toFloat())
                        shadowColor.set(it, ColorStateList.valueOf(0x30000000))
                        shadowFill.set(it, ColorStateList.valueOf(theme.p.primaryContainer))
                        it.invalidate()
                        seen("publish button")
                    }
                }
            }
            old
        }
    }

    fun installGuide() {
        val type = loader.loadClass(discovery + "publishguide.PublishGuidePopoverPart")
        // na() force-lays out the bound content tree via oa() immediately before measuring it.
        bridge.after(type.getDeclaredMethod("oa", View::class.java)) { _, arg, old ->
            if (arg is View && arg.id == Target.DISCOVERY_GUIDE_ACTION) attempt {
                if (GuildDiscoveryStyles(styles()).guideAction(arg)) seen("publish guide")
            }
            old
        }
    }

    fun installGuideShape() {
        val background = loader.loadClass(discovery + "publishguide.PublishGuidePopoverBgView")
        val side = loader.loadClass(discovery + "publishguide.PublishGuidePopoverBgView\$ArrowSide")
        val corner = background.getDeclaredField("d").apply {
            check(type == java.lang.Float.TYPE)
            isAccessible = true
        }
        val float = java.lang.Float.TYPE
        bridge.after(background.getDeclaredMethod("c", side, float, float, float)) { receiver, _, old ->
            if (receiver is View && receiver.id == Target.DISCOVERY_GUIDE_BACKGROUND) attempt {
                // c() already marks QQ's path dirty. The same radius is used to clamp the arrow.
                corner.setFloat(receiver, styles().p.dp(12).toFloat())
            }
            old
        }
    }

    fun installHotCards() {
        val section = discovery + "content.recommend.section."
        val holder = loader.loadClass(section + "RecommendHotEventAdapter\$ViewHolder")
        val data = loader.loadClass(section + "aw")
        val root = holder.getField("itemView")
        bridge.after(holder.getDeclaredMethod("m", Integer.TYPE, data)) { receiver, _, old ->
            attempt {
                val card = root.get(receiver) as? View
                if (card != null && GuildDiscoveryStyles(styles()).hotCard(card)) seen("hot event card")
            }
            old
        }
    }
}
