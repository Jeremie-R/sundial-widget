package com.roberrini.sundial.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import kotlin.math.abs

/**
 * Draws the moon as it stands tonight: a lit shape over a shadowed disc, where the
 * terminator is the ellipse whose horizontal semi-axis is r·(1 − 2·illumination). The
 * area of the lit shape works out at exactly the lit fraction of the disc.
 *
 * Three rules the drawing has to obey, each learnt by breaking it:
 *
 * - The lit side must be the *brighter* one. Painting it in the palette's primary made a
 *   92%-lit moon look 92% in shadow, because a dark shape on a pale card reads as shadow
 *   whatever the arithmetic says.
 * - Detail belongs to the lit side only. The near side always faces us, so the seas do
 *   not swing round with the terminator — the lit shape moves across a surface that stays
 *   put. Craters drawn on the shadow were both wrong and strange.
 * - The seas are drawn crisp. At this size the moon is an illustration, and what makes it
 *   read as the moon is the silhouette of the seas; blurring them only looks like a
 *   photograph out of focus.
 */
object MoonRenderer {

    fun render(
        sizePx: Int,
        illumination: Double,
        waning: Boolean,
        @ColorInt lit: Int,
        @ColorInt shadow: Int,
        @ColorInt outline: Int,
        style: MoonStyle = MoonStyle.SIMPLE,
    ): Bitmap {
        require(sizePx > 0) { "Size must be positive, got $sizePx" }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val centre = sizePx / 2f
        val radius = centre * DISC_FRACTION

        val fraction = illumination.coerceIn(0.0, 1.0).toFloat()
        if (style == MoonStyle.EMOJI) {
            drawEmoji(canvas, sizePx, centre, fraction, waning)
            return bitmap
        }

        canvas.drawCircle(centre, centre, radius, fill(shadow))
        if (fraction > NOTHING_LIT) {
            // The lit area is the true fraction of the disc, with one exception: a
            // crescent thinner than the rim would be hidden behind it, so the sliver is
            // held to a width the eye can find. Only the crescent side is held up —
            // holding the gibbous side would leave a shadow on a full moon.
            val exact = radius * (1 - 2 * fraction)
            val terminator = if (exact > 0) minOf(exact, radius * (1 - MIN_CRESCENT)) else exact
            // How wide the lit shape is across. A crescent is narrow, and shading
            // measured against the whole disc would simply swallow it.
            val litWidth = radius - abs(terminator)
            val litPath = litPath(centre, radius, terminator)
            // The path is mirrored, not the canvas: after full the moon is lit on the
            // other limb, but it is the same face of the moon underneath.
            if (waning) litPath.transform(Matrix().apply { setScale(-1f, 1f, centre, centre) })

            canvas.save()
            canvas.clipPath(litPath)
            // Sunlit rock is very nearly white. The palette tints it, but a photographed
            // moon that comes out the colour of the accent does not look like a moon.
            val surface = if (style == MoonStyle.REALISTIC) ColorUtils.blendARGB(lit, WHITE, 0.42f) else lit
            canvas.drawCircle(centre, centre, radius, fill(surface))
            when (style) {
                MoonStyle.SIMPLE -> Unit
                MoonStyle.DETAILED -> drawMaria(canvas, centre, radius, lit, shadow, SEA_DEPTH_DRAWN)
                MoonStyle.REALISTIC -> drawSurface(canvas, centre, radius, surface, shadow, litWidth)
                // Returned above, before any of this was drawn.
                MoonStyle.EMOJI -> Unit
            }
            canvas.restore()

            if (style == MoonStyle.REALISTIC) {
                softenTerminator(canvas, litPath, centre, radius, terminator, litWidth, waning, shadow)
            }
        }

        // The rim last, so it frames the whole disc instead of being painted over.
        val rim = Paint(Paint.ANTI_ALIAS_FLAG)
        rim.style = Paint.Style.STROKE
        rim.strokeWidth = sizePx * OUTLINE_FRACTION
        rim.color = outline
        canvas.drawCircle(centre, centre, radius, rim)
        return bitmap
    }

    /** The lit limb from top to bottom, then the terminator back up. */
    private fun litPath(centre: Float, radius: Float, terminator: Float) = Path().apply {
        val disc = RectF(centre - radius, centre - radius, centre + radius, centre + radius)
        arcTo(disc, -90f, 180f)
        if (abs(terminator) < FLAT_TERMINATOR_PX) {
            // Half moon: the terminator is a straight edge, which close() draws for us.
            close()
        } else {
            val oval = RectF(centre - abs(terminator), centre - radius, centre + abs(terminator), centre + radius)
            // Round the near side for a crescent, the far side for a gibbous.
            arcTo(oval, 90f, if (terminator > 0) -180f else 180f)
        }
    }

