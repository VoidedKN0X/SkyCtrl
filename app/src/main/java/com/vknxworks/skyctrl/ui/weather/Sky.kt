package com.vknxworks.skyctrl.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.ui.theme.LocalCtrlColors
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Weather drawn in code (no image files), as in SkyCtrl for Linux's sky.rs: the condition art (sun, moon, clouds,
 * rain, snow, lightning) in any size, the moon in its phase, and the animated sky behind the current weather. The
 * animation runs (20 frames a second for rain and snow, 10 for the rest) only while it's on screen and the app is in
 * front, and rests after some seconds without a touch ([SkyMotion]); with "Animated backgrounds" off it's one still picture.
 */
object Sky {
    private fun hex(h: Long) = Color(0xFF000000 or h)
    private fun frac(x: Double) = x - floor(x)

    /** The clouds' outlines by width, around (0, 0): a cloud that drifts is moved, not built and rasterised again. */
    private val outlines = object : LinkedHashMap<Float, Path>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Float, Path>?) = size > 32
    }

    /** A puffy cloud with its middle at (cx, cy), [w] wide: one shape, so a see-through cloud is evenly see-through. */
    fun DrawScope.cloud(cx: Float, cy: Float, w: Float, c: Color, a: Float = 1f) {
        val p = outlines.getOrPut(w) {
            val r = w / 4f
            Path().apply {
                addOval(Rect(Offset(-r * 1.1f, r * 0.25f), r * 0.85f))
                addOval(Rect(Offset(-r * 0.1f, -r * 0.35f), r * 1.15f))
                addOval(Rect(Offset(r * 1.15f, r * 0.2f), r * 0.9f))
                addRect(Rect(-r * 1.1f, r * 0.1f, -r * 1.1f + r * 2.25f, r * 1.1f))
            }
        }
        translate(cx, cy) { drawPath(p, c, alpha = a) }
    }

    private fun DrawScope.sun(cx: Float, cy: Float, r: Float, spin: Float) {
        val c = hex(0xFDB813)
        val w = (r * 0.16f).coerceAtLeast(1f)
        for (i in 0 until 8) {
            val a = spin + i * PI.toFloat() / 4f
            drawLine(c, Offset(cx + cos(a) * r * 1.35f, cy + sin(a) * r * 1.35f), Offset(cx + cos(a) * r * 1.75f, cy + sin(a) * r * 1.75f), w, StrokeCap.Round)
        }
        drawCircle(c, r, Offset(cx, cy))
    }

    /** The moon as a lit disc in its phase (0 new, 0.5 full). */
    fun DrawScope.moon(cx: Float, cy: Float, r: Float, phase: Double, lit: Color, dark: Color, darkA: Float) {
        drawCircle(dark, r, Offset(cx, cy), alpha = darkA)
        val p = frac(phase)
        // The terminator is an ellipse with horizontal radius |cos(2πp)|·r.
        val k = cos(2.0 * PI * p).toFloat()
        val waxing = p < 0.5
        val path = Path()
        // The lit limb: right half while waxing, left while waning.
        val box = Rect(Offset(cx, cy), r)
        if (waxing) path.arcTo(box, -90f, 180f, true) else path.arcTo(box, 90f, 180f, true)
        // Back along the terminator.
        val steps = 32
        for (i in 0..steps) {
            val j = if (waxing) i else steps - i
            val a = PI / 2.0 - PI * j / steps
            val y = cy + (sin(a) * r).toFloat()
            val xOff = (cos(a) * r * k).toFloat()
            path.lineTo(if (waxing) cx + xOff else cx - xOff, y)
        }
        path.close()
        drawPath(path, lit)
    }

    /** The moon's colour on a light card (as SkyCtrl for Linux): the pale one it has on the sky vanishes there. */
    val MOON_ON_LIGHT: Color = hex(0x6B74A6)

    private fun DrawScope.moonIcon(cx: Float, cy: Float, r: Float, c: Color) {
        // A crescent for "night" art.
        val disc = Path().apply { addOval(Rect(Offset(cx, cy), r)) }
        val bite = Path().apply { addOval(Rect(Offset(cx + r * 0.55f, cy - r * 0.35f), r * 0.85f)) }
        drawPath(Path.combine(PathOperation.Difference, disc, bite), c)
    }

    private fun DrawScope.drops(x: Float, y: Float, s: Float, n: Int, c: Color) {
        val w = (s * 0.06f).coerceAtLeast(1.2f)
        for (i in 0 until n) {
            val dx = x + s * (0.28f + 0.2f * i)
            val dy = y + if (i % 2 == 0) 0f else s * 0.08f
            drawLine(c, Offset(dx, dy), Offset(dx - s * 0.06f, dy + s * 0.16f), w, StrokeCap.Round)
        }
    }

    private fun DrawScope.flakes(x: Float, y: Float, s: Float, n: Int, c: Color) {
        for (i in 0 until n) {
            val dx = x + s * (0.3f + 0.2f * i)
            val dy = y + if (i % 2 == 0) s * 0.04f else s * 0.14f
            drawCircle(c, s * 0.05f, Offset(dx, dy))
        }
    }

    private fun DrawScope.bolt(x: Float, y: Float, s: Float) {
        val p = Path().apply {
            moveTo(x + s * 0.52f, y)
            lineTo(x + s * 0.38f, y + s * 0.17f)
            lineTo(x + s * 0.5f, y + s * 0.17f)
            lineTo(x + s * 0.4f, y + s * 0.34f)
            lineTo(x + s * 0.62f, y + s * 0.12f)
            lineTo(x + s * 0.5f, y + s * 0.12f)
            lineTo(x + s * 0.58f, y)
            close()
        }
        drawPath(p, hex(0xFACC15))
    }

    /**
     * The condition art in a square at (x, y) of side [s]. [onLight]: on a light card the clouds are a few tones
     * darker, or white clouds would vanish; so are the moon, snow, ice and hail. [spin] turns the sun's rays (the hero's slow animation).
     */
    fun DrawScope.art(cond: Cond, day: Boolean, x: Float, y: Float, s: Float, onLight: Boolean, spin: Float = 0f) {
        val lightCloud = if (onLight) hex(0xB4BCCB) else hex(0xE8EBF2)
        val greyCloud = if (onLight) hex(0x8D96A8) else hex(0xA9B1C2)
        val darkCloud = if (onLight) hex(0x646D80) else hex(0x7B8496)
        val flake = if (onLight) hex(0x7DA3D8) else Color.White
        val rain = hex(0x60A5FA)
        val ice = if (onLight) hex(0x0E9BC4) else hex(0xBAE6FD)
        val hail = if (onLight) flake else hex(0xE0F2FE)
        val moonColour = if (onLight) MOON_ON_LIGHT else hex(0xE5E7EB)
        fun body(small: Boolean) {
            if (day) sun(x + s * (if (small) 0.36f else 0.5f), y + s * (if (small) 0.36f else 0.5f), s * (if (small) 0.16f else 0.22f), spin)
            else moonIcon(x + s * (if (small) 0.38f else 0.5f), y + s * (if (small) 0.36f else 0.5f), s * (if (small) 0.17f else 0.24f), moonColour)
        }
        when (cond) {
            Cond.Clear -> body(false)
            Cond.MostlyClear -> {
                body(true)
                cloud(x + s * 0.62f, y + s * 0.62f, s * 0.42f, lightCloud)
            }
            Cond.PartlyCloudy -> {
                body(true)
                cloud(x + s * 0.56f, y + s * 0.58f, s * 0.62f, lightCloud)
            }
            Cond.Cloudy -> {
                cloud(x + s * 0.62f, y + s * 0.42f, s * 0.5f, greyCloud)
                cloud(x + s * 0.46f, y + s * 0.56f, s * 0.66f, lightCloud)
            }
            Cond.Fog -> {
                cloud(x + s * 0.5f, y + s * 0.4f, s * 0.62f, greyCloud)
                listOf(0.18f to 0.78f, 0.26f to 0.86f, 0.14f to 0.7f).forEachIndexed { i, (a, b) ->
                    val yy = y + s * (0.66f + 0.1f * i)
                    drawLine(lightCloud, Offset(x + s * a, yy), Offset(x + s * b, yy), s * 0.06f, StrokeCap.Round)
                }
            }
            Cond.Drizzle, Cond.LightRain, Cond.Showers, Cond.FreezingDrizzle -> {
                if (cond == Cond.Showers) body(true)
                cloud(x + s * 0.52f, y + s * 0.48f, s * 0.66f, if (cond == Cond.Showers) lightCloud else greyCloud)
                drops(x, y + s * 0.72f, s, 2, if (cond == Cond.FreezingDrizzle) ice else rain)
            }
            Cond.Rain, Cond.HeavyRain, Cond.FreezingRain -> {
                cloud(x + s * 0.52f, y + s * 0.46f, s * 0.7f, if (cond == Cond.HeavyRain) darkCloud else greyCloud)
                drops(x - s * 0.06f, y + s * 0.7f, s, if (cond == Cond.HeavyRain) 4 else 3, if (cond == Cond.FreezingRain) ice else rain)
            }
            Cond.Sleet -> {
                cloud(x + s * 0.52f, y + s * 0.46f, s * 0.7f, greyCloud)
                drops(x - s * 0.06f, y + s * 0.7f, s, 1, rain)
                flakes(x + s * 0.2f, y + s * 0.72f, s, 2, flake)
            }
            Cond.LightSnow, Cond.Snow, Cond.HeavySnow, Cond.SnowShowers -> {
                if (cond == Cond.SnowShowers) body(true)
                cloud(x + s * 0.52f, y + s * 0.46f, s * 0.7f, if (cond == Cond.HeavySnow) darkCloud else greyCloud)
                flakes(x - s * 0.04f, y + s * 0.72f, s, when (cond) {
                    Cond.LightSnow -> 2
                    Cond.HeavySnow -> 4
                    else -> 3
                }, flake)
            }
            Cond.Thunder, Cond.Hail -> {
                cloud(x + s * 0.52f, y + s * 0.42f, s * 0.72f, darkCloud)
                bolt(x, y + s * 0.62f, s)
                if (cond == Cond.Hail) {
                    for ((dx, dy) in listOf(0.26f to 0.74f, 0.74f to 0.7f, 0.66f to 0.88f)) drawCircle(hail, s * 0.045f, Offset(x + s * dx, y + s * dy))
                } else {
                    drops(x - s * 0.02f, y + s * 0.7f, s, 1, rain) // left of the bolt
                }
            }
        }
    }

    /** The sky's two colours (top, bottom) for a condition, day or night. */
    fun gradient(cond: Cond, day: Boolean): Pair<Color, Color> {
        val (a, b) = when {
            cond == Cond.Clear && day -> 0x2F6FE0L to 0x6AA8F5L
            cond == Cond.Clear -> 0x0B1026L to 0x2C2A6BL
            (cond == Cond.MostlyClear || cond == Cond.PartlyCloudy) && day -> 0x3E73C8L to 0x86AEE0L
            cond == Cond.MostlyClear || cond == Cond.PartlyCloudy -> 0x141A33L to 0x34386AL
            cond == Cond.Cloudy && day -> 0x5C6B82L to 0x93A1B5L
            cond == Cond.Cloudy -> 0x1A1F2AL to 0x363D4CL
            cond == Cond.Fog && day -> 0x6E7480L to 0xA4A9B3L
            cond == Cond.Fog -> 0x24272EL to 0x41454FL
            cond == Cond.Thunder || cond == Cond.Hail -> 0x231F4AL to 0x4A4F63L
            cond.isSnowy && day -> 0x6F7F9CL to 0xAEBBD0L
            cond.isSnowy -> 0x1B2130L to 0x3A4356L
            day -> 0x3F4B5EL to 0x67768CL
            else -> 0x10151FL to 0x262E3DL
        }
        return hex(a) to hex(b)
    }

    private fun nClouds(cond: Cond) = when (cond) {
        Cond.Clear, Cond.Fog -> 0
        Cond.MostlyClear -> 1
        Cond.PartlyCloudy -> 3
        else -> 5
    }

    private fun cloudWidth(i: Int) = 120.0 + 70.0 * frac(i * 0.29)

    /** The animated sky: a gradient for the weather, drifting clouds, rain or snow, stars, the sun's glow, lightning. */
    fun DrawScope.paintSky(cond: Cond, day: Boolean, t: Double, lightning: Boolean) {
        val w = size.width.toDouble()
        val h = size.height.toDouble()
        val dp = density
        val (top, bottom) = gradient(cond, day)
        drawRect(Brush.verticalGradient(listOf(top, bottom)))
        // Clear night: stars.
        if (!day && (cond == Cond.Clear || cond == Cond.MostlyClear || cond == Cond.PartlyCloudy)) {
            for (i in 0 until 40) {
                val fi = i.toDouble()
                val x = frac(fi * 0.618034 + 0.13) * w
                val y = frac(fi * 0.414214 + 0.07) * h * 0.85
                val a = 0.35 + 0.45 * (0.5 + 0.5 * sin(t * (0.8 + frac(fi * 0.37)) + fi))
                drawCircle(Color.White, ((0.8 + frac(fi * 0.73) * 0.9) * dp).toFloat(), Offset(x.toFloat(), y.toFloat()), alpha = a.toFloat())
            }
        }
        // Clear day: the sun's glow in the corner.
        if (day && (cond == Cond.Clear || cond == Cond.MostlyClear)) {
            val c = Offset((w * 0.82).toFloat(), (h * 0.18).toFloat())
            val r = (h * 0.9 * (1.0 + 0.03 * sin(t * 0.8))).toFloat()
            drawRect(Brush.radialGradient(listOf(Color(1f, 0.92f, 0.6f, 0.55f), Color(1f, 0.92f, 0.6f, 0f)), c, r))
        }
        // Clouds drifting by (sizes in dp, like the Linux app's logical pixels).
        for (i in 0 until nClouds(cond)) {
            val fi = i.toDouble()
            val speed = (6.0 + frac(fi * 0.53) * 8.0) * dp
            val span = w + 260.0 * dp
            val x = frac(fi * 0.31 + t * speed / span) * span - 130.0 * dp
            val y = h * (0.12 + 0.5 * frac(fi * 0.47 + 0.1))
            val a = (if (day) 0.22 else 0.10) + 0.08 * frac(fi * 0.71)
            cloud(x.toFloat(), y.toFloat(), (cloudWidth(i) * dp).toFloat(), Color.White, a.toFloat())
        }
        if (cond == Cond.Fog) {
            for (i in 0 until 5) {
                val fi = i.toDouble()
                val y = h * (0.25 + 0.15 * fi)
                val x = ((t * (4.0 + fi * 2.0) + fi * 40.0) % 80.0 - 40.0) * dp
                drawRect(Color.White, Offset((x - 40 * dp).toFloat(), y.toFloat()), Size((w + 120 * dp).toFloat(), ((14.0 + 6.0 * frac(fi * 0.3)) * dp).toFloat()), alpha = 0.10f)
            }
        }
        // Rain.
        if (cond.isWet && !cond.isSnowy) {
            val n = when (cond) {
                Cond.HeavyRain, Cond.Thunder, Cond.Hail -> 70
                Cond.Rain, Cond.FreezingRain -> 50
                else -> 28
            }
            val drop = Color(0.75f, 0.85f, 1f)
            // All drops in one go: cheaper than a call for each.
            val ends = ArrayList<Offset>(2 * n)
            for (i in 0 until n) {
                val fi = i.toDouble()
                val x = frac(fi * 0.618034) * (w + 40 * dp) - 20 * dp
                val y = frac(fi * 0.271 + t * (0.9 + frac(fi * 0.37) * 0.5)) * (h + 30 * dp) - 15 * dp
                ends += Offset((x + 3 * dp).toFloat(), y.toFloat())
                ends += Offset(x.toFloat(), (y + 12 * dp).toFloat())
            }
            drawPoints(ends, PointMode.Lines, drop, 1.4f * dp, StrokeCap.Round, alpha = 0.45f)
        }
        if (cond.isSnowy) {
            val n = if (cond == Cond.HeavySnow) 60 else 40
            for (i in 0 until n) {
                val fi = i.toDouble()
                val y = frac(fi * 0.271 + t * (0.08 + frac(fi * 0.37) * 0.07)) * (h + 10 * dp) - 5 * dp
                val x = frac(fi * 0.618034) * w + 8.0 * dp * sin(t * 0.8 + fi)
                drawCircle(Color.White, ((1.4 + frac(fi * 0.53) * 1.6) * dp).toFloat(), Offset(x.toFloat(), y.toFloat()), alpha = 0.75f)
            }
        }
        // Lightning: a short flash every few seconds.
        if (lightning && (cond == Cond.Thunder || cond == Cond.Hail)) {
            val p = frac(t / 6.5)
            if (p < 0.04 || (p >= 0.07 && p < 0.09)) drawRect(Color.White, alpha = 0.28f)
        }
    }
}

