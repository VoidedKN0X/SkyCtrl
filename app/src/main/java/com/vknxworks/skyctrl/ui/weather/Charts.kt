package com.vknxworks.skyctrl.ui.weather

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.data.weather.Hour
import com.vknxworks.skyctrl.data.weather.Minute
import com.vknxworks.skyctrl.data.weather.TimeValue
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.roundHalfAway
import com.vknxworks.skyctrl.data.weather.whole
import com.vknxworks.skyctrl.ui.theme.CtrlColors
import com.vknxworks.skyctrl.ui.theme.LocalCtrlColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** What the hourly chart shows. */
enum class ChartKind(@StringRes val label: Int) {
    Temp(R.string.temperature),
    Precip(R.string.precipitation),
    Wind(R.string.wind),
    Uv(R.string.uv_index),
    Humidity(R.string.humidity),
    Pressure(R.string.pressure),
    Cloud(R.string.cloud_cover),
}

/**
 * Charts drawn on a canvas, as in SkyCtrl for Linux's charts.rs: the hourly chart (temperature, precipitation, wind,
 * UV, humidity, pressure, clouds) that scrolls sideways, the next two hours' rain, the temperature range bars of the
 * daily list, the sun's arc, the moon and small level bars.
 */
object Charts {
    val COL = 56.dp
    val RAIN = Color(0.376f, 0.647f, 0.98f)

    /** The chance of rain as text: the bars' blue is too pale to read on a light card, so a deeper one there (as SkyCtrl for Linux). */
    val RainText: Color @Composable @ReadOnlyComposable get() = if (LocalCtrlColors.current.isDark) RAIN else Color(0xFF1D4ED8)
    private val GUST = Color(0.58f, 0.64f, 0.72f)
    private val SUN = Color(0.99f, 0.72f, 0.07f)

    /** UV index colours (WHO). */
    fun uvColour(uv: Double): Color = when (Units.uvLevel(uv)) {
        0 -> Color(0.30f, 0.75f, 0.40f)
        1 -> Color(0.98f, 0.80f, 0.08f)
        2 -> Color(0.98f, 0.55f, 0.15f)
        3 -> Color(0.90f, 0.20f, 0.25f)
        else -> Color(0.60f, 0.30f, 0.85f)
    }

    /** European AQI band colours (0-5). */
    fun aqiColour(band: Int): Color = listOf(
        Color(0.31f, 0.78f, 0.47f), Color(0.55f, 0.80f, 0.30f), Color(0.98f, 0.80f, 0.08f),
        Color(0.98f, 0.50f, 0.15f), Color(0.88f, 0.20f, 0.25f), Color(0.55f, 0.20f, 0.55f),
    )[band.coerceIn(0, 5)]

    /** A temperature's colour (blue when cold, through green and yellow, red when hot). */
    fun tempColour(c: Double): Color {
        val stops = listOf(
            -15.0 to Color(0.45f, 0.45f, 0.95f), 0.0 to Color(0.35f, 0.70f, 0.98f), 10.0 to Color(0.35f, 0.80f, 0.65f),
            18.0 to Color(0.75f, 0.85f, 0.30f), 26.0 to Color(0.98f, 0.65f, 0.20f), 35.0 to Color(0.93f, 0.27f, 0.27f),
        )
        if (c <= stops[0].first) return stops[0].second
        for (i in 0 until stops.size - 1) {
            val (a, ca) = stops[i]
            val (b, cb) = stops[i + 1]
            if (c <= b) {
                val f = ((c - a) / (b - a)).toFloat()
                return Color(ca.red + (cb.red - ca.red) * f, ca.green + (cb.green - ca.green) * f, ca.blue + (cb.blue - ca.blue) * f)
            }
        }
        return stops.last().second
    }

    /** Text centred on x, with its top at y. */
    fun DrawScope.textC(m: TextMeasurer, s: String, x: Float, y: Float, sizeSp: Float, bold: Boolean, c: Color, a: Float = 1f) {
        if (s.isEmpty()) return
        // The chart's rows are a fixed height: its small print grows with the text size only as far as the rows allow.
        val sizeSp = sizeSp * minOf(fontScale, 1.1f) / fontScale
        val l = m.measure(s, TextStyle(fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, color = c.copy(alpha = c.alpha * a)))
        drawText(l, topLeft = Offset(x - l.size.width / 2f, y))
    }

