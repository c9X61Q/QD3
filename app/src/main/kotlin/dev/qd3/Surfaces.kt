package dev.qd3

import android.content.res.Resources
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable

internal object Surfaces {
    fun tabMark(res: Resources, id: Int): Mark? {
        if (id !in 0x7f08435a..0x7f08439a && id !in 0x7f08555e..0x7f085571) return null
        val name = res.getResourceEntryName(id)
        if (res.getResourcePackageName(id) != Target.PACKAGE) return null
        return when {
            name.startsWith("qui_tab_conversation_") || name.startsWith("skin_tab_icon_conversation_") -> Mark.CHAT
            name.startsWith("qui_tab_contact_") || name.startsWith("skin_tab_icon_contact_") -> Mark.PEOPLE
            name.startsWith("qui_tab_guild_") || name.startsWith("skin_tab_icon_guild_") -> Mark.FORUM
            name.startsWith("qui_tab_activity_") || name.startsWith("skin_tab_icon_plugin_") -> Mark.EXPLORE
            name.startsWith("qui_tab_me_") -> Mark.PROFILE
            name.startsWith("qui_tab_small_world_") || name.startsWith("qui_tab_new_btm_small_world_") ||
                name.startsWith("skin_tab_icon_see_") || name.startsWith("skin_tab_icon_wezone_") -> Mark.EXPLORE
            else -> null
        }
    }

