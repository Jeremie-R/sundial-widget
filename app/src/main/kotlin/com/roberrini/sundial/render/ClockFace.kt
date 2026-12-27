package com.roberrini.sundial.render

import androidx.annotation.StringRes
import com.roberrini.sundial.R

/** What sits inside the dial. */
enum class ClockFace(@param:StringRes val label: Int) {
    /** HH:MM on one line, with the date beneath. */
    DIGITAL(R.string.face_digital),

    /** Four big digits in a 2x2 block, each tucked under the next. No date. */
    STACKED(R.string.face_stacked),

    /** HH:MM on one line, with the widget's city beneath instead of the date. */
    CITY(R.string.face_city),

    /** Hands, ticked by the launcher itself. */
    ANALOG(R.string.face_analog),

    /** Tonight's moon, filling the middle. No time or date. */
    MOON(R.string.face_moon),

    /** Nothing in the middle: just the dial, the sun path and the sun. */
    NONE(R.string.face_none),
    ;

    /** Whether this face shows digits, and so takes the typeface options. */
    val isDigital: Boolean get() = this == DIGITAL || this == STACKED || this == CITY
}

/** How a city's name is written on the dial. */
enum class CityLabel(@param:StringRes val label: Int) {
    /** The whole name: "San Francisco". */
    FULL(R.string.city_label_full),

    /** Three letters, airport-board style: "SAN". Overridable per widget. */
    SHORT(R.string.city_label_short),
}

/**
 * Type family for the digits.
 *
 * The two system families are drawn by a `TextClock` in the widget layout, which the
 * launcher ticks for free. [custom] families are bundled fonts: a `@font/` resource does
 * not apply when the launcher inflates our RemoteViews, so those digits are painted into
 * the dial bitmap instead and refreshed on a one-minute tick.
 */
enum class ClockTypeface(
    @param:StringRes val label: Int,
    /** Bundled font, painted into the bitmap rather than set on a TextClock. */
    val custom: Boolean = false,
    /** Whether [ClockWeight] does anything: single-style fonts ignore it. */
    val hasWeights: Boolean = true,
    /** Asset under `assets/fonts/`, for the bundled families. */
    val asset: String? = null,
) {
    MODERN(R.string.typeface_modern),
    CLASSIC(R.string.typeface_classic),

    /** Modak: one ultra-heavy weight, the roundest of the four. */
    BUBBLE(R.string.typeface_bubble, custom = true, hasWeights = false, asset = "fonts/modak.ttf"),

    /** Sour Gummy italic, opened out to its widest width axis. */
    WIDE(R.string.typeface_wide, custom = true, asset = "fonts/sour_gummy_italic.ttf"),

    /** Comic Neue Light (300). */
    LIGHT(R.string.typeface_light, custom = true, hasWeights = false, asset = "fonts/comic_neue_light.ttf"),
    ;

    /**
     * How wide a gap each digit cuts into the one behind it on the stacked face, as a
     * fraction of the digit's cap height. Thin faces need a finer gap or the strokes
     * are eaten by it.
     */
    fun haloFraction(weight: ClockWeight): Float = when {
        this == LIGHT -> 0.028f
        hasWeights && weight == ClockWeight.REGULAR -> 0.045f
        else -> 0.065f
    }
}

/** How heavy the digits are. Two steps, chosen per family rather than a free slider. */
enum class ClockWeight(@param:StringRes val label: Int) {
    REGULAR(R.string.weight_regular),
    BOLD(R.string.weight_bold),
}

/** Stroke of the analog hands. */
enum class HandWeight(@param:StringRes val label: Int, val fraction: Float) {
    FINE(R.string.hands_fine, 0.016f),
    REGULAR(R.string.hands_regular, 0.026f),
    BOLD(R.string.hands_bold, 0.040f),
}

/** How the four digits of the stacked face are coloured. */
enum class StackColors(@param:StringRes val label: Int) {
    /** All four in the look's own text colour. */
    SOLID(R.string.stack_solid),

    /** Alternating, so each digit separates from the one it sits on. */
    TONAL(R.string.stack_tonal),
}

/** How much detail the moon disc carries. */
enum class MoonStyle(@param:StringRes val label: Int) {
    /** A clean two-tone disc. */
    SIMPLE(R.string.moon_simple),

    /** The same disc with maria and craters shaded in. */
    DETAILED(R.string.moon_detailed),

    /** A photographed moon: limb darkening, soft maria, rayed craters, soft terminator. */
    REALISTIC(R.string.moon_realistic),

    /**
     * The system's own moon emoji. Only eight steps, so the wedge is rougher than the
     * drawn faces — but the moon it draws is the familiar one, which is the point.
     */
    EMOJI(R.string.moon_emoji),
}

/**
 * How the digits are painted. Flat is one pass in one tone; Cube repeats them down
 * the diagonal in receding tones, so the time reads as a solid object rather than a
 * label. It is a treatment, not a family, so it combines with any typeface.
 */
enum class DigitStyle(@param:StringRes val label: Int) {
    FLAT(R.string.digits_flat),
    CUBE(R.string.digits_cube),
}

/**
 * What the analog face shows. Hands are hands. Orbit replaces them with two filling
 * rings — hour outside, minute inside — which reads as a dial rather than a clock and
 * never has a hand lying across the time.
 */
enum class AnalogStyle(@param:StringRes val label: Int) {
    HANDS(R.string.analog_hands),
    ORBIT(R.string.analog_orbit),
}
