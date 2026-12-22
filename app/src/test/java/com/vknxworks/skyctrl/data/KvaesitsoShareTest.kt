package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.share.KvaesitsoShare
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Day
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Hour
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KvaesitsoShareTest {
    private val now = 1_800_000_000L
    private val cert = ByteArray(40) { it.toByte() }
    private val pkg = "de.mm20.launcher2.release"
    private val ok = KvaesitsoShare.approval(pkg, cert)

    private val fc = Forecast(
        source = "met", fetched = now - 600, lat = 12.3456, lon = 65.4321,
        hourly = List(24 * 10) { Hour(time = now - 7200 + it * 3600L, temp = 10.0, wind = 36.0, humidity = 81.6, precip = 0.4, precipProb = 55.0, cond = Cond.Showers, day = it % 2 == 0) },
        daily = listOf(Day(time = now - 40_000, min = 3.0, max = 12.0)),
    )
    private fun cell(row: Array<Any?>, name: String) = row[KvaesitsoShare.COLUMNS.indexOf(name)]

    @Test fun nobodyIsAnsweredUntilSwitchedOn() {
        assertFalse(KvaesitsoShare.allowed(pkg, emptySet()) { _, _ -> true })
        assertFalse(KvaesitsoShare.allowed(null, setOf(ok)) { _, _ -> true })
    }

    @Test fun onlyTheApprovedPackageWithItsCertificate() {
        val signed = { p: String, c: ByteArray -> p == pkg && KvaesitsoShare.approval(pkg, cert).endsWith(c.toHexString()) }
        assertTrue(KvaesitsoShare.allowed(pkg, setOf(ok), signed))
        assertFalse(KvaesitsoShare.allowed("org.example.other", setOf(ok)) { _, _ -> true })
        assertFalse(KvaesitsoShare.allowed("$pkg.evil", setOf(ok)) { _, _ -> true })
        // Same package name, another certificate.
        assertFalse(KvaesitsoShare.allowed(pkg, setOf(KvaesitsoShare.approval(pkg, ByteArray(40))), signed))
        assertFalse(KvaesitsoShare.allowed(pkg, setOf(pkg, "$pkg/", "$pkg/zz")) { _, _ -> true })
    }

    @Test fun aRowPerHourInTheLaunchersUnits() {
        val rows = KvaesitsoShare.rows("Exampletown", fc, now) { "Showers" }
        assertEquals(7 * 24, rows.size)
        val r = rows.first()
        assertEquals(KvaesitsoShare.COLUMNS.size, r.size)
        assertEquals(now * 1000, cell(r, "timestamp"))
        assertEquals((now - 600) * 1000, cell(r, "created_at"))
        assertEquals(283.15, cell(r, "temperature") as Double, 0.001)
        assertEquals(276.15, cell(r, "temperature_min") as Double, 0.001)
        assertEquals(10.0, cell(r, "wind_speed") as Double, 0.001)
        assertEquals(82, cell(r, "humidity"))
        assertEquals(55, cell(r, "rain_probability"))
        assertEquals("Rain", cell(r, "icon"))
        assertEquals("Showers", cell(r, "condition"))
        assertEquals(0, cell(r, "night"))
        assertEquals(1, cell(rows[1], "night"))
        assertNull(cell(r, "pressure"))
        // A later day without its own entry gets no minimum of another day.
        assertNull(cell(rows.last(), "temperature_min"))
    }

    @Test fun noCoordinates() {
        assertFalse(KvaesitsoShare.COLUMNS.any { it == "lat" || it == "lon" })
        val all = KvaesitsoShare.rows("Exampletown", fc, now) { "x" }.flatMap { it.toList() }
        assertFalse(all.any { it == fc.lat || it == fc.lon || it.toString().contains("12.3456") })
    }

    @Test fun theOfferedPlaceIsANameOnly() =
        assertEquals(listOf("id" to "skyctrl", "lat" to null, "lon" to null, "name" to "Exampletown"), KvaesitsoShare.PLACE_COLUMNS.toList().zip(KvaesitsoShare.place("Exampletown")))

    @Test fun anOldForecastGivesNothing() =
        assertArrayEquals(emptyArray<Any>(), KvaesitsoShare.rows("Exampletown", fc, now + 30 * 86_400) { "x" }.toTypedArray())

    /** The names Kvaesitso knows (WeatherIcon in its shared code). */
    @Test fun everyConditionHasAnIconTheLauncherKnows() {
        val known = setOf("Clear", "Overcast", "ExtremeCold", "Haze", "Fog", "Hail", "ExtremeHeat", "PartlyCloudy", "Sleet", "Snow", "Thunder", "Thunderstorm", "Wind", "Rain", "LightRain", "HeavyRain")
        for (c in Cond.entries) assertTrue(c.name, KvaesitsoShare.icon(c) in known)
    }
}
