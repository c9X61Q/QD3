package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.*
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.ImageView
import android.widget.RelativeLayout

internal class Styles(val p: Palette) {
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val selected = intArrayOf(attr.state_selected)
    private val active = intArrayOf(attr.state_activated)
    private val pressed = intArrayOf(attr.state_pressed)

    fun shape(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = p.dp(radiusDp).toFloat()
    }

    fun ripple(fill: Drawable) = RippleDrawable(ColorStateList.valueOf(p.press), fill, null)

    // Replacing a background can silently reset padding from the QQ theme.
    fun View.paint(drawable: Drawable?) {
        val relative = isPaddingRelative
        val l = if (relative) paddingStart else paddingLeft
        val r = if (relative) paddingEnd else paddingRight
        val t = paddingTop
        val b = paddingBottom
        background = drawable
        if (relative) setPaddingRelative(l, t, r, b) else setPadding(l, t, r, b)
    }

    private fun TextView.colors() {
        setTextColor(p.text)
        setHintTextColor(p.muted)
        highlightColor = p.press
    }

    fun search(bar: View) {
        val bg = bar.findViewById<View>(Target.SEARCH_BG) ?: return
        bg.paint(shape(p.high, 28))
        (bar.findViewById<View>(Target.SEARCH_INPUT) as? TextView)?.colors()
    }

    fun input(edit: TextView) {
        edit.paint(shape(p.high, 24))
        edit.colors()
    }

    fun send(button: TextView) {
        val states = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
        val fill = PressShape(p)
        fill.color = ColorStateList(states, intArrayOf(p.high, p.primary))
        button.backgroundTintList = null
        button.stateListAnimator = null
        button.elevation = 0f
        button.typeface = medium
        button.paint(ripple(fill))
        button.setTextColor(ColorStateList(states, intArrayOf(p.muted, p.onPrimary)))
    }

    fun header(header: View) {
        val title = header.findViewById<View>(Target.HEADING) as? TextView ?: return
        header.paint(ColorDrawable(p.surface))
        title.setTextColor(p.text)
        title.typeface = medium
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        (header.findViewById<View>(Target.ADD) as? ImageView)?.apply {
            setImageDrawable(Symbol(Mark.ADD, p.onPrimaryContainer, width = p.dp(24)))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            paint(ripple(shape(p.primaryContainer, 16)))
        }
    }

