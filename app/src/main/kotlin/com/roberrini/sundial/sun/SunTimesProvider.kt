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
    fun today(place: Place?): SunTimes = on(place, 0)

    /**
     * The sun [daysFromToday] either side of today, so the app can say how much the
     * day has gained or lost. Counted in that place's own time zone, which is the only
     * place "yesterday" means anything.
     */
    fun on(context: Context, daysFromToday: Long): SunTimes = on(WidgetPlace.ofApp(context), daysFromToday)

    fun on(place: Place?, daysFromToday: Long): SunTimes {
        if (place == null) return SunTimes.DEFAULT
        val date = LocalDate.now(place.zone).plusDays(daysFromToday)
        return SunCalculator.compute(place.lat, place.lon, date, place.zone)
    }
}
