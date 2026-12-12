package com.roberrini.sundial.settings

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.roberrini.sundial.R
import com.roberrini.sundial.render.ClockFace
import com.roberrini.sundial.render.ClockTypeface
import com.roberrini.sundial.render.ClockWeight
import com.roberrini.sundial.render.HandWeight
import com.roberrini.sundial.render.Look
import com.roberrini.sundial.render.MoonStyle
import com.roberrini.sundial.render.NightSun
import com.roberrini.sundial.render.Shape
import com.roberrini.sundial.render.StackColors
import com.roberrini.sundial.render.SundialColors
import com.roberrini.sundial.render.SundialStyle
import com.roberrini.sundial.render.TwilightBar
import com.roberrini.sundial.widget.WidgetSize

/** Where the widget's colours come from: the device's own Material You palette, or a fixed hue. */
enum class HuePreset(@param:StringRes val label: Int, val degrees: Double?) {
    DEVICE(R.string.hue_device, null),
    TEAL(R.string.hue_teal, 195.0),
    SKY(R.string.hue_sky, 240.0),
    LAVENDER(R.string.hue_lavender, 300.0),
    ROSE(R.string.hue_rose, 350.0),
    PEACH(R.string.hue_peach, 45.0),
    LIME(R.string.hue_lime, 125.0),
}

enum class ThemeMode(@param:StringRes val label: Int) {
    AUTO(R.string.theme_auto),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

/**
 * Persisted appearance choices, and the palette/style they resolve to.
 *
 * Every style key is stored once per [WidgetSize] (see [WidgetSize.prefix]), so each
 * widget keeps its own look. The palette, the theme and the location stay shared.
 */
object AppearanceSettings {

    private const val PREFS = "sundial"
    private const val KEY_LOOK = "look"
    private const val KEY_SHAPE = "shape"
    private const val KEY_FACE = "clock_face"
    private const val KEY_TYPEFACE = "clock_typeface"
    private const val KEY_WEIGHT = "clock_weight"
    private const val KEY_HAND_WEIGHT = "hand_weight"
    private const val KEY_STACK_COLORS = "stack_colors"
    private const val KEY_MOON_STYLE = "moon_style"
    private const val KEY_TWILIGHT_BAR = "twilight_bar"
    private const val KEY_NIGHT_SUN = "night_sun"
    private const val KEY_SPARKLES = "sparkles"
    private const val KEY_HUE = "hue"
    private const val KEY_THEME = "theme"

    fun style(context: Context, size: WidgetSize = WidgetSize.MEDIUM): SundialStyle {
        val p = prefs(context)
        val defaults = SundialStyle()
        return SundialStyle(
            look = p.enum(size + KEY_LOOK, defaults.look),
            shape = p.enum(size + KEY_SHAPE, defaults.shape),
            twilightBar = p.enum(size + KEY_TWILIGHT_BAR, defaults.twilightBar),
            nightSun = p.enum(size + KEY_NIGHT_SUN, defaults.nightSun),
            sparkles = p.getBoolean(size + KEY_SPARKLES, defaults.sparkles),
            // Nothing legible fits in a single cell, so the small widget is the dial alone.
            face = if (size.showsClock) p.enum(size + KEY_FACE, defaults.face) else ClockFace.NONE,
            typeface = p.enum(size + KEY_TYPEFACE, defaults.typeface),
            weight = p.enum(size + KEY_WEIGHT, defaults.weight),
            handWeight = p.enum(size + KEY_HAND_WEIGHT, defaults.handWeight),
            stackColors = p.enum(size + KEY_STACK_COLORS, defaults.stackColors),
            moonStyle = p.enum(size + KEY_MOON_STYLE, defaults.moonStyle),
        )
    }

    fun setLook(context: Context, size: WidgetSize, look: Look) = put(context, size + KEY_LOOK, look.name)
    fun setShape(context: Context, size: WidgetSize, shape: Shape) = put(context, size + KEY_SHAPE, shape.name)
    fun setTwilightBar(context: Context, size: WidgetSize, bar: TwilightBar) = put(context, size + KEY_TWILIGHT_BAR, bar.name)
    fun setNightSun(context: Context, size: WidgetSize, nightSun: NightSun) = put(context, size + KEY_NIGHT_SUN, nightSun.name)
    fun setFace(context: Context, size: WidgetSize, face: ClockFace) = put(context, size + KEY_FACE, face.name)
    fun setTypeface(context: Context, size: WidgetSize, typeface: ClockTypeface) = put(context, size + KEY_TYPEFACE, typeface.name)
    fun setWeight(context: Context, size: WidgetSize, weight: ClockWeight) = put(context, size + KEY_WEIGHT, weight.name)
    fun setHandWeight(context: Context, size: WidgetSize, hands: HandWeight) = put(context, size + KEY_HAND_WEIGHT, hands.name)
    fun setStackColors(context: Context, size: WidgetSize, colors: StackColors) = put(context, size + KEY_STACK_COLORS, colors.name)
    fun setMoonStyle(context: Context, size: WidgetSize, style: MoonStyle) = put(context, size + KEY_MOON_STYLE, style.name)

    fun setSparkles(context: Context, size: WidgetSize, on: Boolean) =
        prefs(context).edit { putBoolean(size + KEY_SPARKLES, on) }

    fun huePreset(context: Context): HuePreset = prefs(context).enum(KEY_HUE, HuePreset.DEVICE)
    fun setHuePreset(context: Context, preset: HuePreset) = prefs(context).edit { putString(KEY_HUE, preset.name) }

    fun themeMode(context: Context): ThemeMode = prefs(context).enum(KEY_THEME, ThemeMode.AUTO)
    fun setThemeMode(context: Context, mode: ThemeMode) = prefs(context).edit { putString(KEY_THEME, mode.name) }

    fun isDark(context: Context): Boolean = when (themeMode(context)) {
        ThemeMode.AUTO -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    fun colors(context: Context, dark: Boolean = isDark(context)): SundialColors {
        val hue = huePreset(context).degrees
        return if (hue == null) SundialColors.fromSystem(context, dark) else SundialColors.fromHue(hue, dark)
    }

    private fun put(context: Context, key: String, value: String) = prefs(context).edit { putString(key, value) }

    /** This size's name for a key: the medium widget owns the bare key, for continuity. */
    private operator fun WidgetSize.plus(key: String): String = prefix + key

    private inline fun <reified E : Enum<E>> android.content.SharedPreferences.enum(key: String, default: E): E =
        getString(key, null)?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
