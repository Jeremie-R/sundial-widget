package com.roberrini.sundial.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import androidx.core.graphics.ColorUtils
import com.roberrini.sundial.moon.MoonInfo
import com.roberrini.sundial.sun.DaySpan
import com.roberrini.sundial.sun.SunTimes
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the sundial face into a [Bitmap]. Pure Canvas code with no Android component
 * dependencies, so it can be unit-tested, previewed in the settings screen, and rendered
 * for the widget from the same function.
 *
 * The face is a 24h dial: midnight at the bottom, noon at the top, time running
 * clockwise. Today's daylight is drawn from sunrise to sunset; a thinner bar extends it
 * to astronomical dawn and dusk (plain, or fading through the civil, nautical and
 * astronomical twilights); the night is left blank. The sun sits on the same circle at the current
 * time, filled while above the horizon. The centre is left empty for the time and date
 * the widget layout overlays (or [TextOverlay] paints, for previews).
 *
 * Geometry is expressed as fractions of the shorter bitmap edge, matching the design
 * lab's 200-unit box, so every size renders the same picture.
 */
object SundialRenderer {

    /** Colours and weight the time/date text should use for a look. */
    data class TextStyle(@param:ColorInt val time: Int, @param:ColorInt val date: Int, val heavy: Boolean)

    /**
     * Text painted into the bitmap itself; only for previews, since the widget uses
     * TextClocks. [hour] and [minute] feed the stacked face, and [typeface] lets a preview
     * use the same font the widget's layout would.
     */
    data class TextOverlay(
        val time: String,
        val date: String,
        /** The widget's place, written as the user asked for it; "" when there is none. */
        val city: String = "",
        val hour: String = time.substringBefore(':'),
        val minute: String = time.substringAfter(':'),
        val typeface: Typeface? = null,
    )

    /**
     * The clock takes the palette's accent in every look but High contrast, whose whole
     * point is pure ink on pure ground. The date stays a step back, on a neutral role.
     */
    fun textStyle(look: Look, c: SundialColors): TextStyle = when (look) {
        Look.PILLOW -> TextStyle(c.primary, c.primary, heavy = true)
        Look.BOLD -> TextStyle(c.primary, c.onSurfaceVariant, heavy = true)
        Look.LINE -> TextStyle(c.primary, c.onSurfaceVariant, heavy = false)
        Look.HIGH_CONTRAST -> TextStyle(c.ink, c.ink, heavy = true)
        Look.BEADS -> TextStyle(c.primary, c.onSecondaryContainer, heavy = true)
        Look.TICKS -> TextStyle(c.primary, c.onSurfaceVariant, heavy = false)
        Look.COMET -> TextStyle(c.primary, c.onSurfaceVariant, heavy = true)
        Look.TWIN -> TextStyle(c.primary, c.onSurfaceVariant, heavy = true)
        Look.COUNTERWEIGHT -> TextStyle(c.primary, c.onSurfaceVariant, heavy = true)
    }

    /**
     * @param progress fraction of the 24h day elapsed: 0f = midnight, 0.5f = noon, 1f = next midnight
     * @param sunTimes today's daylight and twilight spans, in the same 0f..1f units
     */
    /**
     * Which of the three layers a drawing carries. The widget always draws all of
     * them; a chooser draws only the one it is choosing, so its rows differ in that
     * and in nothing else. Picking a background against nine copies of the same
     * clock and the same sun path is picking it with the answer buried.
     */
    data class Parts(
        /** The blob behind everything: the background shape. */
        val shape: Boolean = true,
        /** The ring: twilight, daylight, the sun and whatever marks it. */
        val dial: Boolean = true,
        /** What fills the middle: digits, a stack, hands, the moon. */
        val clock: Boolean = true,
    ) {
        companion object {
            val ALL = Parts()
            val SHAPE = Parts(dial = false, clock = false)
            val DIAL = Parts(shape = false, clock = false)
            val CLOCK = Parts(shape = false, dial = false)
        }
    }

    fun render(
        width: Int,
        height: Int,
        @FloatRange(from = 0.0, to = 1.0) progress: Float,
        sunTimes: SunTimes,
        colors: SundialColors,
        style: SundialStyle,
        text: TextOverlay? = null,
        moon: MoonInfo? = null,
        parts: Parts = Parts.ALL,
    ): Bitmap {
        require(width > 0 && height > 0) { "Bitmap size must be positive, got ${width}x$height" }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        Face(canvas, width.toFloat(), height.toFloat(), progress.coerceIn(0f, 1f), sunTimes, colors, style, moon, parts)
            .draw(text)
        if (parts.clock && style.face == ClockFace.MOON && moon != null) {
            drawMoonOnFace(canvas, width, height, colors, style, moon)
        }
        return bitmap
    }

    /** The moon face's disc, in the upper half; the widget layout pads its text clear of it. */
    private fun drawMoonOnFace(
        canvas: Canvas,
        width: Int,
        height: Int,
        colors: SundialColors,
        style: SundialStyle,
        moon: MoonInfo,
    ) {
        val size = min(width, height)
        val radius = size * MOON_RADIUS
        val disc = MoonRenderer.render(
            sizePx = (radius * 2).toInt().coerceAtLeast(8),
            illumination = moon.illumination,
            waning = moon.waning,
            lit = colors.moonLit,
            shadow = colors.moonShadow,
            outline = colors.outline,
            style = style.moonStyle,
        )
        canvas.drawBitmap(disc, width / 2f - disc.width / 2f, height / 2f - disc.height / 2f, null)
    }

