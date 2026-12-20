package com.roberrini.sundial.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.annotation.ColorInt
import kotlin.math.abs

/**
 * Draws the moon as a lit shape over a dim disc: the terminator is the ellipse whose
 * horizontal semi-axis is r·(1 − 2·illumination), so the shape runs from a thin crescent
 * through a straight-edged half to a nearly full disc. The area of the lit shape works
 * out at exactly the lit fraction of the disc.
 *
 * Both sides are painted. Leaving the dark side empty, as this once did, makes every
 * phase above half read as the same filled blob — the only difference between 74% and
 * 100% was a hairline of outline, which at icon size is no difference at all.
 */
object MoonRenderer {

    fun render(
        sizePx: Int,
        illumination: Double,
        waning: Boolean,
        @ColorInt lit: Int,
        @ColorInt outline: Int,
        @ColorInt unlit: Int = outline,
        detailed: Boolean = false,
    ): Bitmap {
        require(sizePx > 0) { "Size must be positive, got $sizePx" }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val centre = sizePx / 2f
        val radius = centre * DISC_FRACTION

        // The dark side first, as a whole disc; the lit shape then covers its part of it.
        canvas.drawCircle(centre, centre, radius, fill(unlit))

        val fraction = illumination.coerceIn(0.0, 1.0).toFloat()
        if (fraction > NOTHING_LIT) {
            canvas.save()
            // The waxing shape mirrored: after full, the moon is lit on the other limb.
            if (waning) canvas.scale(-1f, 1f, centre, centre)

            val terminator = radius * (1 - 2 * fraction)
            val disc = RectF(centre - radius, centre - radius, centre + radius, centre + radius)
            val path = Path().apply {
                // Lit limb, from the top round to the bottom.
                arcTo(disc, -90f, 180f)
                if (abs(terminator) < FLAT_TERMINATOR_PX) {
                    // Half moon: the terminator is a straight edge, which close() draws for us.
                    close()
                } else {
                    val oval = RectF(centre - abs(terminator), centre - radius, centre + abs(terminator), centre + radius)
                    // Back from bottom to top: round the near side for a crescent, the far side for a gibbous.
                    arcTo(oval, 90f, if (terminator > 0) -180f else 180f)
                }
            }
            canvas.drawPath(path, fill(lit))
            if (detailed) drawMaria(canvas, path, centre, radius, lit, unlit, outline)
            canvas.restore()
        }

        // The rim last, so it frames the whole disc instead of being painted over.
        canvas.drawCircle(
            centre, centre, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = sizePx * OUTLINE_FRACTION
                color = outline
            },
        )
        return bitmap
    }

    /**
     * The dark plains and a few craters. On the lit side they are filled in the dark
     * tone, so they read as maria; on the dark side only their outline shows, so the
     * disc stays legible without competing with the terminator.
     */
    private fun drawMaria(
        canvas: Canvas,
        litPath: Path,
        centre: Float,
        radius: Float,
        @ColorInt lit: Int,
        @ColorInt unlit: Int,
        @ColorInt outline: Int,
    ) {
        canvas.save()
        canvas.clipPath(litPath)
        for ((dx, dy, r) in MARIA) {
            canvas.drawCircle(centre + dx * radius, centre + dy * radius, r * radius, fill(unlit))
        }
        canvas.restore()

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.055f
            color = lit
        }
        canvas.save()
        val dark = Path().apply { addCircle(centre, centre, radius, Path.Direction.CW) }
        dark.op(litPath, Path.Op.DIFFERENCE)
        canvas.clipPath(dark)
        ring.color = outline
        for ((dx, dy, r) in MARIA) {
            canvas.drawCircle(centre + dx * radius, centre + dy * radius, r * radius, ring)
        }
        canvas.restore()
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    /** Maria and craters as (x, y, radius) multiples of the disc radius, from the near side's look. */
    private val MARIA = listOf(
        Triple(-0.30f, -0.34f, 0.26f),
        Triple(0.16f, -0.44f, 0.17f),
        Triple(-0.44f, 0.10f, 0.20f),
        Triple(0.30f, 0.28f, 0.22f),
        Triple(-0.06f, 0.46f, 0.14f),
        Triple(0.52f, -0.16f, 0.12f),
    )

    private const val DISC_FRACTION = 0.92f
    private const val OUTLINE_FRACTION = 0.028f
    private const val NOTHING_LIT = 0.004f
    private const val FLAT_TERMINATOR_PX = 0.5f
}
