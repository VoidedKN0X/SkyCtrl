package com.vknxworks.skyctrl.widget

import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Current
import com.vknxworks.skyctrl.data.weather.Day
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Hour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetViewTest {
    private val t0 = 1_797_202_800L // a whole hour
    private val fc = Forecast(
        fetched = t0 + 120, current = Current(temp = 11.0, cond = Cond.Rain, day = true),
        hourly = (0 until 24).map { Hour(time = t0 + it * 3600L, temp = it.toDouble(), cond = Cond.Cloudy, day = it < 6) },
        daily = listOf(Day(time = t0, max = 14.0, min = 3.0)),
    )

    @Test fun freshShowsWhatWasMeasured() {
        val w = WidgetWeather.of(fc, t0 + 600)!!
        assertEquals(11.0, w.temp, 0.0)
        assertEquals(Cond.Rain, w.cond)
        assertEquals(14.0, w.max!!, 0.0)
        assertFalse(w.old)
        assertEquals(listOf(1.0, 2.0, 3.0, 4.0, 5.0), w.hours.map { it.temp })
    }

    @Test fun laterShowsTheForecastOfThatHourAndSaysItIsOld() {
        val w = WidgetWeather.of(fc, t0 + 7 * 3600 + 60)!!
        assertEquals(7.0, w.temp, 0.0)
        assertEquals(Cond.Cloudy, w.cond)
        assertFalse(w.day)
        assertTrue(w.old)
    }

    @Test fun nothingLeftToSay() = assertNull(WidgetWeather.of(fc, t0 + 5 * 86400))
}
