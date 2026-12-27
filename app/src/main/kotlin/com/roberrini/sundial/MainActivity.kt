package com.roberrini.sundial

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import android.view.LayoutInflater
import android.widget.GridLayout
import com.roberrini.sundial.action.ActionSlot
import com.roberrini.sundial.action.LaunchAction
import com.roberrini.sundial.location.Cities
import com.roberrini.sundial.location.WidgetPlace
import com.roberrini.sundial.location.LocationSettings
import com.roberrini.sundial.location.LocationSource
import com.roberrini.sundial.moon.MoonInfo
import com.roberrini.sundial.moon.MoonProvider
import com.roberrini.sundial.render.DialPreview
import com.roberrini.sundial.render.MoonRenderer
import com.roberrini.sundial.render.MoonStyle
import com.roberrini.sundial.sun.DaySpan
import com.roberrini.sundial.sun.SunTimes
import com.roberrini.sundial.sun.SunTimesProvider
import com.roberrini.sundial.settings.AppearanceSettings
import com.roberrini.sundial.settings.WidgetLibrary
import com.roberrini.sundial.widget.WidgetSize
import com.roberrini.sundial.settings.WidgetDesign
import com.roberrini.sundial.util.AppLinks
import com.roberrini.sundial.util.DayTimeFormat
import com.roberrini.sundial.util.RelativeTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

