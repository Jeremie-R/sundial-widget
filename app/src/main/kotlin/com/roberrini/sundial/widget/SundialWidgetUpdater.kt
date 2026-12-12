package com.roberrini.sundial.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.graphics.drawable.Icon
import android.content.Context
import android.util.Log
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import com.roberrini.sundial.R
import com.roberrini.sundial.render.SundialColors
import com.roberrini.sundial.action.ActionSlot
import com.roberrini.sundial.action.LaunchAction
import com.roberrini.sundial.moon.MoonInfo
import com.roberrini.sundial.moon.MoonProvider
import com.roberrini.sundial.render.DialPreview
import com.roberrini.sundial.render.SundialRenderer
import com.roberrini.sundial.render.ClockFace
import com.roberrini.sundial.render.ClockTypeface
import com.roberrini.sundial.render.ClockWeight
import com.roberrini.sundial.render.SundialStyle
import com.roberrini.sundial.settings.AppearanceSettings
import com.roberrini.sundial.sun.SunTimes
import com.roberrini.sundial.sun.SunTimesProvider
import com.roberrini.sundial.time.DayProgress
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Turns "now" into RemoteViews for every widget instance: reads the sizes the launcher
 * reports for each instance, renders a bitmap per size and hands it to the ImageView in
 * the widget layout.
 *
 * Each [WidgetSize] has its own saved appearance, so the work is done per size: all of
 * one size's instances share a [Frame], since they draw the same picture.
 *
 * Where the digits are one of the two system families, they are a TextClock in the
 * layout and tick on their own inside the launcher, so the alarm only has to move the
 * sun. The bundled fonts and the stacked face are painted into the bitmap instead — see
 * [SundialStyle.drawsTimeInBitmap] — and those tick once a minute.
 */
object SundialWidgetUpdater {

    /** Whether any widget of any size is on a home screen. */
    fun anyPlaced(context: Context): Boolean = WidgetSize.entries.any { it.ids(context).isNotEmpty() }