    /**
     * Where the four digits of the stacked face sit, as offsets from the middle of the
     * block.
     *
     * The grid is sized from the widest digit in the *font*, not from the four digits on
     * show, so nothing resizes or shifts as the clock runs. Overlap then falls out of the
     * shapes themselves: a wide digit laps well over its neighbour, a narrow 1 only
     * brushes it. Positions come from each glyph's ink rather than its advance, because a
     * display face can carry far more ink than its advance width suggests.
     */
    private class StackBlock(paint: Paint, digits: String) {

        /** Cap height, from a digit that has no descender. */
        val capHeight: Float

        /** Added to a row's centre line to get the baseline to draw on. */
        val baselineOffset: Float

        val width: Float
        val height: Float

        private val offsets = FloatArray(STACK_DIGITS)

        init {
            val bounds = Rect()
            var widest = 0f
            for (digit in 0..9) {
                paint.getTextBounds(digit.toString(), 0, 1, bounds)
                widest = maxOf(widest, bounds.width().toFloat())
            }
            val cell = widest * (1f - OVERLAP_X)

            paint.getTextBounds("8", 0, 1, bounds)
            capHeight = bounds.height().toFloat()
            baselineOffset = -(bounds.top + bounds.bottom) / 2f

            width = widest + cell
            height = capHeight * (2f - OVERLAP_Y)

            for (i in 0 until STACK_DIGITS) {
                paint.getTextBounds(digits, i, i + 1, bounds)
                // Left-aligned draw, so back off by half the glyph's own ink to centre it.
                offsets[i] = cell / 2f * (if (i % 2 == 0) -1f else 1f) - (bounds.left + bounds.right) / 2f
            }
        }

        /** Where to start drawing digit [i], relative to the middle of the block. */
        fun dx(i: Int): Float = offsets[i]

        fun dy(i: Int): Float = capHeight * (1f - OVERLAP_Y) / 2f * if (i < 2) -1f else 1f
    }