/**
 * The app's home screen: the dial as the widget draws it now, today's sun and moon for
 * the configured location, and the buttons that leave for the clock app or settings.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var dial: ImageView
    private lateinit var location: TextView
    private lateinit var sunrise: TextView
    private lateinit var sunset: TextView
    private lateinit var countdownLine: TextView
    private lateinit var daylightValue: TextView
    private lateinit var daylightNote: TextView
    private lateinit var goldenValue: TextView
    private lateinit var goldenNote: TextView
    private lateinit var moonIcon: ImageView
    private lateinit var moonPhase: TextView
    private lateinit var moonIllumination: TextView
    private lateinit var moonCountdown: TextView
    private lateinit var compactMoonIcon: ImageView
    private lateinit var compactMoonValue: TextView
    private lateinit var compactMoonNote: TextView
    private lateinit var compactGoldenValue: TextView
    private lateinit var compactGoldenNote: TextView
    private lateinit var compactTwilightLabel: TextView
    private lateinit var densityButton: ImageButton

    /** True while the page is folded down to the figures; remembered between visits. */
    private var compact = false
    private lateinit var widgetGrid: GridLayout
    private lateinit var primaryButton: MaterialButton
    private lateinit var secondaryButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dial = findViewById(R.id.dial)
        location = findViewById(R.id.location)
        sunrise = findViewById(R.id.sunrise_value)
        sunset = findViewById(R.id.sunset_value)
        countdownLine = findViewById(R.id.countdown_line)
        daylightValue = findViewById(R.id.daylight_value)
        daylightNote = findViewById(R.id.daylight_note)
        goldenValue = findViewById(R.id.golden_value)
        goldenNote = findViewById(R.id.golden_note)
        moonIcon = findViewById(R.id.moon_icon)
        moonPhase = findViewById(R.id.moon_phase)
        moonIllumination = findViewById(R.id.moon_illumination)
        moonCountdown = findViewById(R.id.moon_countdown)
        compactMoonIcon = findViewById(R.id.compact_moon_icon)
        compactMoonValue = findViewById(R.id.compact_moon_value)
        compactMoonNote = findViewById(R.id.compact_moon_note)
        compactGoldenValue = findViewById(R.id.compact_golden_value)
        compactGoldenNote = findViewById(R.id.compact_golden_note)
        compactTwilightLabel = findViewById(R.id.compact_twilight_label)
        densityButton = findViewById(R.id.button_density)
        findViewById<View>(R.id.footer_settings).setOnClickListener { openSettings() }
        findViewById<View>(R.id.footer_review).setOnClickListener { AppLinks.rate(this) }
        findViewById<View>(R.id.footer_feedback).setOnClickListener { AppLinks.feedback(this) }
        findViewById<TextView>(R.id.footer_version).text =
            getString(R.string.footer_version, BuildConfig.VERSION_NAME)
        compact = AppearanceSettings.compactHome(this)
        densityButton.setOnClickListener {
            compact = !compact
            AppearanceSettings.setCompactHome(this, compact)
            applyDensity()
            refresh()
        }
        widgetGrid = findViewById(R.id.home_widget_grid)
        primaryButton = findViewById(R.id.button_primary)
        secondaryButton = findViewById(R.id.button_secondary)

        // The sun and moon need a location, and that's set in settings.
        location.setOnClickListener { openSettings() }

        // First run: there is no location yet, so start where the permission is asked for.
        if (savedInstanceState == null && LocationSettings.source(this) == null) openSettings()
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    /** Settings, opened on one saved widget, so the tap lands on an edit screen. */
    private fun editWidget(design: WidgetDesign) {
        startActivity(
            Intent(this, SettingsActivity::class.java)
                .putExtra(SettingsActivity.EXTRA_DESIGN_ID, design.id),
        )
    }

    override fun onResume() {
        super.onResume()
        applyDensity()
        refresh()
    }

    /** Everything here is "now": re-read it each time the screen comes forward. */
    private fun refresh() {
        showDial()
        showLocation()
        showSun(SunTimesProvider.today(this))
        showMoon(MoonProvider.today(this))
        showWidgets()
        showButtons()
    }

    /**
     * Which half of the page is on. Compact drops the day-length card, which the line
     * under the dial already answers, folds the moon's table down to the two numbers
     * people read it for, and puts twilight on one line.
     */
    private fun applyDensity() {
        fun show(id: Int, visible: Boolean) {
            findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
        }
        show(R.id.row_two_up, !compact)
        show(R.id.card_twilight, !compact)
        show(R.id.moon_section, !compact)
        show(R.id.row_compact, compact)
        show(R.id.card_compact_twilight, compact)
        densityButton.setImageResource(if (compact) R.drawable.ic_expanded else R.drawable.ic_compact)
    }

    /**
     * The library, on the home screen. The widgets are what people paid for, so they
     * belong on the page rather than two taps inside settings; each tile opens that
     * widget's own editor, and the last one makes another.
     */
    private fun showWidgets() {
        widgetGrid.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val px = resources.getDimensionPixelSize(R.dimen.home_tile_size)
        val designs = WidgetLibrary.designs(this)
        for ((index, saved) in designs.withIndex()) {
            val view = inflater.inflate(R.layout.item_thumb, widgetGrid, false)
            val image = view.findViewById<ImageView>(R.id.thumb_image)
            image.layoutParams = image.layoutParams.apply { width = px; height = px }
            val place = WidgetPlace.of(this, saved)
            image.setImageBitmap(
                DialPreview.render(
                    this, px,
                    AppearanceSettings.style(this, saved),
                    AppearanceSettings.colors(this, saved),
                    place,
                    WidgetPlace.labelFor(this, saved, place),
                ),
            )
            view.findViewById<TextView>(R.id.thumb_label).text = when {
                index == 0 -> getString(R.string.widget_main)
                else -> AppearanceSettings.city(this, saved)?.name
                    ?: getString(R.string.widget_nth, index + 1)
            }
            view.findViewById<View>(R.id.thumb_frame).isSelected = false
            view.setOnClickListener { editWidget(saved) }
            placeTile(view)
        }
        val add = inflater.inflate(R.layout.item_add_tile, widgetGrid, false)
        add.findViewById<ImageView>(R.id.add_image).let { it.layoutParams = it.layoutParams.apply { width = px; height = px } }
        add.setOnClickListener { editWidget(WidgetLibrary.create(this, WidgetSize.MEDIUM)) }
        placeTile(add)
    }

    private fun placeTile(view: View) {
        val gap = resources.getDimensionPixelSize(R.dimen.home_tile_gap)
        view.layoutParams = GridLayout.LayoutParams().apply {
            width = GridLayout.LayoutParams.WRAP_CONTENT
            height = GridLayout.LayoutParams.WRAP_CONTENT
            setMargins(0, 0, gap, gap)
        }
        widgetGrid.addView(view)
    }

    /** The hero dial: the library's first widget, drawn exactly as it is on a home screen. */
    private fun showDial() {
        val size = resources.getDimensionPixelSize(R.dimen.landing_dial_size)
        val main = WidgetLibrary.main(this)
        val place = WidgetPlace.of(this, main)
        dial.setImageBitmap(
            DialPreview.render(
                this, size,
                AppearanceSettings.style(this, main),
                AppearanceSettings.colors(this, main),
                place,
                WidgetPlace.labelFor(this, main, place),
            ),
        )
    }

    private fun showLocation() {
        val settings = LocationSettings.source(this)
        location.text = when {
            settings == LocationSource.CITY -> LocationSettings.city(this)?.label
            settings == LocationSource.DEVICE -> LocationSettings.storedDeviceLocation(this)
                ?.let { getString(R.string.loc_near, Cities.nearest(it.lat, it.lon).name) }
            else -> null
        } ?: getString(R.string.landing_no_location)
    }

    private fun showSun(sun: SunTimes) {
        // Sunrise and sunset are what anyone opens this for, so they get the headline.
        sunrise.text = single(sun.daylight, start = true)
        sunset.text = single(sun.daylight, start = false)
        showCountdown(sun)
        showDayLength(sun)
        showGolden(sun)
        showCompactTwilight(sun)
        infoRow(R.id.row_civil, R.string.info_civil, range(sun.civil))
        infoRow(R.id.row_nautical, R.string.info_nautical, range(sun.nautical))
        infoRow(R.id.row_astronomical, R.string.info_astronomical, range(sun.astronomical))
    }

    private fun showMoon(moon: MoonInfo?) {
        val hasMoon = moon != null
        findViewById<View>(R.id.moon_section).visibility =
            if (hasMoon && !compact) View.VISIBLE else View.GONE
        findViewById<View>(R.id.card_compact_moon).visibility =
            if (hasMoon) View.VISIBLE else View.INVISIBLE
        if (moon == null) return

        val size = resources.getDimensionPixelSize(R.dimen.moon_icon_size)
        moonIcon.setImageBitmap(
            MoonRenderer.render(
                sizePx = size,
                illumination = moon.illumination,
                waning = moon.waning,
                lit = MaterialColors.getColor(moonIcon, com.google.android.material.R.attr.colorPrimaryContainer),
                shadow = MaterialColors.getColor(moonIcon, com.google.android.material.R.attr.colorOnSurfaceVariant),
                outline = MaterialColors.getColor(moonIcon, com.google.android.material.R.attr.colorOutline),
                // Whatever the first widget draws, so the page and the home screen
                // agree: picking Emoji and still seeing the drawing here is a bug.
                style = AppearanceSettings.style(this, WidgetLibrary.main(this)).moonStyle,
            ),
        )
        moonPhase.setText(moon.phaseName.label)
        moonIllumination.text = getString(R.string.moon_lit, (moon.illumination * 100).roundToInt())
        infoRow(
            R.id.row_moonrise, R.string.info_moonrise,
            when {
                moon.alwaysUp -> getString(R.string.moon_always_up)
                moon.alwaysDown -> getString(R.string.moon_always_down)
                else -> DayTimeFormat.of(this, moon.rise)
            },
        )
        infoRow(
            R.id.row_moonset, R.string.info_moonset,
            if (moon.alwaysUp || moon.alwaysDown) "" else DayTimeFormat.of(this, moon.set),
        )
        infoRow(R.id.row_full_moon, R.string.info_full_moon, DayTimeFormat.dateTime(this, moon.full))
        infoRow(R.id.row_new_moon, R.string.info_new_moon, DayTimeFormat.dateTime(this, moon.new))
        moonCountdown.text = countdown(moon)
        showCompactMoon(moon)
    }

    /** The moon in two numbers: how much of it is lit, and when it is next whole or gone. */
    private fun showCompactMoon(moon: MoonInfo) {
        val size = resources.getDimensionPixelSize(R.dimen.compact_moon_size)
        compactMoonIcon.setImageBitmap(
            MoonRenderer.render(
                sizePx = size,
                illumination = moon.illumination,
                waning = moon.waning,
                lit = MaterialColors.getColor(compactMoonIcon, com.google.android.material.R.attr.colorPrimaryContainer),
                shadow = MaterialColors.getColor(
                    compactMoonIcon, com.google.android.material.R.attr.colorOnSurfaceVariant,
                ),
                outline = MaterialColors.getColor(compactMoonIcon, com.google.android.material.R.attr.colorOutline),
                style = AppearanceSettings.style(this, WidgetLibrary.main(this)).moonStyle,
            ),
        )
        compactMoonValue.text = getString(R.string.moon_percent, (moon.illumination * 100).roundToInt())
        val now = Instant.now()
        // Whichever of full and new comes first: one line, not a table.
        val (toFull, toNew) = Duration.between(now, moon.full) to Duration.between(now, moon.new)
        val full = !toFull.isNegative && toFull <= toNew || toNew.isNegative
        val gap = if (full) toFull else toNew
        compactMoonNote.text = getString(
            if (full) R.string.moon_full_in else R.string.moon_new_in,
            RelativeTime.span(this, gap),
        )
    }

    /**
     * The three twilights on one line: the end of them while the sun is still up, the
     * start of them when the next thing to happen is sunrise.
     */
    private fun showCompactTwilight(sun: SunTimes) {
        val t = nowThere()
        val ending = sun.daylight.let { it == DaySpan.All || it is DaySpan.Between && it.contains(t) }
        compactTwilightLabel.setText(
            if (ending) R.string.twilight_tonight else R.string.twilight_morning,
        )
        findViewById<TextView>(R.id.compact_civil).text =
            getString(R.string.twilight_civil_short, single(sun.civil, !ending))
        findViewById<TextView>(R.id.compact_nautical).text =
            getString(R.string.twilight_nautical_short, single(sun.nautical, !ending))
        findViewById<TextView>(R.id.compact_astro).text =
            getString(R.string.twilight_astro_short, single(sun.astronomical, !ending))
    }

    /**
     * How far off the nearer of full and new is. The search looks back a day, so one that
     * has just happened reads "Full moon 3 hours ago" rather than naming next month's.
     */
    private fun countdown(moon: MoonInfo): String {
        val now = Instant.now()
        val (phase, at) = moon.nearestPrincipal(now)
        val name = getString(phase.label)
        val gap = Duration.between(now, at)
        val span = RelativeTime.span(this, gap)
        return when {
            gap.abs().toMinutes() < 30 -> getString(R.string.moon_now, name)
            gap.isNegative -> getString(R.string.moon_ago, name, span)
            else -> getString(R.string.moon_in, name, span)
        }
    }

    private fun showButtons() {
        bind(primaryButton, ActionSlot.BUTTON_PRIMARY)
        bind(secondaryButton, ActionSlot.BUTTON_SECONDARY)
    }

    private fun bind(button: MaterialButton, slot: ActionSlot) {
        val action = LaunchAction.load(this, slot)
        val intent = action.toIntent(this)
        // A button with nothing to open would be a dead end, so it isn't shown at all.
        button.visibility = if (intent == null) View.GONE else View.VISIBLE
        button.text = action.label(this)
        button.setOnClickListener {
            runCatching { startActivity(intent) }
                .onFailure { Toast.makeText(this, R.string.action_failed, Toast.LENGTH_SHORT).show() }
        }
    }

    /**
     * The one figure people open the app for: how much daylight is left, or how long
     * until it comes back. A quiet line under the two times it sits between — the dial
     * above stays the widget's own picture, which is what it is here to show.
     */
    private fun showCountdown(sun: SunTimes) {
        val t = nowThere()
        val span = sun.daylight
        countdownLine.text = when {
            span == DaySpan.All -> getString(R.string.countdown_all_day)
            span == DaySpan.None -> getString(R.string.countdown_all_night)
            span is DaySpan.Between && span.contains(t) ->
                getString(R.string.countdown_daylight, lengthOf((span.end - t + 1f) % 1f))
            span is DaySpan.Between ->
                getString(R.string.countdown_until_sunrise, lengthOf((span.start - t + 1f) % 1f))
            else -> ""
        }
    }

    /** How long today is, and the minute or two that separates it from yesterday. */
    private fun showDayLength(sun: SunTimes) {
        daylightValue.text = dayLength(sun.daylight)
        val today = lengthFraction(sun.daylight)
        val yesterday = lengthFraction(SunTimesProvider.on(this, -1).daylight)
        val delta = ((today - yesterday) * 1440).roundToInt()
        daylightNote.text = when {
            delta > 0 -> getString(R.string.daylight_note_longer, lengthOf(delta / 1440f))
            delta < 0 -> getString(R.string.daylight_note_shorter, lengthOf(-delta / 1440f))
            else -> getString(R.string.daylight_note_same)
        }
    }

    /** This evening's low light: when it starts, and when it is gone. */
    private fun showGolden(sun: SunTimes) {
        val t = nowThere()
        // Once this evening's light has gone, the card is about tomorrow's, or the
        // compact line would count 22 hours forward to a time that is already past.
        val today = sun.goldenEvening
        val span = if (today is DaySpan.Between && t > today.end) {
            SunTimesProvider.on(this, 1).goldenEvening
        } else {
            today
        }
        if (span !is DaySpan.Between) {
            goldenValue.setText(R.string.golden_none)
            goldenNote.text = ""
            compactGoldenValue.setText(R.string.golden_none)
            compactGoldenNote.text = ""
            return
        }
        goldenValue.text = DayTimeFormat.of(this, span.start)
        goldenNote.text = getString(R.string.golden_until, DayTimeFormat.of(this, span.end))

        // Compact leads with the clock time and says how far off it is, since the card
        // is half as wide and "in 2h 40m" is what the glance is for.
        compactGoldenValue.text = DayTimeFormat.of(this, span.start)
        compactGoldenNote.text = if (span.contains(t)) {
            getString(R.string.golden_now, DayTimeFormat.of(this, span.end))
        } else {
            getString(R.string.golden_in, lengthOf((span.start - t + 1f) % 1f))
        }
    }

    /**
     * The time of day where the page is drawn for, as a fraction of a day. Not the
     * phone's: pin the app to New York from Bordeaux and the phone's clock says it is
     * the evening while New York is still at lunch, and every countdown reads the
     * wrong side of the day.
     */
    private fun nowThere(): Float {
        val zone = WidgetPlace.ofApp(this)?.zone ?: ZoneId.systemDefault()
        return LocalTime.now(zone).toSecondOfDay() / 86400f
    }

    private fun infoRow(rowId: Int, labelId: Int, value: String) {
        val row = findViewById<View>(rowId)
        row.findViewById<TextView>(R.id.info_label).setText(labelId)
        row.findViewById<TextView>(R.id.info_value).text = value
    }

    private fun single(span: DaySpan, start: Boolean): String = when (span) {
        DaySpan.All -> getString(R.string.sun_all_day_short)
        DaySpan.None -> getString(R.string.sun_none_short)
        is DaySpan.Between -> DayTimeFormat.of(this, if (start) span.start else span.end)
    }

    private fun range(span: DaySpan): String = when (span) {
        DaySpan.All -> getString(R.string.sun_all_day_short)
        DaySpan.None -> getString(R.string.sun_none_short)
        is DaySpan.Between -> getString(
            R.string.info_range, DayTimeFormat.of(this, span.start), DayTimeFormat.of(this, span.end),
        )
    }

    private fun dayLength(span: DaySpan): String = lengthOf(lengthFraction(span))

    private fun lengthFraction(span: DaySpan): Float = when (span) {
        DaySpan.All -> 1f
        DaySpan.None -> 0f
        is DaySpan.Between -> (span.end - span.start + 1f) % 1f
    }

    /** A fraction of the day as hours and minutes; under an hour, just the minutes. */
    private fun lengthOf(fraction: Float): String {
        val minutes = (fraction * 1440).roundToInt()
        return if (minutes < 60) getString(R.string.duration_m, minutes)
        else getString(R.string.duration_hm, minutes / 60, minutes % 60)
    }
}
