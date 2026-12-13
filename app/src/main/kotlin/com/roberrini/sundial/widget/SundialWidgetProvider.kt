package com.roberrini.sundial.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.roberrini.sundial.settings.AppearanceSettings
import com.roberrini.sundial.settings.StyleTarget
import android.os.Bundle

/**
 * Shared behaviour for every size of the widget. One provider is declared per
 * [WidgetSize], because that is how the launcher's own picker offers them: a 2x2 clock and
 * a 1x1 dial are two entries, and the user can place either or both.
 *
 * The update alarm is a single one for the whole app, so the tick — which only the medium
 * provider receives, since that is the component the alarm's PendingIntent names —
 * re-renders every size.
 */
abstract class BaseSundialProvider(private val size: WidgetSize) : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        SundialWidgetUpdater.update(context, appWidgetManager, appWidgetIds, size)
        // Idempotent: also recovers the alarm if it was ever dropped (e.g. after a force-stop).
        SundialUpdateScheduler.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        // The user resized the widget: re-render bitmaps for the new sizes.
        SundialWidgetUpdater.update(context, appWidgetManager, intArrayOf(appWidgetId), size)
    }

    /** A widget taken off the home screen takes its settings with it. */
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            AppearanceSettings.forget(context, StyleTarget.Instance(id, size))
        }
    }

    override fun onEnabled(context: Context) {
        SundialUpdateScheduler.schedule(context)
    }

    override fun onDisabled(context: Context) {
        // Only the last widget of *any* size should stop the clock.
        if (!SundialWidgetUpdater.anyPlaced(context)) SundialUpdateScheduler.cancel(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TICK) {
            onTick(context)
            return
        }
        super.onReceive(context, intent)
    }

    private fun onTick(context: Context) {
        if (!SundialWidgetUpdater.anyPlaced(context)) {
            // Nothing left to draw (e.g. onDisabled was missed): stop ticking.
            SundialUpdateScheduler.cancel(context)
            return
        }
        SundialWidgetUpdater.updateAll(context)
    }

    companion object {
        /** Sent by [SundialUpdateScheduler]'s alarm to move the sun. */
        const val ACTION_TICK = "com.roberrini.sundial.action.TICK"
    }
}

/** 2x2 and up: the dial with a clock in it. */
class SundialWidgetProvider : BaseSundialProvider(WidgetSize.MEDIUM)

/** 1x1: the sun path on its own. */
class SundialSmallWidgetProvider : BaseSundialProvider(WidgetSize.SMALL)