    // Verify the name and owning package as well as the numeric ID to avoid plugin resources.
    fun replace(res: Resources, id: Int, original: Drawable, p: Palette): Drawable {
        if (id ushr 16 != 0x7f08) return original
        if (original is Background || original is Symbol) return original
        val tab = tabMark(res, id)
        if (tab != null) {
            val entry = res.getResourceEntryName(id)
            return Symbol(tab, p.muted, p.onSecondaryContainer, original.intrinsicWidth,
                original.intrinsicHeight, entry.endsWith("_pressed") || "_selected" in entry)
        }
        if (id == 0x7f083bc8 || id == 0x7f083ee5 || id == 0x7f08427b) {
            if (res.getResourcePackageName(id) != Target.PACKAGE) return original
            val mark = when (res.getResourceEntryName(id)) {
                "qui_add_circle_aio_oversized_light" -> Mark.ADD
                "qui_emoticon_aio_oversized_light" -> Mark.FACE
                "qui_search_icon_secondary_01" -> Mark.SEARCH
                else -> return original
            }
            return Symbol(mark, p.muted, p.primary, original.intrinsicWidth, original.intrinsicHeight)
        }
        val name = when (id) {
            0x7f083ddf -> "qui_common_bubble_blue_bg"
            0x7f083de0 -> "qui_common_bubble_guest_bg"
            0x7f085331 -> "skin_aio_friend_bubble_nor"
            0x7f085333 -> "skin_aio_friend_bubble_pressed"
            0x7f0853b7 -> "skin_aio_user_bubble_nor"
            0x7f0853b9 -> "skin_aio_user_bubble_pressed"
            0x7f083daa -> "qui_common_bg_chat_bg"
            0x7f083dac -> "qui_common_bg_leba_bg"
            0x7f083dad -> "qui_common_bg_list_bg"
            0x7f083db7 -> "qui_common_bg_middle_light_r12"
            0x7f083db9 -> "qui_common_bg_middle_light_top_r24"
            0x7f083dbe -> "qui_common_bg_middle_standard_bg_corner_16"
            0x7f083dc0 -> "qui_common_bg_nav_aio_bg"
            0x7f083dc1 -> "qui_common_bg_nav_bottom_aio_bg"
            0x7f083dc3 -> "qui_common_bg_nav_bottom_bg"
            0x7f083dc4 -> "qui_common_bg_nav_primary_bg"
            0x7f083dc5 -> "qui_common_bg_nav_secondary_bg"
            0x7f083dc6 -> "qui_common_bg_primary_bg"
            0x7f083dc8 -> "qui_common_bg_setting_me_bg"
            0x7f083eaa -> "qui_diy_dialog_bg"
            0x7f083f78 -> "qui_gray_unread_bg_fill_standard_quaternary"
            0x7f08407e -> "qui_menu_item_bg_corner_6"
            0x7f08407f -> "qui_menu_item_pressed_bg_corner_6"
            0x7f0840e0 -> "qui_msg_list_bg"
            0x7f084354 -> "qui_switch_track_checked"
            0x7f084355 -> "qui_switch_track_not_checked"
            0x7f084366 -> "qui_tab_bottom_nav_bg"
            0x7f084401 -> "qui_unread_number_red_bg"
            0x7f0849e8 -> "qzone_common_bg_card_bg"
            0x7f084f2b -> "qzone_skin_feed_card_bg"
            0x7f084f2c -> "qzone_skin_feed_card_bg_shadow_8"
            0x7f081b31 -> "guild_theme_channel_item_normal_with_border"
            0x7f081b32 -> "guild_theme_channel_item_pressed_with_border"
            0x7f0857ac -> "kkh" // GuildTextChannelListFragment background
            0x7f0853d2 -> "skin_bottom_bar_background_theme_version2"
            0x7f083c27 -> "qui_aio_input_bg"
            0x7f08534b -> "skin_aio_input_bg"
            0x7f08551f -> "skin_searchbar_input"
            0x7f085522 -> "skin_searchbar_input_theme_version2"
            else -> return original
        }
        if (name != res.getResourceEntryName(id) || res.getResourcePackageName(id) != Target.PACKAGE)
            return original
        var radius = 0
        val color = when (id) {
            0x7f083ddf, 0x7f0853b7, 0x7f0853b9 -> {
                radius = 20
                if (id == 0x7f0853b9) mix(p.outgoing, Color.BLACK, .14f) else p.outgoing
            }
            0x7f083de0, 0x7f085331, 0x7f085333 -> {
                radius = 20
                if (id == 0x7f085333) mix(p.high, p.text, .1f) else p.high
            }
            0x7f083dc1, 0x7f083dc3, 0x7f084366, 0x7f0853d2 -> p.container
            0x7f083db7, 0x7f083dbe, 0x7f0849e8 -> {
                radius = 16
                p.container
            }
            0x7f084f2b, 0x7f084f2c -> {
                radius = 24
                p.container
            }
            0x7f081b31, 0x7f081b32 -> {
                radius = 16
                if (id == 0x7f081b32) p.secondaryContainer else p.low
            }
            0x7f083db9, 0x7f083eaa -> {
                radius = 28
                p.high
            }
            0x7f08407e, 0x7f08407f -> {
                radius = 8
                if (id == 0x7f08407f) mix(p.high, p.primary, .14f) else p.high
            }
            0x7f083f78, 0x7f084401 -> {
                radius = 24
                if (id == 0x7f084401) p.error else p.secondaryContainer
            }
            0x7f084354, 0x7f084355 -> {
                radius = 24
                if (id == 0x7f084354) p.primary else p.high
            }
            0x7f083c27, 0x7f08534b, 0x7f08551f, 0x7f085522 -> {
                radius = 24
                p.high
            }
            else -> p.surface
        }
        val background = Background(original, color, p.dp(radius))
        if (id == 0x7f083db9) {
            val top = p.dp(28).toFloat()
            background.cornerRadii = floatArrayOf(top, top, top, top, 0f, 0f, 0f, 0f)
        }
        if (id == 0x7f084355) background.setStroke(p.dp(1), p.outline)
        if (radius == 20) {
            val edge = p.dp(22).toFloat()
            val tail = p.dp(6).toFloat()
            val sent = id == 0x7f083ddf || id == 0x7f0853b7 || id == 0x7f0853b9
            val left = if (sent) edge else tail
            val right = if (sent) tail else edge
            background.cornerRadii = floatArrayOf(edge,edge, edge,edge, right,right, left,left)
        }
        return background
    }

    private class Background(old: Drawable, fill: Int, radius: Int) : GradientDrawable() {
        private val insets = Rect().also { old.getPadding(it) }
        private val width = old.intrinsicWidth
        private val height = old.intrinsicHeight

        init {
            setColor(fill)
            cornerRadius = radius.toFloat()
        }

        override fun getPadding(out: Rect): Boolean {
            out.set(insets)
            return (out.left or out.top or out.right or out.bottom) != 0
        }
        override fun getIntrinsicWidth() = width
        override fun getIntrinsicHeight() = height
    }
}
