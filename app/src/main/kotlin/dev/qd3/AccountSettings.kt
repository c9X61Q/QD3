package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Button
import android.widget.CompoundButton
import android.widget.RelativeLayout
import android.widget.TextView
import java.util.WeakHashMap

/** Changes the fragment's presentation. The host owns security checks, routes and callbacks. */
internal class AccountSettings(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    fun install() {
        val fragment = loader.loadClass("${Target.PACKAGE}.qqsec.account.AccountSecurityFragment")
        val risk = loader.loadClass("${Target.PACKAGE}.qqsec.account.AccountRiskInfoView")
        val nav = loader.loadClass("com.tencent.biz.qui.quisecnavbar.QUISecNavBar")
        val action = loader.loadClass("com.tencent.biz.qui.quisecnavbar.BaseAction")
        val roles = checkNotNull(action.enumConstants).associateBy { (it as Enum<*>).name }
        val titleRole = roles.getValue("ACTION_CENTER_TEXT")
        val backRole = roles.getValue("ACTION_LEFT_BUTTON")
        val viewOf = nav.getMethod("g", action)
        val itemPackage = "${Target.PACKAGE}.widget.listitem"
        val adapter = loader.loadClass("$itemPackage.QUIListItemAdapter")
        val holder = loader.loadClass("$itemPackage.e")
        val itemView = holder.getField("itemView")
        val adapterOf = fragment.getDeclaredField("x").apply { isAccessible = true }
        val doubleRow = loader.loadClass("$itemPackage.QUIDoubleLineListItem")
        val normalRow = loader.loadClass(Target.QUI_LIST_ITEMS.first())
        val left = normalRow.getMethod("o")
        val right = normalRow.getMethod("p")
        val subtitleOf = left.returnType.getMethod("g")
        val valueOf = right.returnType.getMethod("p")
        val buttonOf = right.returnType.getMethod("h")
        val toggleOf = right.returnType.getMethod("o")
        val active = WeakHashMap<View, Unit>()
        val activeAdapters = WeakHashMap<Any, Unit>()
        val look = AccountSettingsStyles()
        fun bar(view: View) {
            look.appBar(view, viewOf.invoke(view, titleRole) as? TextView, viewOf.invoke(view, backRole) as? ImageView, styles())
        }
        bridge.after(fragment.getDeclaredMethod("onCreateView",
            LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)) { receiver, _, result ->
            if (result is ViewGroup) attempt {
                val list = result.findViewById<View>(Target.SETTINGS_LIST) ?: return@attempt
                val title = result.findViewById<View>(Target.SETTINGS_NAV)?.takeIf(nav::isInstance) ?: return@attempt
                look.page(result, list, styles())
                adapterOf.get(receiver)?.let { activeAdapters[it] = Unit }
                active[title] = Unit
                bar(title)
            }
            result
        }
        bridge.after(nav.getDeclaredMethod("onThemeChanged")) { receiver, _, result ->
            if (receiver is View && active.containsKey(receiver)) attempt { bar(receiver) }
            result
        }
        bridge.after(adapter.getDeclaredMethod("j0", holder, Integer.TYPE)) { receiver, modelHolder, result ->
            if (activeAdapters.containsKey(receiver) && modelHolder != null) attempt {
                val row = itemView.get(modelHolder) as? View ?: return@attempt
                if (!normalRow.isInstance(row)) return@attempt
                val title = row.findViewById<TextView>(Target.SETTINGS_LABEL) ?: return@attempt
                val description = if (doubleRow.isInstance(row)) subtitleOf.invoke(left.invoke(row)) as? TextView else null
                val side = right.invoke(row)
                look.row(row, title, description, valueOf.invoke(side) as? TextView,
                    buttonOf.invoke(side) as? Button, toggleOf.invoke(side) as? CompoundButton, styles())
            }
            result
        }
        val cardFactory = loader.loadClass("${Target.PACKAGE}.qqsec.account.v")
        bridge.after(cardFactory.getDeclaredMethod("G", ViewGroup::class.java)) { _, _, result ->
            if (result is View && risk.isInstance(result)) attempt { look.riskCard(result, styles()) }
            result
        }
        bridge.after(risk.getDeclaredMethod("m", java.lang.Boolean.TYPE, String::class.java)) { receiver, _, result ->
            if (receiver is View) attempt { look.riskCard(receiver, styles()) }
            result
        }
    }
}

