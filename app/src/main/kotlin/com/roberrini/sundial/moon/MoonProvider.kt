package com.roberrini.sundial.moon

import android.content.Context
import com.roberrini.sundial.location.Place
import com.roberrini.sundial.location.WidgetPlace
import java.time.LocalDate

/** Today's moon for a place, or null when there is no location yet. */
object MoonProvider {

    /** The app's own location. */
    fun today(context: Context): MoonInfo? = today(WidgetPlace.ofApp(context))

    fun today(place: Place?): MoonInfo? {
        if (place == null) return null
        return MoonCalculator.info(LocalDate.now(place.zone), place.zone, place.lat, place.lon)
    }
}
