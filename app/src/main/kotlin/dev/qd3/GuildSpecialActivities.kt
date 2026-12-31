package dev.qd3

import android.util.Log
import android.widget.FrameLayout
import android.widget.LinearLayout

/** After QQ has applied card sizes, data, visibility and exposure tracking for this section. */
internal class GuildSpecialActivities(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val component = GuildSpecialActivityStyles()
    private var reported = false

    fun install() {
        val pkg = Target.PACKAGE + ".guild.discoveryv2.content.view.specialactivity."
        val row = loader.loadClass(pkg + "SpecialActivityCardLinearLayout").asSubclass(LinearLayout::class.java)
        val card = loader.loadClass(pkg + "SpecialActivityCardView").asSubclass(FrameLayout::class.java)
        bridge.after(row.getDeclaredMethod("a")) { receiver, _, result ->
            if (receiver is LinearLayout && receiver.id == Target.DISCOVERY_SPECIAL_ROW) attempt {
                val failure = receiver.resources.getColor(Target.DISCOVERY_SPECIAL_COVER_FAILURE, receiver.context.theme)
                if (component.update(receiver, styles(), failure, card::isInstance) && !reported) {
                    reported = true
                    Log.i("QD3", "Guild discovery special activities styled")
                }
            }
            result
        }
    }
}
