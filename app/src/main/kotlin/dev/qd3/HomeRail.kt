package dev.qd3

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

/** Scoped to the ViewPager2 home in QQ 17600. Old TabHost and unknown layouts keep their bottom bar. */
internal class HomeRailHook(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    fun install() {
        val frame = loader.loadClass("${Target.PACKAGE}.tab.TabFrameLayout")
        val tabs = loader.loadClass(Target.TAB_LAYOUT)
        val tabAt = tabs.getMethod("k", Integer.TYPE)
        val tagOf = tabAt.returnType.getMethod("h")
        val selected = tabs.getMethod("j")
        val badgeType = loader.loadClass(Target.BADGE_VIEW)
        val hasContent = badgeType.getMethod("hasContent")
        val kind = badgeType.getMethod("getViewType")
        val text = badgeType.getDeclaredField("mText").apply { isAccessible = true }
        var seen = false
        bridge.after(frame.getDeclaredMethod("onFinishInflate")) { receiver, _, result ->
            val root = receiver as? FrameLayout
            if (root?.id != Target.TAB_FRAME) return@after result
            attempt {
                val drag = root.findViewById<FrameLayout>(Target.TAB_DRAG_FRAME) ?: return@attempt
                val pager = drag.findViewById<View>(Target.TAB_PAGER) ?: return@attempt
                val bar = drag.findViewById<ViewGroup>(Target.TABS) ?: return@attempt
                val blur = drag.findViewById<View>(Target.TAB_BLUR) ?: return@attempt
                if (drag.parent !== root || pager.parent !== drag || bar.parent !== drag || blur.parent !== drag ||
                    !tabs.isInstance(bar) || pager.javaClass.name != "androidx.viewpager2.widget.ViewPager2" ||
                    drag.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT
                ) return@attempt
                val overlay = root.findViewById<View>(Target.TAB_OVERLAY)
                HomeRail(root, drag, pager, bar, blur, overlay, styles) {
                    val strip = bar.getChildAt(0) as? ViewGroup ?: return@HomeRail null
                    if (bar.childCount != 1 || strip.childCount !in 3..5) return@HomeRail null
                    val index = selected.invoke(bar) as Int
                    if (index !in 0 until strip.childCount) return@HomeRail null
                    (0 until strip.childCount).map { i ->
                        val tab = strip.getChildAt(i)
                        val item = tabAt.invoke(bar, i) ?: return@HomeRail null
                        val tag = tagOf.invoke(item) as? String ?: return@HomeRail null
                        val mark = when (tag) {
                            "${Target.PACKAGE}.activity.home.Conversation" -> Mark.CHAT
                            "${Target.PACKAGE}.activity.contacts.base.Contacts" -> Mark.PEOPLE
                            "${Target.PACKAGE}.guild.mainframe.GuildFragmentDelegateFrame" -> Mark.FORUM
                            "${Target.PACKAGE}.leba.Leba",
                            "${Target.PACKAGE}.activity.qcircle.QCircleFrame" -> Mark.EXPLORE
                            else -> return@HomeRail null
                        }
                        val label = tab.findViewById<TextView>(Target.TAB_LABEL)
                            ?.text?.toString()?.takeIf(String::isNotBlank) ?: return@HomeRail null
                        val originalBadge = tab.findViewById<View>(Target.TAB_BADGE)
                        var badge: HomeRail.Badge? = null
                        if (originalBadge != null && visibleInTab(originalBadge, tab)) {
                            if (!badgeType.isInstance(originalBadge)) return@HomeRail null
                            if (hasContent.invoke(originalBadge) == true) {
                                val type = kind.invoke(originalBadge) as Int
                                if (type !in 0..5) return@HomeRail null
                                val value = if (type >= 2) text.get(originalBadge) as? String else null
                                if (type >= 2 && (value.isNullOrBlank() || value.length > 5)) return@HomeRail null
                                badge = HomeRail.Badge(value, type % 2 == 0, originalBadge.contentDescription?.toString())
                            }
                        }
                        HomeRail.Destination(tag, tab, label, mark, i == index, badge)
                    }
                }.install()
                if (!seen) {
                    seen = true
                    Log.i("QD3", "Home adaptive navigation observing the ViewPager2 shell")
                }
            }
            result
        }
    }

    private fun visibleInTab(view: View, tab: View): Boolean {
        var child = view
        while (child !== tab) {
            if (child.visibility != View.VISIBLE || child.alpha <= 0f) return false
            child = child.parent as? View ?: return false
        }
        return tab.visibility == View.VISIBLE
    }
}

