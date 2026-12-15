package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.api.ApiException
import com.vknxworks.skyctrl.data.api.Geocode
import com.vknxworks.skyctrl.data.api.Http
import com.vknxworks.skyctrl.data.api.Met
import com.vknxworks.skyctrl.data.api.MeteoAlarm
import com.vknxworks.skyctrl.data.api.OpenMeteo
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.weather.Astro
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.daysFromHours
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The services' answers (synthetic, shaped like the real ones), and hostile versions of them (SkyCtrl for Linux's fuzz tests). */
class ParsersTest {
    private val start = 1797202800L // 14 Dec 2026 00:00 Brussels
    private val now = start + 10 * 3600

    private fun nums(n: Int, f: (Int) -> Any?) = (0 until n).joinToString(",", "[", "]") { f(it)?.toString() ?: "null" }

    private val openMeteo: String by lazy {
        val h = 48
        """
        {"latitude": 51.05, "longitude": 3.72, "timezone": "Europe/Brussels", "utc_offset_seconds": 3600, "elevation": 9.0,
         "current": {"time": $now, "temperature_2m": 4.2, "relative_humidity_2m": 88, "apparent_temperature": 1.1, "is_day": 1,
           "precipitation": 0.0, "weather_code": 3, "cloud_cover": 100, "pressure_msl": 1012.4, "wind_speed_10m": 14.0,
           "wind_direction_10m": 230, "wind_gusts_10m": 31.0, "dew_point_2m": 2.3, "visibility": 18000, "uv_index": 0.4},
         "minutely_15": {"time": ${nums(8) { now + it * 900 }}, "precipitation": ${nums(8) { if (it > 3) 0.3 else 0.0 }}},
         "hourly": {"time": ${nums(h) { start + it * 3600L }}, "temperature_2m": ${nums(h) { 2 + it % 24 * 0.3 }},
           "apparent_temperature": ${nums(h) { it % 24 * 0.3 }}, "precipitation_probability": ${nums(h) { it * 2 }},
           "precipitation": ${nums(h) { if (it == 20) 1.5 else 0.0 }}, "weather_code": ${nums(h) { if (it == 20) 63 else 2 }},
           "is_day": ${nums(h) { if (it % 24 in 8..16) 1 else 0 }}, "wind_speed_10m": ${nums(h) { 10 }}, "wind_gusts_10m": ${nums(h) { 25 }},
           "wind_direction_10m": ${nums(h) { 200 }}, "relative_humidity_2m": ${nums(h) { 80 }}, "dew_point_2m": ${nums(h) { 1 }},
           "pressure_msl": ${nums(h) { 1010 + it * 0.1 }}, "cloud_cover": ${nums(h) { 70 }}, "visibility": ${nums(h) { 20000 }},
           "uv_index": ${nums(h) { if (it % 24 == 12) 1.2 else 0 }}},
         "daily": {"time": ${nums(2) { start + it * 86400L }}, "weather_code": [63, 3], "temperature_2m_max": [8.9, 7.1],
           "temperature_2m_min": [1.9, null], "precipitation_sum": [1.5, 0], "precipitation_probability_max": [80, 10],
           "precipitation_hours": [1, 0], "wind_speed_10m_max": [20, 15], "wind_gusts_10m_max": [40, 30],
           "wind_direction_10m_dominant": [220, 200], "uv_index_max": [1.2, 1.0]}}
        """.trimIndent()
    }

