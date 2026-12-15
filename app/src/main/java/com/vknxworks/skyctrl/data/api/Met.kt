package com.vknxworks.skyctrl.data.api

import com.vknxworks.skyctrl.data.weather.Astro
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Current
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Hour
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.daysFromHours
import kotlinx.serialization.json.JsonElement
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlin.math.pow

/**
 * MET Norway's Locationforecast 2.0 (api.met.no, CC BY 4.0, no key): about 10 days, hourly for the first two and a
 * half, then every 6 hours. Days are put together from those hours in the place's time zone.
 */
object Met {
    fun parseTime(iso: String): Long? = try {
        OffsetDateTime.parse(iso).toEpochSecond()
    } catch (e: DateTimeParseException) {
        null
    }

    suspend fun forecast(lat: Double, lon: Double, tz: String, now: Long): Forecast {
        // MET asks for at most 4 decimals.
        val q = "/weatherapi/locationforecast/2.0/complete?lat=${OpenMeteo.coord(lat)}&lon=${OpenMeteo.coord(lon)}"
        return parse(Http.getJson(Http.url("api.met.no", q)), lat, lon, tz, now)
    }

    fun parse(v: JsonElement, lat: Double, lon: Double, tz: String, now: Long): Forecast {
        val zone = if (tz.isEmpty()) Zone.local() else Zone.of(tz, 0)
        val series = v.at("properties", "timeseries").arr().orEmpty()
        val hourly = mutableListOf<Hour>()
        val all = mutableListOf<Hour>()
        val extremes = mutableListOf<Triple<Long, Double, Double>>()
        for (e in series) {
            val time = e["time"].str()?.let(::parseTime) ?: continue
            val d = e["data"]
            val inst = d.at("instant", "details")
            val temp = inst["air_temperature"].num() ?: continue
            val one = d["next_1_hours"]
            val six = d["next_6_hours"]
            val block = one ?: six
            val symbol = block.at("summary", "symbol_code").str() ?: "cloudy"
            val alt = Astro.sunAltitude(time + if (one != null) 1800 else 3 * 3600, lat, lon)
            val h = Hour(
                time = time,
                temp = temp,
                feels = null,
                precip = block.at("details", "precipitation_amount").num() ?: 0.0,
                precipProb = block.at("details", "probability_of_precipitation").num(),
                cond = Cond.fromMet(symbol),
                day = alt > -0.833,
                wind = (inst["wind_speed"].num() ?: 0.0) * 3.6,
                gust = inst["wind_speed_of_gust"].num()?.let { it * 3.6 },
                windDir = inst["wind_from_direction"].num(),
                humidity = inst["relative_humidity"].num(),
                dewPoint = inst["dew_point_temperature"].num(),
                pressure = inst["air_pressure_at_sea_level"].num(),
                cloud = inst["cloud_area_fraction"].num(),
                visibility = null,
                uv = inst["ultraviolet_index_clear_sky"].num(),
            )
            if (six != null) {
                val mx = six.at("details", "air_temperature_max").num()
                val mn = six.at("details", "air_temperature_min").num()
                if (mx != null && mn != null) extremes += Triple(zone.dayStart(time + 3 * 3600), mx, mn)
            }
            if (one != null) hourly += h
            all += h
        }
        if (hourly.isEmpty()) throw ApiException(Failure.UNEXPECTED)
        // Days: hourly entries while there are any, the 6-hour ones after.
        val lastHourly = hourly.last().time
        val forDays = hourly + all.filter { it.time > lastHourly }
        val daily = daysFromHours(forDays, zone).map { d ->
            var day = d
            for ((t, mx, mn) in extremes) if (t == day.time) day = day.copy(max = maxOf(day.max, mx), min = minOf(day.min, mn))
            day
        }
        val cur = hourly.lastOrNull { it.time <= now } ?: hourly.first()
        val current = Current(
            time = cur.time,
            temp = cur.temp,
            // MET's "apparent_air_temperature" isn't in every answer: work it out.
            feels = feelsLike(cur.temp, cur.wind, cur.humidity),
            humidity = cur.humidity,
            dewPoint = cur.dewPoint,
            pressure = cur.pressure,
            wind = cur.wind,
            windDir = cur.windDir,
            gust = cur.gust,
            cloud = cur.cloud,
            visibility = null,
            uv = cur.uv,
            precip = cur.precip,
            cond = cur.cond,
            day = cur.day,
        )
        return Forecast(
            source = "met",
            fetched = now,
            tz = tz,
            utcOffset = zone.offsetAt(now),
            lat = lat,
            lon = lon,
            elevation = v.at("geometry", "coordinates", 2).num(),
            current = current,
            hourly = hourly.map { it.copy(feels = feelsLike(it.temp, it.wind, it.humidity)) },
            daily = daily,
        )
    }

    /** Apparent temperature: wind chill when cold and windy, heat index when hot and humid (°C, km/h). */
    fun feelsLike(t: Double, windKmh: Double, rh: Double?): Double {
        if (t <= 10.0 && windKmh > 4.8) {
            val v = windKmh.pow(0.16)
            return 13.12 + 0.6215 * t - 11.37 * v + 0.3965 * t * v
        }
        if (rh != null && t >= 27.0) {
            val tf = t * 9.0 / 5.0 + 32.0
            val hi = -42.379 + 2.04901523 * tf + 10.14333127 * rh - 0.22475541 * tf * rh - 0.00683783 * tf * tf - 0.05481717 * rh * rh + 0.00122874 * tf * tf * rh + 0.00085282 * tf * rh * rh - 0.00000199 * tf * tf * rh * rh
            return (hi - 32.0) * 5.0 / 9.0
        }
        return t
    }
}
