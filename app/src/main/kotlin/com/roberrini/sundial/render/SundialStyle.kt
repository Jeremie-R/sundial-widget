package com.roberrini.sundial.render

import androidx.annotation.StringRes
import com.roberrini.sundial.R

/** The five treatments from the design lab. */
enum class Look(@param:StringRes val label: Int) {
    PILLOW(R.string.look_pillow),
    BOLD(R.string.look_bold),
    LINE(R.string.look_line),
    HIGH_CONTRAST(R.string.look_high_contrast),
    BEADS(R.string.look_beads),

    /** A mark every quarter of an hour, long on the hour: the path as a ruler. */
    TICKS(R.string.look_ticks),

    /** A faint path, the last hours lit behind the sun, and the sun as a burst. */
    COMET(R.string.look_comet),

    /** The sun's track, and a second one inside it for the moon's hours up. */
    TWIN(R.string.look_twin),

    /**
     * A ticked ring with the clock on a disc that is pushed away from whatever is
     * lit, so the face leans through the day and is never symmetric.
     */
    COUNTERWEIGHT(R.string.look_counterweight),
}

/** Background silhouette behind the dial. */
enum class Shape(@param:StringRes val label: Int) {
    NONE(R.string.shape_none),
    CIRCLE(R.string.shape_circle),
    SQUIRCLE(R.string.shape_squircle),
    COOKIE_12(R.string.shape_cookie12),
    COOKIE_9(R.string.shape_cookie9),
    COOKIE_7(R.string.shape_cookie7),
    COOKIE_4(R.string.shape_cookie4),
    CLOVER_8(R.string.shape_clover8),
    SUNNY(R.string.shape_sunny),
    BURST(R.string.shape_burst),
}

/** How the sun is drawn while it is below the twilight line. */
enum class NightSun(@param:StringRes val label: Int) {
    OUTLINE(R.string.night_outline),
    MOON(R.string.night_moon),
    HIDDEN(R.string.night_hidden),
}

/** How the thin bar from the daylight track out to astronomical dawn/dusk is drawn. */
enum class TwilightBar(@param:StringRes val label: Int) {
    /** One uniform line all the way. */
    PLAIN(R.string.twilight_plain),
    /** Three bands (civil, nautical, astronomical) fading outward. */
    FADING(R.string.twilight_fading),
}

/**
 * What marks the sun on its track. Every look has always drawn a disc; these are
 * the shapes that are worth drawing instead, and they work on any of them.
 */
enum class SunMarker(@param:StringRes val label: Int) {
    /** Whatever disc the look draws for itself. */
    DOT(R.string.sun_dot),
    /** Rays and a disc: the sun as a child draws it. */
    BURST(R.string.sun_burst),
    /** A rounded bar lying along the radius, like a mark cut into the ring. */
    NOTCH(R.string.sun_notch),
}

/** Everything about the dial's appearance that isn't a colour. */
data class SundialStyle(
    val look: Look = Look.PILLOW,
    val shape: Shape = Shape.COOKIE_12,
    val twilightBar: TwilightBar = TwilightBar.PLAIN,
    val nightSun: NightSun = NightSun.OUTLINE,
    /** What stands for the sun while it is above the horizon. */
    val sunMarker: SunMarker = SunMarker.DOT,
    val sparkles: Boolean = false,
    val face: ClockFace = ClockFace.DIGITAL,
    val typeface: ClockTypeface = ClockTypeface.MODERN,
    val weight: ClockWeight = ClockWeight.BOLD,
    val handWeight: HandWeight = HandWeight.REGULAR,
    val stackColors: StackColors = StackColors.SOLID,
    val moonStyle: MoonStyle = MoonStyle.SIMPLE,
    /** Flat digits, or an extrusion down the diagonal. Digital and city faces only. */
    /** Hands, or two filling rings. Analog face only. */
    val analogStyle: AnalogStyle = AnalogStyle.HANDS,
    /**
     * Whether the accent crosses toward the palette's third tone as the sun nears a
     * horizon, so morning and evening are a different colour from noon. Off by
     * default: a widget whose colour moves is a choice, not something to wake up to.
     */
    val dayTint: Boolean = false,
    /** Long or short form of the city's name, for the city face and the 1x1's label. */
    val cityLabel: CityLabel = CityLabel.FULL,
    /** On the 1x1, whether the city's short name sits in the middle of the dial. */
    val smallLabel: Boolean = false,
) {
    /**
     * Whether the digits have to be painted into the dial bitmap rather than left to a
     * TextClock: a bundled font cannot be applied to a view the launcher inflates, and
     * the stacked face needs each digit placed and part-erased by hand. Those faces are
     * re-rendered every minute instead of every quarter of an hour.
     */
    val drawsTimeInBitmap: Boolean
        get() = when (face) {
            ClockFace.STACKED -> true
            // The counterweight writes the time off the middle of the dial, where the
        // launcher's own clock view cannot put it, so it paints its own digits too.
        ClockFace.DIGITAL, ClockFace.CITY -> typeface.custom || look == Look.COUNTERWEIGHT
            // Orbit's rings are part of the dial; only hands can be left to the launcher.
            // The counterweight's hands hang off the disc, not the middle, so the
        // launcher's own clock view cannot draw them: they go in the bitmap.
        ClockFace.ANALOG -> analogStyle == AnalogStyle.ORBIT || look == Look.COUNTERWEIGHT
            ClockFace.MOON, ClockFace.NONE -> false
        }
}
