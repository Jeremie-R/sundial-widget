package com.roberrini.sundial.location

import android.content.Context
import com.roberrini.sundial.render.CityLabel
import com.roberrini.sundial.settings.AppearanceSettings
import com.roberrini.sundial.settings.WidgetDesign
import java.time.ZoneId

/** A resolved place: where to compute the sky for, and what to call it. */
data class Place(
    val lat: Double,
    val lon: Double,
    val zone: ZoneId,
    /** Full name, e.g. "San Francisco". */
    val name: String,
    /** Three letters, e.g. "SAN". */
    val code: String,
) {
    fun label(style: CityLabel): String = if (style == CityLabel.SHORT) code else name
}

/**
 * Where one widget looks. A widget pinned to a city shows that city's day in that city's
 * own time zone; one left on "same as the app" follows the phone.
 */
object WidgetPlace {

    fun of(context: Context, design: WidgetDesign): Place? {
        AppearanceSettings.city(context, design)?.let { return of(it) }
        return ofApp(context)
    }

    fun of(city: City) = Place(city.lat, city.lon, city.zoneId, city.name, city.code)

    /** The app's own location: the device fix or the city picked in settings. */
    fun ofApp(context: Context): Place? {
        LocationSettings.city(context)?.takeIf { LocationSettings.source(context) == LocationSource.CITY }
            ?.let { return of(it) }
        val fix = LocationSettings.resolve(context) ?: return null
        // A device fix has no name of its own, so the nearest listed city lends one.
        val near = Cities.nearest(fix.lat, fix.lon)
        return Place(fix.lat, fix.lon, ZoneId.systemDefault(), near.name, near.code)
    }

    /** The text a widget writes for its place: the user's own letters win if they set any. */
    fun labelFor(context: Context, design: WidgetDesign, place: Place?): String {
        val typed = AppearanceSettings.labelText(context, design)
        if (typed.isNotBlank()) return typed
        val style = AppearanceSettings.style(context, design).cityLabel
        return place?.label(style) ?: fallback(style)
    }

    private fun fallback(style: CityLabel) = if (style == CityLabel.SHORT) "---" else ""
}
