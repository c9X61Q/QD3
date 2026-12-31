package dev.qd3

import android.R.attr
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

/** Styles for the native channel settings tree and task-channel confirmation sheet. */
internal class GuildSettingStyles(private val styles: Styles) {
    private val p get() = styles.p
    private val secondary = SecondaryStyles(styles)

    private fun type(view: TextView, sp: Float, colors: ColorStateList, medium: Boolean = false) {
        if (view.textColors != colors) view.setTextColor(colors)
        if (view.textSize != TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp, view.resources.displayMetrics
            )) view.textSize = sp
        if (medium && view.typeface != mediumFace) view.typeface = mediumFace
    }

    fun screen(root: View, content: View?) {
        val bar = root.findViewById<View>(Target.GUILD_SETTINGS_BAR) ?: return
        secondary.surface(root)
        content?.let { secondary.surface(it) }
        secondary.surface(bar)
        bar.findViewById<TextView>(Target.GUILD_SETTINGS_TITLE)?.let {
            secondary.title(it)
            if (Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading = true
        }
        val back = bar.findViewById<View>(Target.GUILD_SETTINGS_BACK)
        // The back glyph is the host TextView background and can be hidden by the host.
        back?.background?.let { glyph -> tint(glyph, p.text) }
    }

    fun row(tile: View, title: TextView?, detail: TextView?, arrow: ImageView?, shape: String?) {
        val (first, last) = when (shape) {
            "TopRound" -> true to false
            "BottomRound" -> false to true
            "NoneRound" -> false to false
            "AllRound" -> true to true
            else -> return
        }
        secondary.settingsTile(tile, first, last)
        title?.let { secondary.settingsTitle(it) }
        detail?.let { secondary.settingsDetail(it) }
        arrow?.drawable?.let { glyph -> tint(glyph, p.muted) }
    }

    private fun tint(glyph: Drawable, color: Int) {
        val filter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        if (glyph.colorFilter != filter) glyph.mutate().colorFilter = filter
    }

    fun tips(root: View) {
        root.findViewById<TextView>(Target.GUILD_SETTINGS_TIP)?.let { secondary.settingsDetail(it) }
        // Two audio activity tips are separate actions. Preserve their ImageSpan and click listeners.
        for (id in intArrayOf(Target.GUILD_SETTINGS_AUDIO_TIP, Target.GUILD_SETTINGS_AUDIO_MORE)) {
            root.findViewById<TextView>(id)?.let {
                type(it, 14f, ColorStateList.valueOf(p.primary))
                it.minimumHeight = maxOf(it.minimumHeight, p.dp(48))
            }
        }
    }

    fun gap(view: View) {
        view.minimumHeight = p.dp(16)
        secondary.surface(view)
    }

    fun dangerRow(view: TextView) = action(view, Role.DANGER_ROW)

    fun missionSheet(root: View): Boolean {
        val sheet = root.findViewById<ViewGroup>(Target.GUILD_MISSION_DELETE_SHEET) ?: return false
        val body = sheet.findViewById<TextView>(Target.GUILD_MISSION_DELETE_HINT) ?: return false
        val bodyIndex = sheet.indexOfChild(body)
        if (bodyIndex > 0) (sheet.getChildAt(bodyIndex - 1) as? TextView)?.let {
            secondary.title(it)
            if (Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading = true
        }
        secondary.settingsDetail(body)
        val text = body.text
        if (text is Spanned) {
            val spans = text.getSpans(0, text.length, ForegroundColorSpan::class.java)
                .filter { it.foregroundColor != p.primary }
            if (spans.isNotEmpty()) body.text = SpannableString(text).apply {
                for (span in spans) {
                    setSpan(ForegroundColorSpan(p.primary), getSpanStart(span), getSpanEnd(span), getSpanFlags(span))
                    removeSpan(span)
                }
            }
        }
        val top = p.dp(28).toFloat()
        with(styles) {
            sheet.paint(shape(p.high, 28).apply {
                cornerRadii = floatArrayOf(top, top, top, top, 0f, 0f, 0f, 0f)
            })
            sheet.findViewById<View>(Target.GUILD_MISSION_DELETE_HANDLE)?.apply {
                // In QQ this ImageView is wrap_content in both axes, so supply a drawable with a size.
                paint(shape(p.outline, 4).apply { setSize(p.dp(32), p.dp(4)) })
            }
        }
        val cancel = sheet.findViewById<TextView>(Target.GUILD_MISSION_DELETE_CANCEL)
        val confirm = sheet.findViewById<TextView>(Target.GUILD_MISSION_DELETE_CONFIRM)
        if (cancel?.parent === confirm?.parent) {
            val actions = cancel?.parent as? View
            actions?.layoutParams?.let {
                if (it.height > 0) {
                    it.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    actions.layoutParams = it
                }
            }
        }
        cancel?.let { action(it, Role.CANCEL) }
        confirm?.let { action(it, Role.CONFIRM) }
        return true
    }

    private fun action(view: TextView, role: Role) {
        val (fill, ink) = when (role) {
            Role.DANGER_ROW -> p.container to p.error
            Role.CANCEL -> p.secondaryContainer to p.onSecondaryContainer
            Role.CONFIRM -> p.error to p.onError
        }
        val disabledFill = if (role == Role.DANGER_ROW) p.container else p.low
        val colors = ColorStateList(enabled, intArrayOf(mix(disabledFill, p.text, .38f), ink))
        type(view, 14f, colors, medium = true)
        if (view.minimumHeight < p.dp(48)) view.minimumHeight = p.dp(48)
        view.backgroundTintList = null
        view.stateListAnimator = null
        val background = view.background as? GuildAction
        if (background?.palette !== p || background.role != role) {
            val radius = if (role == Role.DANGER_ROW) 20 else 28
            with(styles) {
                view.paint(GuildAction(
                    p, role,
                    ColorStateList(enabled, intArrayOf(Color.TRANSPARENT, (ink and 0xffffff) or 0x1f000000)),
                    shape(fill, radius).apply { color = ColorStateList(enabled, intArrayOf(disabledFill, fill)) }
                ))
            }
        }
    }

    private enum class Role { DANGER_ROW, CANCEL, CONFIRM }

    private class GuildAction(
        val palette: Palette, val role: Role, ripple: ColorStateList, fill: Drawable
    ) : RippleDrawable(ripple, fill, null)

    private companion object {
        val mediumFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val enabled = arrayOf(intArrayOf(-attr.state_enabled), intArrayOf())
    }
}
