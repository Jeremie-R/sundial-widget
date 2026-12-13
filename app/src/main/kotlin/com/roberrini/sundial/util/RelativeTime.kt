package com.roberrini.sundial.util

import android.content.Context
import com.roberrini.sundial.R
import java.time.Duration

/**
 * "in 3 days", "4 hours ago" — one coarse unit, which is all a sky event needs. Minutes
 * up to an hour, hours up to two days, days after that.
 */
object RelativeTime {

    fun span(context: Context, duration: Duration): String {
        val minutes = duration.abs().toMinutes()
        return when {
            minutes < 60 -> context.resources.getQuantityString(R.plurals.dur_minutes, minutes.toInt(), minutes.toInt())
            minutes < 48 * 60 -> {
                val hours = (minutes / 60).toInt()
                context.resources.getQuantityString(R.plurals.dur_hours, hours, hours)
            }
            else -> {
                val days = (minutes / 1440).toInt()
                context.resources.getQuantityString(R.plurals.dur_days, days, days)
            }
        }
    }
}
