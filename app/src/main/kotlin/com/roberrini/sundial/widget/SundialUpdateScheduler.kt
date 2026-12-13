package com.roberrini.sundial.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.roberrini.sundial.settings.AppearanceSettings
import com.roberrini.sundial.settings.WidgetLibrary
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * Schedules the periodic re-render that moves the sun. Uses an inexact, non-wakeup
 * `RTC` repeating alarm: it never wakes the device on its own and is delivered the next
 * time the device is awake, which is the least battery-invasive option that still keeps
 * the dot moving whenever the screen is on. No exact-alarm permission is needed.
 *
 * Where the digits are a TextClock, they update every minute regardless of this alarm,
 * and [UPDATE_INTERVAL_MS] only has to keep the sun moving. The faces whose digits are
 * painted into the bitmap have no such help, so they tick at [MINUTE_INTERVAL_MS] —
 * still a non-wakeup alarm, so it costs nothing while the phone is asleep.
 */
object SundialUpdateScheduler {

    /**
     * How often the sun position is re-rendered. The only knob to tighten for finer
     * motion (AlarmManager enforces a floor of 1 minute for repeating alarms).
     */
    val UPDATE_INTERVAL_MS: Long = TimeUnit.MINUTES.toMillis(15)

    /** Cadence for the faces that draw their own digits; they have to keep up with the clock. */
    val MINUTE_INTERVAL_MS: Long = TimeUnit.MINUTES.toMillis(1)

    /**
     * One alarm serves every widget, so the fastest placed one sets the pace. A widget
     * that isn't on a home screen doesn't get a say.
     */
    fun intervalFor(context: Context): Long {
        val needsMinutes = WidgetSize.entries.any { size ->
            size.showsClock && size.ids(context).any { id ->
                AppearanceSettings.style(context, WidgetLibrary.designFor(context, id, size)).drawsTimeInBitmap
            }
        }
        return if (needsMinutes) MINUTE_INTERVAL_MS else UPDATE_INTERVAL_MS
    }

    fun schedule(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val interval = intervalFor(context)
        // Align the first tick to the next interval boundary (e.g. :00, :15, :30, :45).
        val now = System.currentTimeMillis()
        val firstTick = (now / interval + 1) * interval
        alarmManager.setInexactRepeating(
            AlarmManager.RTC,
            firstTick,
            interval,
            tickPendingIntent(context),
        )
        Log.d(TAG, "Scheduled ticks every ${interval / 1000}s, first at ${Date(firstTick)}")
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.cancel(tickPendingIntent(context))
    }

    private fun tickPendingIntent(context: Context): PendingIntent {
        // Always the medium provider, whichever sizes are placed: it is the component
        // the existing alarms already name, and its tick re-renders every size.
        val intent = Intent(context, SundialWidgetProvider::class.java)
            .setAction(BaseSundialProvider.ACTION_TICK)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val TAG = "SundialWidget"
    private const val REQUEST_CODE = 0
}