internal class HomeRail(
    private val root: FrameLayout,
    private val body: FrameLayout,
    private val pager: View,
    private val nativeBar: ViewGroup,
    private val nativeBlur: View,
    private val overlay: View?,
    private val styles: () -> Styles,
    private val destinations: () -> List<Destination>?
) : View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    data class Badge(val value: String?, val error: Boolean, val description: String?)
    data class Destination(
        val key: String, val original: View, val title: String,
        val mark: Mark, val selected: Boolean, val badge: Badge?
    )

    private val rail = LinearLayout(root.context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        visibility = View.GONE
    }
    private val header = control()
    private val scroll = ScrollView(root.context).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = false
    }
    private val items = LinearLayout(root.context).apply { orientation = LinearLayout.VERTICAL }
    private val footer = control()
    private val restore = control().apply { visibility = View.GONE }
    private val buttons = mutableListOf<RailItem>()
    private var observer: ViewTreeObserver? = null
    private var wide = false
    private var expandRequested = false
    private var useBottom = false
    private var lastPalette: Palette? = null
    private var lastExpanded: Boolean? = null
    private var ownedStart: Int? = null
    private var savedStart = 0
    private var hiddenBar = false
    private var hiddenBlur = false
    private var savedImportance = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    private var animateWidth = false
    private var widthTarget: Int? = null
    private var widthAnimation: ValueAnimator? = null
    private val location = IntArray(2)

    fun install() {
        val p = styles().p
        rail.addView(header, p.dp(48), p.dp(48))
        scroll.addView(items, FrameLayout.LayoutParams(-1, -2))
        rail.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        rail.addView(footer, p.dp(48), p.dp(48))
        root.addView(rail, FrameLayout.LayoutParams(p.dp(80), -1, Gravity.START))
        root.addView(restore, FrameLayout.LayoutParams(p.dp(48), p.dp(48), Gravity.END or Gravity.BOTTOM))
        header.setOnClickListener {
            if (wide && rail.isShown) {
                expandRequested = !expandRequested
                animateWidth = true
                updateSafely()
            }
        }
        footer.setOnClickListener { useBottom = true; updateSafely(); restore.requestFocus() }
        restore.setOnClickListener { useBottom = false; updateSafely(); (if (header.isShown) header else footer).requestFocus() }
        root.addOnAttachStateChangeListener(this)
        if (root.isAttachedToWindow) onViewAttachedToWindow(root)
    }

    private fun control() = ImageButton(root.context).apply {
        scaleType = ImageView.ScaleType.CENTER
        isFocusable = true
    }

    private val chinese get() = root.resources.configuration.locales[0].language == "zh"
    private fun words(zh: String, en: String) = if (chinese) zh else en

    override fun onViewAttachedToWindow(v: View) {
        observer = v.viewTreeObserver.also { it.addOnPreDrawListener(this) }
    }

    override fun onViewDetachedFromWindow(v: View) {
        observer?.takeIf(ViewTreeObserver::isAlive)?.removeOnPreDrawListener(this)
        observer = null
        deactivate()
    }

    override fun onPreDraw(): Boolean {
        updateSafely()
        return true
    }

    private fun updateSafely() {
        if (attempt { update(); true } != true) deactivate()
    }

    private fun update() {
        val current = styles()
        val p = current.p
        // A nonzero bottom pad can belong to a QQ skin. QQ may rewrite it to zero while
        // changing skins; preserving the original layout avoids restoring a stale value.
        val canBeWide = root.width >= p.dp(600) && root.height >= p.dp(264) && body.isShown &&
            pager.paddingBottom == 0 &&
            overlay?.isShown != true && nativeBar.alpha > .9f &&
            abs(nativeBar.translationY) < p.dp(8) &&
            (nativeBar.visibility == View.VISIBLE || hiddenBar && nativeBar.visibility == View.INVISIBLE)
        val tabs = if (canBeWide) destinations()?.takeIf { v ->
            v.size in 3..5 && v.count(Destination::selected) == 1 && v.map(Destination::key).distinct().size == v.size
        } else null
        if (tabs == null) {
            deactivate()
            return
        }
        wide = root.width >= p.dp(840)
        val wantsExpanded = wide && expandRequested
        val start = insetPadding()
        if (useBottom) {
            deactivate(hideRestore = false)
            showRestore(current)
            return
        }
        restore.visibility = View.GONE
        val width = p.dp(if (wantsExpanded) 220 else 80) + start.first
        rail.setPaddingIfChanged(start.first, start.second + p.dp(8), 0, start.third + p.dp(8))
        setWidthTarget(width)
        // Switch label placement once the animated rail can fit a horizontal row.
        val expanded = rail.layoutParams.width - start.first >= p.dp(152)
        val restyle = lastPalette !== p || lastExpanded != expanded
        if (restyle) {
            lastPalette = p
            lastExpanded = expanded
            rail.setBackgroundColor(p.surface)
            header.skin(current, Mark.NAV_RAIL)
            footer.skin(current, Mark.NAV_BOTTOM)
            restore.skin(current, Mark.NAV_RAIL)
        }
        header.visibility = if (wide) View.VISIBLE else View.GONE
        if (wide) header.description(if (wantsExpanded) words("收起导航轨", "Collapse navigation rail")
            else words("展开导航轨", "Expand navigation rail"))
        footer.description(words("使用底部导航", "Use bottom navigation"))
        if (Build.VERSION.SDK_INT >= 28 && rail.accessibilityPaneTitle == null) {
            rail.accessibilityPaneTitle = words("首页导航", "Main navigation")
        }
        if (buttons.size != tabs.size || buttons.indices.any { buttons[it].current?.key != tabs[it].key }) {
            val focus = buttons.firstOrNull { it.hasFocus() }?.current?.key
            buttons.clear()
            items.removeAllViews()
            repeat(tabs.size) {
                val item = RailItem(root)
                buttons += item
                items.addView(item, LinearLayout.LayoutParams(-1, -2))
            }
            tabs.indexOfFirst { it.key == focus }.takeIf { it >= 0 }?.let { buttons[it].requestFocus() }
        }
        for (i in tabs.indices) buttons[i].bind(tabs[i], current, expanded, restyle, chinese)
        reserve(rail.layoutParams.width)
        rail.visibility = View.VISIBLE
    }

    private fun setWidthTarget(target: Int) {
        val animate = animateWidth
        animateWidth = false
        if (widthTarget == target) return
        widthTarget = target
        widthAnimation?.cancel()
        widthAnimation = null
        val start = rail.layoutParams.width
        if (start == target || !animate || !ValueAnimator.areAnimatorsEnabled()) {
            setRailWidth(target)
            return
        }
        widthAnimation = ValueAnimator.ofInt(start, target).apply {
            duration = 320
            interpolator = spring
            addUpdateListener {
                setRailWidth((it.animatedValue as Int).coerceIn(minOf(start, target), maxOf(start, target)))
            }
            start()
        }
    }

    private fun setRailWidth(width: Int) {
        val params = rail.layoutParams
        if (params.width != width) {
            params.width = width
            rail.layoutParams = params
            // Move the host with the rail in the same layout pass.
            if (rail.isShown) reserve(width)
        }
    }

    private fun reserve(width: Int) {
        val p = body.layoutParams as FrameLayout.LayoutParams
        if (ownedStart == null || p.marginStart != ownedStart) savedStart = p.marginStart
        val next = savedStart + width
        if (p.marginStart != next) {
            p.marginStart = next
            body.layoutParams = p
        }
        ownedStart = next
        if (nativeBar.visibility == View.VISIBLE) {
            if (!hiddenBar) savedImportance = nativeBar.importantForAccessibility
            hiddenBar = true
            nativeBar.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            nativeBar.visibility = View.INVISIBLE
        }
        if (nativeBlur.visibility == View.VISIBLE) {
            hiddenBlur = true
            nativeBlur.visibility = View.INVISIBLE
        }
    }

    private fun deactivate(hideRestore: Boolean = true) {
        widthAnimation?.cancel()
        widthAnimation = null
        widthTarget = null
        animateWidth = false
        if (rail.visibility != View.GONE) rail.visibility = View.GONE
        if (hideRestore && restore.visibility != View.GONE) restore.visibility = View.GONE
        ownedStart?.let { applied ->
            val params = body.layoutParams as? FrameLayout.LayoutParams
            if (params?.marginStart == applied) {
                params.marginStart = savedStart
                body.layoutParams = params
            }
            ownedStart = null
        }
        if (hiddenBar) {
            if (nativeBar.visibility == View.INVISIBLE) nativeBar.visibility = View.VISIBLE
            nativeBar.importantForAccessibility = savedImportance
            hiddenBar = false
        }
        if (hiddenBlur) {
            if (nativeBlur.visibility == View.INVISIBLE) nativeBlur.visibility = View.VISIBLE
            hiddenBlur = false
        }
    }

    private fun showRestore(styles: Styles) {
        val p = styles.p
        if (lastPalette !== p || restore.background == null) restore.skin(styles, Mark.NAV_RAIL)
        restore.description(words("恢复侧边导航", "Restore side navigation"))
        val params = restore.layoutParams as FrameLayout.LayoutParams
        val bottom = nativeBar.height + p.dp(8)
        if (params.bottomMargin != bottom || params.marginEnd != p.dp(8)) {
            params.marginEnd = p.dp(8)
            params.bottomMargin = bottom
            restore.layoutParams = params
        }
        restore.visibility = View.VISIBLE
    }

    private fun insetPadding(): Triple<Int, Int, Int> {
        if (Build.VERSION.SDK_INT < 30) return Triple(0, 0, 0)
        val insets = root.rootWindowInsets?.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        ) ?: return Triple(0, 0, 0)
        root.getLocationInWindow(location)
        val decor = root.rootView
        val right = decor.width - location[0] - root.width
        val start = if (root.layoutDirection == View.LAYOUT_DIRECTION_RTL) insets.right - right
            else insets.left - location[0]
        return Triple(start.coerceAtLeast(0), (insets.top - location[1]).coerceAtLeast(0),
            (insets.bottom - (decor.height - location[1] - root.height)).coerceAtLeast(0))
    }

    private fun ImageButton.skin(styles: Styles, mark: Mark) {
        val p = styles.p
        setImageDrawable(Symbol(mark, p.text, width = p.dp(24)))
        background = styles.ripple(styles.shape(p.high, 24))
    }

    private fun ImageButton.description(text: String) {
        if (contentDescription == text) return
        contentDescription = text
        tooltipText = text
    }

    private class RailItem(root: View) : LinearLayout(root.context) {
        var current: Destination? = null
            private set
        private var itemPalette: Palette? = null
        private var itemExpanded = false
        private val spot = FrameLayout(context)
        private val icon = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER }
        private val bubble = TextView(context).apply { gravity = Gravity.CENTER; maxLines = 1 }
        private val label = TextView(context).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }

        init {
            isFocusable = true
            gravity = Gravity.CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            spot.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            label.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(spot)
            addView(label)
            spot.addView(icon)
            spot.addView(bubble)
            setOnClickListener { current?.original?.takeIf { it.isEnabled && it.isAttachedToWindow }?.performClick() }
        }

        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = "android.widget.Button"
            info.isSelected = isSelected
        }

        fun bind(value: Destination, styles: Styles, expanded: Boolean, restyle: Boolean, chinese: Boolean) {
            val p = styles.p
            val old = current
            current = value
            val keyChanged = itemPalette !== p || itemExpanded != expanded || restyle
            if (keyChanged) {
                itemPalette = p
                itemExpanded = expanded
                orientation = if (expanded) HORIZONTAL else VERTICAL
                gravity = if (expanded) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
                minimumHeight = p.dp(if (expanded) 64 else 68)
                setPaddingRelative(p.dp(if (expanded) 16 else 4), p.dp(4), p.dp(if (expanded) 16 else 4), p.dp(4))
                spot.layoutParams = LayoutParams(p.dp(if (expanded) 32 else 72), p.dp(36))
                val iconWidth = p.dp(24)
                icon.layoutParams = FrameLayout.LayoutParams(iconWidth, iconWidth, Gravity.CENTER)
                spot.background = if (expanded) null else Selection(p, maxWidthDp = 56).apply {
                    alignToIcon(p.dp(18).toFloat(), p.dp(36))
                }
                label.layoutParams = if (expanded) LayoutParams(0, -2, 1f).apply { marginStart = p.dp(8) }
                    else LayoutParams(-1, -2)
                label.gravity = if (expanded) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
                label.textAlignment = if (expanded) View.TEXT_ALIGNMENT_VIEW_START else View.TEXT_ALIGNMENT_CENTER
                label.textSize = if (expanded) 14f else 12f
                label.typeface = ContactStyles.medium
                (bubble.parent as? ViewGroup)?.removeView(bubble)
                if (expanded) addView(bubble) else spot.addView(bubble)
                background = RippleDrawable(ColorStateList.valueOf(p.press),
                    if (expanded) Selection(p, fullWidth = true) else null, styles.shape(p.surface, 28))
            }
            val enabled = value.original.isEnabled
            if (keyChanged || old?.mark != value.mark || old.selected != value.selected || isEnabled != enabled) {
                val ink = when {
                    !enabled -> mix(p.surface, p.text, .38f)
                    value.selected -> p.onSecondaryContainer
                    else -> p.muted
                }
                icon.setImageDrawable(Symbol(value.mark, ink,
                    width = p.dp(24), filled = value.selected))
                label.setTextColor(if (enabled && value.selected && !expanded) p.text else ink)
            }
            if (label.text != value.title) label.text = value.title
            if (isSelected != value.selected) isSelected = value.selected
            if (spot.isSelected != value.selected) spot.isSelected = value.selected
            if (isEnabled != enabled) isEnabled = enabled
            val long = value.original.isLongClickable
            if (isLongClickable != long) {
                if (long) setOnLongClickListener { current?.original?.performLongClick() == true }
                else { setOnLongClickListener(null); isLongClickable = false }
            }
            if (keyChanged || old?.badge != value.badge) {
                val badge = value.badge
                bubble.visibility = if (badge == null) View.GONE else View.VISIBLE
                if (badge != null) {
                    val valueText = badge.value
                    bubble.text = valueText
                    val pad = if (valueText == null) 0 else p.dp(4)
                    bubble.setPadding(pad, 0, pad, 0)
                    bubble.textSize = 10f
                    bubble.minWidth = 0
                    bubble.minHeight = if (valueText == null) 0 else p.dp(16)
                    bubble.setTextColor(if (badge.error) p.onError else p.onSecondaryContainer)
                    bubble.background = styles.shape(if (badge.error) p.error else p.secondaryContainer, 12)
                    bubble.layoutParams = if (expanded) {
                        val size = if (valueText == null) p.dp(8) else -2
                        LayoutParams(size, size).apply { marginStart = p.dp(8) }
                    } else if (valueText == null)
                        FrameLayout.LayoutParams(p.dp(8), p.dp(8), Gravity.TOP or Gravity.END).apply { marginEnd = p.dp(12) }
                    else FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END)
                }
            }
            val announcement = value.badge?.let { badge ->
                badge.description?.takeIf(String::isNotBlank) ?: badge.value
                    ?: if (chinese) "有未读" else "Unread"
            }
            val nativeMeaning = value.original.contentDescription?.toString()?.takeIf(String::isNotBlank) ?: value.title
            val description = if (announcement.isNullOrBlank() || announcement in nativeMeaning) nativeMeaning
                else "$nativeMeaning · $announcement"
            if (contentDescription != description) contentDescription = description
            if (tooltipText != value.title) tooltipText = value.title
        }
    }
}

private fun View.setPaddingIfChanged(start: Int, top: Int, end: Int, bottom: Int) {
    if (paddingStart != start || paddingTop != top || paddingEnd != end || paddingBottom != bottom) {
        setPaddingRelative(start, top, end, bottom)
    }
}
