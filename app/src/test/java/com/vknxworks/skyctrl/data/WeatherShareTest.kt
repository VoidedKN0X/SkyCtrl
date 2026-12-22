package com.vknxworks.skyctrl.data.share

import com.vknxworks.skyctrl.data.weather.Air
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Current
import com.vknxworks.skyctrl.data.weather.Day
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Hour
import com.vknxworks.skyctrl.data.weather.Zone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.zip.GZIPInputStream

/** What SkyCtrl hands to other apps is what Gadgetbridge's GenericWeatherReceiver reads (WeatherSpec, v2026-12). */
class WeatherShareTest {
    private val zone = Zone.of("Europe/Brussels")
    private val midnight = zone.make(2026, 12, 14, 0, 0)!!
    private val now = midnight + 13 * 3600 + 600
    private val fc = Forecast(
        source = "met", fetched = now - 60, tz = "Europe/Brussels", utcOffset = 3600, lat = 51.05, lon = 3.72,
        current = Current(time = now, temp = 4.4, feels = -1.2, humidity = 81.6, wind = 20.26, windDir = 225.0, pressure = 1003.44, cond = Cond.HeavyRain, day = true),
        hourly = (0 until 96).map { Hour(time = midnight + it * 3600L, temp = it.toDouble() / 10, cond = Cond.Cloudy) },
        daily = (0 until 5).map { Day(time = midnight + it * 86400L, max = 5.0 + it, min = -it.toDouble(), cond = Cond.LightSnow, precipProb = 40.0 + it) },
        air = Air(euAqi = 30.0, usAqi = 42.0, co = 230.0, no2 = 12.34),
    )
    private val o = WeatherShare.weather("Ghent", here = false, fc = fc, zone = zone, now = now) { "words for $it" }
    private fun JsonObject.i(k: String) = getValue(k).jsonPrimitive.int
    private fun JsonObject.d(k: String) = getValue(k).jsonPrimitive.double

    @Test fun now() {
        assertEquals("Ghent", o.getValue("location").jsonPrimitive.content)
        assertEquals((now - 60).toInt(), o.i("timestamp"))
        assertEquals(278, o.i("currentTemp")) // 4.4 °C = 277.55 K
        assertEquals(272, o.i("feelsLikeTemp"))
        assertEquals(500, o.i("currentConditionCode"))
        assertEquals("words for HeavyRain", o.getValue("currentCondition").jsonPrimitive.content)
        assertEquals(278, o.i("todayMaxTemp"))
        assertEquals(273, o.i("todayMinTemp"))
        assertEquals(82, o.i("currentHumidity"))
        assertEquals(20.3, o.d("windSpeed"), 1e-9)
        assertEquals(1003.4, o.d("pressure"), 1e-9)
        assertEquals(40, o.i("precipProbability"))
    }

    @Test fun sunMoonAndAir() {
        // Ghent on 14 December: up about 8:38, down about 16:36.
        assertEquals((midnight + 8 * 3600 + 38 * 60).toDouble(), o.d("sunRise"), 400.0)
        assertEquals((midnight + 16 * 3600 + 36 * 60).toDouble(), o.d("sunSet"), 400.0)
        assertTrue(o.i("moonPhase") in 0..359)
        val air = o.getValue("airQuality").jsonObject
        assertEquals(0.23, air.d("co"), 1e-9) // mg/m³
        assertEquals(12.3, air.d("no2"), 1e-9)
        assertEquals(42, air.i("aqi"))
    }

    @Test fun daysStartTomorrowAndHoursNow() {
        val days = o.getValue("forecasts").jsonArray
        assertEquals(4, days.size)
        assertEquals(279, days[0].jsonObject.i("maxTemp"))
        assertEquals(600, days[0].jsonObject.i("conditionCode"))
        val hours = o.getValue("hourly").jsonArray
        assertEquals(72, hours.size)
        assertEquals((midnight + 13 * 3600).toInt(), hours[0].jsonObject.i("timestamp"))
    }

    @Test fun coordinatesAndUnknownValuesStayOut() {
        assertFalse("latitude" in o)
        assertFalse("longitude" in o)
        assertFalse("uvIndex" in o)
        assertFalse("visibility" in o)
    }

    /** Gadgetbridge only takes whole numbers where it reads an Integer: a "278.0" there would be dropped. */
    @Test fun wholeNumbersAreWritten() {
        for (k in listOf("timestamp", "currentConditionCode", "sunRise", "sunSet", "moonPhase", "isCurrentLocation")) {
            assertTrue(k, o.getValue(k).jsonPrimitive.content.matches(Regex("\\d+")))
        }
    }

    @Test fun packed() {
        val text = GZIPInputStream(WeatherShare.gzip("[$o]").inputStream()).readBytes().toString(Charsets.UTF_8)
        assertEquals(o, Json.parseToJsonElement(text).jsonArray.single())
        assertTrue(o.toString().length < 60_000) // far below what a message between apps can hold
    }

    @Test fun everyConditionHasACodeReceiversKnow() {
        val known = setOf(800, 801, 802, 803, 804, 500, 600, 771, 741, 721, 751, 611, 616, 511, 210, 211)
        assertTrue(Cond.entries.all { WeatherShare.code(it) in known })
    }
}
