package dev.qd3

import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.R.color as SystemColor
import kotlin.math.roundToInt

internal class Palette(r: Resources) {
    private val density = r.displayMetrics.density
    val night = r.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    val surface: Int
    val text: Int
    val muted: Int
    val primary: Int
    val onPrimary: Int
    val secondaryContainer: Int
    val outgoing: Int

    val container: Int
    val low: Int
    val high: Int
    val outline: Int
    val divider: Int
    val primaryContainer: Int
    val onPrimaryContainer: Int
    val tertiaryContainer: Int
    val onTertiaryContainer: Int
    val onSecondaryContainer: Int
    val error: Int
    val onError: Int

    init {
        fun tone(light: Int, dark: Int) = r.getColor(if (night) dark else light, null)
        if (Build.VERSION.SDK_INT >= 34) {
            surface = tone(SystemColor.system_surface_light, SystemColor.system_surface_dark)
            text = tone(SystemColor.system_on_surface_light, SystemColor.system_on_surface_dark)
            muted = tone(SystemColor.system_on_surface_variant_light, SystemColor.system_on_surface_variant_dark)
            primary = tone(SystemColor.system_primary_light, SystemColor.system_primary_dark)
            onPrimary = tone(SystemColor.system_on_primary_light, SystemColor.system_on_primary_dark)
            secondaryContainer = tone(SystemColor.system_secondary_container_light, SystemColor.system_secondary_container_dark)
            outgoing = r.getColor(SystemColor.system_primary_light, null)
        } else if (Build.VERSION.SDK_INT >= 31) {
            val n = tone(SystemColor.system_neutral1_10, SystemColor.system_neutral1_900)
            surface = if (night) mix(n, Color.BLACK, .30f) else n
            text = tone(SystemColor.system_neutral1_900, SystemColor.system_neutral1_100)
            muted = tone(SystemColor.system_neutral2_700, SystemColor.system_neutral2_200)
            primary = tone(SystemColor.system_accent1_600, SystemColor.system_accent1_200)
            onPrimary = if (night) r.getColor(SystemColor.system_accent1_800, null) else Color.WHITE
            secondaryContainer = tone(SystemColor.system_accent2_100, SystemColor.system_accent2_700)
            // QQ supplies white text on outgoing bubbles, even in night mode.
            outgoing = r.getColor(SystemColor.system_accent1_600, null)
        } else {
            surface = if (night) 0xff141218.toInt() else 0xfffff7ff.toInt()
            text = if (night) 0xffe6e0e9.toInt() else 0xff1d1b20.toInt()
            muted = if (night) 0xffcac4d0.toInt() else 0xff49454f.toInt()
            primary = if (night) 0xffd0bcff.toInt() else 0xff6750a4.toInt()
            onPrimary = if (night) 0xff381e72.toInt() else Color.WHITE
            secondaryContainer = if (night) 0xff4a4458.toInt() else 0xffe8def8.toInt()
            outgoing = 0xff6750a4.toInt()
        }
        if (Build.VERSION.SDK_INT >= 34) {
            container = tone(SystemColor.system_surface_container_light, SystemColor.system_surface_container_dark)
            low = tone(SystemColor.system_surface_container_low_light, SystemColor.system_surface_container_low_dark)
            high = tone(SystemColor.system_surface_container_high_light, SystemColor.system_surface_container_high_dark)
            outline = tone(SystemColor.system_outline_light, SystemColor.system_outline_dark)
            divider = tone(SystemColor.system_outline_variant_light, SystemColor.system_outline_variant_dark)
            primaryContainer = tone(SystemColor.system_primary_container_light, SystemColor.system_primary_container_dark)
            onPrimaryContainer = tone(SystemColor.system_on_primary_container_light, SystemColor.system_on_primary_container_dark)
            onSecondaryContainer = tone(SystemColor.system_on_secondary_container_light, SystemColor.system_on_secondary_container_dark)
            tertiaryContainer = tone(SystemColor.system_tertiary_container_light, SystemColor.system_tertiary_container_dark)
            onTertiaryContainer = tone(SystemColor.system_on_tertiary_container_light, SystemColor.system_on_tertiary_container_dark)
            error = tone(SystemColor.system_error_light, SystemColor.system_error_dark)
            onError = tone(SystemColor.system_on_error_light, SystemColor.system_on_error_dark)
        } else {
            container = mix(surface, primary, if (night) .09f else .065f)
            low = mix(surface, primary, if (night) .05f else .04f)
            high = mix(surface, primary, if (night) .16f else .12f)
            outline = mix(surface, muted, .62f)
            divider = mix(surface, muted, .34f)
            primaryContainer = mix(surface, primary, if (night) .28f else .19f)
            onPrimaryContainer = text
            onSecondaryContainer = text
            tertiaryContainer = if (night) 0xff633b48.toInt() else 0xffffd8e4.toInt()
            onTertiaryContainer = if (night) 0xffffd8e4.toInt() else 0xff31111d.toInt()
            error = if (night) 0xffffb4ab.toInt() else 0xffba1a1a.toInt()
            onError = if (night) 0xff690005.toInt() else Color.WHITE
        }
    }
    val press = (primary and 0xffffff) or 0x29000000
    fun dp(value: Int) = (value * density).roundToInt()
}

internal fun mix(a: Int, b: Int, amount: Float): Int {
    fun blend(x: Int, y: Int) = (x + (y - x) * amount).roundToInt()
    return Color.rgb(blend(Color.red(a), Color.red(b)), blend(Color.green(a), Color.green(b)),
        blend(Color.blue(a), Color.blue(b)))
}