    /** The seas, flat and crisp, in a single tone sunk [depth] of the way to the shadow. */
    private fun drawMaria(
        canvas: Canvas,
        centre: Float,
        radius: Float,
        @ColorInt lit: Int,
        @ColorInt shadow: Int,
        depth: Float,
    ) {
        val sea = fill(ColorUtils.blendARGB(lit, shadow, depth))
        val small = radius < MINOR_DETAIL_PX
        for (mare in MARIA) {
            // Below a certain size the small seas are a pixel of mud: draw the ones that
            // carry the shape and leave the rest out.
            if (small && !mare.major) continue
            canvas.drawPath(mare.path(centre, radius), sea)
        }
    }

    /**
     * What the drawn moon has, plus what a photograph adds: deeper seas, Tycho and
     * Copernicus with their rays, and the limb falling away as a sphere's does.
     */
    private fun drawSurface(
        canvas: Canvas,
        centre: Float,
        radius: Float,
        @ColorInt lit: Int,
        @ColorInt shadow: Int,
        litWidth: Float,
    ) {
        drawMaria(canvas, centre, radius, lit, shadow, SEA_DEPTH_PHOTO)

        if (radius >= MINOR_DETAIL_PX) {
            val bright = ColorUtils.blendARGB(lit, WHITE, 0.75f)
            for ((dx, dy, r) in RAYED) {
                val x = centre + dx * radius
                val y = centre + dy * radius
                // The rays as a halo, then the crater itself crisp on top of them.
                canvas.drawCircle(
                    x, y, r * radius * RAY_REACH,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            x, y, r * radius * RAY_REACH,
                            ColorUtils.setAlphaComponent(bright, 70),
                            ColorUtils.setAlphaComponent(bright, 0),
                            Shader.TileMode.CLAMP,
                        )
                    },
                )
                canvas.drawCircle(x, y, r * radius, fill(bright))
            }
        }

        // A sphere is darkest where it curves away: the limb, all the way round — but a
        // crescent is nothing but limb, so ease off as the lit part narrows.
        val limb = (litWidth / radius).coerceIn(0f, 1f)
        canvas.drawCircle(
            centre, centre, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    centre, centre, radius,
                    intArrayOf(
                        ColorUtils.setAlphaComponent(shadow, 0),
                        ColorUtils.setAlphaComponent(shadow, 0),
                        ColorUtils.setAlphaComponent(shadow, (110 * limb).toInt()),
                    ),
                    floatArrayOf(0f, 0.68f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    /**
     * The terminator is a sunrise seen edge-on, not a cut, so it fades over a little
     * width — but only a little: at this size a wide fade reads as blur.
     */
    private fun softenTerminator(
        canvas: Canvas,
        litPath: Path,
        centre: Float,
        radius: Float,
        terminator: Float,
        litWidth: Float,
        waning: Boolean,
        @ColorInt shadow: Int,
    ) {
        val band = Path()
        if (abs(terminator) < FLAT_TERMINATOR_PX) {
            band.moveTo(centre, centre - radius)
            band.lineTo(centre, centre + radius)
        } else {
            val oval = RectF(centre - abs(terminator), centre - radius, centre + abs(terminator), centre + radius)
            band.arcTo(oval, 90f, if (terminator > 0) -180f else 180f)
        }
        if (waning) band.transform(Matrix().apply { setScale(-1f, 1f, centre, centre) })

        canvas.save()
        canvas.clipPath(litPath)
        canvas.drawPath(
            band,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                // Never more than a third of the lit width, or a crescent disappears
                // into its own sunrise.
                val width = minOf(radius * 0.10f, litWidth * 0.35f)
                strokeWidth = width
                color = ColorUtils.setAlphaComponent(shadow, 140)
                maskFilter = BlurMaskFilter(width * 0.6f, BlurMaskFilter.Blur.NORMAL)
            },
        )
        canvas.restore()
    }

    /**
     * The system's moon emoji, in whatever emoji font the phone carries. It has eight
     * steps where the drawn faces have a continuous terminator, so the wedge is a
     * rounding of tonight rather than tonight itself — but it is the moon everyone
     * already knows, and it brings its own colour, which no palette tone can.
     */
    private fun drawEmoji(canvas: Canvas, sizePx: Int, centre: Float, fraction: Float, waning: Boolean) {
        val glyph = when {
            fraction < NEW_MOON -> PHASE_GLYPHS[0]
            fraction >= FULL_MOON -> PHASE_GLYPHS[4]
            fraction in QUARTER_LOW..QUARTER_HIGH -> if (waning) PHASE_GLYPHS[6] else PHASE_GLYPHS[2]
            fraction < QUARTER_LOW -> if (waning) PHASE_GLYPHS[7] else PHASE_GLYPHS[1]
            else -> if (waning) PHASE_GLYPHS[5] else PHASE_GLYPHS[3]
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx * EMOJI_SIZE
            textAlign = Paint.Align.CENTER
        }
        // Centre on the glyph's own ink, not on the font's baseline: emoji sit high in
        // the em box and a baseline-placed one hangs off the bottom of the dial.
        val metrics = paint.fontMetrics
        canvas.drawText(glyph, centre, centre - (metrics.ascent + metrics.descent) / 2f, paint)
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    /**
     * One sea, as an outline on the unit disc. The curve runs *through* its points —
     * Catmull-Rom, written out as cubics — so the coast has the lobes and inlets it was
     * drawn with. Smoothing between midpoints instead rounded every sea into a pebble.
     *
     * The positions are where the seas really sit, projected as the eye sees them
     * (x = sin lon · cos lat, y = −sin lat), and the ones that touch on the moon are
     * drawn as one: Imbrium runs into Procellarum down the western limb, Serenitatis
     * into Tranquillitatis east of centre. That sprawl is what the eye recognises; ten
     * separate seas at this size are just specks.
     */
    private class Mare(val major: Boolean, private vararg val points: Float) {
        fun path(centre: Float, radius: Float): Path {
            val n = points.size / 2
            fun x(i: Int) = centre + points[(((i % n) + n) % n) * 2] * radius
            fun y(i: Int) = centre + points[(((i % n) + n) % n) * 2 + 1] * radius
            return Path().apply {
                moveTo(x(0), y(0))
                for (i in 0 until n) {
                    cubicTo(
                        x(i) + (x(i + 1) - x(i - 1)) / 6f, y(i) + (y(i + 1) - y(i - 1)) / 6f,
                        x(i + 1) - (x(i + 2) - x(i)) / 6f, y(i + 1) - (y(i + 2) - y(i)) / 6f,
                        x(i + 1), y(i + 1),
                    )
                }
                close()
            }
        }
    }

    private val MARIA = listOf(
        // Imbrium running south into Oceanus Procellarum: the whole western sprawl.
        Mare(
            true,
            -0.30f, -0.66f, -0.05f, -0.50f, -0.16f, -0.30f, -0.38f, -0.20f, -0.40f, 0.05f,
            -0.50f, 0.28f, -0.68f, 0.14f, -0.76f, -0.14f, -0.66f, -0.46f,
        ),
        // Serenitatis joined to Tranquillitatis, east of centre.
        Mare(
            true,
            0.10f, -0.50f, 0.32f, -0.56f, 0.40f, -0.36f, 0.58f, -0.22f, 0.60f, 0.00f,
            0.44f, 0.08f, 0.30f, -0.08f, 0.16f, -0.30f,
        ),
        // Mare Crisium: the one sea that stands clearly apart, near the eastern limb.
        Mare(true, 0.72f, -0.32f, 0.84f, -0.26f, 0.80f, -0.14f, 0.69f, -0.19f),
        // Nubium and Humorum together, across the south.
        Mare(true, -0.14f, 0.28f, -0.04f, 0.42f, -0.20f, 0.52f, -0.44f, 0.48f, -0.56f, 0.36f, -0.42f, 0.28f),
        // Mare Fecunditatis, which only earns its place on a large disc.
        Mare(false, 0.56f, 0.06f, 0.72f, 0.14f, 0.70f, 0.32f, 0.56f, 0.30f),
    )

    /**
     * Tycho, and only Tycho: one bright point with its rays spread round it. Two of
     * these read as dust on the screen; one reads as a crater.
     */
    private val RAYED = listOf(Triple(-0.13f, 0.66f, 0.038f))

    /** How far a sea is sunk towards the shadow: lighter when drawn, deeper on a photo. */
    private const val SEA_DEPTH_DRAWN = 0.34f
    private const val SEA_DEPTH_PHOTO = 0.52f

    /** Under this radius in pixels the small seas and the craters are a pixel of mud. */
    private const val MINOR_DETAIL_PX = 34f

    /** How far Tycho's rays reach, as a multiple of the crater. */
    private const val RAY_REACH = 5f

    /** New, waxing crescent, first quarter, waxing gibbous, full, then back round. */
    private val PHASE_GLYPHS = listOf(
        "\uD83C\uDF11", "\uD83C\uDF12", "\uD83C\uDF13", "\uD83C\uDF14",
        "\uD83C\uDF15", "\uD83C\uDF16", "\uD83C\uDF17", "\uD83C\uDF18",
    )

    /** Where the eight steps fall. A quarter is anything close enough to half lit. */
    private const val NEW_MOON = 0.04f
    private const val FULL_MOON = 0.96f
    private const val QUARTER_LOW = 0.46f
    private const val QUARTER_HIGH = 0.54f

    /** The glyph's em size against the bitmap: emoji draw smaller than their box. */
    private const val EMOJI_SIZE = 0.95f

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val DISC_FRACTION = 0.92f
    private const val OUTLINE_FRACTION = 0.028f

    /** Below this the moon is drawn dark: a 1%-lit moon is not there to be seen. */
    private const val NOTHING_LIT = 0.015f

    /** The narrowest crescent that survives being drawn, as a fraction of the radius. */
    private const val MIN_CRESCENT = 0.13f

    private const val FLAT_TERMINATOR_PX = 0.5f
}