internal class AccountSettingsStyles {
    private data class Insets(val paddingStart: Int, val paddingEnd: Int)
    private val listInsets = WeakHashMap<View, Insets>()
    private val cards = WeakHashMap<View, Palette>()
    private val riskLayouts = WeakHashMap<View, Unit>()

    fun page(root: ViewGroup, list: View, styles: Styles) {
        val p = styles.p
        val s = SecondaryStyles(styles)
        s.surface(root)
        s.surface(list)
        val baseline = listInsets.getOrPut(list) { Insets(list.paddingStart, list.paddingEnd) }
        // The immersive top offset and system navigation padding remain owned by QQ.
        list.setPaddingRelative(baseline.paddingStart + p.dp(8), list.paddingTop,
            baseline.paddingEnd + p.dp(8), list.paddingBottom)
    }

    fun appBar(bar: View, title: TextView?, back: ImageView?, styles: Styles) {
        val p = styles.p
        bar.minimumHeight = maxOf(bar.minimumHeight, p.dp(56))
        title?.let {
            SecondaryStyles(styles).title(it)
            if (Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading = true
            it.maxLines = 2
        }
        back?.let {
            it.imageTintList = ColorStateList.valueOf(p.text)
            // The native nav button owns the listener and its measured hit area.
            it.minimumWidth = maxOf(it.minimumWidth, p.dp(48))
            it.minimumHeight = maxOf(it.minimumHeight, p.dp(48))
            it.layoutParams?.let { size ->
                val w = size.width in 1 until p.dp(48)
                val h = size.height in 1 until p.dp(48)
                if (w || h) {
                    if (w) size.width = p.dp(48)
                    if (h) size.height = p.dp(48)
                    it.layoutParams = size
                }
            }
        }
    }

    fun row(
        row: View, title: TextView, description: TextView?, detail: TextView?,
        button: Button?, toggle: CompoundButton?, styles: Styles
    ) {
        val p = styles.p
        row.minimumHeight = maxOf(row.minimumHeight, p.dp(56))
        row.layoutParams?.takeIf { it.height > 0 }?.let { size ->
            size.height = ViewGroup.LayoutParams.WRAP_CONTENT
            row.layoutParams = size
        }
        val top = maxOf(row.paddingTop, p.dp(6))
        val bottom = maxOf(row.paddingBottom, p.dp(6))
        if (top != row.paddingTop || bottom != row.paddingBottom) {
            row.setPaddingRelative(row.paddingStart, top, row.paddingEnd, bottom)
        }
        val typography = SecondaryStyles(styles)
        typography.settingsTitle(title)
        alignStart(title)
        wrap(title)
        description?.takeIf { it.parent != null }?.let {
            typography.settingsDetail(it)
            alignStart(it)
            wrap(it)
        }
        detail?.takeIf { it.parent != null }?.let { typography.settingsDetail(it); wrap(it) }
        button?.takeIf { it.parent != null }?.let {
            typography.textAction(it)
            it.minimumHeight = maxOf(it.minimumHeight, p.dp(48))
            wrap(it)
        }
        toggle?.takeIf { it.parent != null }?.let {
            it.minimumHeight = maxOf(it.minimumHeight, p.dp(48))
            val disabled = mix(p.surface, p.text, .38f)
            if (it.textColors.getColorForState(intArrayOf(-attr.state_enabled), p.text) != disabled ||
                it.textColors.defaultColor != p.text
            ) it.setTextColor(ColorStateList(arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()), intArrayOf(disabled, p.text)))
        }
    }

    private fun wrap(text: TextView) {
        if (text.maxLines == 1) {
            text.isSingleLine = false
            text.maxLines = 2
        }
    }