    fun smoothPath(pts: List<Offset>): Path {
        val p = Path()
        if (pts.isEmpty()) return p
        p.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val (x0, y0) = pts[i - 1]
            val (x1, y1) = pts[i]
            val mx = (x0 + x1) / 2f
            p.cubicTo(mx, y0, mx, y1, x1, y1)
        }
        return p
    }

    fun DrawScope.roundedTop(x: Float, y: Float, w: Float, h: Float, r0: Float, c: Color, a: Float = 1f) {
        if (h <= 0f) return
        val r = minOf(r0, h, w / 2f)
        val p = Path().apply {
            addRoundRect(RoundRect(Rect(x, y, x + w, y + h), topLeft = CornerRadius(r), topRight = CornerRadius(r), bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero))
        }
        drawPath(p, c, alpha = a)
    }

    /** An arrow centred on (x, y) showing where wind from [fromDeg] blows to. */
    fun DrawScope.arrow(x: Float, y: Float, r: Float, fromDeg: Double, c: Color) {
        val a = Math.toRadians(fromDeg + 180.0)
        // Screen: 0° up, clockwise.
        val dx = sin(a).toFloat()
        val dy = -cos(a).toFloat()
        val col = c.copy(alpha = 0.75f * c.alpha)
        drawLine(col, Offset(x - dx * r, y - dy * r), Offset(x + dx * r, y + dy * r), 1.6f * density)
        val px = -dy
        val py = dx
        val head = 4f * density
        val half = 3.5f * density
        val p = Path().apply {
            moveTo(x + dx * r, y + dy * r)
            lineTo(x + dx * (r - head) + px * half, y + dy * (r - head) + py * half)
            lineTo(x + dx * (r - head) - px * half, y + dy * (r - head) - py * half)
            close()
        }
        drawPath(p, col)
    }

    private fun DrawScope.pill(x: Float, w: Float, c: Color, a: Float = 1f) {
        drawRoundRect(c, Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2f), alpha = a)
    }

    private fun DrawScope.pillBrush(x: Float, w: Float, b: Brush) {
        drawRoundRect(b, Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2f))
    }

    /** The hourly chart: one column of [COL] per hour, for [kind]. Put it in a sideways-scrolling row. */
    @Composable
    fun Hourly(hours: List<Hour>, zone: Zone, kind: ChartKind, u: UnitPrefs) {
        val m = rememberTextMeasurer()
        val ink = CtrlColors.Text
        val acc = CtrlColors.AccentText
        val onLight = !LocalCtrlColors.current.isDark
        val rainText = RainText
        val label = stringResource(kind.label)
        val n = hours.size.coerceAtLeast(1)
        Canvas(Modifier.width(COL * n).height(242.dp).semantics { contentDescription = label }) {
            val d = density
            val col = COL.toPx()
            val h = size.height
            val topIcons = if (kind == ChartKind.Temp) 34f * d else 0f
            val labelH = 18f * d
            val bottom = h - 52f * d // the hours, the chance of rain and the unit below
            val plotTop = topIcons + labelH + 6f * d
            val plotH = bottom - plotTop - 8f * d
            fun xOf(i: Int) = i * col + col / 2f
            // Hour and day separators.
            hours.forEachIndexed { i, hr ->
                val x = xOf(i)
                if (zone.parts(hr.time).hour == 0 && i > 0) {
                    drawLine(ink.copy(alpha = 0.12f), Offset(i * col, 4f * d), Offset(i * col, bottom), 1f * d)
                    textC(m, Fmt.weekdayShort(zone.parts(hr.time + 3600).weekday), i * col + 18f * d, 0f, 10f, true, ink, 0.55f)
                }
                textC(m, Units.hour(u, zone, hr.time), x, bottom + 6f * d, 11f, false, ink, 0.7f)
                if (kind == ChartKind.Temp) with(Sky) { art(hr.cond, hr.day, x - 13f * d, 6f * d, 26f * d, onLight) }
                val pp = hr.precipProb
                if (pp != null && pp >= 10.0 && kind != ChartKind.Precip) textC(m, Units.percent(pp), x, bottom + 22f * d, 10f, false, rainText)
            }
            if (hours.isEmpty()) return@Canvas
            val vals = hours.map {
                when (kind) {
                    ChartKind.Temp -> Units.tempValue(u, it.temp)
                    ChartKind.Precip -> Units.precipValue(u, it.precip)
                    ChartKind.Wind -> Units.windValue(u, it.wind)
                    ChartKind.Uv -> it.uv ?: 0.0
                    ChartKind.Humidity -> it.humidity ?: 0.0
                    ChartKind.Pressure -> it.pressure ?: 0.0
                    ChartKind.Cloud -> it.cloud ?: 0.0
                }
            }
            val second: List<Double?> = hours.map {
                when (kind) {
                    ChartKind.Temp -> it.feels?.let { f -> Units.tempValue(u, f) }
                    ChartKind.Wind -> it.gust?.let { g -> Units.windValue(u, g) }
                    ChartKind.Precip -> it.precipProb
                    else -> null
                }
            }
            var lo = vals.min()
            var hi = vals.max()
            if (kind != ChartKind.Precip) second.filterNotNull().forEach { lo = minOf(lo, it); hi = maxOf(hi, it) }
            when (kind) {
                ChartKind.Precip -> { lo = 0.0; hi = maxOf(hi, if (Units.precipUnit(u) == "in") 0.2 else 4.0) }
                ChartKind.Uv -> { lo = 0.0; hi = maxOf(hi, 8.0) }
                ChartKind.Humidity, ChartKind.Cloud -> { lo = 0.0; hi = 100.0 }
                ChartKind.Wind -> lo = 0.0
                else -> {}
            }
            if (hi - lo < 1e-6) hi = lo + 1.0
            fun yOf(v: Double) = (plotTop + plotH - (v - lo) / (hi - lo) * plotH).toFloat()
            when (kind) {
                ChartKind.Precip, ChartKind.Uv, ChartKind.Cloud -> {
                    vals.forEachIndexed { i, v ->
                        val x = xOf(i)
                        val y = yOf(v)
                        val c = when (kind) {
                            ChartKind.Uv -> uvColour(v)
                            ChartKind.Cloud -> Color(0.62f, 0.66f, 0.74f)
                            else -> RAIN
                        }
                        val bw = col * 0.5f
                        val bh = (plotTop + plotH - y).coerceAtLeast(if (v > 0.0) 2f * d else 0f)
                        roundedTop(x - bw / 2f, plotTop + plotH - bh, bw, bh, 5f * d, c, 0.85f)
                        val lab = when (kind) {
                            ChartKind.Precip -> if (hours[i].precip >= 0.05) String.format(Locale.ROOT, "%.1f", v) else ""
                            ChartKind.Uv -> whole(v)
                            else -> Units.percent(v)
                        }
                        textC(m, lab, x, plotTop + plotH - bh - labelH, 10.5f, true, ink, 0.9f)
                    }
                    // The chance of rain as a line over the bars, on its own 0-100 scale.
                    if (kind == ChartKind.Precip) {
                        val pts = second.mapIndexedNotNull { i, p -> p?.let { Offset(xOf(i), (plotTop + plotH - it / 100.0 * plotH).toFloat()) } }
                        drawPath(smoothPath(pts), acc, alpha = 0.9f, style = Stroke(2f * d))
                        second.forEachIndexed { i, p -> if (p != null && p >= 10.0) textC(m, Units.percent(p), xOf(i), bottom + 22f * d, 10f, false, acc) }
                    }
                }
                else -> {
                    // The second line (feels like, gusts) thin and dashed underneath.
                    val pts2 = second.mapIndexedNotNull { i, v -> v?.let { Offset(xOf(i), yOf(it)) } }
                    if (pts2.size > 1) {
                        drawPath(smoothPath(pts2), if (kind == ChartKind.Wind) GUST else ink, alpha = 0.45f, style = Stroke(1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * d, 4f * d))))
                    }
                    val pts = vals.mapIndexed { i, v -> Offset(xOf(i), yOf(v)) }
                    // A soft fill under the main line.
                    val fill = smoothPath(pts).apply {
                        lineTo(pts.last().x, plotTop + plotH)
                        lineTo(pts[0].x, plotTop + plotH)
                        close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(acc.copy(alpha = 0.28f), acc.copy(alpha = 0f)), plotTop, plotTop + plotH))
                    drawPath(smoothPath(pts), acc, style = Stroke(2.5f * d))
                    pts.forEachIndexed { i, p ->
                        drawCircle(acc, 3f * d, p)
                        val lab = when (kind) {
                            ChartKind.Temp -> Units.temp(u, hours[i].temp)
                            ChartKind.Humidity -> Units.percent(vals[i])
                            ChartKind.Pressure -> Units.pressureNumber(u, vals[i])
                            else -> whole(vals[i])
                        }
                        textC(m, lab, p.x, p.y - labelH - 2f * d, 11f, true, ink, 0.95f)
                        // The wind's direction as a small arrow under the line (pointing where it blows to).
                        if (kind == ChartKind.Wind) hours[i].windDir?.let { dir -> arrow(p.x, bottom - 10f * d, 6f * d, dir, ink) }
                    }
                }
            }
            // A short note of the unit, under the chance of rain (beside it, it ran into the first one).
            val unit = when (kind) {
                ChartKind.Temp -> if (u.temp == "f") "°F" else "°C"
                ChartKind.Precip -> Units.precipUnit(u)
                ChartKind.Wind -> Units.windUnit(u)
                ChartKind.Pressure -> Units.pressureUnit(u)
                ChartKind.Humidity, ChartKind.Cloud -> "%"
                ChartKind.Uv -> ""
            }
            if (unit.isNotEmpty()) {
                val l = m.measure(unit, TextStyle(fontSize = (10f * minOf(fontScale, 1.1f) / fontScale).sp, color = ink.copy(alpha = 0.5f)))
                drawText(l, topLeft = Offset(4f * d, h - 14f * d))
            }
        }
    }

    /** The next two hours' rain: one bar per 15 minutes. */
    @Composable
    fun Nowcast(minutes: List<Minute>, zone: Zone, u: UnitPrefs) {
        val m = rememberTextMeasurer()
        val ink = CtrlColors.Text
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val d = density
            val w = size.width
            val n = minutes.size.coerceAtLeast(1)
            val bottom = size.height - 20f * d
            // Rain rate per hour: light < 2.5 mm/h, moderate < 7.6, heavy above.
            val max = 10.0
            drawRect(ink.copy(alpha = 0.1f), Offset(0f, bottom), Size(w, 1f * d))
            minutes.forEachIndexed { i, mm ->
                val rate = mm.precip * 4.0
                val bw = w / n
                val x = i * bw
                val bh = (minOf(sqrt(rate / max), 1.0).toFloat() * (bottom - 6f * d)).coerceAtLeast(if (mm.precip > 0.0) 3f * d else 0f)
                roundedTop(x + bw * 0.15f, bottom - bh, bw * 0.7f, bh, 5f * d, RAIN, 0.9f)
                if (i % 2 == 0) textC(m, Units.clock(u, zone, mm.time), x + bw / 2f, bottom + 4f * d, 10f, false, ink, 0.6f)
            }
        }
    }

    /** The temperature range bar of a day: its low to high, on the scale of the whole list. */
    @Composable
    fun RangeBar(lo: Double, hi: Double, allLo: Double, allHi: Double, now: Double?, modifier: Modifier) {
        val ink = CtrlColors.Text
        Canvas(modifier.height(8.dp)) {
            val w = size.width
            val h = size.height
            if (w < h * 2f) return@Canvas
            val span = maxOf(allHi - allLo, 1.0)
            val r = h / 2f
            pill(0f, w, ink, 0.1f)
            val x0 = ((lo - allLo) / span * w).toFloat()
            val x1 = maxOf(((hi - allLo) / span * w).toFloat(), x0 + h)
            pillBrush(x0, x1 - x0, Brush.horizontalGradient(listOf(tempColour(lo), tempColour(hi)), x0, x1))
            if (now != null) {
                val x = ((now - allLo) / span * w).toFloat().coerceIn(r, w - r)
                drawCircle(Color.White, r + 1f * density, Offset(x, r))
                drawCircle(Color(0.1f, 0.1f, 0.1f), r - 1.5f * density, Offset(x, r), alpha = 0.8f)
            }
        }
    }

    /** A level bar (AQI, UV, pollen): [frac] filled in [colour]. */
    @Composable
    fun LevelBar(frac: Double, colour: Color, modifier: Modifier = Modifier.fillMaxWidth()) {
        val ink = CtrlColors.Text
        Canvas(modifier.height(6.dp)) {
            pill(0f, size.width, ink, 0.1f)
            pill(0f, maxOf(size.width * frac.coerceIn(0.0, 1.0).toFloat(), size.height), colour)
        }
    }

    /** The sun's path over the day, with where it is now. */
    @Composable
    fun SunArc(rise: Long, set: Long, now: Long) {
        val ink = CtrlColors.Text
        Canvas(Modifier.fillMaxWidth().height(92.dp)) {
            val d = density
            val w = size.width
            val base = size.height - 10f * d
            val x0 = 16f * d
            val x1 = w - 16f * d
            val cx = (x0 + x1) / 2f
            val rx = (x1 - x0) / 2f
            val ry = base - 10f * d
            drawLine(ink.copy(alpha = 0.15f), Offset(4f * d, base), Offset(w - 4f * d, base), 1f * d)
            val oval = Rect(cx - rx, base - ry, cx + rx, base + ry)
            drawArc(ink.copy(alpha = 0.35f), 180f, 180f, false, oval.topLeft, oval.size, style = Stroke(1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * d, 4f * d))))
            val f = if (set > rise) (now - rise).toDouble() / (set - rise) else -1.0
            if (f in 0.0..1.0) {
                val a = PI + f * PI
                val sx = (cx + cos(a) * rx).toFloat()
                val sy = (base + sin(a) * ry).toFloat()
                // The part of the path already travelled.
                drawArc(SUN, 180f, (f * 180.0).toFloat(), false, oval.topLeft, oval.size, alpha = 0.9f, style = Stroke(2.5f * d))
                drawCircle(Brush.radialGradient(listOf(SUN.copy(alpha = 0.5f), SUN.copy(alpha = 0f)), Offset(sx, sy), 18f * d), 18f * d, Offset(sx, sy))
                drawCircle(SUN, 7f * d, Offset(sx, sy))
            }
        }
    }

    /** The moon in its phase, as a small picture. */
    @Composable
    fun Moon(phase: Double, size: Dp) {
        val ink = CtrlColors.Text
        val lit = if (LocalCtrlColors.current.isDark) Color(0.93f, 0.92f, 0.86f) else Sky.MOON_ON_LIGHT
        Canvas(Modifier.size(size)) {
            val r = minOf(this.size.width, this.size.height) / 2f - 1f
            with(Sky) { moon(this@Canvas.size.width / 2f, this@Canvas.size.height / 2f, r, phase, lit, ink, 0.12f) }
        }
    }

    /** A drawn wind arrow (compass needle). */
    @Composable
    fun WindArrow(fromDeg: Double, size: Dp) {
        val ink = CtrlColors.Text
        val acc = CtrlColors.AccentText
        Canvas(Modifier.size(size)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = minOf(cx, cy) - 2f * density
            drawCircle(ink.copy(alpha = 0.18f), r, Offset(cx, cy), style = Stroke(1.5f * density))
            arrow(cx, cy, r * 0.75f, fromDeg, acc)
        }
    }

    /** The air quality index for the next hours (European AQI), bars coloured by band. */
    @Composable
    fun AqiHours(values: List<TimeValue>, zone: Zone, u: UnitPrefs) {
        val m = rememberTextMeasurer()
        val ink = CtrlColors.Text
        Canvas(Modifier.width(28.dp * values.size.coerceAtLeast(1)).height(130.dp)) {
            val d = density
            val bottom = size.height - 20f * d
            val max = maxOf(values.maxOfOrNull { it.value } ?: 0.0, 60.0)
            values.forEachIndexed { i, (t, v) ->
                val x = i * 28f * d
                val bh = (v / max * (bottom - 20f * d)).toFloat().coerceAtLeast(2f * d)
                roundedTop(x + 6f * d, bottom - bh, 16f * d, bh, 4f * d, aqiColour(Units.eaqiLevel(v)), 0.9f)
                val hh = zone.parts(t).hour
                if (hh % 3 == 0) textC(m, Units.hour(u, zone, t), x + 14f * d, bottom + 4f * d, 10f, false, ink, 0.6f)
                if (hh % 6 == 0) textC(m, whole(roundHalfAway(v)), x + 14f * d, bottom - bh - 16f * d, 10f, true, ink, 0.85f)
            }
        }
    }
}
