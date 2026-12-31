package dev.qd3

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView

/** Keeps QQ's recommendation adapter and its separate full-page action in place. */
internal class ContactRecommendationPreview private constructor(context: Context) : FrameLayout(context) {
    private var expanded = false
    private lateinit var disclosure: ImageButton
    private val chinese get() = resources.configuration.locales[0].language == "zh"

    private fun attach(frame: FrameLayout, header: View, list: View, original: LayoutParams, styles: Styles) {
        val p = styles.p
        val block = list.parent as FrameLayout
        val index = block.indexOfChild(list)
        block.removeView(list)
        block.addView(this, index, LayoutParams(original))
        addView(list, LayoutParams(original.width, original.height))

        disclosure = ImageButton(context).apply {
            scaleType = ImageView.ScaleType.CENTER
            isFocusable = true
            setOnClickListener { setExpanded(!expanded) }
            accessibilityDelegate = object : AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.addAction(if (expanded) AccessibilityNodeInfo.AccessibilityAction.ACTION_COLLAPSE
                        else AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND)
                }

                override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
                    return when (action) {
                        AccessibilityNodeInfo.ACTION_EXPAND -> { setExpanded(true); true }
                        AccessibilityNodeInfo.ACTION_COLLAPSE -> { setExpanded(false); true }
                        else -> super.performAccessibilityAction(host, action, args)
                    }
                }
            }
        }
        frame.addView(disclosure, LayoutParams(p.dp(48), p.dp(48), Gravity.END or Gravity.CENTER_VERTICAL))
        setExpanded(false, animate = false)
        updateStyles(header, styles)
    }

    private fun updateStyles(header: View, styles: Styles) {
        val p = styles.p
        val headerParams = header.layoutParams as? LayoutParams ?: return
        val gap = p.dp(48)
        if (headerParams.marginEnd != gap) header.layoutParams = headerParams.apply { marginEnd = gap }
        if (disclosure.layoutParams.width != gap) {
            disclosure.layoutParams = disclosure.layoutParams.apply { width = gap; height = gap }
        }
        disclosure.background = styles.ripple(styles.shape(p.secondaryContainer, 28))
        disclosure.setImageDrawable(Symbol(Mark.EXPAND_MORE, p.onSecondaryContainer, width = p.dp(22)))
        val params = layoutParams as LayoutParams
        if (params.topMargin != gap) layoutParams = params.apply { topMargin = gap }
    }

    private fun setExpanded(value: Boolean, animate: Boolean = true) {
        expanded = value
        visibility = if (value) VISIBLE else GONE
        disclosure.contentDescription = if (chinese) {
            if (value) "收起推荐预览" else "展开推荐预览"
        } else if (value) "Collapse recommendations" else "Expand recommendations"
        if (Build.VERSION.SDK_INT >= 30) {
            disclosure.stateDescription = if (chinese) {
                if (value) "已展开" else "已收起"
            } else if (value) "Expanded" else "Collapsed"
        }
        disclosure.animate().cancel()
        val rotation = if (value) 180f else 0f
        if (animate && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            disclosure.animate().rotation(rotation).setDuration(300).setInterpolator(spring).start()
        } else disclosure.rotation = rotation
    }

    companion object {
        fun bind(block: FrameLayout, frame: FrameLayout, header: View, list: View, styles: Styles) {
            val existing = list.parent as? ContactRecommendationPreview
            if (existing != null) {
                existing.updateStyles(header, styles)
                return
            }
            if (frame.parent !== block || header.parent !== frame || list.parent !== block) return
            val params = list.layoutParams as? LayoutParams ?: return
            ContactRecommendationPreview(block.context).attach(frame, header, list, params, styles)
        }
    }
}
