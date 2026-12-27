package com.roberrini.sundial.render

import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateFormat
import com.roberrini.sundial.location.Place
import com.roberrini.sundial.location.WidgetPlace
import com.roberrini.sundial.moon.MoonProvider
import com.roberrini.sundial.settings.AppearanceSettings
import com.roberrini.sundial.settings.WidgetDesign
import com.roberrini.sundial.sun.SunTimesProvider
import com.roberrini.sundial.time.DayProgress
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The dial as the widget would draw it right now, with the time and date painted in.
 * Shared by the landing page's hero, the settings previews and thumbnails, and by the
 * widget itself for the faces whose digits cannot be left to a TextClock.
 */
object DialPreview {

    fun render(
        context: Context,
        sizePx: Int,
        style: SundialStyle,
        colors: SundialColors,
        place: Place? = WidgetPlace.ofApp(context),
        label: String = "",
        parts: SundialRenderer.Parts = SundialRenderer.Parts.ALL,
    ): Bitmap = SundialRenderer.render(
        width = sizePx,
        height = sizePx,
        progress = DayProgress.now(place?.zone ?: java.time.ZoneId.systemDefault()),
        sunTimes = SunTimesProvider.today(place),
        colors = colors,
        style = style,
        text = overlay(context, style, place, label),
        moon = MoonProvider.today(place),
        parts = parts,
    )

    /**
     * The time, date and font to paint into the dial. Follows the device's 12/24-hour
     * setting, as the widget's TextClocks do, so a preview and the widget agree.
     */
    fun overlay(
        context: Context,
        style: SundialStyle,
        place: Place? = null,
        label: String = "",
    ): SundialRenderer.TextOverlay {
        val h24 = DateFormat.is24HourFormat(context)
        val zone = place?.zone ?: java.time.ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val now = LocalTime.now(zone)
        fun format(pattern: String) = now.format(DateTimeFormatter.ofPattern(pattern))
        return SundialRenderer.TextOverlay(
            time = format(if (h24) "HH:mm" else "h:mm"),
            date = "${today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${today.dayOfMonth}",
            city = label,
            // The stack is always four digits, so the hour keeps its leading zero.
            hour = format(if (h24) "HH" else "hh"),
            minute = format("mm"),
            typeface = ClockFonts.digits(context, style.typeface, style.weight),
        )
    }
}