    private fun alignStart(text: TextView) {
        if (text.textAlignment != View.TEXT_ALIGNMENT_VIEW_START) text.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }

    fun riskCard(card: View, styles: Styles) {
        val p = styles.p
        val label = card.findViewById<TextView>(Target.ACCOUNT_RISK_LABEL)
        val safe = card.findViewById<TextView>(Target.ACCOUNT_RISK_SAFE_LABEL)
        if (label == null || safe == null) return
        if (cards.put(card, p) !== p || card.background == null) with(styles) {
            card.paint(shape(p.container, 24))
        }
        for (item in listOf(label, safe)) {
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            item.typeface = ContactStyles.medium
            // QQ's warning artwork and severity wording stay attached to the native state.
            if (item.currentTextColor != p.text) item.setTextColor(p.text)
            item.maxLines = 2
        }
        arrangeRisk(card, label, safe, p)
    }

    private fun arrangeRisk(card: View, label: TextView, safe: TextView, p: Palette) {
        val content = card.findViewById<RelativeLayout>(Target.ACCOUNT_RISK_CONTENT) ?: return
        val arrow = content.findViewById<ImageView>(Target.ACCOUNT_RISK_CHEVRON) ?: return
        if (label.parent !== content || safe.parent !== content || arrow.parent !== content) return
        val position = arrow.layoutParams as? RelativeLayout.LayoutParams ?: return
        val touch = p.dp(48)
        val resolvedEnd = if (arrow.layoutDirection == View.LAYOUT_DIRECTION_RTL)
            RelativeLayout.LEFT_OF else RelativeLayout.RIGHT_OF
        val alignedToEnd = position.getRule(RelativeLayout.END_OF) == label.id ||
            position.getRule(resolvedEnd) == label.id
        if (!alignedToEnd || position.width != touch || position.height != touch ||
            position.getRule(RelativeLayout.CENTER_VERTICAL) == 0) {
            position.removeRule(RelativeLayout.RIGHT_OF)
            position.removeRule(RelativeLayout.ALIGN_PARENT_TOP)
            position.addRule(RelativeLayout.END_OF, label.id)
            position.addRule(RelativeLayout.CENTER_VERTICAL)
            position.width = touch
            position.height = touch
            position.topMargin = 0
            arrow.layoutParams = position
        }
        arrow.scaleType = ImageView.ScaleType.CENTER_INSIDE
        val innerInset = p.dp(14)
        if (arrow.paddingStart != innerInset || arrow.paddingEnd != innerInset) {
            arrow.setPaddingRelative(innerInset, innerInset, innerInset, innerInset)
        }
        // QQ attaches the same risk-details action to both the label and the chevron.
        // Keep the arrow tappable and expose the named label to accessibility services.
        arrow.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        for (item in listOf(label, safe)) {
            item.minimumHeight = maxOf(item.minimumHeight, touch)
            item.gravity = Gravity.CENTER
            item.maxLines = Int.MAX_VALUE
            item.ellipsize = null
        }
        val art = card.findViewById<View>(Target.ACCOUNT_RISK_ART)
        art?.let { margins(it, p.dp(16), null) }
        margins(content, p.dp(8), p.dp(12))

        fun boundText(width: Int) {
            if (width <= 0) return
            val inner = width - card.paddingStart - card.paddingEnd - p.dp(32)
            val riskWidth = (inner - touch).coerceAtLeast(p.dp(48))
            if (label.maxWidth != riskWidth) label.maxWidth = riskWidth
            if (safe.maxWidth != inner && inner > 0) safe.maxWidth = inner
        }
        boundText(card.width)
        if (riskLayouts.put(card, Unit) == null) {
            card.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                if (right - left != oldRight - oldLeft) boundText(right - left)
            }
        }
    }

    private fun margins(view: View, top: Int, bottom: Int?) {
        val params = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (params.topMargin == top && (bottom == null || params.bottomMargin == bottom)) return
        params.topMargin = top
        if (bottom != null) params.bottomMargin = bottom
        view.layoutParams = params
    }
}
