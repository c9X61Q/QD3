package dev.qd3

import android.animation.ValueAnimator
import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.drawable.InsetDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.TextView
import java.util.WeakHashMap

/** Material presentation for the existing QQ profile drawer and adapter. */
internal class AvatarMenu(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    fun install() {
        val type = loader.loadClass("${Target.PACKAGE}.parts.QQSettingMeMenuPanelPartV3")
        val listField = type.getDeclaredField("e").apply { isAccessible = true }
        val panelField = type.getDeclaredField("d").apply { isAccessible = true }
        val fillerField = type.getDeclaredField("f").apply { isAccessible = true }
        val controllers = WeakHashMap<Any, MenuController>()
        fun style(part: Any) {
            val panel = panelField.get(part) as? ViewGroup ?: return
            val list = listField.get(part) as? ViewGroup ?: return
            if (panel.id != Target.ME_MENU_PANEL || list.id != Target.ME_MENU_LIST || list.parent !== panel) return
            val filler = fillerField.get(part) as? View
            SecondaryStyles(styles()).surface(panel, styles().p.container)
            filler?.let { SecondaryStyles(styles()).surface(it, styles().p.container) }
            if (!controllers.containsKey(part)) controllers[part] = MenuController(list, styles).also { it.install() }
        }
        bridge.after(type.getDeclaredMethod("onInitView", View::class.java)) { part, _, result ->
            attempt { style(part) }
            result
        }
        bridge.after(type.getDeclaredMethod("onPostThemeChanged")) { part, _, result ->
            attempt { style(part) }
            result
        }
        bridge.after(type.getDeclaredMethod("onPartResume", Activity::class.java)) { part, _, result ->
            attempt { style(part); controllers[part]?.requestEntry() }
            result
        }
    }
}

internal object AvatarMenuStyles {
    fun row(view: View, styles: Styles): Boolean {
        val label = view.findViewById<TextView>(Target.ME_MENU_LABEL) ?: return false
        if (view.findViewById<ImageView>(Target.ME_MENU_ICON) == null) return false
        val p = styles.p
        if ((view.background as? AvatarMenuTile)?.palette !== p) with(styles) {
            view.paint(AvatarMenuTile(this))
        }
        val desired = if (view.isEnabled) p.text else mix(p.container, p.text, .38f)
        val s = SecondaryStyles(styles)
        val display = label.resources.displayMetrics
        val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, display)
        if (label.textSize != size) label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        if (label.currentTextColor != desired) label.setTextColor(desired)
        if (label.textAlignment != View.TEXT_ALIGNMENT_VIEW_START) label.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        if (label.maxLines != 2) label.maxLines = 2
        if (label.ellipsize != TextUtils.TruncateAt.END) label.ellipsize = TextUtils.TruncateAt.END
        if (view.minimumHeight < p.dp(56)) view.minimumHeight = p.dp(56)
        view.layoutParams?.takeIf { it.height > 0 }?.let { params ->
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT
            view.layoutParams = params
        }
        view.findViewById<View>(Target.ME_MENU_LABEL_SLOT)?.let { labelSlot ->
            labelSlot.layoutParams?.takeIf { it.height > 0 }?.let { size ->
                size.height = ViewGroup.LayoutParams.WRAP_CONTENT
                labelSlot.minimumHeight = maxOf(labelSlot.minimumHeight, p.dp(48))
                labelSlot.layoutParams = size
            }
        }
        view.findViewById<TextView>(Target.ME_MENU_DETAIL)?.let(s::settingsDetail)
        view.findViewById<ImageView>(Target.ME_MENU_CHEVRON)?.let { arrow ->
            if (arrow.imageTintList?.defaultColor != p.muted) arrow.imageTintList = ColorStateList.valueOf(p.muted)
        }
        // Leave QQ's asynchronously loaded icons and badge hosts intact.
        return true
    }
}

private class AvatarMenuTile(styles: Styles) : InsetDrawable(
    styles.ripple(styles.shape(styles.p.low, 12)), styles.p.dp(8), styles.p.dp(2), styles.p.dp(8), styles.p.dp(2)
) {
    val palette = styles.p
}

private class MenuController(
    private val list: ViewGroup, private val styles: () -> Styles
) : View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private var observer: ViewTreeObserver? = null
    private var animateEntry = true
    private var animation: ValueAnimator? = null

    fun install() {
        list.addOnAttachStateChangeListener(this)
        if (list.isAttachedToWindow) onViewAttachedToWindow(list)
    }

    fun requestEntry() {
        animateEntry = true
        list.invalidate()
    }

    override fun onViewAttachedToWindow(view: View) {
        observer = view.viewTreeObserver.also { it.addOnPreDrawListener(this) }
    }

    override fun onViewDetachedFromWindow(view: View) {
        observer?.takeIf(ViewTreeObserver::isAlive)?.removeOnPreDrawListener(this)
        observer = null
        if (animation != null) {
            animation?.cancel()
            animation = null
            list.alpha = 1f
        }
    }

    override fun onPreDraw(): Boolean {
        if (!list.isShown) return true
        attempt {
            val style = styles()
            SecondaryStyles(style).surface(list, style.p.container)
            var found = false
            for (i in 0 until list.childCount) {
                if (AvatarMenuStyles.row(list.getChildAt(i), style)) found = true
            }
            if (found && animateEntry) {
                animateEntry = false
                if (animation == null && list.alpha == 1f && ValueAnimator.areAnimatorsEnabled()) {
                    animation = ValueAnimator.ofFloat(.85f, 1f).apply {
                        duration = 220
                        interpolator = spring
                        addUpdateListener {
                            list.alpha = (it.animatedValue as Float).coerceAtMost(1f)
                            if (it.animatedFraction >= 1f) animation = null
                        }
                        start()
                    }
                }
            }
        }
        return true
    }
}
