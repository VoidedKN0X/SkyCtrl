package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.api.Http
import com.vknxworks.skyctrl.data.api.MeteoAlarm
import com.vknxworks.skyctrl.data.places.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SkyCtrl for Linux's meteoalarm.rs tests, and a synthetic feed. */
class MeteoAlarmTest {
    private val brussels = Place(name = "Brussels", lat = 50.8467, lon = 4.3525, nuts = "BE100", admins = listOf("Brussels Capital"), countryCode = "BE")

    @Test
    fun matching() {
        val a = MeteoAlarm.Area("Brussel", listOf("NUTS2" to "BE10"), emptyList())
        assertTrue(MeteoAlarm.areaMatches(a, brussels))
        val b = MeteoAlarm.Area("Luik", listOf("NUTS2" to "BE33"), emptyList())
        assertFalse(MeteoAlarm.areaMatches(b, brussels))
        val poly = MeteoAlarm.Area("X", emptyList(), listOf("50.0,4.0 51.0,4.0 51.0,5.0 50.0,5.0 50.0,4.0"))
        assertTrue(MeteoAlarm.areaMatches(poly, brussels))
        // By name when there is no shape or region code.
        val name = MeteoAlarm.Area("Province of Brussels-Capital", emptyList(), emptyList())
        assertTrue(MeteoAlarm.areaMatches(name, brussels))
        assertEquals("belgium", MeteoAlarm.feedFor("be"))
        assertEquals(null, MeteoAlarm.feedFor("US"))
        assertEquals("liege", MeteoAlarm.norm("Province de Liège"))
        assertFalse(MeteoAlarm.inPolygon(50.0, 4.0, "nonsense"))
    }

    private val feed = """
        {"warnings": [
          {"uuid": "w1", "alert": {"identifier": "id1", "msgType": "Alert", "info": [
            {"language": "nl-BE", "event": "Wind", "headline": "Gele waarschuwing", "description": "Veel wind.", "instruction": "",
             "onset": "2026-12-14T10:00:00+01:00", "expires": "2026-12-14T22:00:00+01:00", "senderName": "KMI", "web": "https://www.meteo.be",
             "parameter": [{"valueName": "awareness_level", "value": "2; yellow; Moderate"}],
             "area": [{"areaDesc": "Brussel", "geocode": [{"valueName": "NUTS2", "value": "BE10"}], "polygon": []}]},
            {"language": "en-GB", "event": "Wind", "headline": "Yellow warning", "description": "Windy.", "instruction": "Stay inside.",
             "onset": "2026-12-14T10:00:00+01:00", "expires": "2026-12-14T22:00:00+01:00", "senderName": "RMI", "web": "https://www.meteo.be",
             "parameter": [{"valueName": "awareness_level", "value": "2; yellow; Moderate"}],
             "area": [{"areaDesc": "Brussels", "geocode": [{"valueName": "NUTS2", "value": "BE10"}], "polygon": []}]}
          ]}},
          {"uuid": "w2", "alert": {"identifier": "id2", "msgType": "Update", "info": [
            {"language": "en-GB", "event": "Wind", "onset": "2026-12-14T10:00:00+01:00", "expires": "2026-12-14T22:00:00+01:00",
             "parameter": [{"valueName": "awareness_level", "value": "2; yellow; Moderate"}],
             "area": [{"areaDesc": "Brussels", "geocode": [{"valueName": "NUTS2", "value": "BE10"}]}]}]}},
          {"uuid": "w3", "alert": {"msgType": "Alert", "info": [
            {"language": "en-GB", "event": "Rain", "onset": "2026-12-14T10:00:00+01:00", "expires": "2026-12-15T22:00:00+01:00",
             "parameter": [{"valueName": "awareness_level", "value": "3; orange; Severe"}],
             "area": [{"areaDesc": "Luik", "geocode": [{"valueName": "NUTS2", "value": "BE33"}]}]}]}},
          {"uuid": "w4", "alert": {"msgType": "Cancel", "info": [
            {"language": "en-GB", "event": "Snow", "parameter": [{"valueName": "awareness_level", "value": "4; red; Extreme"}],
             "area": [{"areaDesc": "Brussels", "geocode": [{"valueName": "NUTS2", "value": "BE10"}]}]}]}},
          {"uuid": "w5", "alert": {"msgType": "Alert", "info": [
            {"language": "en-GB", "event": "Fog", "expires": "2026-12-14T22:00:00+01:00",
             "parameter": [{"valueName": "awareness_level", "value": "1; green; Minor"}],
             "area": [{"areaDesc": "Brussels", "geocode": [{"valueName": "NUTS2", "value": "BE10"}]}]}]}}
        ]}
    """.trimIndent()

    @Test
    fun feedIsMatchedInYourLanguage() {
        val w = MeteoAlarm.parseFeed(Http.json.parseToJsonElement(feed))
        val now = 1797240000L // 14 Dec 2026 10:20 Brussels
        val nl = MeteoAlarm.match(w, brussels, "nl", now)
        // The update of the same warning is kept once; Liège's, the cancelled and the green one are left out.
        assertEquals(1, nl.size)
        assertEquals("w1", nl[0].id)
        assertEquals("Veel wind.", nl[0].description)
        assertEquals(2, nl[0].level)
        assertEquals("Brussel", nl[0].area)
        val fr = MeteoAlarm.match(w, brussels, "fr", now)
        assertEquals("Windy.", fr[0].description)
        assertEquals("Stay inside.", fr[0].instruction)
        // Expired ones are left out.
        assertTrue(MeteoAlarm.match(w, brussels, "en", now + 2 * 86400).isEmpty())
    }
}
