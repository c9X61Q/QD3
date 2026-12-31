package dev.qd3

import android.os.Looper
import android.util.Log
import android.view.View
import java.lang.reflect.Executable

/** Bound to the NT chat implementation in QQ 17600. No Ark payload is inspected. */
internal class ArkCards(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    styles: () -> Styles
) {
    private val ui = ArkStyles(styles)
    private val prefix = Target.PACKAGE + ".aio.msglist.holder.component.ark."

    fun installPlaceholders() {
        val card = loader.loadClass(prefix + "view.ArkAppView")
        val panelField = card.getDeclaredField("d").apply { isAccessible = true }
        val implField = card.getField("mViewImpl")
        val getModel = implField.type.getMethod("getViewModel")
        val getScriptType = getModel.returnType.getMethod("GetAppScriptType")
        val loading = card.getDeclaredMethod("onLoading")
        val failed = card.getDeclaredMethod("onLoadFailed", String::class.java, Integer.TYPE, Boolean::class.java)
        val success = card.getDeclaredMethod("onLoadSuccess")
        var seen = false

        fun find(view: View) = panel(view, panelField.get(view) as? View)

        fun render(panel: View, state: ArkPlaceholder, hasModel: Boolean = false) {
            if (ui.placeholder(panel, state, hasModel) && !seen) {
                seen = true
                Log.i("QD3", "NT Ark placeholder styled")
            }
        }
        after(loading) { v, _ ->
            find(v)?.let { render(it, ArkPlaceholder.LOADING) }
        }
        after(failed, 1) { v, error ->
            val panel = find(v) ?: return@after
            val model = getModel.invoke(implField.get(v))
            // A script reload runs onLoading instead of either failure layout.
            if (model != null && getScriptType.invoke(model) == 2) return@after
            render(panel, if (error == -5) ArkPlaceholder.OFFLINE else ArkPlaceholder.FAILURE, model != null)
        }
        after(success) { v, _ ->
            // The host can retain the placeholder when success precedes the first valid size.
            find(v)?.takeIf { it.visibility == View.GONE }?.let(ui::restorePlaceholder)
        }
    }

    fun installFrame() {
        val card = loader.loadClass(prefix + "view.ArkAppView")
        val panelField = card.getDeclaredField("d").apply { isAccessible = true }
        val container = loader.loadClass(prefix + "view.ArkAppContainer")
        val panelType = loader.loadClass(prefix + "ArkAppLoadLayout")
        val impl = card.getField("mViewImpl")
        val border = impl.type.getField("mBorderType")
        val bind = card.getDeclaredMethod("b", container, panelType, Boolean::class.java)
        var seen = false
        after(bind, 1) { v, arg ->
            val current = panelField.get(v)
            val round = arg === current && panel(v, current as? View) != null &&
                impl.get(v)?.let { border.getInt(it) == 1 } == true
            if (ui.frame(v, round) && !seen) {
                seen = true
                Log.i("QD3", "NT Ark rounded frame styled")
            }
        }
    }

    private fun panel(card: View, panel: View?): View? {
        if (card.id != Target.AIO_ARK_VIEW || panel?.id != Target.AIO_ARK_PLACEHOLDER) return null
        val parent = panel.parent ?: return null
        return panel.takeIf { (card.parent as? View)?.parent === parent }
    }

    private fun after(method: Executable, index: Int = 0, apply: (View, Any?) -> Unit) {
        bridge.after(method, index) { receiver, arg, result ->
            if (receiver is View && Looper.myLooper() == Looper.getMainLooper())
                attempt { apply(receiver, arg) }
            result
        }
    }
}