    /** Re-render every widget of every size; safe to call from any receiver. */
    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        var placed = false
        for (size in WidgetSize.entries) {
            val ids = size.ids(context)
            if (ids.isEmpty()) continue
            placed = true
            update(context, manager, ids, size)
        }
        // A face may have changed to or from one that needs a minute tick.
        if (placed) SundialUpdateScheduler.schedule(context)
    }

    fun update(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray,
        size: WidgetSize = WidgetSize.MEDIUM,
    ) {
        if (appWidgetIds.isEmpty()) return
        val colors = AppearanceSettings.colors(context)
        val style = AppearanceSettings.style(context, size)
        val frame = Frame(
            progress = DayProgress.now(),
            sunTimes = SunTimesProvider.today(context),
            colors = colors,
            style = style,
            textStyle = SundialRenderer.textStyle(style.look, colors),
            tapIntent = tapPendingIntent(context),
            moon = if (style.face == ClockFace.MOON) MoonProvider.today(context) else null,
            text = if (style.drawsTimeInBitmap) DialPreview.overlay(context, style) else null,
        )
        for (id in appWidgetIds) {
            manager.updateAppWidget(id, buildRemoteViews(context, manager, id, frame))
        }
        Log.d(TAG, "Rendered ${appWidgetIds.size} ${size.name.lowercase()} widget(s) at progress=${frame.progress}")
    }

    /** Everything about "now" that is the same for every widget instance and size. */
    private class Frame(
        val progress: Float,
        val sunTimes: SunTimes,
        val colors: SundialColors,
        val style: SundialStyle,
        val textStyle: SundialRenderer.TextStyle,
        val tapIntent: PendingIntent?,
        val moon: MoonInfo?,
        val text: SundialRenderer.TextOverlay?,
    )

    /** Activity to launch on tap, per the user's choice; null means the widget isn't clickable. */
    private fun tapPendingIntent(context: Context): PendingIntent? {
        val intent = LaunchAction.load(context, ActionSlot.WIDGET_TAP).toIntent(context) ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildRemoteViews(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        frame: Frame,
    ): RemoteViews {
        val options = manager.getAppWidgetOptions(appWidgetId)
        // Android 12+ launchers report every size the widget can be shown at
        // (e.g. portrait and landscape). Provide a tailored bitmap for each.
        val sizes = BundleCompat.getParcelableArrayList(
            options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java,
        ).orEmpty().take(MAX_SIZE_VARIANTS)

        if (sizes.isNotEmpty()) {
            return RemoteViews(sizes.associateWith { size -> viewsForSize(context, size, frame) })
        }

        // Fallback for launchers that only report min/max bounds.
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, DEFAULT_SIZE_DP)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, DEFAULT_SIZE_DP)
        return viewsForSize(context, SizeF(widthDp.toFloat(), heightDp.toFloat()), frame)
    }

    private fun viewsForSize(context: Context, size: SizeF, frame: Frame): RemoteViews {
        val density = context.resources.displayMetrics.density
        val style = frame.style
        // The bitmap covers the whole cell: the background shape is part of the drawing.
        val bitmap = SundialRenderer.render(
            dpToPx(size.width, density), dpToPx(size.height, density),
            frame.progress, frame.sunTimes, frame.colors, style,
            text = frame.text, moon = frame.moon,
        )
        val dialDp = min(size.width, size.height)

        return RemoteViews(context.packageName, layoutFor(style.face)).apply {
            setImageViewBitmap(R.id.widget_dial, bitmap)
            when {
                style.face == ClockFace.ANALOG -> applyAnalog(frame, dialDp, density)
                // The dial-only layout has no text views to hide in the first place.
                style.face == ClockFace.NONE -> Unit
                // The digits are already in the bitmap; nothing is left for the layout.
                style.drawsTimeInBitmap -> hideText()
                style.face == ClockFace.MOON -> hideText()
                else -> applyDigital(frame, dialDp)
            }
            if (frame.tapIntent != null) setOnClickPendingIntent(R.id.widget_root, frame.tapIntent)
        }
    }

    private fun layoutFor(face: ClockFace): Int = when (face) {
        ClockFace.ANALOG -> R.layout.widget_sundial_analog
        ClockFace.NONE -> R.layout.widget_sundial_dial
        ClockFace.DIGITAL, ClockFace.STACKED, ClockFace.MOON -> R.layout.widget_sundial
    }

    private fun RemoteViews.applyAnalog(frame: Frame, dialDp: Float, density: Float) {
        val handPx = dpToPx(dialDp * ANALOG_SIZE, density)
        val icons = SundialRenderer.analogHands(handPx, frame.colors, frame.style)
        setIcon(R.id.widget_analog, "setDial", Icon.createWithBitmap(icons.dial))
        setIcon(R.id.widget_analog, "setHourHand", Icon.createWithBitmap(icons.hour))
        setIcon(R.id.widget_analog, "setMinuteHand", Icon.createWithBitmap(icons.minute))
    }

    private fun RemoteViews.applyDigital(frame: Frame, dialDp: Float) {
        setViewVisibility(R.id.widget_text_block, View.VISIBLE)
        val index = variantIndex(frame.style)
        for ((i, id) in TIME_VIEWS.withIndex()) styleTime(id, i == index, frame, dialDp)
        setViewVisibility(R.id.widget_date, View.VISIBLE)
        setTextColor(R.id.widget_date, frame.textStyle.date)
        setTextViewTextSize(
            R.id.widget_date, TypedValue.COMPLEX_UNIT_SP,
            (dialDp * SundialRenderer.DATE_TEXT).coerceAtLeast(MIN_DATE_SP),
        )
    }

    /** For the faces whose middle is drawn, not laid out: the moon, and the bitmap digits. */
    private fun RemoteViews.hideText() {
        setViewVisibility(R.id.widget_text_block, View.GONE)
        // Also hidden one by one, so a TextClock behind a gone parent stops ticking.
        for (id in TIME_VIEWS) setViewVisibility(id, View.GONE)
        setViewVisibility(R.id.widget_date, View.GONE)
    }

    /** Shows or hides one typeface variant, and styles it if it is the visible one. */
    private fun RemoteViews.styleTime(id: Int, visible: Boolean, frame: Frame, dialDp: Float) {
        setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
        if (!visible) return
        setTextColor(id, frame.textStyle.time)
        setTextViewTextSize(
            id, TypedValue.COMPLEX_UNIT_SP,
            (dialDp * SundialRenderer.TIME_TEXT).coerceAtLeast(MIN_TIME_SP),
        )
        // Cleared explicitly: a launcher reapplies actions to the view it already has, so
        // a stretch set by an older version of the app would otherwise stick.
        setFloat(id, "setTextScaleX", 1f)
        setFloat(id, "setLetterSpacing", 0f)
    }

    /** Index into [TIME_VIEWS], which runs regular/bold for each of the two system families. */
    private fun variantIndex(style: SundialStyle): Int {
        val family = if (style.typeface == ClockTypeface.CLASSIC) 1 else 0
        return family * 2 + if (style.weight == ClockWeight.BOLD) 1 else 0
    }

    private fun dpToPx(dp: Float, density: Float): Int =
        (dp * density).roundToInt().coerceIn(MIN_BITMAP_PX, MAX_BITMAP_PX)

    private const val TAG = "SundialWidget"

    // Regular/bold pairs per family (modern, classic), in the order variantIndex() computes.
    private val TIME_VIEWS = listOf(
        R.id.time_modern_regular, R.id.time_modern_bold,
        R.id.time_classic_regular, R.id.time_classic_bold,
    )

    /** The analog hands are rendered at this multiple of the dial, then scaled by the clock view. */
    private const val ANALOG_SIZE = 1.0f

    // Floors for the scaled text on tiny widgets.
    private const val MIN_TIME_SP = 14f
    private const val MIN_DATE_SP = 9f

    /** RemoteViews(Map) allows at most 16 variants. */
    private const val MAX_SIZE_VARIANTS = 16

    /** 2x2 cells on a typical launcher (70dp per cell minus margins). */
    private const val DEFAULT_SIZE_DP = 110

    private const val MIN_BITMAP_PX = 32

    /** Keeps the per-widget bitmap well under the Binder transaction budget. */
    private const val MAX_BITMAP_PX = 1024
}