/**
 * When the sky moves. Every step of it makes the phone draw the whole window again, so it moves while you're looking
 * for it (a few seconds after the page opens or you touch it), slows down to a stop, and then costs nothing. While the
 * page scrolls it stands still: a scroll needs the time, and nobody sees a cloud drift then.
 */
class SkyMotion(internal val scrolling: () -> Boolean = { false }) {
    internal val touches = Channel<Unit>(Channel.CONFLATED)
    fun touched() { touches.trySend(Unit) }

    companion object {
        const val MOVE_MS = 8_000L
        const val SLOW_MS = 2_000L
        private const val START_MS = 600L

        /** How fast it goes, 0 to 1, [since] ms after it started with [left] ms to go: a soft start and a soft stop. */
        fun speed(since: Long, left: Long): Float =
            minOf(since.toFloat() / START_MS, left.toFloat() / SLOW_MS, 1f).coerceAtLeast(0f)
    }
}

/** The sky's time: [seconds] it has moved, and whether it moves at full speed ([lively]: only then there is lightning). */
class SkyClock {
    var seconds by mutableFloatStateOf(0f)
        internal set
    var lively by mutableStateOf(false)
        internal set
}

/** Moves only while the app is in front, [animate] is on and [motion] says so. */
@Composable
fun rememberSkyClock(cond: Cond, animate: Boolean, motion: SkyMotion): SkyClock {
    val clock = remember { SkyClock() }
    val lifecycle = LocalLifecycleOwner.current
    if (animate) {
        LaunchedEffect(cond, motion) {
            // Rain, snow and lightning move fast and get 20 frames a second; the rest look the same at 10.
            val step = if (cond.isWet || cond.isSnowy || cond == Cond.Thunder || cond == Cond.Hail) 50L else 100L
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                fun ms() = System.nanoTime() / 1_000_000
                try {
                    while (true) {
                        // One spell of movement, longer when you touch the page meanwhile.
                        val start = ms()
                        var end = start + SkyMotion.MOVE_MS
                        var last = start
                        while (!motion.scrolling()) {
                            delay(step)
                            val now = ms()
                            if (motion.touches.tryReceive().isSuccess) end = now + SkyMotion.MOVE_MS
                            if (now >= end) break
                            val speed = SkyMotion.speed(now - start, end - now)
                            clock.lively = speed == 1f
                            clock.seconds += (now - last) / 1000f * speed
                            last = now
                        }
                        clock.lively = false
                        // At rest until a touch or a scroll; then on again, once the page stands still.
                        if (!motion.scrolling()) motion.touches.receive()
                        snapshotFlow { motion.scrolling() }.first { !it }
                        while (motion.touches.tryReceive().isSuccess) Unit
                    }
                } finally {
                    clock.lively = false
                }
            }
        }
    }
    return clock
}

/** A small drawn weather icon, for cards and lists (on the card's tone). */
@Composable
fun WeatherIcon(cond: Cond, day: Boolean, modifier: Modifier) {
    val onLight = !LocalCtrlColors.current.isDark
    val name = stringResource(Fmt.cond(cond))
    Canvas(modifier.semantics { contentDescription = name }) {
        val s = minOf(size.width, size.height)
        with(Sky) { art(cond, day, (size.width - s) / 2f, (size.height - s) / 2f, s, onLight) }
    }
}
