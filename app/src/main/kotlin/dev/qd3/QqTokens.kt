package dev.qd3

import android.R.attr
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources

/** QQ's shared QUI tokens, including callers that bypass the Android Resources wrappers. */
internal class QqTokens(private val resources: Resources, private val palette: () -> Palette) {
    private enum class Role {
        SURFACE, LOW, CONTAINER, HIGH, PRIMARY, ON_PRIMARY, TEXT, MUTED, DISABLED,
        DIVIDER, OUTLINE, ERROR, ERROR_PRESSED, ON_ERROR, SECONDARY_CONTAINER,
        ON_SECONDARY_CONTAINER, PRIMARY_PRESSED, MUTED_PRESSED, TEXT_PRESSED,
        SURFACE_PRESSED, CONTAINER_PRESSED, SELECTABLE_TEXT, SELECTABLE_MUTED, SELECTABLE_PRIMARY,
        SELECTABLE_TAB, INCOMING, OUTGOING, ON_OUTGOING
    }

    private data class Token(val name: String, val role: Role)

    private val tokens = buildMap {
        fun add(role: Role, vararg names: String) {
            for (name in names) {
                val id = resources.getIdentifier(name, "color", Target.PACKAGE)
                if (id != 0) put(id, Token(name, role))
            }
        }
        fun qui(role: Role, vararg names: String) {
            add(role, *names.map { "qui_common_$it" }.toTypedArray())
        }

        qui(Role.SURFACE, "bg_bottom_standard", "bg_nav_aio", "bg_nav_primary", "bg_top_dark")
        qui(Role.LOW, "bg_bottom_light", "bg_top_light", "bg_middle_standard")
        qui(Role.CONTAINER, "bg_nav_bottom", "bg_nav_bottom_aio", "bg_nav_secondary",
            "bg_middle_light", "fill_standard_extra", "fill_light_primary", "fill_light_secondary")
        qui(Role.HIGH, "fill_light_primary_stick", "fill_light_tertiary", "overlay_surface_bg")
        qui(Role.PRIMARY, "bg_bottom_brand", "brand_light", "brand_standard", "fill_standard_brand",
            "icon_aio_nav_active", "icon_aio_toolbar_active", "text_link", "text_link_qzone",
            "button_bg_primary_default", "progressbar_played", "progressbar_dot")
        qui(Role.ON_PRIMARY, "on_brand_primary", "button_text_primary_default")
        qui(Role.TEXT, "text_primary", "text_primary_light", "text_nav_primary", "icon_primary",
            "icon_nav_primary", "icon_primary_light", "overlay_surface_fg")
        qui(Role.MUTED, "text_secondary", "text_secondary_02", "text_secondary_light",
            "text_nav_secondary", "text_tertiary", "icon_nav_secondary", "icon_secondary",
            "icon_tertiary", "icon_aio_toolbar_normal")
        qui(Role.DISABLED, "text_primary_disabled", "text_primary_light_disabled",
            "text_nav_primary_disabled", "text_nav_secondary_disabled", "text_secondary_disabled",
            "text_tertiary_disabled", "text_link_disabled", "text_link_qzone_disabled",
            "icon_nav_primary_disabled")
        qui(Role.DIVIDER, "border_superlight", "border_light", "progressbar_bg")
        qui(Role.OUTLINE, "border_standard")
        qui(Role.ERROR, "feedback_error")
        qui(Role.ERROR_PRESSED, "feedback_error_pressed")
        qui(Role.PRIMARY_PRESSED, "text_link_pressed", "text_link_qzone_pressed")
        qui(Role.MUTED_PRESSED, "text_nav_secondary_pressed", "text_secondary_pressed", "text_tertiary_pressed")
        qui(Role.TEXT_PRESSED, "text_nav_primary_pressed", "icon_nav_primary_pressed",
            "text_primary_pressed", "text_primary_light_pressed")
        qui(Role.SURFACE_PRESSED, "bg_top_light_pressed")
        qui(Role.CONTAINER_PRESSED, "fill_light_primary_pressed", "fill_light_secondary_pressed")
        qui(Role.SELECTABLE_PRIMARY, "text_link_selector", "text_link_qzone_selector")
        qui(Role.SELECTABLE_TEXT, "text_primary_selector", "text_primary_light_selector",
            "text_nav_primary_selector", "icon_nav_primary_selector",
            "text_primary_selector_brand_standard")
        qui(Role.SELECTABLE_MUTED, "text_secondary_selector", "text_nav_secondary_selector",
            "text_tertiary_selector", "text_secondary_selector_brand_standard")
        qui(Role.SELECTABLE_TAB, "text_tabbar_primary", "icon_tabbar_primary")
        qui(Role.INCOMING, "bubble_guest", "bubble_guest_secondary")
        qui(Role.TEXT, "bubble_guest_text", "bubble_guest_text_primary")
        qui(Role.MUTED, "bubble_guest_text_secondary")
        qui(Role.OUTGOING, "bubble_host_bottom", "bubble_host_top")
        qui(Role.ON_OUTGOING, "bubble_host_text", "bubble_host_text_primary")
        add(Role.SURFACE, "skin_refresh_background")
        add(Role.CONTAINER, "qui_cardlist_card_bg", "qzone_common_bg_card")
        add(Role.SURFACE, "guild_feed_list_main_bg_color", "guild_skin_frame_bg_start",
            "qzone_skin_homepage_timeline_bg_color")
        add(Role.LOW, "guild_skin_title_bar_new_bg", "guild_skin_channel_item_bg_normal")
        add(Role.SECONDARY_CONTAINER, "guild_skin_channel_item_bg_selected",
            "guild_skin_text_subtype_item_select_solid", "qzone_skin_widget_tab_selected_bg")
        add(Role.ON_SECONDARY_CONTAINER, "guild_skin_text_subtype_select_color")
        add(Role.MUTED, "guild_skin_text_subtype_un_select_color")
        add(Role.DIVIDER, "guild_skin_channel_item_bg_border")
        add(Role.HIGH, "skin_dialog_bg_color", "qzone_publish_mood_sheet_bg_color")
        add(Role.TEXT, "skin_action_sheet_title")
        add(Role.MUTED, "skin_action_sheet_secondary_title")
        add(Role.DIVIDER, "skin_divider_color", "skin_action_sheet_item_divider",
            "qzone_divide_line_background_color")
        add(Role.PRIMARY, "qui_button_bg_primary_default", "qui_button_text_primary_outline_default")
        add(Role.ON_PRIMARY, "qui_button_text_primary_default", "qui_button_text_primary_pressed")
        add(Role.PRIMARY_PRESSED, "qui_button_bg_primary_pressed")
        add(Role.SECONDARY_CONTAINER, "qui_button_bg_secondary_default")
        add(Role.ON_SECONDARY_CONTAINER, "qui_button_text_secondary_default",
            "qui_button_text_secondary_pressed")
        add(Role.ON_ERROR, "skin_qq_conversation_unread_red_text_color")
    }

