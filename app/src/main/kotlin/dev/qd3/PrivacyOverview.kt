package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.provider.Settings
import android.text.Layout
import android.text.Layout.BREAK_STRATEGY_BALANCED
import android.text.Layout.BREAK_STRATEGY_SIMPLE
import android.text.TextUtils
import android.text.TextPaint
import android.text.StaticLayout
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView

/** Adapts the first-run policy overview without replacing QQ's text, links or choices. */
internal object PrivacyOverview {
    @android.annotation.SuppressLint("ResourceType")
    fun apply(root: View, styles: Styles): Boolean {
        if (root !is RelativeLayout) return false
        val title = root.findViewById<TextView>(Target.DIALOG_TITLE) ?: return false
        val expected = root.resources.getText(Target.PRIVACY_OVERVIEW_TITLE)
        if (!TextUtils.equals(title.text, expected) || title.parent !== root) return false
        val body = root.findViewById<LinearLayout>(Target.DIALOG_BODY) ?: return false
        val message = body.findViewById<TextView>(Target.DIALOG_TEXT) ?: return false
        val actions = root.findViewById<LinearLayout>(Target.DIALOG_ACTIONS) ?: return false
        val negative = actions.findViewById<TextView>(Target.DIALOG_LEFT) ?: return false
        val positive = actions.findViewById<TextView>(Target.DIALOG_RIGHT) ?: return false
        val oldScroll = message.parent as? BodyScroll
        val bodyChild = oldScroll ?: message
        if (body.parent !== root || actions.parent !== root || bodyChild.parent !== body ||
            negative.parent !== actions || positive.parent !== actions ||
            message.visibility != View.VISIBLE || negative.visibility != View.VISIBLE ||
            positive.visibility != View.VISIBLE ||
            (0 until body.childCount).any { body.getChildAt(it) !== bodyChild && body.getChildAt(it).visibility == View.VISIBLE }
        ) return false

        val p = styles.p
        val resources = root.resources
        val hostScale = resources.configuration.fontScale
        val systemScale = Settings.System.getFloat(root.context.contentResolver, Settings.System.FONT_SCALE, hostScale)
        // QQ supplies its own font scale for this Activity. Preserve a larger system accessibility choice.
        val scale = maxOf(hostScale, systemScale)
        val typeMetrics = if (scale > hostScale) {
            root.context.createConfigurationContext(Configuration().apply { fontScale = scale }).resources.displayMetrics
        } else resources.displayMetrics
        fun pixels(sp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, typeMetrics)
        with(styles) { root.paint(shape(p.high, 28)) }
        val shortWindow = root.resources.configuration.screenHeightDp in 1..430
        val outerTop = p.dp(if (shortWindow) 16 else 24)
        val outerBottom = p.dp(if (shortWindow) 8 else 16)
        val inset = p.dp(24)
        val width = root.resources.configuration.screenWidthDp.takeIf { it > 0 }
            ?.let { p.dp((it - 48).coerceIn(192, 352)) } ?: p.dp(304)
        root.layoutParams = root.layoutParams.apply { this.width = width }
        root.setPaddingRelative(0, outerTop, 0, outerBottom)
        dMargins(title, inset, p.dp(if (shortWindow) 8 else 12))
        dMargins(body, inset, p.dp(if (shortWindow) 8 else 16))
        root.findViewById<View>(Target.DIALOG_DIVIDER)?.visibility = View.GONE
        actions.findViewById<View>(Target.DIALOG_ACTION_DIVIDER)?.visibility = View.GONE
        (actions.layoutParams as RelativeLayout.LayoutParams).let { lp ->
            lp.addRule(RelativeLayout.BELOW, Target.DIALOG_BODY)
            actions.layoutParams = lp
        }
        actions.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        actions.setPaddingRelative(inset, 0, inset, 0)

        title.setSingleLine(false)
        title.maxLines = Int.MAX_VALUE
        title.ellipsize = null
        title.gravity = Gravity.START or Gravity.TOP
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, pixels(24f))
        title.typeface = ContactStyles.medium
        title.breakStrategy = BREAK_STRATEGY_BALANCED
        title.setTextColor(p.text)
        if (Build.VERSION.SDK_INT >= 28) title.isAccessibilityHeading = true

