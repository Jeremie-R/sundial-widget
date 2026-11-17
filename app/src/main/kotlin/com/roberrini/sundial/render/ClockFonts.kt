package com.roberrini.sundial.render

import android.content.Context
import android.graphics.Typeface
import android.util.Log

/**
 * The font the digits are drawn with, for both the widget and the in-app previews.
 *
 * The two system families resolve to the same fonts the widget's TextClocks name in XML,
 * so a preview matches the widget exactly. The bundled families are loaded from
 * `assets/fonts/` and cached: they are subset to digits and a colon, so each is a couple
 * of kilobytes.
 */
object ClockFonts {

    private val cache = HashMap<String, Typeface>()

    /** The face for the clock digits, or null to let the caller pick a default. */
    @Synchronized
    fun digits(context: Context, typeface: ClockTypeface, weight: ClockWeight): Typeface {
        val bold = weight == ClockWeight.BOLD
        val asset = typeface.asset ?: return when (typeface) {
            ClockTypeface.CLASSIC -> Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            else -> Typeface.create(if (bold) "sans-serif-black" else "sans-serif", Typeface.NORMAL)
        }
        val axes = variationsFor(typeface, bold)
        return cache.getOrPut(asset + axes.orEmpty()) {
            runCatching {
                Typeface.Builder(context.assets, asset)
                    .apply { if (axes != null) setFontVariationSettings(axes) }
                    .build()
            }.getOrNull() ?: Typeface.DEFAULT_BOLD.also {
                Log.w(TAG, "Could not load $asset; falling back to the system face")
            }
        }
    }

    /** The smaller date line never changes family: it has to stay legible at ~8sp. */
    fun date(): Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    /**
     * Sour Gummy is variable on width and weight; "Wide" means its widest, and the
     * weight switch moves between a chunky and an ultra-heavy italic. The other bundled
     * fonts are single static instances.
     */
    private fun variationsFor(typeface: ClockTypeface, bold: Boolean): String? = when (typeface) {
        ClockTypeface.WIDE -> "'wdth' 125, 'wght' ${if (bold) 900 else 600}"
        else -> null
    }

    private const val TAG = "SundialWidget"
}
