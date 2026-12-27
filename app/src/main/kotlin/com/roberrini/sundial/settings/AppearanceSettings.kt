package com.roberrini.sundial.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.roberrini.sundial.R
import com.roberrini.sundial.location.Cities
import com.roberrini.sundial.location.City
import com.roberrini.sundial.render.AnalogStyle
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
import com.roberrini.sundial.render.SunMarker
import com.roberrini.sundial.render.SundialColors
import com.roberrini.sundial.render.SundialStyle
import com.roberrini.sundial.render.TwilightBar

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
 * Every key is written under a [WidgetDesign]'s prefix, so each saved widget keeps its
 * own look, palette and city. The app's own screen has no design of its own and uses the
 * unprefixed keys, read through [appColors].
 */
object AppearanceSettings {

    private const val PREFS = "sundial"
    /** The home page only; nothing to do with any one widget. */
    private const val KEY_COMPACT_HOME = "compact_home"

    private const val KEY_LOOK = "look"
    private const val KEY_SHAPE = "shape"
    private const val KEY_FACE = "clock_face"
    private const val KEY_TYPEFACE = "clock_typeface"
    private const val KEY_WEIGHT = "clock_weight"
    private const val KEY_HAND_WEIGHT = "hand_weight"
    private const val KEY_STACK_COLORS = "stack_colors"
    private const val KEY_MOON_STYLE = "moon_style"
    private const val KEY_ANALOG_STYLE = "analog_style"
    private const val KEY_DAY_TINT = "day_tint"
    private const val KEY_TWILIGHT_BAR = "twilight_bar"
    private const val KEY_NIGHT_SUN = "night_sun"
    private const val KEY_SUN_MARKER = "sun_marker"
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
        KEY_STACK_COLORS, KEY_MOON_STYLE, KEY_ANALOG_STYLE, KEY_DAY_TINT,
        KEY_TWILIGHT_BAR, KEY_NIGHT_SUN, KEY_SUN_MARKER, KEY_SPARKLES,
        KEY_CITY_LABEL, KEY_LABEL_TEXT, KEY_SMALL_LABEL, KEY_HUE, KEY_THEME, KEY_CITY,
    )

    // ---- the style ----

    fun style(context: Context, design: WidgetDesign): SundialStyle {
        val p = prefs(context)
        val d = SundialStyle()
        return SundialStyle(
            look = p.enum(design + KEY_LOOK, d.look),
            shape = p.enum(design + KEY_SHAPE, d.shape),
            twilightBar = p.enum(design + KEY_TWILIGHT_BAR, d.twilightBar),
            nightSun = p.enum(design + KEY_NIGHT_SUN, d.nightSun),
            sunMarker = p.enum(design + KEY_SUN_MARKER, d.sunMarker),
            sparkles = p.getBoolean(design + KEY_SPARKLES, d.sparkles),
            // Nothing legible fits in a single cell, so the small widget is the dial alone.
            face = if (design.size.showsClock) p.enum(design + KEY_FACE, d.face) else ClockFace.NONE,
            typeface = p.enum(design + KEY_TYPEFACE, d.typeface),
            weight = p.enum(design + KEY_WEIGHT, d.weight),
            handWeight = p.enum(design + KEY_HAND_WEIGHT, d.handWeight),
            stackColors = p.enum(design + KEY_STACK_COLORS, d.stackColors),
            moonStyle = p.enum(design + KEY_MOON_STYLE, d.moonStyle),
            analogStyle = p.enum(design + KEY_ANALOG_STYLE, d.analogStyle),
            dayTint = p.getBoolean(design + KEY_DAY_TINT, d.dayTint),
            cityLabel = p.enum(design + KEY_CITY_LABEL, d.cityLabel),
            smallLabel = p.getBoolean(design + KEY_SMALL_LABEL, d.smallLabel),
        )
    }

    fun setLook(c: Context, d: WidgetDesign, v: Look) = put(c, d + KEY_LOOK, v.name)
    fun setShape(c: Context, d: WidgetDesign, v: Shape) = put(c, d + KEY_SHAPE, v.name)
    fun setTwilightBar(c: Context, d: WidgetDesign, v: TwilightBar) = put(c, d + KEY_TWILIGHT_BAR, v.name)
    fun setNightSun(c: Context, d: WidgetDesign, v: NightSun) = put(c, d + KEY_NIGHT_SUN, v.name)
    fun setSunMarker(c: Context, d: WidgetDesign, v: SunMarker) = put(c, d + KEY_SUN_MARKER, v.name)
    fun setFace(c: Context, d: WidgetDesign, v: ClockFace) = put(c, d + KEY_FACE, v.name)
    fun setTypeface(c: Context, d: WidgetDesign, v: ClockTypeface) = put(c, d + KEY_TYPEFACE, v.name)
    fun setWeight(c: Context, d: WidgetDesign, v: ClockWeight) = put(c, d + KEY_WEIGHT, v.name)
    fun setHandWeight(c: Context, d: WidgetDesign, v: HandWeight) = put(c, d + KEY_HAND_WEIGHT, v.name)
    fun setStackColors(c: Context, d: WidgetDesign, v: StackColors) = put(c, d + KEY_STACK_COLORS, v.name)
    fun setMoonStyle(c: Context, d: WidgetDesign, v: MoonStyle) = put(c, d + KEY_MOON_STYLE, v.name)
    fun setAnalogStyle(c: Context, d: WidgetDesign, v: AnalogStyle) = put(c, d + KEY_ANALOG_STYLE, v.name)
    fun setDayTint(c: Context, d: WidgetDesign, on: Boolean) = prefs(c).edit { putBoolean(d + KEY_DAY_TINT, on) }
    fun setCityLabel(c: Context, d: WidgetDesign, v: CityLabel) = put(c, d + KEY_CITY_LABEL, v.name)
    fun setSparkles(c: Context, d: WidgetDesign, on: Boolean) = prefs(c).edit { putBoolean(d + KEY_SPARKLES, on) }
    fun setSmallLabel(c: Context, d: WidgetDesign, on: Boolean) = prefs(c).edit { putBoolean(d + KEY_SMALL_LABEL, on) }

    /** A label the user typed to replace the city's own name; blank means "use the city". */
    fun labelText(context: Context, design: WidgetDesign): String =
        prefs(context).getString(design + KEY_LABEL_TEXT, null).orEmpty()

    fun setLabelText(context: Context, design: WidgetDesign, text: String) =
        prefs(context).edit { putString(design + KEY_LABEL_TEXT, text.trim()) }

    // ---- the palette ----

    fun huePreset(context: Context, design: WidgetDesign? = null): HuePreset =
        prefs(context).enum(key(design, KEY_HUE), HuePreset.DEVICE)

    fun setHuePreset(context: Context, design: WidgetDesign?, preset: HuePreset) =
        put(context, key(design, KEY_HUE), preset.name)

    fun themeMode(context: Context, design: WidgetDesign? = null): ThemeMode =
        prefs(context).enum(key(design, KEY_THEME), ThemeMode.AUTO)

    fun setThemeMode(context: Context, design: WidgetDesign?, mode: ThemeMode) =
        put(context, key(design, KEY_THEME), mode.name)

    fun isDark(context: Context, design: WidgetDesign? = null): Boolean = when (themeMode(context, design)) {
        ThemeMode.AUTO -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    fun colors(context: Context, design: WidgetDesign? = null): SundialColors {
        val hue = huePreset(context, design).degrees
        val dark = isDark(context, design)
        return if (hue == null) SundialColors.fromSystem(context, dark) else SundialColors.fromHue(hue, dark)
    }

    /** The palette for the app's own screens. */
    fun appColors(context: Context): SundialColors = colors(context, null)

    // ---- the place ----

    /** The city this target is pinned to, or null to follow the app's own location. */
    fun city(context: Context, design: WidgetDesign): City? =
        Cities.byId(prefs(context).getString(design + KEY_CITY, null))

    fun setCity(context: Context, design: WidgetDesign, city: City?) = prefs(context).edit {
        if (city == null) remove(design + KEY_CITY) else putString(design + KEY_CITY, city.id)
    }

    // ---- copying and clearing, for the library ----

    /** Copy every setting from one key prefix to another; used when migrating. */
    fun copyAll(from: SharedPreferences, to: SharedPreferences.Editor, fromPrefix: String, toPrefix: String) {
        for (key in ALL_KEYS) {
            when (val value = from.all[fromPrefix + key]) {
                is String -> to.putString(toPrefix + key, value)
                is Boolean -> to.putBoolean(toPrefix + key, value)
                else -> Unit
            }
        }
    }

    /** Forget everything a deleted design had. */
    fun removeAll(editor: SharedPreferences.Editor, design: WidgetDesign) {
        for (key in ALL_KEYS) editor.remove(design.prefix + key)
    }

    // ---- plumbing ----

    private fun key(design: WidgetDesign?, key: String) = (design?.prefix ?: "") + key

    private fun put(context: Context, key: String, value: String) = prefs(context).edit { putString(key, value) }

    private operator fun WidgetDesign.plus(key: String): String = prefix + key

    private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
        getString(key, null)?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    /** Whether the home page is folded down to the figures and nothing else. */
    fun compactHome(context: Context): Boolean = prefs(context).getBoolean(KEY_COMPACT_HOME, false)

    fun setCompactHome(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_COMPACT_HOME, value).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
