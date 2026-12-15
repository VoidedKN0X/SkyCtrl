package com.vknxworks.skyctrl.data

import com.vknxworks.skyctrl.data.weather.Air
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Day
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Hour
import com.vknxworks.skyctrl.data.weather.TimeValue
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.daysFromHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** SkyCtrl for Linux's model.rs tests. */
class ModelTest {
    @Test
    fun codes() {
        assertEquals(Cond.Clear, Cond.fromWmo(0))
        assertEquals(Cond.HeavyRain, Cond.fromWmo(65))
        assertEquals(Cond.Hail, Cond.fromWmo(99))
        assertEquals(Cond.Cloudy, Cond.fromWmo(12345))
        assertEquals(Cond.Showers, Cond.fromMet("lightrainshowers_day"))
        assertEquals(Cond.Thunder, Cond.fromMet("heavysnowandthunder"))
        assertEquals(Cond.PartlyCloudy, Cond.fromMet("partlycloudy_night"))
        assertEquals(Cond.Sleet, Cond.fromMet("lightsleetshowers_day"))
        assertEquals(Cond.SnowShowers, Cond.fromMet("heavysnowshowers_day"))
    }

    @Test
    fun daysFromHoursGroupsLocalDays() {
        val z = Zone.of("Europe/Brussels", 0)
        // 14 Dec 2026 00:00 Brussels = 13 Dec 23:00 UTC.
        val start = 1797202800L
        val hours = (0 until 48).map { i ->
            Hour(
                time = start + i * 3600L, temp = (i % 24).toDouble(), precip = if (i == 30) 2.0 else 0.0,
                cond = if (i == 30) Cond.Rain else Cond.Cloudy, day = (i % 24) in 8 until 17, wind = 10.0,
            )
        }
        val days = daysFromHours(hours, z)
        assertEquals(2, days.size)
        assertEquals(start, days[0].time)
        assertEquals(23.0, days[0].max, 0.0)
        assertEquals(2.0, days[1].precip, 0.0)
        // One rainy hour doesn't make a rainy day.
        assertEquals(Cond.Cloudy, days[1].cond)
    }

    @Test
    fun brokenValuesAreDroppedOrClamped() {
        val f = Forecast(
            utcOffset = Long.MAX_VALUE,
            hourly = listOf(Hour(time = Long.MAX_VALUE), Hour(time = 1_800_000_000, temp = 1e300, humidity = -5.0)),
            daily = listOf(Day(time = -1)),
            air = Air(euAqi = 1e300, daily = listOf(TimeValue(Long.MIN_VALUE, 5.0))),
        ).sanitized()
        assertEquals(14L * 3600, f.utcOffset)
        assertEquals(1, f.hourly.size)
        assertEquals(70.0, f.hourly[0].temp, 0.0)
        assertEquals(0.0, f.hourly[0].humidity!!, 0.0)
        assertTrue(f.daily.isEmpty())
        assertEquals(999.0, f.air!!.euAqi!!, 0.0)
        assertTrue(f.air!!.daily.isEmpty())
        // Hours near the end of time don't overflow.
        assertEquals(1, Forecast(hourly = listOf(Hour(time = Long.MAX_VALUE))).hoursFrom(0).size)
        // NaN and infinity become something the screens can show.
        val g = Forecast(hourly = listOf(Hour(time = 1, temp = Double.NaN, uv = Double.POSITIVE_INFINITY))).sanitized()
        assertEquals(0.0, g.hourly[0].temp, 0.0)
        assertEquals(null, g.hourly[0].uv)
    }

    @Test
    fun alertsWorstFirstAndExpiredDropped() {
        val f = Forecast(
            alerts = listOf(
                com.vknxworks.skyctrl.data.weather.Alert(id = "a", level = 2, onset = 10, expires = 1000),
                com.vknxworks.skyctrl.data.weather.Alert(id = "b", level = 4, onset = 20, expires = 1000),
                com.vknxworks.skyctrl.data.weather.Alert(id = "c", level = 3, onset = 5, expires = 50),
                com.vknxworks.skyctrl.data.weather.Alert(id = "d", level = 2, onset = 5, expires = 0),
            ),
        )
        assertEquals(listOf("b", "d", "a"), f.activeAlerts(100).map { it.id })
    }
}