    fun row(row: View, first: Boolean = false, last: Boolean = false) {
        val panel = row.findViewById<View>(Target.CONTENT) ?: return
        (panel.findViewById<View>(Target.TITLE) as? TextView)?.apply {
            if (currentTextColor != p.text) setTextColor(p.text)
            if (typeface != medium) typeface = medium
            val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, resources.displayMetrics)
            if (textSize != size) setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        }
        (panel.findViewById<View>(Target.SUMMARY) as? TextView)?.apply {
            setTextColor(p.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        val badge = row.findViewById<View>(Target.BADGE)
        if (badge is TextView && badge.currentTextColor != p.onError) {
            badge.paint(shape(p.error, 24))
            badge.setTextColor(p.onError)
            badge.typeface = medium
        }
        // Some holders get a pinned tile from ChatsColorCache. Keep that distinction on rebind.
        val background = panel.background as? ConversationTile
        if (background?.palette === p) {
            background.corners(first, last)
        } else {
            panel.paint(ConversationTile(p, background?.pinned == true).apply { corners(first, last) })
        }
    }

    fun settingsRow(view: View) {
        if (!view.isEnabled || !view.isClickable || view.background is ConversationTile ||
            view.background is SettingsTile) return
        view.paint(ConversationTile(p, false).apply { corners(true, true) })
    }

    @android.annotation.SuppressLint("ResourceType") // IDs belong to the validated QQ build.
    fun dialog(root: View) {
        val title = root.findViewById<TextView>(Target.DIALOG_TITLE) ?: return
        root.paint(shape(p.high, 28))
        title.typeface = medium
        title.setTextColor(p.text)
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        root.findViewById<TextView>(Target.DIALOG_TEXT)?.setTextColor(p.muted)
        root.findViewById<View>(Target.DIALOG_DIVIDER)?.setBackgroundColor(p.divider)
        for (id in intArrayOf(Target.DIALOG_LEFT, Target.DIALOG_RIGHT)) {
            val button = root.findViewById<TextView>(id) ?: continue
            val old = button.currentTextColor
            val error = old == p.error || (Color.red(old) > 145 &&
                Color.red(old) - Color.green(old) > 65 && Color.red(old) - Color.blue(old) > 55)
            button.paint(ripple(shape(Color.TRANSPARENT, 24)))
            button.typeface = medium
            button.setTextColor(ColorStateList(
                arrayOf(intArrayOf(-attr.state_enabled), intArrayOf()),
                intArrayOf(mix(p.high, p.text, .38f), if (error) p.error else p.primary)
            ))
        }
    }

    @android.annotation.SuppressLint("ResourceType") // IDs belong to the validated QQ build.
    fun sheet(container: ViewGroup) {
        container.paint(shape(p.high, 28).apply {
            val top = p.dp(28).toFloat()
            cornerRadii = floatArrayOf(top, top, top, top, 0f, 0f, 0f, 0f)
        })
        for (i in 0 until container.childCount) {
            val row = container.getChildAt(i)
            val label = row.findViewById<TextView>(Target.SHEET_LABEL) ?: continue
            if (row.isClickable && row.background != null) {
                val fill = shape(p.high, 12)
                fill.color = ColorStateList(
                    arrayOf(intArrayOf(attr.state_selected), intArrayOf(attr.state_activated), intArrayOf()),
                    intArrayOf(p.secondaryContainer, p.secondaryContainer, p.high)
                )
                row.paint(InsetDrawable(ripple(fill), p.dp(8), p.dp(1), p.dp(8), p.dp(1)))
            }
            if (label.currentTextColor == p.text) label.typeface = medium
        }
    }

    fun tabs(bar: ViewGroup) {
        if ((bar.background as? ColorDrawable)?.color != p.container)
            bar.paint(ColorDrawable(p.container))
        val strip = if (bar.childCount == 1) bar.getChildAt(0) as? ViewGroup ?: return else bar
        if (strip.childCount !in 2..8) return
        for (i in 0 until strip.childCount) {
            val tab = strip.getChildAt(i)
            val existing = tab.background as? Selection
            val selection = if (existing?.palette === p) existing else Selection(p).also {
                tab.paint(it)
                styleLabel(tab)
            }
            val icon = tab.findViewById<View>(Target.TAB_ICON)
            val label = tab.findViewById<TextView>(Target.TAB_LABEL)
            if (tab is RelativeLayout && icon?.parent === tab && label?.parent === tab) {
                reserveIconSpace(icon, label)
            }
            if (tab is ViewGroup && icon != null && icon.isLaidOut && icon !== tab) {
                val rect = Rect(0, 0, icon.width, icon.height)
                tab.offsetDescendantRectToMyCoords(icon, rect)
                val contentHeight = (icon.height - icon.paddingTop - icon.paddingBottom).coerceIn(0, p.dp(29))
                selection.alignToIcon(rect.top + icon.paddingTop + contentHeight / 2f, rect.bottom)
            }
        }
    }

    private fun reserveIconSpace(icon: View, label: TextView) {
        val params = icon.layoutParams as? RelativeLayout.LayoutParams ?: return
        if (params.getRule(RelativeLayout.ABOVE) == label.id) return
        params.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        params.addRule(RelativeLayout.ALIGN_PARENT_TOP)
        params.addRule(RelativeLayout.ABOVE, label.id)
        icon.layoutParams = params
    }

    private fun styleLabel(v: View) {
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) styleLabel(v.getChildAt(i))
        } else if (v is TextView && v.id == Target.TAB_LABEL) {
            v.setTextColor(ColorStateList(arrayOf(selected, active, intArrayOf()),
                intArrayOf(p.text, p.text, p.muted)))
            v.typeface = medium
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
    }
}

internal class ConversationTile(
    val palette: Palette,
    val pinned: Boolean,
    private val fill: GradientDrawable = GradientDrawable()
) : InsetDrawable(
    RippleDrawable(ColorStateList.valueOf(palette.press), fill, null),
    palette.dp(8), palette.dp(2), palette.dp(8), palette.dp(2)
) {
    private var top = -1
    private var bottom = -1

    init {
        fill.color = ColorStateList(
            arrayOf(intArrayOf(attr.state_selected), intArrayOf(attr.state_activated),
                intArrayOf(attr.state_pressed), intArrayOf()),
            intArrayOf(palette.secondaryContainer, palette.secondaryContainer,
                mix(palette.container, palette.primary, .18f),
                if (pinned) palette.high else palette.container)
        )
        corners(true, true)
    }

    fun corners(first: Boolean, last: Boolean) {
        val nextTop = palette.dp(if (first) 24 else 8)
        val nextBottom = palette.dp(if (last) 24 else 8)
        if (top == nextTop && bottom == nextBottom) return
        top = nextTop
        bottom = nextBottom
        fill.cornerRadii = FloatArray(8) { if (it < 4) top.toFloat() else bottom.toFloat() }
    }

    // Insets are decorative. QQ's layout owns the content padding.
    override fun getPadding(padding: android.graphics.Rect): Boolean {
        padding.setEmpty()
        return false
    }
}
