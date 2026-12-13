package com.roberrini.sundial.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.roberrini.sundial.R
import com.roberrini.sundial.location.Cities
import com.roberrini.sundial.location.City
import com.roberrini.sundial.render.CityLabel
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

/** Where a dial's colours come from: the device's own Material You palette, or a fixed hue. */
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
 * Every key is written under a [StyleTarget]'s prefix, so each placed widget keeps its
 * own look, palette and city. The unprefixed keys belong to the medium template, which
 * is where the settings lived before widgets became individually configurable — so
 * nothing anyone had already set up moved.
 *
 * The app's own screen uses [appColors], which reads those same unprefixed keys.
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
    private const val KEY_CITY_LABEL = "city_label"
    private const val KEY_LABEL_TEXT = "label_text"
    private const val KEY_SMALL_LABEL = "small_label"
    private const val KEY_HUE = "hue"
    private const val KEY_THEME = "theme"
    private const val KEY_CITY = "widget_city"

    /** Every key a target owns, so one widget's settings can be copied or deleted whole. */
    private val ALL_KEYS = listOf(
        KEY_LOOK, KEY_SHAPE, KEY_FACE, KEY_TYPEFACE, KEY_WEIGHT, KEY_HAND_WEIGHT,
        KEY_STACK_COLORS, KEY_MOON_STYLE, KEY_TWILIGHT_BAR, KEY_NIGHT_SUN, KEY_SPARKLES,
        KEY_CITY_LABEL, KEY_LABEL_TEXT, KEY_SMALL_LABEL, KEY_HUE, KEY_THEME, KEY_CITY,
    )

    // ---- the style ----

    fun style(context: Context, target: StyleTarget): SundialStyle {
        val p = prefs(context)
        val d = SundialStyle()
        return SundialStyle(
            look = p.enum(target + KEY_LOOK, d.look),
            shape = p.enum(target + KEY_SHAPE, d.shape),
            twilightBar = p.enum(target + KEY_TWILIGHT_BAR, d.twilightBar),
            nightSun = p.enum(target + KEY_NIGHT_SUN, d.nightSun),
            sparkles = p.getBoolean(target + KEY_SPARKLES, d.sparkles),
            // Nothing legible fits in a single cell, so the small widget is the dial alone.
            face = if (target.size.showsClock) p.enum(target + KEY_FACE, d.face) else ClockFace.NONE,
            typeface = p.enum(target + KEY_TYPEFACE, d.typeface),
            weight = p.enum(target + KEY_WEIGHT, d.weight),
            handWeight = p.enum(target + KEY_HAND_WEIGHT, d.handWeight),
            stackColors = p.enum(target + KEY_STACK_COLORS, d.stackColors),
            moonStyle = p.enum(target + KEY_MOON_STYLE, d.moonStyle),
            cityLabel = p.enum(target + KEY_CITY_LABEL, d.cityLabel),
            smallLabel = p.getBoolean(target + KEY_SMALL_LABEL, d.smallLabel),
        )
    }

    fun setLook(c: Context, t: StyleTarget, v: Look) = put(c, t + KEY_LOOK, v.name)
    fun setShape(c: Context, t: StyleTarget, v: Shape) = put(c, t + KEY_SHAPE, v.name)
    fun setTwilightBar(c: Context, t: StyleTarget, v: TwilightBar) = put(c, t + KEY_TWILIGHT_BAR, v.name)
    fun setNightSun(c: Context, t: StyleTarget, v: NightSun) = put(c, t + KEY_NIGHT_SUN, v.name)
    fun setFace(c: Context, t: StyleTarget, v: ClockFace) = put(c, t + KEY_FACE, v.name)
    fun setTypeface(c: Context, t: StyleTarget, v: ClockTypeface) = put(c, t + KEY_TYPEFACE, v.name)
    fun setWeight(c: Context, t: StyleTarget, v: ClockWeight) = put(c, t + KEY_WEIGHT, v.name)
    fun setHandWeight(c: Context, t: StyleTarget, v: HandWeight) = put(c, t + KEY_HAND_WEIGHT, v.name)
    fun setStackColors(c: Context, t: StyleTarget, v: StackColors) = put(c, t + KEY_STACK_COLORS, v.name)
    fun setMoonStyle(c: Context, t: StyleTarget, v: MoonStyle) = put(c, t + KEY_MOON_STYLE, v.name)
    fun setCityLabel(c: Context, t: StyleTarget, v: CityLabel) = put(c, t + KEY_CITY_LABEL, v.name)
    fun setSparkles(c: Context, t: StyleTarget, on: Boolean) = prefs(c).edit { putBoolean(t + KEY_SPARKLES, on) }
    fun setSmallLabel(c: Context, t: StyleTarget, on: Boolean) = prefs(c).edit { putBoolean(t + KEY_SMALL_LABEL, on) }

    /** A label the user typed to replace the city's own name; blank means "use the city". */
    fun labelText(context: Context, target: StyleTarget): String =
        prefs(context).getString(target + KEY_LABEL_TEXT, null).orEmpty()

    fun setLabelText(context: Context, target: StyleTarget, text: String) =
        prefs(context).edit { putString(target + KEY_LABEL_TEXT, text.trim()) }

    // ---- the palette ----

    fun huePreset(context: Context, target: StyleTarget? = null): HuePreset =
        prefs(context).enum(key(target, KEY_HUE), HuePreset.DEVICE)

    fun setHuePreset(context: Context, target: StyleTarget?, preset: HuePreset) =
        put(context, key(target, KEY_HUE), preset.name)

    fun themeMode(context: Context, target: StyleTarget? = null): ThemeMode =
        prefs(context).enum(key(target, KEY_THEME), ThemeMode.AUTO)

    fun setThemeMode(context: Context, target: StyleTarget?, mode: ThemeMode) =
        put(context, key(target, KEY_THEME), mode.name)

    fun isDark(context: Context, target: StyleTarget? = null): Boolean = when (themeMode(context, target)) {
        ThemeMode.AUTO -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    fun colors(context: Context, target: StyleTarget? = null): SundialColors {
        val hue = huePreset(context, target).degrees
        val dark = isDark(context, target)
        return if (hue == null) SundialColors.fromSystem(context, dark) else SundialColors.fromHue(hue, dark)
    }

    /** The palette for the app's own screens. */
    fun appColors(context: Context): SundialColors = colors(context, null)

    // ---- the place ----

    /** The city this target is pinned to, or null to follow the app's own location. */
    fun city(context: Context, target: StyleTarget): City? =
        Cities.byId(prefs(context).getString(target + KEY_CITY, null))

    fun setCity(context: Context, target: StyleTarget, city: City?) = prefs(context).edit {
        if (city == null) remove(target + KEY_CITY) else putString(target + KEY_CITY, city.id)
    }

    // ---- instance lifecycle ----

    /**
     * Give a newly placed widget its own copy of the template, once. After this it is
     * independent: editing the template again will not reach back into it.
     */
    fun materialise(context: Context, instance: StyleTarget.Instance) {
        val p = prefs(context)
        if (p.getBoolean(instance + KEY_BORN, false)) return
        val template = StyleTarget.Template(instance.size)
        p.edit {
            putBoolean(instance + KEY_BORN, true)
            for (key in ALL_KEYS) {
                val value = p.all[template + key] ?: continue
                when (value) {
                    is String -> putString(instance + key, value)
                    is Boolean -> putBoolean(instance + key, value)
                }
            }
        }
    }

    /** The launcher dropped a widget: take its settings with it. */
    fun forget(context: Context, instance: StyleTarget.Instance) = prefs(context).edit {
        remove(instance + KEY_BORN)
        for (key in ALL_KEYS) remove(instance + key)
    }

    // ---- plumbing ----

    private const val KEY_BORN = "born"

    private fun key(target: StyleTarget?, key: String) = (target?.prefix ?: "") + key

    private fun put(context: Context, key: String, value: String) = prefs(context).edit { putString(key, value) }

    private operator fun StyleTarget.plus(key: String): String = prefix + key

    private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
        getString(key, null)?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
