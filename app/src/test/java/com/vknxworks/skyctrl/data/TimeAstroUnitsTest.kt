package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.weather.Astro
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.roundHalfAway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** SkyCtrl for Linux's time.rs, astro.rs and units.rs tests. */
class TimeAstroUnitsTest {
    @Test
    fun dayStartAcrossDaylightSaving() {
        val z = Zone.of("Europe/Brussels", 0)
        // 29 March 2026, 12:00 UTC (summer time began at 01:00 UTC): midnight was 23:00 UTC the day before.
        assertEquals(1_774_738_800L, z.dayStart(1_774_785_600))
        // 25 October 2026, 12:00 UTC (back to winter time): midnight was 22:00 UTC the day before.
        assertEquals(1_792_879_200L, z.dayStart(1_792_929_600))
        assertEquals(13, z.parts(1_792_929_600).hour)
        // A day is 23 or 25 hours long then.
        assertEquals(23L * 3600, z.make(2026, 3, 30, 0, 0)!! - z.make(2026, 3, 29, 0, 0)!!)
        assertEquals(25L * 3600, z.make(2026, 10, 26, 0, 0)!! - z.make(2026, 10, 25, 0, 0)!!)
    }

    @Test
    fun brokenZonesFallBack() {
        // An unknown name with an offset: that offset; nonsense times don't throw.
        val z = Zone.of("Not/AZone", 3600)
        assertEquals(1, z.parts(0).hour)
        z.dayStart(Long.MAX_VALUE)
        z.dayStart(Long.MIN_VALUE)
        z.parts(Long.MAX_VALUE)
        assertEquals(null, z.make(2026, 13, 40, 25, 61))
        Zone.of("", 999_999_999)
    }

    @Test
    fun brusselsSun() {
        // 21 June 2026, local noon in Brussels (10:00 UTC): sunrise about 05:30, sunset about 22:00 (CEST).
        when (val s = Astro.sun(1782036000, 50.8467, 4.3525)) {
            is Astro.SunDay.RiseSet -> {
                val riseH = (s.rise % 86400) / 3600.0 + 2.0
                val setH = (s.set % 86400) / 3600.0 + 2.0
                assertTrue("$riseH", riseH in 5.2..5.8)
                assertTrue("$setH", setH in 21.8..22.3)
            }
            else -> fail("$s")
        }
        // Tromsø in December: polar night; in June: midnight sun.
        assertEquals(Astro.SunDay.AlwaysDown, Astro.sun(1797246000, 69.65, 18.96))
        assertEquals(Astro.SunDay.AlwaysUp, Astro.sun(1782036000, 69.65, 18.96))
    }

    @Test
    fun fullMoon() {
        // Full moon on 24 December 2026 around 01:28 UTC.
        val (frac, phase) = Astro.moonPhase(1797998880)
        assertTrue("$frac", frac > 0.98)
        assertTrue("$phase", phase in 0.45..0.55)
        assertEquals(4, Astro.phaseIndex(0.5))
        assertEquals(0, Astro.phaseIndex(0.99))
        // Moonrise and moonset somewhere in a Brussels day, without throwing at the poles.
        val (r, s) = Astro.moonTimes(1797202800, 50.85, 4.35)
        assertTrue(r != null || s != null)
        Astro.moonTimes(1797202800, 89.9, 0.0)
    }

    @Test
    fun scales() {
        assertEquals(0, Units.beaufort(0.5))
        assertEquals(4, Units.beaufort(25.0))
        assertEquals(12, Units.beaufort(130.0))
        assertEquals(5, Units.compassIndex(225.0)) // SW
        assertEquals(0, Units.compassIndex(359.0)) // N
        assertEquals(0, Units.compassIndex(-10.0))
        assertEquals(1, Units.eaqiLevel(35.0))
        assertEquals(2, Units.usaqiLevel(120.0))
        assertEquals(3, Units.pollenLevel("grass", 50.0))
        assertEquals(0, Units.pollenLevel("birch", 0.5))
        assertEquals(1, Units.uvLevel(4.4))
        assertEquals(2, Units.uvLevel(5.5))
    }

    @Test
    fun writing() {
        val u = UnitPrefs()
        assertEquals("0°", Units.temp(u, -0.3))
        assertEquals("-1°", Units.temp(u, -0.5))
        assertEquals("48°", Units.temp(u.copy(temp = "f"), 9.0))
        assertEquals("21 km/h", Units.wind(u, 21.2))
        assertEquals("6 m/s", Units.wind(u.copy(wind = "ms"), 21.6))
        assertEquals("4 Bft", Units.wind(u.copy(wind = "bft"), 25.0))
        assertEquals("1.2 mm", Units.precip(u, 1.23))
        assertEquals("12 mm", Units.precip(u, 12.3))
        assertEquals("0.05 in", Units.precip(u.copy(precip = "in"), 1.27))
        assertEquals("1013 hPa", Units.pressure(u, 1013.2))
        assertEquals("29.92 inHg", Units.pressure(u.copy(pressure = "inhg"), 1013.25))
        assertEquals("760 mmHg", Units.pressure(u.copy(pressure = "mmhg"), 1013.25))
        assertEquals("9.5 km", Units.distance(u, 9500.0))
        assertEquals("24 km", Units.distance(u, 24140.0))
        assertEquals("15 mi", Units.distance(u.copy(distance = "mi"), 24140.0))
        assertEquals("45%", Units.percent(44.5))
        assertEquals(3.0, roundHalfAway(2.5), 0.0)
        val z = Zone.of("Europe/Brussels")
        assertEquals("14:05", Units.clock(u, z, 1797253500))
        assertEquals("2:05 PM", Units.clock(u.copy(clock24 = false), z, 1797253500))
        assertEquals("12 AM", Units.hour(u.copy(clock24 = false), z, 1797202800))
    }
}