    fun color(res: Resources, id: Int): Int? {
        val role = token(res, id) ?: return null
        return color(role, palette())
    }

    fun states(res: Resources, id: Int, old: ColorStateList): ColorStateList? {
        val role = token(res, id) ?: return null
        val p = palette()
        val default = color(role, p)
        return when (role) {
            Role.SELECTABLE_TEXT, Role.SELECTABLE_MUTED, Role.SELECTABLE_PRIMARY, Role.SELECTABLE_TAB ->
                ColorStateList(
                    arrayOf(intArrayOf(-attr.state_enabled), intArrayOf(attr.state_selected),
                        intArrayOf(attr.state_activated), intArrayOf(attr.state_pressed), intArrayOf()),
                    intArrayOf(color(Role.DISABLED, p), p.primary, p.primary,
                        mix(default, p.primary, .22f), default)
                )
            else -> if (old.isStateful) null else ColorStateList.valueOf(default)
        }
    }

    private fun token(res: Resources, id: Int): Role? {
        val token = tokens[id] ?: return null
        if (res !== resources && (res.getResourcePackageName(id) != Target.PACKAGE ||
                res.getResourceEntryName(id) != token.name)) return null
        return token.role
    }

    private fun color(role: Role, p: Palette): Int = when (role) {
        Role.SURFACE -> p.surface
        Role.LOW -> p.low
        Role.CONTAINER, Role.INCOMING -> p.container
        Role.HIGH -> p.high
        Role.PRIMARY, Role.SELECTABLE_PRIMARY -> p.primary
        Role.ON_PRIMARY -> p.onPrimary
        Role.TEXT, Role.SELECTABLE_TEXT -> p.text
        Role.MUTED, Role.SELECTABLE_MUTED, Role.SELECTABLE_TAB -> p.muted
        Role.DISABLED -> mix(p.surface, p.text, .38f)
        Role.DIVIDER -> p.divider
        Role.OUTLINE -> p.outline
        Role.ERROR -> p.error
        Role.ERROR_PRESSED -> mix(p.error, p.onError, .12f)
        Role.ON_ERROR -> p.onError
        Role.SECONDARY_CONTAINER -> p.secondaryContainer
        Role.ON_SECONDARY_CONTAINER -> p.onSecondaryContainer
        Role.PRIMARY_PRESSED -> mix(p.primary, p.onPrimary, .12f)
        Role.MUTED_PRESSED -> mix(p.muted, p.primary, .16f)
        Role.TEXT_PRESSED -> mix(p.text, p.primary, .16f)
        Role.SURFACE_PRESSED -> mix(p.low, p.primary, .12f)
        Role.CONTAINER_PRESSED -> mix(p.container, p.primary, .12f)
        Role.OUTGOING -> p.outgoing
        Role.ON_OUTGOING -> android.graphics.Color.WHITE
    }

    fun install(bridge: Bridge, loader: ClassLoader) {
        val int = Integer.TYPE
        val theme = Resources.Theme::class.java
        attempt {
            bridge.after(Resources::class.java.getMethod("getColor", int, theme)) { res, id, old ->
                color(res as Resources, id as Int) ?: old
            }
        }
        attempt {
            bridge.after(Resources::class.java.getMethod("getColorStateList", int, theme)) { res, id, old ->
                if (old is ColorStateList) states(res as Resources, id as Int, old) ?: old else old
            }
        }
        attempt {
            val skin = loader.loadClass("com.tencent.theme.SkinEngine")
            bridge.after(skin.getMethod("getColor", int)) { _, id, old ->
                color(resources, id as Int) ?: old
            }
        }
        attempt {
            val manager = loader.loadClass("eu.a")
            val context = Context::class.java
            bridge.after(manager.getMethod("d", context, int, int), 1) { _, id, old ->
                color(resources, id as Int) ?: old
            }
            bridge.after(manager.getMethod("e", context, int, int), 1) { _, id, old ->
                if (old is ColorStateList) states(resources, id as Int, old) ?: old else old
            }
        }
    }
}
