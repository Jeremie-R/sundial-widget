package com.roberrini.sundial.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.annotation.StringRes
import com.roberrini.sundial.R

/**
 * The home-screen sizes Sundial offers. Each one is its own widget provider and keeps its
 * own appearance, so the same home screen can carry a 2x2 clock and a bare 1x1 dial that
 * look nothing alike.
 *
 * The palette, the theme and the location are deliberately *not* per size: they say where
 * you are and what colour the app is, and splitting them would only invite two widgets
 * that disagree about today.
 */
enum class WidgetSize(
    @param:StringRes val label: Int,
    @param:StringRes val hint: Int,
    /**
     * Prefix on this size's preference keys. The medium widget's keys are unprefixed, so
     * everything configured before the small widget existed still belongs to it.
     */
    val prefix: String,
    /** Whether a clock fits at all: one launcher cell has no room for digits or hands. */
    val showsClock: Boolean,
    /** Side of the settings preview, in dp — roughly the share of the screen it takes. */
    val previewDp: Float,
) {
    MEDIUM(R.string.size_medium, R.string.size_medium_hint, "", true, 176f),
    SMALL(R.string.size_small, R.string.size_small_hint, "small_", false, 104f),
    ;

    val provider: Class<out AppWidgetProvider>
        get() = when (this) {
            MEDIUM -> SundialWidgetProvider::class.java
            SMALL -> SundialSmallWidgetProvider::class.java
        }

    /** The placed instances of this size, if any. */
    fun ids(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, provider))
}