        message.setTextSize(TypedValue.COMPLEX_UNIT_PX, pixels(14f))
        message.setHorizontallyScrolling(false)
        message.breakStrategy = BREAK_STRATEGY_SIMPLE
        message.justificationMode = Layout.JUSTIFICATION_MODE_NONE
        message.setPaddingRelative(message.paddingStart, message.paddingTop,
            maxOf(message.paddingEnd, p.dp(4)), message.paddingBottom)
        val bodyExtra = pixels(20f) - message.paint.fontSpacing
        message.setLineSpacing(bodyExtra.coerceAtLeast(0f), 1f)
        message.setTextColor(p.muted)
        message.setLinkTextColor(p.primary)
        if (oldScroll == null) {
            val position = body.indexOfChild(message)
            val scroll = BodyScroll(message, title, actions)
            body.removeViewAt(position)
            body.addView(scroll, position, LinearLayout.LayoutParams(-1, -2))
            message.maxHeight = Int.MAX_VALUE
            message.isVerticalScrollBarEnabled = false
            scroll.addView(message, FrameLayout.LayoutParams(-1, -2))
        }

        val labelColors = ColorStateList(
            arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()),
            intArrayOf(mix(p.high, p.text, .38f), p.primary)
        )
        for (button in listOf(negative, positive)) {
            with(styles) { button.paint(ripple(shape(Color.TRANSPARENT, 24))) }
            button.setSingleLine(false)
            button.ellipsize = null
            button.maxLines = Int.MAX_VALUE
            button.setTextSize(TypedValue.COMPLEX_UNIT_PX, pixels(14f))
            button.typeface = ContactStyles.medium
            button.setTextColor(labelColors)
            button.minimumWidth = p.dp(64)
            button.minWidth = p.dp(64)
            button.minimumHeight = p.dp(48)
            button.minHeight = p.dp(48)
            button.setPaddingRelative(p.dp(12), p.dp(6), p.dp(12), p.dp(6))
            button.gravity = Gravity.CENTER
            button.layoutParams = (button.layoutParams as LinearLayout.LayoutParams).apply {
                this.width = ViewGroup.LayoutParams.WRAP_CONTENT
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                weight = 0f
            }
        }
        val actionWidth = width - 2 * inset
        val actionsWrap = listOf(negative, positive).sumOf {
            maxOf(p.dp(64), Layout.getDesiredWidth(it.text, it.paint).toInt() + p.dp(25))
        } + p.dp(8) > actionWidth
        actions.orientation = if (actionsWrap) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        negative.layoutParams = (negative.layoutParams as LinearLayout.LayoutParams).apply {
            marginEnd = if (actionsWrap) 0 else p.dp(8)
            bottomMargin = if (actionsWrap) p.dp(4) else 0
        }
        return true
    }

    private fun dMargins(view: View, horizontal: Int, bottom: Int) {
        val lp = view.layoutParams as RelativeLayout.LayoutParams
        lp.marginStart = horizontal
        lp.marginEnd = horizontal
        lp.topMargin = 0
        lp.bottomMargin = bottom
        view.layoutParams = lp
    }

    private class BodyScroll(message: TextView, private val title: TextView, private val actions: LinearLayout) :
        ScrollView(message.context) {
        init {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            scrollBarStyle = View.SCROLLBARS_INSIDE_INSET
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val config = resources.configuration
            val density = resources.displayMetrics.density
            fun dp(value: Int) = (value * density + .5f).toInt()
            val bodyWidth = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(dp(100))
            val titleHeight = StaticLayout.Builder
                .obtain(title.text, 0, title.text.length, TextPaint(title.paint), bodyWidth)
                .setIncludePad(title.includeFontPadding)
                .setBreakStrategy(title.breakStrategy)
                .build().height
            val actionWidth = bodyWidth + actions.paddingStart + actions.paddingEnd
            actions.measure(MeasureSpec.makeMeasureSpec(actionWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            val windowHeight = if (config.screenHeightDp > 0) dp(config.screenHeightDp)
                else resources.displayMetrics.heightPixels
            // Keep the actions in reach while the text itself may scroll.
            val limit = (windowHeight - titleHeight - actions.measuredHeight - dp(108))
                .coerceIn(dp(48), dp(432))
            val available = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) limit
                else minOf(limit, MeasureSpec.getSize(heightMeasureSpec))
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST))
        }
    }
}
