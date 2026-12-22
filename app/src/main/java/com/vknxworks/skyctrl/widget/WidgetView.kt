package com.vknxworks.skyctrl.widget

import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Forecast

/** One hour of the widget's row. */
data class WidgetHour(val time: Long, val temp: Double, val cond: Cond, val day: Boolean)

/** The numbers a widget shows, picked from the kept forecast for the moment it is drawn. */
data class WidgetWeather(
    val temp: Double,
    val cond: Cond,
    val day: Boolean,
    val max: Double?,
    val min: Double?,
    val hours: List<WidgetHour>,
    /** Fetched longer ago than [OLD_SECS]: the widget then says from when it is. */
    val old: Boolean,
) {
    companion object {
        const val OLD_SECS = 3 * 3600L
        /** The measured "now" is right for this long; after that the forecast for the hour is the better guess. */
        const val CURRENT_SECS = 3600L
        const val HOURS = 5

        /** Null when [fc] has nothing to say about [now] any more (a forecast from weeks ago). */
        fun of(fc: Forecast, now: Long): WidgetWeather? {
            val hours = fc.hoursFrom(now)
            val age = now - fc.fetched
            val h = hours.firstOrNull()?.takeIf { it.time <= now }
            val fresh = age < CURRENT_SECS
            if (!fresh && h == null) return null
            val today = fc.today(now)
            return WidgetWeather(
                temp = if (fresh) fc.current.temp else h!!.temp,
                cond = if (fresh) fc.current.cond else h!!.cond,
                day = if (fresh) fc.current.day else h!!.day,
                max = today?.max,
                min = today?.min,
                hours = hours.filter { it.time > now }.take(HOURS).map { WidgetHour(it.time, it.temp, it.cond, it.day) },
                old = age >= OLD_SECS,
            )
        }
    }
}
