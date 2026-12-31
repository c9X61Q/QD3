package dev.qd3

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/** Uses the distance QQ's header already scrolls, without consuming any of its gestures. */
internal class ContactsAppBar(private val styles: () -> Styles) {
    private val active = WeakHashMap<View, WeakReference<Binding>>()

    fun bind(pane: View) {
        val existing = active[pane]?.get()
        if (existing != null) {
            existing.refresh()
            return
        }
        val bar = pane.findViewById<View>(Target.CONTACT_APP_BAR) ?: return
        val scroll = pane.findViewById<View>(Target.CONTACT_SCROLL) ?: return
        val title = bar.findViewById<TextView>(Target.CONTACT_TITLE) ?: return
        val header = scroll.findViewById<LinearLayout>(Target.CONTACT_HEADER)
        val search = header?.findViewById<View>(Target.CONTACT_SEARCH)
        val expanded = if (search?.parent === header && header != null &&
            header.orientation == LinearLayout.VERTICAL && !title.isClickable && !title.isFocusable
        ) TextView(header.context).also {
            it.visibility = View.GONE
            it.maxLines = 2
            it.ellipsize = TextUtils.TruncateAt.END
            it.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            it.typeface = ContactStyles.emphasized
            header.addView(it, header.indexOfChild(search), LinearLayout.LayoutParams(-1, -2))
        } else null
        val binding = Binding(pane, bar, scroll, title, expanded, search)
        active[pane] = WeakReference(binding)
        scroll.addOnAttachStateChangeListener(binding)
        if (scroll.isAttachedToWindow) binding.onViewAttachedToWindow(scroll)
        binding.refresh()
    }

