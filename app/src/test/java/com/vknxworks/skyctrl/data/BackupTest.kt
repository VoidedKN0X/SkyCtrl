package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.places.Places
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.settings.BackupFormatException
import com.vknxworks.skyctrl.data.settings.LockTimeout
import com.vknxworks.skyctrl.data.settings.SettingsBackups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** SkyCtrl for Linux's backup.rs tests, plus Android's privacy rules and Linux-made files. */
class BackupTest {
    private fun rejects(text: String, newer: Boolean = false) {
        try {
            SettingsBackups.parse(text)
            fail("accepted: $text")
        } catch (e: BackupFormatException) {
            assertEquals(newer, e.newer)
        }
    }

    @Test
    fun roundTrip() {
        val d = Places(listOf(
            Place(id = "here", lat = 1.0, lon = 2.0),
            Place(id = "g2800866", name = "Brussels", lat = 50.85, lon = 4.35, tz = "Europe/Brussels", countryCode = "BE", nuts = "BE100", nickname = "Work"),
        ))
        val p = AppSettings(tempUnit = "f", hideScreenshots = true, notifyDaily = true, dailyTime = "06:30")
        val text = SettingsBackups.export(SettingsBackups.from(d, p, false, true, "0.1.0", "2026-12-14T12:00+01:00"))
        // Never where you are.
        assertFalse(text.contains("\"here\""))
        assertTrue(text.contains("\"app\": \"SkyCtrl\""))
        assertTrue(text.contains("\"country_code\": \"BE\""))
        val e = SettingsBackups.parse(text)
        assertEquals(1, e.places.size)
        assertEquals("Work", e.places[0].nickname)
        val q = SettingsBackups.apply(e.settings, AppSettings())
        assertEquals("f", q.tempUnit)
        assertEquals("06:30", q.dailyTime)
        assertTrue(q.notifyDaily)
        assertTrue(q.hideScreenshots)
        assertEquals(false, e.settings.wallpaperColour)
        assertEquals(true, e.settings.reduceTransparency)
        // "Current location" stays when the places are replaced.
        val after = SettingsBackups.applyPlaces(d.copy(places = d.places + Place(id = "g1", name = "Gent")), e)
        assertEquals(listOf("here", "g2800866"), after.places.map { it.id })
    }

    @Test
    fun badFiles() {
        rejects("{\"app\":\"SkyCtrl\",\"format\":2}", newer = true)
        rejects("{\"app\":\"Other\"}")
        rejects("{}")
        rejects("[]")
        rejects("not json")
        rejects("{\"app\":\"SkyCtrl\",\"places\":[{\"id\":\"here\",\"name\":\"x\"}]}")
        rejects("{\"app\":\"SkyCtrl\",\"places\":[{\"id\":\"g1\",\"name\":\"x\",\"lat\":91}]}")
        rejects("{\"app\":\"SkyCtrl\",\"places\":[{\"id\":\"g1\",\"name\":\" \"}]}")
        val many = (1..31).joinToString(",") { "{\"id\":\"g$it\",\"name\":\"P$it\"}" }
        rejects("{\"app\":\"SkyCtrl\",\"places\":[$many]}")
    }

    @Test
    fun linuxFileRestores() {
        // As SkyCtrl for Linux writes it (serde: null for missing values, no Android fields).
        val text = """
            {
              "app": "SkyCtrl", "format": 1, "created": "2026-12-14T12:00:00+01:00", "appVersion": "1.0.1",
              "places": [{"id": "g2797656", "name": "Gent", "region": "Flanders, East Flanders", "admins": ["Flanders", "East Flanders"],
                "country": "Belgium", "country_code": "BE", "lat": 51.05, "lon": 3.71667, "tz": "Europe/Brussels",
                "population": 231493, "nuts": null, "nickname": null}],
              "settings": {"theme": "black", "wallpaperColour": true, "reduceTransparency": false, "source": "met",
                "tempUnit": "c", "windUnit": "bft", "precipUnit": "in", "pressureUnit": "mmhg", "distanceUnit": "mi",
                "clock": "12", "animations": false, "airQuality": true, "alertsShown": false, "refreshMinutes": 720,
                "notifyAlerts": true, "notifyAlertLevel": 3, "notifyDaily": false, "dailyTime": "07:30",
                "notifyCurrent": true, "notifyRain": true, "somethingNew": 1}
            }
        """.trimIndent()
        val e = SettingsBackups.parse(text)
        assertEquals("Gent", e.places[0].name)
        assertEquals("BE", e.places[0].countryCode)
        assertEquals(null, e.places[0].nuts)
        val s = SettingsBackups.apply(e.settings, AppSettings())
        assertEquals("met", s.source)
        assertEquals("bft", s.windUnit)
        assertEquals("12", s.clock)
        assertEquals(720, s.refreshMinutes)
        assertEquals(3, s.notifyAlertLevel)
        assertEquals("black", s.theme)
        assertFalse(s.animations)
    }

    @Test
    fun privacyOnlyGetsStricterAndUnknownValuesAreIgnored() {
        val cur = AppSettings(lockTimeout = LockTimeout.MINUTE_1, hideRecents = true, windUnit = "ms")
        val e = SettingsBackups.parse(
            "{\"app\":\"SkyCtrl\",\"settings\":{\"lockTimeout\":\"RESTART\",\"hideRecents\":false,\"windUnit\":\"furlongs\",\"refreshMinutes\":7,\"notifyAlertLevel\":9,\"dailyTime\":\"25:00\"}}",
        )
        val s = SettingsBackups.apply(e.settings, cur)
        assertEquals(LockTimeout.MINUTE_1, s.lockTimeout)
        assertTrue(s.hideRecents)
        assertEquals("ms", s.windUnit)
        assertEquals(60, s.refreshMinutes)
        assertEquals(2, s.notifyAlertLevel)
        assertEquals("07:00", s.dailyTime)
        val sooner = SettingsBackups.apply(SettingsBackups.parse("{\"app\":\"SkyCtrl\",\"settings\":{\"lockTimeout\":\"IMMEDIATELY\"}}").settings, cur)
        assertEquals(LockTimeout.IMMEDIATELY, sooner.lockTimeout)
    }

    @Test
    fun placesList() {
        var p = Places()
        p = p.add(Place(id = "a", name = "A")).add(Place(id = "b", name = "B")).add(Place(id = "a", name = "A"))
        assertEquals(listOf("a", "b"), p.places.map { it.id })
        p = p.withHere(true)
        assertEquals("here", p.places[0].id)
        // "Current location" stays first.
        assertEquals(p, p.shift("a", -1))
        p = p.shift("b", -1)
        assertEquals(listOf("here", "b", "a"), p.places.map { it.id })
        // Moved less than a kilometre: kept; rounded to about 100 m.
        val moved = p.movedHere(50.84671, 4.35249)!!
        assertEquals(50.847, moved.find("here")!!.lat, 0.0)
        assertEquals(null, moved.movedHere(50.8469, 4.3526))
        p = p.remove("b").withHere(false)
        assertEquals(listOf("a"), p.places.map { it.id })
        assertEquals("a", p.selected)
        assertEquals("Home", p.withNickname("a", "Home").places[0].nickname)
        assertEquals(null, p.withNickname("a", "  ").places[0].nickname)
        assertTrue(Places((1..40).map { Place(id = "g$it", name = "$it") }).normalized().places.size == Places.MAX_PLACES)
    }
}