    private val met: String by lazy {
        val entries = (0 until 60).joinToString(",") { i ->
            val t = java.time.Instant.ofEpochSecond(start - 3600 + i * 3600L).toString()
            val one = if (i < 50) """, "next_1_hours": {"summary": {"symbol_code": "${if (i == 12) "rain" else "partlycloudy_day"}"}, "details": {"precipitation_amount": ${if (i == 12) 1.2 else 0.0}, "probability_of_precipitation": 30}}""" else ""
            """{"time": "$t", "data": {"instant": {"details": {"air_temperature": ${3 + i % 24 * 0.2}, "wind_speed": 5.0, "wind_speed_of_gust": 9.0,
               "wind_from_direction": 240, "relative_humidity": 85, "dew_point_temperature": 1.0, "air_pressure_at_sea_level": 1011,
               "cloud_area_fraction": 60, "ultraviolet_index_clear_sky": 0.5}}$one,
               "next_6_hours": {"summary": {"symbol_code": "cloudy"}, "details": {"air_temperature_max": 9.5, "air_temperature_min": 0.5, "precipitation_amount": 0.2}}}}"""
        }
        """{"type": "Feature", "geometry": {"type": "Point", "coordinates": [3.72, 51.05, 9]}, "properties": {"timeseries": [$entries]}}"""
    }

    private val air: String by lazy {
        val h = 72
        """
        {"timezone": "Europe/Brussels", "utc_offset_seconds": 3600,
         "hourly": {"time": ${nums(h) { start + it * 3600L }}, "european_aqi": ${nums(h) { if (it > 60) null else 20 + it % 30 }},
           "us_aqi": ${nums(h) { 40 }}, "pm10": ${nums(h) { 12 }}, "pm2_5": ${nums(h) { 7 }}, "nitrogen_dioxide": ${nums(h) { 15 }},
           "ozone": ${nums(h) { 50 }}, "sulphur_dioxide": ${nums(h) { 1 }}, "carbon_monoxide": ${nums(h) { 200 }},
           "alder_pollen": ${nums(h) { if (it >= 9) null else 3 }}, "birch_pollen": ${nums(h) { 0 }}, "grass_pollen": ${nums(h) { 0.4 }},
           "mugwort_pollen": ${nums(h) { null }}, "olive_pollen": ${nums(h) { 0 }}, "ragweed_pollen": ${nums(h) { 0 }}}}
        """.trimIndent()
    }

    private val geocode = """
        {"results": [{"id": 2797656, "name": "Gent", "latitude": 51.05, "longitude": 3.71667, "elevation": 10, "feature_code": "PPLA2",
          "country_code": "BE", "admin1_id": 3337388, "timezone": "Europe/Brussels", "population": 231493, "country": "België",
          "admin1": "Vlaanderen", "admin2": "Oost-Vlaanderen", "admin3": "Gent"},
          {"id": 1, "name": "Nowhere", "latitude": 1, "longitude": 2}, {"name": "Broken"}]}
    """.trimIndent()

    private val nuts = """{"features": [{"id": "BE"}, {"id": "BE2"}, {"id": "BE234"}, {"id": "BE23"}]}"""

    private fun json(s: String) = Http.json.parseToJsonElement(s)

    @Test
    fun openMeteoForecast() {
        val f = OpenMeteo.parseForecast(json(openMeteo), 51.05, 3.72, now).sanitized()
        assertEquals("open-meteo", f.source)
        assertEquals("Europe/Brussels", f.tz)
        assertEquals(4.2, f.current.temp, 0.0)
        assertEquals(Cond.Cloudy, f.current.cond)
        assertEquals(8, f.minutely.size)
        assertEquals(48, f.hourly.size)
        assertEquals(Cond.Rain, f.hourly[20].cond)
        // A day without its low is left out.
        assertEquals(1, f.daily.size)
        assertEquals(80.0, f.daily[0].precipProb!!, 0.0)
        assertEquals(Cond.Rain, f.daily[0].cond)
        assertEquals(38, f.hoursFrom(now).size)
    }

    @Test
    fun metForecast() {
        val f = Met.parse(json(met), 51.05, 3.72, "Europe/Brussels", now).sanitized()
        assertEquals("met", f.source)
        assertEquals(50, f.hourly.size)
        assertEquals(Cond.PartlyCloudy, f.current.cond)
        assertEquals(18.0, f.current.wind, 1e-9)
        assertEquals(Met.feelsLike(f.current.temp, 18.0, 85.0), f.current.feels, 1e-9)
        assertEquals(9.0, f.elevation!!, 0.0)
        assertEquals(3600L, f.utcOffset)
        // Days from the hours, with the 6-hour extremes.
        assertTrue(f.daily.isNotEmpty())
        assertEquals(start, f.daily[0].time)
        assertEquals(9.5, f.daily[0].max, 0.0)
        assertEquals(0.5, f.daily[0].min, 0.0)
        // MET Norway's "day" from the sun's height.
        assertTrue(f.hourly.first { Zone.of("Europe/Brussels").parts(it.time).hour == 13 }.day)
        assertTrue(!f.hourly.first { Zone.of("Europe/Brussels").parts(it.time).hour == 2 }.day)
    }