    private class Face(
        val canvas: Canvas,
        width: Float,
        height: Float,
        val t: Float,
        val sun: SunTimes,
        val c: SundialColors,
        val style: SundialStyle,
        /** Only the twin-track look needs it: the moon's hours above the horizon. */
        val moon: MoonInfo? = null,
        /** Which layers to draw: all of them, unless this is a chooser's thumbnail. */
        val parts: Parts = Parts.ALL,
    ) {
        val size = min(width, height)
        val cx = width / 2f
        val cy = height / 2f
        val radius = size * RADIUS
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val look = style.look

        /** What sits behind the dial: the shape's fill, or the surface colour when there is no shape. */
        val background: Int = when (look) {
            Look.PILLOW -> c.primaryContainer
            Look.BOLD -> c.surfaceContainer
            Look.LINE -> c.surface
            Look.HIGH_CONTRAST -> c.ground
            Look.BEADS -> c.secondaryContainer
            Look.TICKS -> c.surface
            Look.COMET -> c.surfaceContainer
            Look.TWIN -> c.primaryContainer
            Look.COUNTERWEIGHT -> c.surfaceContainer
        }
        val ground: Int = if (style.shape == Shape.NONE) c.surface else background

        /** Stroke width of the twilight bar and of the daylight track, for this look. */
        val twilightTrack: Float = size * when (look) {
            Look.PILLOW -> 0.0125f
            Look.BOLD -> 0.025f
            Look.LINE -> 0.0075f
            Look.HIGH_CONTRAST -> 0.015f
            Look.BEADS -> 0.016f
            Look.TICKS -> 0.009f
            Look.COMET -> 0.011f
            Look.TWIN -> 0.012f
            Look.COUNTERWEIGHT -> 0.010f
        }
        val daylightTrack: Float = size * when (look) {
            Look.PILLOW -> 0.095f
            Look.BOLD -> 0.065f
            Look.LINE -> 0.015f
            Look.HIGH_CONTRAST -> 0.045f
            Look.BEADS -> 0.032f
            Look.TICKS -> 0.012f
            Look.COMET -> 0.030f
            Look.TWIN -> 0.042f
            Look.COUNTERWEIGHT -> 0.032f
        }
        val sunRadius: Float = size * when (look) {
            Look.PILLOW -> 0.0525f
            Look.BOLD -> 0.065f
            Look.LINE -> 0.045f
            Look.HIGH_CONTRAST -> 0.06f
            Look.BEADS -> 0.055f
            Look.TICKS -> 0.050f
            Look.COMET -> 0.044f
            Look.TWIN -> 0.050f
            Look.COUNTERWEIGHT -> 0.048f
        }

        /** What colour the sun is drawn in, whichever shape the marker takes. */
        val sunTone: Int = when (look) {
            Look.HIGH_CONTRAST -> c.ink
            Look.BOLD, Look.BEADS, Look.COMET -> c.tertiary
            else -> c.primary
        }

        /**
         * How far the clock leans away from the sun, as a fraction of the shorter edge.
         * Half of what the dial could take: pushed to the limit the disc touches the
         * track, which looks fine on a page you open and restless in the corner of a
         * home screen you glance at fifty times a day.
         */
        val lean: Float = size * LEAN

        /** Where the clock is written: the middle, unless the sun is pushing it away. */
        val tx: Float
        val ty: Float

        init {
            if (look == Look.COUNTERWEIGHT) {
                val angle = Math.toRadians(90.0 + t * 360.0)
                tx = cx - lean * cos(angle).toFloat()
                ty = cy - lean * sin(angle).toFloat()
            } else {
                tx = cx
                ty = cy
            }
        }

        /**
         * The accent the day gets, which is the palette's own accent unless the tint
         * option is on. Material You hands us three accent palettes and the dial has
         * only ever spent one; with the tint on, the sun's colour crosses toward the
         * third as it nears a horizon, so a morning widget and a midday widget are not
         * the same picture. The blend is by the sun's height, not the clock, so it
         * tracks the place and the season rather than a fixed hour.
         */
        val dayAccent: Int =
            if (!style.dayTint) c.primary
            else ColorUtils.blendARGB(c.tertiary, c.primary, dayHeight(t))

        fun draw(text: TextOverlay?) {
            if (parts.shape) drawBackground()
            if (parts.dial && style.sparkles) drawSparkles()
            // The clock goes down before the sun path, so a big face can run under the
            // track rather than having to stay clear of it. The digits cut their own
            // gap for it: see clearTracks.
            if (parts.clock) {
                if (look == Look.COUNTERWEIGHT) drawWeightDisc()
                if (text != null) drawText(text)
            }
            if (parts.dial) {
                drawArcs()
                drawSun()
            }
        }

        private fun drawBackground() {
            val path = Shapes.background(style.shape, cx, cy, size / 2f) ?: return
            canvas.drawPath(path, fill(background))
            if (look == Look.PILLOW || look == Look.TWIN) drawDepth()
            if (look == Look.HIGH_CONTRAST) canvas.drawPath(path, stroke(size * 0.015f, c.ink))
        }

        /**
         * Two discs inside the track, each a step nearer the surface tone than the one
         * around it. Material's tonal palettes exist to be stacked like this: three
         * tones of one hue read as a dish with a floor, where a single flat fill reads
         * as a sticker. Both sit well inside the daylight track, so the looks that
         * hollow their arc against the background are untouched.
         */
        private fun drawDepth() {
            canvas.drawCircle(cx, cy, radius * DEPTH_OUTER, fill(ColorUtils.blendARGB(background, c.surface, 0.40f)))
            canvas.drawCircle(cx, cy, radius * DEPTH_INNER, fill(ColorUtils.blendARGB(background, c.surface, 0.72f)))
        }

        /** The disc the clock rides on, so the lean reads as a body and not a slip. */
        private fun drawWeightDisc() {
            canvas.drawCircle(tx, ty, size * WEIGHT_DISC, fill(c.surface))
        }

        private fun drawArcs() {
            val daylight = sun.daylight
            when (look) {
                Look.PILLOW -> {
                    drawTwilightBar(twilightTrack, c.outline, 0xFF)
                    drawSpan(daylight, stroke(daylightTrack, c.outline))
                    drawSpan(daylight, stroke(size * 0.07f, ground))
                }
                Look.BOLD -> {
                    drawTwilightBar(twilightTrack, dayAccent, 0x59)
                    drawSpan(daylight, stroke(daylightTrack, dayAccent))
                }
                Look.LINE -> {
                    drawTwilightBar(twilightTrack, c.outlineVariant, 0xFF)
                    drawSpan(daylight, stroke(daylightTrack, dayAccent))
                    val tick = stroke(size * 0.0075f, c.outline)
                    for (mark in floatArrayOf(0.25f, 0.75f)) {
                        val (x, y) = point(mark)
                        canvas.drawLine(x - size * 0.03f, y, x + size * 0.03f, y, tick)
                    }
                }
                Look.HIGH_CONTRAST -> {
                    // Never fades: contrast beats nuance.
                    drawSpan(sun.astronomical, stroke(twilightTrack, c.ink))
                    drawSpan(daylight, stroke(daylightTrack, c.ink))
                }
                Look.BEADS -> {
                    if (style.twilightBar == TwilightBar.FADING) {
                        drawBeads(sun.astronomical, 13f / 1440f, size * 0.006f, ColorUtils.setAlphaComponent(c.outline, 0x80), skip = sun.nautical)
                        drawBeads(sun.nautical, 13f / 1440f, size * 0.007f, ColorUtils.setAlphaComponent(c.outline, 0xC0), skip = sun.civil)
                        drawBeads(sun.civil, 13f / 1440f, size * 0.008f, c.outline, skip = daylight)
                    } else {
                        drawBeads(sun.astronomical, 13f / 1440f, size * 0.008f, c.outline, skip = daylight)
                    }
                    drawBeads(daylight, 30f / 1440f, size * 0.016f, dayAccent, skip = null)
                }
                Look.TICKS -> {
                    drawTwilightBar(twilightTrack, c.tertiary, 0x66)
                    drawTicks()
                }
                Look.COMET -> {
                    drawTwilightBar(twilightTrack, c.tertiary, 0x4D)
                    drawSpan(daylight, stroke(daylightTrack, ColorUtils.setAlphaComponent(dayAccent, 0x3D)))
                    drawTrail()
                }
                Look.TWIN -> {
                    drawTwilightBar(twilightTrack, c.tertiary, 0x59)
                    drawSpan(daylight, stroke(daylightTrack, dayAccent))
                    drawMoonTrack()
                }
                Look.COUNTERWEIGHT -> {
                    drawTwilightBar(twilightTrack, c.outlineVariant, 0xFF)
                    canvas.drawOval(oval, stroke(daylightTrack, ColorUtils.setAlphaComponent(c.outline, 0x33)))
                    drawSpan(daylight, stroke(daylightTrack, dayAccent))
                    drawHourRing()
                }
            }
        }

        /**
         * Hour marks outside the track, which is where a dial that leans needs them:
         * the clock has left the middle, so the ring has to say what the hours are.
         */
        private fun drawHourRing() {
            for (h in 0 until 24) {
                val tt = h / 24f
                val long = h % 6 == 0
                val (x1, y1) = point(tt, radius + size * 0.026f)
                val (x2, y2) = point(tt, radius + size * if (long) 0.060f else 0.046f)
                canvas.drawLine(
                    x1, y1, x2, y2,
                    stroke(
                        size * if (long) 0.011f else 0.006f,
                        if (sun.daylight.contains(tt)) c.outline else c.outlineVariant,
                    ),
                )
            }
        }

        /**
         * The path as a ruler: a mark every quarter of an hour, long on the hour. It is
         * the one treatment you can count rather than estimate, which is why it suits
         * the analog faces — a dial with numbers deserves a dial with marks.
         */
        private fun drawTicks() {
            for (i in 0 until TICK_COUNT) {
                val tt = i.toFloat() / TICK_COUNT
                val onHour = i % 4 == 0
                val lit = sun.daylight.contains(tt)
                // Quarters only where they can be counted. A quarter-hour mark through
                // the night says nothing and turns the ring into fur.
                if (!onHour && !lit) continue
                val inner = radius - size * when {
                    onHour && lit -> 0.048f
                    onHour -> 0.026f
                    else -> 0.018f
                }
                val (x1, y1) = point(tt, inner)
                val (x2, y2) = point(tt, radius + size * if (onHour) 0.014f else 0.009f)
                canvas.drawLine(
                    x1, y1, x2, y2,
                    stroke(
                        size * if (onHour) 0.013f else 0.007f,
                        if (lit) dayAccent else ColorUtils.setAlphaComponent(c.outlineVariant, 0xB3),
                    ),
                )
            }
        }

        /**
         * The hours just gone, still lit behind the sun and fading out — a still
         * picture of something moving, which is the trick every good watch face uses.
         * Clipped to the daylight it belongs to, so a sun that rose twenty minutes ago
         * has a twenty-minute tail and not a tail reaching down into the night.
         */
        private fun drawTrail() {
            if (!sun.daylight.contains(t)) return
            val (start, _) = startAndSweep(sun.daylight) ?: return
            val into = (t - start + 1f) % 1f
            for ((reach, alpha) in TRAIL) {
                val span = minOf(reach, into)
                if (span <= 0f) continue
                canvas.drawArc(
                    oval, 90f + (t - span) * 360f, span * 360f, false,
                    stroke(daylightTrack, ColorUtils.setAlphaComponent(dayAccent, alpha)),
                )
            }
        }

        /**
         * A second, inner track for the moon: the stretch of today it spends above the
         * horizon, with a small disc where it stands now. The dial has always been able
         * to say two things at once and has only ever said one.
         */
        private fun drawMoonTrack() {
            val span = moon?.let(::moonSpan) ?: return
            val r = radius * MOON_TRACK
            val box = RectF(cx - r, cy - r, cx + r, cy + r)
            val paint = stroke(size * MOON_TRACK_WIDTH, c.onSurfaceVariant)
            when (span) {
                DaySpan.None -> return
                DaySpan.All -> canvas.drawOval(box, paint)
                is DaySpan.Between -> {
                    val (start, sweep) = startAndSweep(span) ?: return
                    canvas.drawArc(box, 90f + start * 360f, sweep * 360f, false, paint)
                }
            }
            // The dot is always on the ring, so the face reads the same at every hour:
            // filled while the moon is up, hollow while it is under the horizon.
            val (mx, my) = point(t, r)
            val dot = size * 0.020f
            if (span.contains(t)) {
                canvas.drawCircle(mx, my, dot, fill(c.onSurfaceVariant))
            } else {
                canvas.drawCircle(mx, my, dot, fill(ground))
                canvas.drawCircle(mx, my, dot * 0.72f, stroke(size * 0.009f, c.onSurfaceVariant))
            }
        }

        /** The moon's hours up, as a span of today; null when it never rises. */
        private fun moonSpan(m: MoonInfo): DaySpan? = when {
            m.alwaysUp -> DaySpan.All
            m.alwaysDown -> null
            m.rise != null && m.set != null -> DaySpan.Between(m.rise, m.set)
            m.rise != null -> DaySpan.Between(m.rise, 0.9999f)
            m.set != null -> DaySpan.Between(0f, m.set)
            else -> null
        }

        /** How high the sun stands, 0 at either horizon and 1 at the middle of the day. */
        private fun dayHeight(tt: Float): Float {
            val (start, sweep) = startAndSweep(sun.daylight) ?: return 0f
            if (sweep <= 0f || !sun.daylight.contains(tt)) return 0f
            val into = ((tt - start + 1f) % 1f) / sweep
            return sin(Math.PI * into).toFloat().coerceIn(0f, 1f)
        }

        /**
         * The twilight bar out to astronomical dawn/dusk: one uniform line at [alpha], or
         * the astronomical, nautical and civil spans painted over each other so the line
         * is faint at the ends and solid next to the daylight track.
         */
        private fun drawTwilightBar(width: Float, color: Int, alpha: Int) {
            if (style.twilightBar == TwilightBar.PLAIN) {
                drawSpan(sun.astronomical, stroke(width, ColorUtils.setAlphaComponent(color, alpha)))
                return
            }
            drawSpan(sun.astronomical, stroke(width, ColorUtils.setAlphaComponent(color, alpha * 2 / 5)))
            drawSpan(sun.nautical, stroke(width, ColorUtils.setAlphaComponent(color, alpha * 7 / 10)))
            drawSpan(sun.civil, stroke(width, ColorUtils.setAlphaComponent(color, alpha)))
        }

        private fun drawBeads(span: DaySpan, step: Float, r: Float, color: Int, skip: DaySpan?) {
            val paint = fill(color)
            val (start, sweep) = startAndSweep(span) ?: return
            var offset = 0f
            while (offset <= sweep + 1e-4f) {
                val tt = (start + offset) % 1f
                if (skip == null || !skip.contains(tt)) {
                    val (x, y) = point(tt)
                    canvas.drawCircle(x, y, r, paint)
                }
                offset += step
            }
        }

        private fun drawSparkles() {
            val color = when (look) {
                Look.LINE -> c.outlineVariant
                Look.HIGH_CONTRAST -> c.ink
                else -> c.outline
            }
            val paint = fill(ColorUtils.setAlphaComponent(color, 0xCC))
            for ((tt, rr, sz) in SPARKLES) {
                if (sun.astronomical.contains(tt)) continue
                val (x, y) = point(tt, radius * rr)
                canvas.drawPath(Shapes.sparkle(x, y, size * sz), paint)
            }
        }

        private fun drawSun() {
            val (sx, sy) = point(t)
            // Filled only while above the horizon; below it, the night treatment applies.
            val isNight = !sun.daylight.contains(t)
            if (!isNight) {
                // A chosen shape wins over the look's own disc; Dot leaves each look
                // to draw the sun the way it always has.
                when (style.sunMarker) {
                    SunMarker.BURST -> { burstSun(sx, sy); return }
                    SunMarker.NOTCH -> { notchSun(sx, sy); return }
                    SunMarker.DOT -> Unit
                }
                when (look) {
                    Look.PILLOW -> filledSun(sx, sy, sunRadius, dayAccent, catchlight = true)
                    Look.BOLD -> {
                        canvas.drawCircle(sx, sy, sunRadius + size * 0.015f, fill(background))
                        canvas.drawCircle(sx, sy, sunRadius, fill(c.tertiary))
                    }
                    Look.LINE -> {
                        canvas.drawCircle(sx, sy, sunRadius, fill(c.surface))
                        canvas.drawCircle(sx, sy, sunRadius, stroke(size * 0.015f, dayAccent))
                    }
                    Look.HIGH_CONTRAST -> {
                        canvas.drawCircle(sx, sy, sunRadius + size * 0.015f, fill(c.ground))
                        canvas.drawCircle(sx, sy, sunRadius, fill(c.ink))
                    }
                    Look.BEADS -> filledSun(sx, sy, sunRadius, c.tertiary, catchlight = true)
                    Look.TICKS -> filledSun(sx, sy, sunRadius, dayAccent, catchlight = false)
                    Look.COMET -> burstSun(sx, sy)
                    // No catchlight: on this look the sun is a plain disc, so the moon's
                    // own dot on the inner ring is the only thing with a highlight to give.
                    Look.TWIN -> filledSun(sx, sy, sunRadius, dayAccent, catchlight = false)
                    Look.COUNTERWEIGHT -> filledSun(sx, sy, sunRadius, dayAccent, catchlight = false)
                }
                return
            }
            when (style.nightSun) {
                NightSun.HIDDEN -> Unit
                NightSun.MOON -> {
                    val mr = sunRadius * 0.85f
                    val moon = Path().apply { addCircle(sx, sy, mr, Path.Direction.CW) }
                    val bite = Path().apply { addCircle(sx + mr * 0.45f, sy - mr * 0.25f, mr * 0.85f, Path.Direction.CW) }
                    moon.op(bite, Path.Op.DIFFERENCE)
                    val color = when (look) {
                        Look.HIGH_CONTRAST -> c.ink
                        Look.PILLOW -> c.primary
                        else -> c.onSurfaceVariant
                    }
                    canvas.drawPath(moon, fill(color))
                }
                NightSun.OUTLINE -> {
                    val (w, color) = when (look) {
                        Look.PILLOW -> 0.0125f to c.outline
                        Look.BOLD -> 0.015f to ColorUtils.setAlphaComponent(c.primary, 0x80)
                        Look.LINE -> 0.0075f to c.outline
                        Look.HIGH_CONTRAST -> 0.015f to c.ink
                        Look.BEADS -> 0.01f to c.outline
                        Look.TICKS -> 0.008f to c.outline
                        Look.COMET -> 0.011f to c.outline
                        Look.TWIN -> 0.012f to c.outline
                        Look.COUNTERWEIGHT -> 0.011f to c.outline
                    }
                    canvas.drawCircle(sx, sy, sunRadius * 0.8f, stroke(size * w, color))
                }
            }
        }

        /**
         * Rays and a disc: the sun as a child draws it. Behind the trail it stops being
         * a marker and becomes a thing travelling — which is the whole point of pairing
         * the two.
         */
        private fun burstSun(x: Float, y: Float) {
            val ray = stroke(size * 0.011f, sunTone)
            for (i in 0 until BURST_RAYS) {
                val a = Math.toRadians(i * 360.0 / BURST_RAYS)
                canvas.drawLine(
                    x + sunRadius * 1.35f * cos(a).toFloat(), y + sunRadius * 1.35f * sin(a).toFloat(),
                    x + sunRadius * 1.95f * cos(a).toFloat(), y + sunRadius * 1.95f * sin(a).toFloat(),
                    ray,
                )
            }
            canvas.drawCircle(x, y, sunRadius + size * 0.012f, fill(background))
            canvas.drawCircle(x, y, sunRadius, fill(sunTone))
        }

        /**
         * A rounded bar lying along the radius. It is the only marker that says which
         * way is out, so on a dial with no hands it still reads as a pointer.
         */
        private fun notchSun(x: Float, y: Float) {
            canvas.save()
            // Local +x then points away from the centre, so a bar long in x points out.
            canvas.rotate(90f + t * 360f, x, y)
            val thick = size * NOTCH_THICK
            // Long enough to cross the track and stand out both sides of it; a notch
            // that only reaches the track's own width reads as a flaw in the arc.
            val reach = maxOf(size * NOTCH_LONG, daylightTrack * 2.1f)
            fun bar(halfLong: Float, halfThick: Float, color: Int) = canvas.drawRoundRect(
                RectF(x - halfLong, y - halfThick, x + halfLong, y + halfThick),
                halfThick, halfThick, fill(color),
            )
            // A gap in the track's own colour first, so the bar reads on any look.
            bar(reach / 2f + size * 0.010f, thick / 2f + size * 0.010f, ground)
            bar(reach / 2f, thick / 2f, sunTone)
            canvas.restore()
        }

        private fun filledSun(x: Float, y: Float, r: Float, color: Int, catchlight: Boolean) {
            canvas.drawCircle(x, y, r, fill(color))
            if (catchlight) canvas.drawCircle(x - r * 0.38f, y - r * 0.38f, r * 0.24f, fill(c.catchlight))
        }

        /** The place's letters alone, centred: the one-cell widget's whole caption. */
        private fun drawDialLabel(label: String, family: Typeface?, ts: TextStyle) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ts.time
                textAlign = Paint.Align.CENTER
                textSize = size * SMALL_LABEL_TEXT
                typeface = family
            }
            // Long words shrink rather than run off the dial.
            val widest = size * DIGITAL_WIDTH
            val measured = paint.measureText(label)
            if (measured > widest) paint.textSize *= widest / measured
            val saved = canvas.saveLayer(
                tx - size * 0.4f, ty - size * 0.2f, tx + size * 0.4f, ty + size * 0.2f, null,
            )
            canvas.drawText(label, tx, ty + paint.textSize * 0.36f, paint)
            clearTracks(size * TRACK_GAP)
            canvas.restoreToCount(saved)
        }

        private fun drawText(text: TextOverlay) {
            val ts = textStyle(look, c)
            val family = text.typeface ?: Typeface.create(
                if (ts.heavy) "sans-serif-black" else "sans-serif-medium", Typeface.NORMAL,
            )
            fun paint(fraction: Float, color: Int, face: Typeface?) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textAlign = Paint.Align.CENTER
                textSize = size * fraction
                this.typeface = face
            }

            when (style.face) {
                ClockFace.ANALOG ->
                    if (style.analogStyle == AnalogStyle.ORBIT) drawOrbit() else drawPreviewHands()
                ClockFace.STACKED -> drawStack(text.hour + text.minute, family, ts)
                ClockFace.MOON -> Unit
                // The 1x1 has room for the place and nothing else.
                ClockFace.NONE ->
                    if (style.smallLabel && text.city.isNotBlank()) drawDialLabel(text.city, family, ts)
                ClockFace.DIGITAL, ClockFace.CITY -> {
                    val time = paint(TIME_TEXT, ts.time, family)
                    // A bundled display face runs much wider than Roboto at the same point
                    // size, so pull it back to fit rather than let it leave the dial.
                    // On the counterweight the budget is the disc, not the dial: the
                    // clock has left the middle and has to fit what it is riding on.
                    val room = if (look == Look.COUNTERWEIGHT) size * WEIGHT_DISC * 1.62f
                    else size * DIGITAL_WIDTH
                    val widest = room
                    val measured = time.measureText(text.time)
                    if (measured > widest) time.textSize *= widest / measured
                    // Same layer trick as the stack: where a wide face reaches the track,
                    // the track wins, with a gap rather than a collision.
                    val saved = canvas.saveLayer(
                        tx - size * 0.34f, ty - size * 0.16f, tx + size * 0.40f, ty + size * 0.26f, null,
                    )
                    val baseline = ty + size * 0.06f
                    canvas.drawText(text.time, tx, baseline, time)
                    // The counterweight's disc holds the time and nothing else: a date
                    // or a place name under it would leave the disc on both sides.
                    val second = when {
                        look == Look.COUNTERWEIGHT -> ""
                        style.face == ClockFace.CITY -> text.city
                        else -> text.date
                    }
                    val below = paint(DATE_TEXT, ts.date, ClockFonts.date())
                    // A long place name has to shrink too, or it leaves the disc the
                    // digits were just made to fit.
                    // Narrower than the digits: it sits lower, where a round disc has
                    // less room across than it has through the middle.
                    val belowRoom = widest * 0.86f
                    val secondWidth = below.measureText(second)
                    if (secondWidth > belowRoom) below.textSize *= belowRoom / secondWidth
                    canvas.drawText(second, tx, ty + size * 0.155f, below)
                    clearTracks(size * TRACK_GAP)
                    canvas.restoreToCount(saved)
                }
            }
        }

        /**
         * The hour and the minute as two filling rings instead of two hands. Nothing
         * points anywhere: you read how far each has come round, which is how a
         * progress dial is read and how no watch has ever been read.
         */
        private fun drawOrbit() {
            val w = size * ORBIT_TRACK
            fun ring(r: Float, fraction: Float, color: Int) {
                val box = RectF(cx - r, cy - r, cx + r, cy + r)
                canvas.drawOval(box, stroke(w, ColorUtils.setAlphaComponent(c.outline, 0x3D)))
                canvas.drawArc(box, -90f, fraction * 360f, false, stroke(w, color))
            }
            val hours = t * 24f
            ring(radius * ORBIT_HOUR, hours % 12f / 12f, c.primary)
            ring(radius * ORBIT_MINUTE, hours % 1f, c.tertiary)
        }

        /**
         * Four digits in a 2x2 block, each laid over the one before it: hour tens under
         * hour units under minute tens under minute units.
         *
         * Every digit first clears a gap through whatever is already drawn and then
         * fills, which is what lets one shape read on top of another in a single colour.
         * The clearing happens inside its own layer, so the gap shows the dial through
         * instead of painting over it.
         */
        private fun drawStack(digits: String, family: Typeface, ts: TextStyle) {
            if (digits.length != STACK_DIGITS) return
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.LEFT
                typeface = family
                textSize = PROBE_TEXT
            }
            // Advances and offsets all scale with text size, so one measurement at a probe
            // size gives the size that makes the block fill the dial.
            val probe = StackBlock(paint, digits)
            val block_ = if (look == Look.COUNTERWEIGHT) WEIGHT_DISC * 1.25f else STACK_BLOCK
            paint.textSize = PROBE_TEXT * size * block_ / maxOf(probe.width, probe.height)
            val block = StackBlock(paint, digits)

            val tones = stackTones(ts)
            val halo = block.capHeight * style.typeface.haloFraction(style.weight)
            val cut = Paint(paint).apply {
                style = Paint.Style.STROKE
                // A centred stroke spreads half its width outward, so this leaves `halo`.
                strokeWidth = halo * 2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            // The layer is only as big as the block plus what the gap strokes add, so a
            // large widget is not paying for a full-bitmap offscreen buffer.
            val margin = halo * 2f
            val saved = canvas.saveLayer(
                tx - block.width / 2f - margin, ty - block.height / 2f - margin,
                tx + block.width / 2f + margin, ty + block.height / 2f + margin,
                null,
            )
            for (i in 0 until STACK_DIGITS) {
                val ch = digits.substring(i, i + 1)
                val x = tx + block.dx(i)
                val y = ty + block.dy(i) + block.baselineOffset
                canvas.drawText(ch, x, y, cut)
                canvas.drawText(ch, x, y, paint.apply { color = tones[i] })
            }
            clearTracks(halo)
            canvas.restoreToCount(saved)
        }

        /**
         * Cuts the sun path and the sun itself out of whatever is in the current layer,
         * leaving [gap] of clearance. The track is drawn afterwards and lands in the hole,
         * so it reads as the layer above with a border of its own — rather than the digits
         * having to stay small enough to keep out of its way.
         */
        private fun clearTracks(gap: Float) {
            // Nothing to make way for when the tracks are not being drawn, and the
            // gap would bite a hole out of the digits for a ring that is not there.
            if (!parts.dial) return
            fun clear(width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = width
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            drawSpan(sun.astronomical, clear(twilightTrack + gap * 2f))
            drawSpan(sun.daylight, clear(daylightTrack + gap * 2f))
            if (look == Look.TWIN) {
                // The whole ring, not just the moon's part of it: the gap has to be
                // there before we know where the moon will be tomorrow.
                val r = radius * MOON_TRACK
                canvas.drawCircle(cx, cy, r, clear(size * MOON_TRACK_WIDTH + gap * 2f))
            }
            val (sx, sy) = point(t)
            if (style.nightSun != NightSun.HIDDEN || sun.daylight.contains(t)) {
                canvas.drawCircle(sx, sy, sunRadius + gap, Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                })
            }
        }

        /** Digit colours: one throughout, or a checker, so no two neighbours share a tone. */
        private fun stackTones(ts: TextStyle): List<Int> =
            if (style.stackColors == StackColors.TONAL && look != Look.HIGH_CONTRAST) {
                listOf(ts.time, c.tertiary, c.tertiary, ts.time)
            } else {
                List(STACK_DIGITS) { ts.time }
            }

        /** Static hands for a preview; the real widget lets AnalogClock tick them. */
        private fun drawPreviewHands() {
            // On the counterweight the hands live on the disc, which is smaller than
            // the dial and not in the middle of it: shrink them to its radius and hang
            // them off its centre, or they reach straight out through the track.
            val fit = if (look == Look.COUNTERWEIGHT) WEIGHT_DISC * 0.86f / MINUTE_HAND else 1f
            val stroke = size * style.handWeight.fraction * fit
            fun hand(turns: Float, lengthFraction: Float, color: Int, width: Float) {
                val angle = Math.toRadians(turns * 360.0 - 90.0)
                canvas.drawLine(
                    tx - size * HAND_TAIL * fit * cos(angle).toFloat(),
                    ty - size * HAND_TAIL * fit * sin(angle).toFloat(),
                    tx + size * lengthFraction * fit * cos(angle).toFloat(),
                    ty + size * lengthFraction * fit * sin(angle).toFloat(),
                    stroke(width, color),
                )
            }
            val hours = t * 24f
            hand(hours % 12f / 12f, HOUR_HAND, c.onSurface, stroke)
            hand(hours % 1f, MINUTE_HAND, c.primary, stroke * 0.8f)
            canvas.drawCircle(tx, ty, stroke * 0.9f, fill(c.primary))
        }

        // ---- geometry helpers ----

        private fun point(tt: Float, r: Float = radius): Pair<Float, Float> {
            val angle = Math.toRadians(90.0 + tt * 360.0)
            return (cx + r * cos(angle).toFloat()) to (cy + r * sin(angle).toFloat())
        }

        private fun startAndSweep(span: DaySpan): Pair<Float, Float>? = when (span) {
            DaySpan.None -> null
            DaySpan.All -> 0f to 1f
            is DaySpan.Between -> span.start to ((span.end - span.start + 1f) % 1f)
        }

        private fun drawSpan(span: DaySpan, paint: Paint) {
            when (span) {
                DaySpan.None -> Unit
                DaySpan.All -> canvas.drawOval(oval, paint)
                is DaySpan.Between -> {
                    val (start, sweep) = startAndSweep(span)!!
                    canvas.drawArc(oval, 90f + start * 360f, sweep * 360f, false, paint)
                }
            }
        }

        private fun stroke(strokeWidth: Float, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            this.strokeWidth = strokeWidth
            this.color = color
        }

        private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
    }

    /** Hour and minute hands for an [android.widget.AnalogClock], plus its (empty) dial. */
    class AnalogIcons(val dial: Bitmap, val hour: Bitmap, val minute: Bitmap)

    /**
     * Hands drawn pointing up from the centre of a square bitmap, which is how AnalogClock
     * expects them: it rotates each about the view's centre. The dial carries only the pin,
     * so that it does not rotate with a hand.
     */
    fun analogHands(sizePx: Int, colors: SundialColors, style: SundialStyle): AnalogIcons {
        require(sizePx > 0) { "Size must be positive, got $sizePx" }
        val size = sizePx.toFloat()
        val centre = size / 2f
        val stroke = size * style.handWeight.fraction

        fun hand(lengthFraction: Float, color: Int, width: Float): Bitmap {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = width
                this.color = color
            }
            // A short tail past the centre reads better than a hand that starts exactly on it.
            Canvas(bitmap).drawLine(
                centre, centre + size * HAND_TAIL, centre, centre - size * lengthFraction, paint,
            )
            return bitmap
        }

        val dial = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        Canvas(dial).drawCircle(
            centre, centre, stroke * 0.9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.FILL; color = colors.primary },
        )
        return AnalogIcons(
            dial = dial,
            hour = hand(HOUR_HAND, colors.onSurface, stroke),
            minute = hand(MINUTE_HAND, colors.primary, stroke * 0.8f),
        )
    }

    /** Dial radius as a fraction of the shorter edge (64 of the lab's 200 units). */
    private const val RADIUS = 0.32f

    /** Text sizes as fractions of the shorter edge (34 and 12.5 of 200). */
    const val TIME_TEXT = 0.17f
    const val DATE_TEXT = 0.0625f

    /** Widest the one-line time may run, as a fraction of the shorter edge. */
    private const val DIGITAL_WIDTH = 0.58f

    /** The one-cell widget's place label, as a fraction of the dial. */
    private const val SMALL_LABEL_TEXT = 0.20f

    /** Clearance left around the sun path where the one-line time runs under it. */
    private const val TRACK_GAP = 0.016f

    /**
     * The stacked face's 2x2 block fills this much of the shorter edge: sized so its
     * sides stay inside the sun path's inner edge, leaving only the corners to run under
     * the track. (The widest track, Pillow's, leaves 0.545 free; this keeps a margin.)
     */
    private const val STACK_BLOCK = 0.50f

    /** How far neighbouring digits lie over each other, across and down the block. */
    private const val OVERLAP_X = 0.26f
    private const val OVERLAP_Y = 0.20f

    private const val STACK_DIGITS = 4

    /** Size the stack is measured at before being scaled to fit; big enough to avoid rounding. */
    private const val PROBE_TEXT = 100f

    /** Analog hand geometry, as fractions of the bitmap's edge. */
    private const val HOUR_HAND = 0.17f
    private const val MINUTE_HAND = 0.27f
    private const val HAND_TAIL = 0.04f

    /** How far the counterweight's clock is pushed from the middle. */
    private const val LEAN = 0.041f

    /** The disc the counterweight's clock rides on, as a fraction of the shorter edge. */
    private const val WEIGHT_DISC = 0.165f

    /** The notch marker: how thick the bar is, and how far it reaches across the track. */
    private const val NOTCH_THICK = 0.026f
    private const val NOTCH_LONG = 0.105f

    /** Quarter-hour marks, all the way round, for the Ticks look. */
    private const val TICK_COUNT = 96

    /** Comet's tail: how far back each pass reaches, and how solid it is. */
    private val TRAIL = listOf(0.085f to 0x3D, 0.050f to 0x80, 0.022f to 0xE6)

    /** Rays on the burst sun. */
    private const val BURST_RAYS = 8

    /**
     * The twin look's inner ring, as a fraction of the dial. Close in under the sun's
     * track rather than halfway to the middle: the clock has to live in there.
     */
    private const val MOON_TRACK = 0.84f
    private const val MOON_TRACK_WIDTH = 0.013f

    /** Tonal depth: the two discs inside the track, as fractions of the dial. */
    private const val DEPTH_OUTER = 0.80f
    private const val DEPTH_INNER = 0.54f

    private const val CUBE_STEPS = 14

    /** Orbit's rings: stroke width, and the two radii as fractions of the dial. */
    private const val ORBIT_TRACK = 0.026f
    private const val ORBIT_HOUR = 0.62f
    private const val ORBIT_MINUTE = 0.40f

    /** The moon face is the moon: it fills the dial's middle, with no time or date. */
    const val MOON_RADIUS = 0.22f

    /** Night sparkles: (time of day, radius multiplier, size fraction). Skipped if inside the twilight bar. */
    private val SPARKLES = listOf(
        Triple(0.035f, 0.94f, 0.017f), Triple(0.11f, 1.08f, 0.013f), Triple(0.19f, 0.90f, 0.015f),
        Triple(0.82f, 1.06f, 0.013f), Triple(0.90f, 0.92f, 0.017f), Triple(0.965f, 1.10f, 0.012f),
    )
}