    private inner class Binding(
        private val pane: View, private val bar: View, private val scroll: View,
        private val title: TextView, private val expanded: TextView?, private val search: View?
    ) : View.OnAttachStateChangeListener, ViewTreeObserver.OnGlobalLayoutListener,
        ViewTreeObserver.OnScrollChangedListener {
        private val chrome = bar.findViewById<View>(Target.CONTACT_APP_BAR_CONTENT)
        private val nativeAdd = bar.findViewById<View>(Target.CONTACT_ADD)
        private val nativeImportance = title.importantForAccessibility
        private val nativeAlpha = title.alpha
        private var observer: ViewTreeObserver? = null
        private var palette: Palette? = null
        private val shortcut: ImageButton? = createShortcut()

        private fun createShortcut(): ImageButton? {
            if (expanded == null || search == null) return null
            val row = title.parent as? RelativeLayout ?: return null
            val add = nativeAdd ?: return null
            if (add.parent !== row) return null
            val addParams = add.layoutParams as? RelativeLayout.LayoutParams ?: return null
            if (listOf(RelativeLayout.ALIGN_PARENT_END, RelativeLayout.ALIGN_PARENT_RIGHT,
                    RelativeLayout.ALIGN_PARENT_LEFT).none { addParams.getRule(it) != 0 }) return null
            return ImageButton(row.context).apply {
                visibility = View.GONE
                scaleType = ImageView.ScaleType.CENTER
                isFocusable = true
                setOnClickListener { button ->
                    if (!button.isShown || !search.isShown) return@setOnClickListener
                    val accessibilityFocus = button.createAccessibilityNodeInfo().isAccessibilityFocused
                    val keyboardFocus = button.isFocused
                    scroll.scrollTo(0, 0)
                    search.post {
                        if (keyboardFocus && search.isFocusable) search.requestFocus()
                        if (accessibilityFocus) search.performAccessibilityAction(
                            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
                    }
                }
                val size = styles().p.dp(48)
                row.addView(this, RelativeLayout.LayoutParams(size, size).apply {
                    addRule(RelativeLayout.ALIGN_PARENT_LEFT)
                    addRule(RelativeLayout.CENTER_VERTICAL)
                })
            }
        }

        fun refresh() {
            val style = styles()
            val p = style.p
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            title.typeface = ContactStyles.emphasized
            if (title.currentTextColor != p.text) title.setTextColor(p.text)
            expanded?.apply {
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                minimumHeight = p.dp(52)
                setPaddingRelative(p.dp(16), p.dp(2), p.dp(16), p.dp(8))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                setTextColor(p.text)
            }
            if (palette !== p) {
                palette = p
                shortcut?.apply {
                    val size = p.dp(48)
                    if (layoutParams.width != size) layoutParams = layoutParams.apply { width = size; height = size }
                    background = style.ripple(style.shape(Color.TRANSPARENT, 24))
                    setImageDrawable(Symbol(Mark.SEARCH, p.text, width = p.dp(24), maximumSize = p.dp(24)))
                }
            }
            val chinese = pane.resources.configuration.locales[0].language == "zh"
            shortcut?.contentDescription = if (chinese) "返回联系人搜索框" else "Go to contacts search"
            update()
        }

        private fun update() {
            val p = styles().p
            val y = scroll.scrollY
            val color = if (y > 0) p.container else p.surface
            if ((bar.background as? ColorDrawable)?.color != color) bar.setBackgroundColor(color)
            if (chrome != null && (chrome.background as? ColorDrawable)?.color != color)
                chrome.setBackgroundColor(color)
            val heading = expanded ?: return
            // The title takes extra space only when the content viewport can accommodate it.
            val viewport = pane.height.takeIf { it > 0 } ?: p.dp(pane.resources.configuration.screenHeightDp)
            val flexible = viewport >= p.dp(480) && bar.visibility == View.VISIBLE &&
                title.visibility == View.VISIBLE && !title.text.isNullOrBlank()
            val wanted = if (flexible) View.VISIBLE else View.GONE
            if (heading.visibility != wanted) heading.visibility = wanted
            if (flexible && !TextUtils.equals(heading.text, title.text)) heading.text = title.text
            val extent = maxOf(heading.height, heading.minimumHeight).toFloat()
            val progress = (y / extent).coerceIn(0f, 1f)
            val compact = !flexible || progress >= .65f
            val compactAlpha = if (!flexible) nativeAlpha else
                nativeAlpha * ((progress - .48f) / .28f).coerceIn(0f, 1f)
            if (title.alpha != compactAlpha) title.alpha = compactAlpha
            heading.syncImportance(!compact)
            val compactImportance = if (compact) nativeImportance else View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (title.importantForAccessibility != compactImportance) title.importantForAccessibility = compactImportance
            if (Build.VERSION.SDK_INT >= 28 && !title.isAccessibilityHeading) title.isAccessibilityHeading = true
            shortcut?.let { button ->
                val add = nativeAdd ?: return@let
                val row = add.parent as? View ?: return@let
                val addOnLeft = add.left + add.right < row.width
                val gap = if (addOnLeft) title.left - add.right else add.left - title.right
                val searchBottom = search?.let { it.bottom + ((it.parent as? View)?.top ?: 0) } ?: 0
                val shows = compact && y >= searchBottom && y > 0 && search?.isShown == true && add.isShown &&
                    gap >= p.dp(52) && row.height >= p.dp(48)
                if (shows) {
                    // QQ can anchor its end action to a relative or a physical edge.
                    val desiredLeft = if (addOnLeft) add.right else add.left - p.dp(48)
                    val offset = (desiredLeft - button.left).toFloat()
                    if (button.translationX != offset) button.translationX = offset
                }
                val visibility = if (shows) View.VISIBLE else View.GONE
                if (button.visibility != visibility) button.visibility = visibility
            }
        }

        private fun View.syncImportance(important: Boolean) {
            val requested = if (important) View.IMPORTANT_FOR_ACCESSIBILITY_YES else View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (importantForAccessibility != requested) importantForAccessibility = requested
        }

        override fun onGlobalLayout() = update()
        override fun onScrollChanged() = update()
        override fun onViewAttachedToWindow(view: View) {
            observer = view.viewTreeObserver.also {
                it.addOnGlobalLayoutListener(this)
                it.addOnScrollChangedListener(this)
            }
            refresh()
        }

        override fun onViewDetachedFromWindow(view: View) {
            observer?.takeIf(ViewTreeObserver::isAlive)?.let {
                it.removeOnGlobalLayoutListener(this)
                it.removeOnScrollChangedListener(this)
            }
            observer = null
        }
    }
}
