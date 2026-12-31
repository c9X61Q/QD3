package dev.qd3

import android.R.attr
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.RadioGroup
import java.util.WeakHashMap

internal class QzoneAlbumTabs(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    fun install() {
        val manager = loader.loadClass("com.qzone.album.base.AlbumPersonalizeManager")
        val defaultSkin = manager.getMethod("t")
        val paintNativeTabs = manager.getDeclaredMethod("y", Context::class.java, Integer.TYPE,
            View::class.java, View::class.java, View::class.java, View::class.java, View::class.java,
            RadioButton::class.java, RadioButton::class.java, RadioButton::class.java, RadioButton::class.java)
        val ui = AlbumTabStyles()
        var logged = false
        bridge.after(paintNativeTabs, 2) { receiver, arg, result ->
            val bar = arg as? ViewGroup
            if (bar?.id == Target.QZONE_ALBUM_BAR) attempt {
                val page = bar.parent as? ViewGroup ?: return@attempt
                if (page.id != Target.QZONE_ALBUM_PAGE || page.findViewById<View>(Target.QZONE_ALBUM_PAGER) == null)
                    return@attempt
                val group = bar.findViewById<RadioGroup>(Target.QZONE_ALBUM_TABS) ?: return@attempt
                val plain = defaultSkin.invoke(receiver) == true
                if (ui.apply(group, styles(), plain) && !logged) {
                    logged = true
                    Log.i("QD3", "Qzone album navigation tabs styled")
                }
            }
            result
        }
    }
}

/** Leaves RadioGroup and ViewPager in control of focus, checked state and destination changes. */
internal class AlbumTabStyles {
    private class BarState(val background: Drawable?, val originalHeight: Int, var palette: Palette)
    private class TabState(
        val background: Drawable?, val padding: IntArray,
        val textSize: Float, val typeface: Typeface?, val gravity: Int,
        val minimumHeight: Int, var palette: Palette
    )

    private val bars = WeakHashMap<RadioGroup, BarState>()
    private val tabs = WeakHashMap<RadioButton, TabState>()

    fun apply(group: RadioGroup, styles: Styles, plain: Boolean): Boolean {
        val bar = group.parent as? ViewGroup ?: return false
        if (group.childCount !in 3..4) return false
        val buttons = (0 until group.childCount).map {
            group.getChildAt(it) as? RadioButton ?: return false
        }
        val p = styles.p
        if (!plain) {
            bars.remove(group)?.let {
                with(styles) { group.paint(it.background) }
                bar.layoutParams = bar.layoutParams.apply { height = it.originalHeight }
            }
            for (button in buttons) tabs.remove(button)?.let {
                with(styles) { button.paint(it.background) }
                button.setPaddingRelative(it.padding[0], it.padding[1], it.padding[2], it.padding[3])
                button.setTextSize(TypedValue.COMPLEX_UNIT_PX, it.textSize)
                button.typeface = it.typeface
                button.gravity = it.gravity
                button.minimumHeight = it.minimumHeight
                // The host has just reapplied its personalized text colors.
            }
            return false
        }
        val existing = bars[group]
        if (existing == null || existing.palette !== p) {
            if (existing == null) bars[group] = BarState(group.background, bar.layoutParams.height, p)
            else existing.palette = p
            // This opaque surface replaces the drawing-only icon strip below the radio buttons.
            with(styles) { group.paint(ColorDrawable(p.container)) }
        }
        val colors = ColorStateList(arrayOf(intArrayOf(-attr.state_enabled),
            intArrayOf(attr.state_checked), intArrayOf()), intArrayOf(mix(p.container, p.text, .38f), p.primary, p.muted))
        for (button in buttons) {
            val saved = tabs[button]
            if (saved == null || saved.palette !== p) {
                if (saved == null) tabs[button] = TabState(button.background,
                    intArrayOf(button.paddingStart, button.paddingTop, button.paddingEnd, button.paddingBottom),
                    button.textSize, button.typeface, button.gravity, button.minimumHeight, p)
                else saved.palette = p
                with(styles) { button.paint(tabSurface(styles)) }
                button.setPaddingRelative(p.dp(4), p.dp(6), p.dp(4), p.dp(6))
                button.gravity = Gravity.CENTER
                button.minimumHeight = p.dp(48)
                button.typeface = ContactStyles.medium
            }
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            if (button.textColors != colors) button.setTextColor(colors)
        }
        val lineHeight = buttons.maxOf { it.lineHeight }
        val barHeight = maxOf(p.dp(48), lineHeight * 2 + p.dp(12))
        if (bar.layoutParams.height != barHeight) bar.layoutParams = bar.layoutParams.apply { height = barHeight }
        return true
    }

    private fun tabSurface(styles: Styles): Drawable {
        val p = styles.p
        val indicator = LayerDrawable(arrayOf(ColorDrawable(Color.TRANSPARENT), styles.shape(p.primary, 3))).apply {
            setLayerHeight(1, p.dp(3))
            setLayerInsetStart(1, p.dp(16))
            setLayerInsetEnd(1, p.dp(16))
            setLayerGravity(1, Gravity.BOTTOM or Gravity.FILL_HORIZONTAL)
        }
        val fill = StateListDrawable().apply {
            addState(intArrayOf(attr.state_checked), indicator)
            addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        }
        return RippleDrawable(ColorStateList.valueOf(p.press), fill, styles.shape(Color.WHITE, 12))
    }
}
