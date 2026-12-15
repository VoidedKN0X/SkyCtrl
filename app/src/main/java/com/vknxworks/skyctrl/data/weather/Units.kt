package com.vknxworks.skyctrl.data.weather

import java.util.Locale
import kotlin.math.floor

/** Rounds half away from zero, like Rust's `f64::round` (Kotlin's `round` rounds half to even). */
fun roundHalfAway(x: Double): Double = if (x < 0) -floor(-x + 0.5) else floor(x + 0.5)

/** A whole number as text, without "-0". */
fun whole(x: Double): String {
    val r = roundHalfAway(x)
    return if (r == 0.0) "0" else r.toLong().toString()
}

/** The units you picked in Settings. Keys as in SkyCtrl for Linux. */
data class UnitPrefs(
    val temp: String = "c",
    val wind: String = "kmh",
    val precip: String = "mm",
    val pressure: String = "hpa",
    val distance: String = "km",
    /** 24-hour clock (false: 12 hours with AM/PM). */
    val clock24: Boolean = true,
)

/**
 * Units and how values are written in them. Forecasts are kept in °C, km/h, mm, hPa and metres. Words (UV level,
 * compass points, air quality) are returned as indexes; the screens turn them into the phone's language.
 */
object Units {
    val TEMP = listOf("c" to "°C", "f" to "°F")
    val WIND = listOf("kmh" to "km/h", "ms" to "m/s", "mph" to "mph", "kn" to "kn", "bft" to "Bft")
    val PRECIP = listOf("mm" to "mm", "in" to "in")
    val PRESSURE = listOf("hpa" to "hPa", "inhg" to "inHg", "mmhg" to "mmHg")
    val DISTANCE = listOf("km" to "km", "mi" to "mi")

    private fun fmt(pattern: String, v: Double) = String.format(Locale.ROOT, pattern, v)

    fun tempValue(u: UnitPrefs, c: Double): Double = if (u.temp == "f") c * 9.0 / 5.0 + 32.0 else c

    /** "9°" (the unit is in Settings; weather apps leave it out). */
    fun temp(u: UnitPrefs, c: Double): String = whole(tempValue(u, c)) + "°"

    fun windUnit(u: UnitPrefs): String = WIND.firstOrNull { it.first == u.wind }?.second ?: "km/h"

    fun beaufort(kmh: Double): Int {
        val limits = doubleArrayOf(1.0, 6.0, 12.0, 20.0, 29.0, 39.0, 50.0, 62.0, 75.0, 89.0, 103.0, 118.0)
        val i = limits.indexOfFirst { kmh < it }
        return if (i < 0) 12 else i
    }

    fun windValue(u: UnitPrefs, kmh: Double): Double = when (u.wind) {
        "ms" -> kmh / 3.6
        "mph" -> kmh / 1.609344
        "kn" -> kmh / 1.852
        "bft" -> beaufort(kmh).toDouble()
        else -> kmh
    }

    /** "21 km/h". */
    fun wind(u: UnitPrefs, kmh: Double): String = "${whole(windValue(u, kmh))} ${windUnit(u)}"

    fun precipUnit(u: UnitPrefs): String = if (u.precip == "in") "in" else "mm"

    fun precipValue(u: UnitPrefs, mm: Double): Double = if (u.precip == "in") mm / 25.4 else mm

    /** "1.2 mm", "0.05 in". */
    fun precip(u: UnitPrefs, mm: Double): String = when {
        u.precip == "in" -> fmt("%.2f in", mm / 25.4)
        mm >= 10.0 -> fmt("%.0f mm", mm)
        else -> fmt("%.1f mm", mm)
    }

    fun pressureUnit(u: UnitPrefs): String = when (u.pressure) {
        "inhg" -> "inHg"
        "mmhg" -> "mmHg"
        else -> "hPa"
    }

    /** The number alone, for the chart. */
    fun pressureNumber(u: UnitPrefs, hpa: Double): String = when (u.pressure) {
        "inhg" -> fmt("%.2f", hpa * 0.02953)
        "mmhg" -> fmt("%.0f", hpa * 0.750062)
        else -> fmt("%.0f", hpa)
    }

    fun pressure(u: UnitPrefs, hpa: Double): String = pressureNumber(u, hpa) + " " + pressureUnit(u)

    fun distance(u: UnitPrefs, m: Double): String {
        val (v, unit) = if (u.distance == "mi") m / 1609.344 to "mi" else m / 1000.0 to "km"
        return if (v >= 10.0) fmt("%.0f $unit", v) else fmt("%.1f $unit", v)
    }

    fun percent(v: Double): String = whole(v) + "%"

    /** The compass point for a direction: 0 N, 1 NE, 2 E, 3 SE, 4 S, 5 SW, 6 W, 7 NW. */
    fun compassIndex(deg: Double): Int = ((((deg % 360.0) + 360.0) % 360.0 + 22.5) / 45.0).toInt() % 8

    /** The UV index in words (WHO): 0 low, 1 moderate, 2 high, 3 very high, 4 extreme. */
    fun uvLevel(uv: Double): Int {
        val r = roundHalfAway(uv).toLong()
        return when {
            r <= 2 -> 0
            r <= 5 -> 1
            r <= 7 -> 2
            r <= 10 -> 3
            else -> 4
        }
    }

    /** The European AQI band (0 good … 5 extremely poor). */
    fun eaqiLevel(v: Double): Int = when {
        v <= 20.0 -> 0
        v <= 40.0 -> 1
        v <= 60.0 -> 2
        v <= 80.0 -> 3
        v <= 100.0 -> 4
        else -> 5
    }

    /** The US AQI band (0 good … 5 hazardous). */
    fun usaqiLevel(v: Double): Int = when {
        v <= 50.0 -> 0
        v <= 100.0 -> 1
        v <= 150.0 -> 2
        v <= 200.0 -> 3
        v <= 300.0 -> 4
        else -> 5
    }

    /** Pollen in grains/m³ (rough thresholds used by European pollen services): 0 none … 4 very high. */
    fun pollenLevel(kind: String, v: Double): Int {
        val (low, mid, high) = when (kind) {
            "grass" -> Triple(5.0, 30.0, 80.0)
            "birch", "alder", "olive" -> Triple(10.0, 50.0, 200.0)
            else -> Triple(5.0, 20.0, 50.0)
        }
        return when {
            v < 1.0 -> 0
            v < low -> 1
            v < mid -> 2
            v < high -> 3
            else -> 4
        }
    }

    /** "14:05" or "2:05 PM". */
    fun clock(u: UnitPrefs, z: Zone, t: Long): String {
        val p = z.parts(t)
        return if (u.clock24) "%02d:%02d".format(Locale.ROOT, p.hour, p.minute)
        else "${if (p.hour % 12 == 0) 12 else p.hour % 12}:${"%02d".format(Locale.ROOT, p.minute)} ${if (p.hour < 12) "AM" else "PM"}"
    }

    /** "14" or "2 PM", for the hourly strip. */
    fun hour(u: UnitPrefs, z: Zone, t: Long): String {
        val h = z.parts(t).hour
        return if (u.clock24) "%02d".format(Locale.ROOT, h) else "${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "AM" else "PM"}"
    }
}
