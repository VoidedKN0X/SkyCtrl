package com.vknxworks.skyctrl.data.weather

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos

import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Sun and moon, worked out on the phone (the formulas of Vladimir Agafonkin's SunCalc, after Jean Meeus's
 * "Astronomical Algorithms"): sunrise and sunset, moonrise and moonset, and the moon's phase. Accurate to a minute
 * or two, which is plenty, and works offline for any source. The port of SkyCtrl-Linux's astro.rs.
 */
object Astro {
    private const val RAD = PI / 180.0
    private const val DAY = 86400.0
    private const val J1970 = 2440588.0
    private const val J2000 = 2451545.0
    private const val E = RAD * 23.4397
    private const val J0 = 0.0009

    private fun toJulian(t: Double) = t / DAY - 0.5 + J1970
    private fun fromJulian(j: Double) = (j + 0.5 - J1970) * DAY
    private fun toDays(t: Double) = toJulian(t) - J2000
    private fun rightAscension(l: Double, b: Double) = atan2(sin(l) * cos(E) - tan(b) * sin(E), cos(l))
    private fun declination(l: Double, b: Double) = asin(sin(b) * cos(E) + cos(b) * sin(E) * sin(l))
    private fun altitude(h: Double, phi: Double, dec: Double) = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h))
    private fun siderealTime(d: Double, lw: Double) = RAD * (280.16 + 360.9856235 * d) - lw
    private fun astroRefraction(h0: Double): Double {
        val h = h0.coerceAtLeast(0.0)
        return 0.0002967 / tan(h + 0.00312536 / (h + 0.08901179))
    }
    private fun solarMeanAnomaly(d: Double) = RAD * (357.5291 + 0.98560028 * d)
    private fun eclipticLongitude(m: Double): Double {
        val c = RAD * (1.9148 * sin(m) + 0.02 * sin(2.0 * m) + 0.0003 * sin(3.0 * m))
        return m + c + RAD * 102.9372 + PI
    }
    private fun sunCoords(d: Double): Pair<Double, Double> {
        val l = eclipticLongitude(solarMeanAnomaly(d))
        return declination(l, 0.0) to rightAscension(l, 0.0)
    }
    private fun julianCycle(d: Double, lw: Double) = roundHalfAway(d - J0 - lw / (2.0 * PI))
    private fun approxTransit(ht: Double, lw: Double, n: Double) = J0 + (ht + lw) / (2.0 * PI) + n
    private fun solarTransitJ(ds: Double, m: Double, l: Double) = J2000 + ds + 0.0053 * sin(m) - 0.0069 * sin(2.0 * l)
    private fun hourAngle(h: Double, phi: Double, d: Double) = acos((sin(h) - sin(phi) * sin(d)) / (cos(phi) * cos(d)))

    /** What the sun does on a day: rise and set, or always up / always down. */
    sealed interface SunDay {
        data class RiseSet(val rise: Long, val set: Long, val noon: Long) : SunDay
        data object AlwaysUp : SunDay
        data object AlwaysDown : SunDay
    }

    /** Sunrise and sunset for the day holding [noonHint] (pass local noon). */
    fun sun(noonHint: Long, lat: Double, lon: Double): SunDay {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(noonHint.toDouble())
        val n = julianCycle(d, lw)
        val ds = approxTransit(0.0, lw, n)
        val m = solarMeanAnomaly(ds)
        val l = eclipticLongitude(m)
        val dec = declination(l, 0.0)
        val jnoon = solarTransitJ(ds, m, l)
        val h0 = -0.833 * RAD
        val w = hourAngle(h0, phi, dec)
        if (w.isNaN()) {
            // The sun's height at noon says which.
            val noonAlt = altitude(0.0, phi, dec)
            return if (noonAlt > 0.0) SunDay.AlwaysUp else SunDay.AlwaysDown
        }
        val a = approxTransit(w, lw, n)
        val jset = solarTransitJ(a, m, l)
        val jrise = jnoon - (jset - jnoon)
        return SunDay.RiseSet(fromJulian(jrise).toLong(), fromJulian(jset).toLong(), fromJulian(jnoon).toLong())
    }

    /** The sun's height above the horizon, in degrees. */
    fun sunAltitude(t: Long, lat: Double, lon: Double): Double {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(t.toDouble())
        val (dec, ra) = sunCoords(d)
        val h = siderealTime(d, lw) - ra
        return altitude(h, phi, dec) / RAD
    }

    private data class MoonCoords(val ra: Double, val dec: Double, val dist: Double)

    private fun moonCoords(d: Double): MoonCoords {
        val l = RAD * (218.316 + 13.176396 * d)
        val m = RAD * (134.963 + 13.064993 * d)
        val f = RAD * (93.272 + 13.229350 * d)
        val lon = l + RAD * 6.289 * sin(m)
        val lat = RAD * 5.128 * sin(f)
        val dist = 385001.0 - 20905.0 * cos(m)
        return MoonCoords(rightAscension(lon, lat), declination(lon, lat), dist)
    }

    private fun moonAltitude(t: Double, lat: Double, lon: Double): Double {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(t)
        val c = moonCoords(d)
        val h = siderealTime(d, lw) - c.ra
        val alt = altitude(h, phi, c.dec)
        return alt + astroRefraction(alt)
    }

    /** Moonrise and moonset in the 24 hours from [midnight] (either can be missing that day). */
    fun moonTimes(midnight: Long, lat: Double, lon: Double): Pair<Long?, Long?> {
        val t0 = midnight.toDouble()
        val hc = 0.133 * RAD
        fun at(hours: Double) = moonAltitude(t0 + hours * 3600.0, lat, lon) - hc
        var h0 = at(0.0)
        var rise: Double? = null
        var set: Double? = null
        var i = 1.0
        while (i <= 24.0) {
            val h1 = at(i)
            val h2 = at(i + 1.0)
            val a = (h0 + h2) / 2.0 - h1
            val b = (h2 - h0) / 2.0
            val xe = -b / (2.0 * a)
            val ye = (a * xe + b) * xe + h1
            val d = b * b - 4.0 * a * h1
            var roots = 0
            var x1 = 0.0
            var x2 = 0.0
            if (d >= 0.0) {
                val dx = sqrt(d) / (abs(a) * 2.0)
                x1 = xe - dx
                x2 = xe + dx
                if (abs(x1) <= 1.0) roots++
                if (abs(x2) <= 1.0) roots++
                if (x1 < -1.0) x1 = x2
            }
            if (roots == 1) {
                if (h0 < 0.0) {
                    if (rise == null) rise = i + x1
                } else {
                    if (set == null) set = i + x1
                }
            } else if (roots == 2) {
                if (rise == null) rise = i + if (ye < 0.0) x2 else x1
                if (set == null) set = i + if (ye < 0.0) x1 else x2
            }
            if (rise != null && set != null) break
            h0 = h2
            i += 2.0
        }
        return rise?.let { (t0 + it * 3600.0).toLong() } to set?.let { (t0 + it * 3600.0).toLong() }
    }

    /** The moon at [t]: (illuminated fraction 0-1, phase 0-1 where 0 is new, 0.5 full, waxing below 0.5). */
    fun moonPhase(t: Long): Pair<Double, Double> {
        val d = toDays(t.toDouble())
        val (sDec, sRa) = sunCoords(d)
        val m = moonCoords(d)
        val sdist = 149_598_000.0
        val phi = acos(sin(sDec) * sin(m.dec) + cos(sDec) * cos(m.dec) * cos(sRa - m.ra))
        val inc = atan2(sdist * sin(phi), m.dist - sdist * cos(phi))
        val angle = atan2(cos(sDec) * sin(sRa - m.ra), sin(sDec) * cos(m.dec) - cos(sDec) * sin(m.dec) * cos(sRa - m.ra))
        val fraction = (1.0 + cos(inc)) / 2.0
        val phase = 0.5 + 0.5 * inc * (if (angle < 0.0) -1.0 else 1.0) / PI
        return fraction to phase
    }

    /** The phase in words, as an index: 0 new, 1 waxing crescent, 2 first quarter, 3 waxing gibbous, 4 full, 5 waning gibbous, 6 last quarter, 7 waning crescent. */
    fun phaseIndex(phase: Double): Int = when {
        phase < 0.03 || phase >= 0.97 -> 0
        phase < 0.22 -> 1
        phase < 0.28 -> 2
        phase < 0.47 -> 3
        phase < 0.53 -> 4
        phase < 0.72 -> 5
        phase < 0.78 -> 6
        else -> 7
    }
}