    @Test
    fun feelsLike() {
        assertEquals(20.0, Met.feelsLike(20.0, 30.0, 50.0), 0.0)
        assertTrue(Met.feelsLike(0.0, 30.0, 80.0) < -5.0)
        assertTrue(Met.feelsLike(32.0, 5.0, 70.0) > 36.0)
    }

    @Test
    fun airQuality() {
        val a = OpenMeteo.parseAir(json(air), now)
        // The latest hour that has started: 10:00.
        assertEquals(now, a.time)
        assertEquals(30.0, a.euAqi!!, 0.0)
        assertEquals(7.0, a.pm25!!, 0.0)
        // Alder is missing for the latest hours: a few hours back. Mugwort has none at all.
        assertEquals(listOf("alder", "birch", "grass", "olive", "ragweed"), a.pollen.map { it.kind })
        assertEquals(3.0, a.pollen[0].value, 0.0)
        assertEquals(3, a.daily.size)
        assertEquals(43.0, a.daily[0].value, 0.0)
        assertEquals(51, a.hourly.size)
    }

    @Test
    fun placesAndRegions() {
        val ps = Geocode.parseSearch(json(geocode))
        assertEquals(2, ps.size)
        val g = ps[0]
        assertEquals("g2797656", g.id)
        assertEquals("Vlaanderen, Oost-Vlaanderen", g.region)
        assertEquals(listOf("Vlaanderen", "Oost-Vlaanderen", "Gent"), g.admins)
        assertEquals("Oost-Vlaanderen, België", g.subtitleOrNull())
        assertEquals("Gent", g.titleOrNull())
        assertEquals(null, Place(id = "here").titleOrNull())
        assertEquals("BE234", Geocode.parseNuts(json(nuts)))
        assertEquals(null, Geocode.parseNuts(json("{}")))
        assertEquals("Gent%20%C3%A9%26x", Http.enc("Gent é&x"))
    }

    // ---- Hostile answers: fields made null, of the wrong type, huge or very long; never a crash. ----

    private fun hostile(r: Random, old: JsonElement): JsonElement = when (r.nextInt(12)) {
        0 -> JsonNull
        1 -> JsonPrimitive("x".repeat(r.nextInt(1, 5000)))
        2 -> JsonPrimitive(1e308)
        3 -> JsonPrimitive(-1e308)
        4 -> JsonPrimitive(Long.MAX_VALUE)
        5 -> JsonPrimitive(Long.MIN_VALUE)
        6 -> JsonPrimitive(true)
        7 -> JsonArray(emptyList())
        8 -> JsonObject(emptyMap())
        9 -> JsonPrimitive("2026-13-45T99:99:99+99:00")
        10 -> JsonArray(List(r.nextInt(0, 3)) { old })
        else -> JsonPrimitive(-0.0)
    }

    private fun paths(v: JsonElement, cur: List<Any>, out: MutableList<List<Any>>) {
        out += cur
        when (v) {
            is JsonObject -> v.forEach { (k, x) -> paths(x, cur + k, out) }
            is JsonArray -> v.forEachIndexed { i, x -> if (i < 6) paths(x, cur + i, out) }
            else -> {}
        }
    }

    private fun replace(v: JsonElement, path: List<Any>, f: (JsonElement) -> JsonElement): JsonElement {
        if (path.isEmpty()) return f(v)
        val head = path[0]
        return when {
            v is JsonObject && head is String && v.containsKey(head) -> JsonObject(v + (head to replace(v[head]!!, path.drop(1), f)))
            v is JsonArray && head is Int && head < v.size -> JsonArray(v.mapIndexed { i, x -> if (i == head) replace(x, path.drop(1), f) else x })
            else -> v
        }
    }

