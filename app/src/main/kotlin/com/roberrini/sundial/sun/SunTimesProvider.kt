package com.roberrini.sundial.sun

import android.content.Context
import com.roberrini.sundial.location.Place
import com.roberrini.sundial.location.WidgetPlace
import java.time.LocalDate

/** Today's sun times for a place, or [SunTimes.DEFAULT] when there is none. */
object SunTimesProvider {

    /** The app's own location. */
    fun today(context: Context): SunTimes = today(WidgetPlace.ofApp(context))

    /** Today where [place] is, in that place's own time zone. */
    fun today(place: Place?): SunTimes {
        if (place == null) return SunTimes.DEFAULT
        return SunCalculator.compute(place.lat, place.lon, LocalDate.now(place.zone), place.zone)
    }
}
