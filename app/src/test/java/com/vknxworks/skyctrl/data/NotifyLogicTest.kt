package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.notify.NotifyLogic
import com.vknxworks.skyctrl.data.notify.NotifyState
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.weather.Alert
import com.vknxworks.skyctrl.data.weather.Current
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Minute
import com.vknxworks.skyctrl.data.weather.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The background check's decisions (SkyCtrl for Linux's notify.rs). */
class NotifyLogicTest {
    private val z = Zone.of("Europe/Brussels")
    private val now = z.make(2026, 12, 14, 6, 0)!!

    @Test
    fun parseHm() {
        assertEquals(7 to 30, AppSettings.parseHm("07:30"))
        assertEquals(null, AppSettings.parseHm("24:00"))
        assertEquals(null, AppSettings.parseHm("7"))
        assertEquals(null, AppSettings.parseHm("ab:cd"))
    }

    @Test
    fun nextDue() {
        val p = AppSettings(refreshMinutes = 60)
        assertEquals(0L, NotifyLogic.nextDue(p, NotifyState(), now, z))
        assertEquals(1800L, NotifyLogic.nextDue(p, NotifyState(lastCheck = now - 1800), now, z))
        // The morning forecast at 07:00 comes before the next hourly check... not when the check is sooner.
        val d = p.copy(notifyDaily = true, dailyTime = "06:20")
        assertEquals(1200L, NotifyLogic.nextDue(d, NotifyState(lastCheck = now), now, z))
        // Sent today already: tomorrow's.
        assertEquals(3600L, NotifyLogic.nextDue(d, NotifyState(lastCheck = now, lastDaily = "2026-12-14"), now, z))
    }

    @Test
    fun dailyDue() {
        val p = AppSettings(notifyDaily = true, dailyTime = "05:30")
        assertTrue(NotifyLogic.dailyDue(p, NotifyState(), now, z))
        assertFalse(NotifyLogic.dailyDue(p, NotifyState(lastDaily = "2026-12-14"), now, z))
        assertFalse(NotifyLogic.dailyDue(p.copy(dailyTime = "06:30"), NotifyState(), now, z))
        // More than 3 hours late: not any more today.
        assertFalse(NotifyLogic.dailyDue(p.copy(dailyTime = "02:30"), NotifyState(), now, z))
    }

    @Test
    fun rainSoon() {
        val mins = (0 until 8).map { Minute(now + it * 900L, if (it >= 3) 0.5 else 0.0) }
        val r = NotifyLogic.rainSoon(Forecast(minutely = mins), now + 60)!!
        assertEquals(now + 2700, r.start)
        assertEquals(2.5, r.total, 1e-9)
        // Raining now: no "rain soon".
        assertEquals(null, NotifyLogic.rainSoon(Forecast(minutely = mins, current = Current(precip = 0.2)), now))
        assertEquals(null, NotifyLogic.rainSoon(Forecast(minutely = mins.map { it.copy(precip = 0.0) }), now))
        assertEquals(null, NotifyLogic.rainSoon(Forecast(), now))
    }

    @Test
    fun newAlerts() {
        val fc = Forecast(alerts = listOf(Alert(id = "a", level = 2, expires = now + 100), Alert(id = "b", level = 3, expires = now + 100)))
        val (fresh, ids) = NotifyLogic.newAlerts(fc, 3, listOf("x"), now)
        assertEquals(listOf("b"), fresh.map { it.id })
        assertEquals(listOf("b"), ids)
        assertTrue(NotifyLogic.newAlerts(fc, 2, listOf("a", "b"), now).first.isEmpty())
        assertEquals("cba", NotifyLogic.alertKey("a-b_c"))
    }
}