    private fun mutate(v: JsonElement, r: Random, n: Int): JsonElement {
        val all = mutableListOf<List<Any>>()
        paths(v, emptyList(), all)
        var out = v
        repeat(n) {
            val p = all[r.nextInt(all.size)]
            out = replace(out, p) { hostile(r, it) }
        }
        return out
    }

    private fun exercise(f0: Forecast) {
        val f = f0.sanitized()
        val u = UnitPrefs()
        val z = Zone.of(f.tz, f.utcOffset)
        daysFromHours(f.hourly, z)
        for (h in f.hoursFrom(now).take(60)) {
            Units.temp(u, h.temp); Units.wind(u, h.wind); Units.precip(u, h.precip)
            h.windDir?.let(Units::compassIndex); h.uv?.let(Units::uvLevel); h.pressure?.let { Units.pressure(u, it) }; h.visibility?.let { Units.distance(u, it) }
            Units.hour(u, z, h.time); z.dayStart(h.time); z.parts(h.time)
        }
        for (d in f.daysFrom(now)) {
            Units.temp(u, d.max); z.parts(d.time); Astro.sun(d.time + 43200, f.lat, f.lon); Astro.moonTimes(d.time, f.lat, f.lon)
        }
        f.today(now)
        f.activeAlerts(now)
        Astro.moonPhase(now)
        Http.json.encodeToString(Forecast.serializer(), f)
    }

    private fun survive(block: () -> Unit) {
        try {
            block()
        } catch (e: ApiException) {
            // A clean "the service sent something unexpected" is fine.
        }
    }

    @Test
    fun hostileAnswersNeverCrash() {
        val r = Random(20261215)
        val place = Place(id = "p", name = "Gent", countryCode = "BE", lat = 51.05, lon = 3.72, nuts = "BE234", tz = "Europe/Brussels")
        val fixtures = listOf(openMeteo, met, air, geocode, nuts).map { json(it) }
        val feed = json("""{"warnings": [{"uuid": "w", "alert": {"msgType": "Alert", "info": [{"language": "en", "event": "Wind", "onset": "2026-12-14T10:00:00+01:00", "expires": "2026-12-14T22:00:00+01:00", "parameter": [{"valueName": "awareness_level", "value": "2; yellow"}], "area": [{"areaDesc": "Gent", "geocode": [{"valueName": "NUTS3", "value": "BE234"}], "polygon": ["51,3 52,3 52,4 51,3"]}]}]}}]}""")
        repeat(400) { round ->
            val n = 1 + r.nextInt(6)
            survive { exercise(OpenMeteo.parseForecast(mutate(fixtures[0], r, n), 51.05, 3.72, now)) }
            survive { exercise(Met.parse(mutate(fixtures[1], r, n), 51.05, 3.72, "Europe/Brussels", now)) }
            survive { exercise(Forecast(air = OpenMeteo.parseAir(mutate(fixtures[2], r, n), now))) }
            survive { Geocode.parseSearch(mutate(fixtures[3], r, n)).forEach { it.titleOrNull(); it.subtitleOrNull(); Zone.of(it.tz) } }
            survive { Geocode.parseNuts(mutate(fixtures[4], r, n)) }
            survive { exercise(Forecast(alerts = MeteoAlarm.match(MeteoAlarm.parseFeed(mutate(feed, r, n)), place, "nl", now))) }
            if (round == 0) {
                // Whole answers of the wrong kind.
                for (x in listOf("[]", "null", "1", "\"x\"", "{}")) {
                    survive { OpenMeteo.parseForecast(json(x), 0.0, 0.0, now) }
                    survive { Met.parse(json(x), 0.0, 0.0, "", now) }
                    survive { OpenMeteo.parseAir(json(x), now) }
                    survive { Geocode.parseSearch(json(x)) }
                    survive { MeteoAlarm.parseFeed(json(x)) }
                }
            }
        }
    }
}
