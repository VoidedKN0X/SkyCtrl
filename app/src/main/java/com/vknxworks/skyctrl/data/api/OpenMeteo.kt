package com.vknxworks.skyctrl.data.api

import com.vknxworks.skyctrl.data.weather.Air
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Current
import com.vknxworks.skyctrl.data.weather.Day
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Hour
import com.vknxworks.skyctrl.data.weather.Minute
import com.vknxworks.skyctrl.data.weather.Pollen
import com.vknxworks.skyctrl.data.weather.TimeValue
import com.vknxworks.skyctrl.data.weather.Zone
import kotlinx.serialization.json.JsonElement
import java.util.Locale

/**
 * Open-Meteo (open-meteo.com, CC BY 4.0, no key): the forecast (best model for the place, 16 days), the next two
 * hours in 15-minute steps, and air quality with pollen (CAMS).
 */
object OpenMeteo {
    private const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,dew_point_2m,visibility,uv_index"
    private const val HOURLY = "temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,is_day,wind_speed_10m,wind_gusts_10m,wind_direction_10m,relative_humidity_2m,dew_point_2m,pressure_msl,cloud_cover,visibility,uv_index"
    private const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,precipitation_hours,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant,uv_index_max"
    private const val AIR = "european_aqi,us_aqi,pm10,pm2_5,nitrogen_dioxide,ozone,sulphur_dioxide,carbon_monoxide,alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen"
    val POLLEN = listOf("alder", "birch", "grass", "mugwort", "olive", "ragweed")

    fun coord(v: Double): String = String.format(Locale.ROOT, "%.4f", v)

    private fun col(v: JsonElement?, block: String, name: String): List<Double?> {
        val a = v[block][name].arr() ?: return emptyList()
        val c = a.map { it.num() }
        // Times (unix seconds) only between 1970 and 2100: anything else is broken data.
        return if (name == "time") c.map { t -> t?.takeIf { it >= 0.0 && it < 4.1e9 } } else c
    }

    private fun List<Double?>.at(i: Int): Double? = getOrNull(i)

    suspend fun forecast(lat: Double, lon: Double, now: Long): Forecast {
        val q = "/v1/forecast?latitude=${coord(lat)}&longitude=${coord(lon)}&current=$CURRENT&minutely_15=precipitation&forecast_minutely_15=8&hourly=$HOURLY&daily=$DAILY&timezone=auto&forecast_days=16&timeformat=unixtime"
        return parseForecast(Http.getJson(Http.url("api.open-meteo.com", q)), lat, lon, now)
    }

    fun parseForecast(v: JsonElement, lat: Double, lon: Double, now: Long): Forecast {
        fun n(name: String) = v["current"][name].num()
        val current = Current(
            time = (n("time") ?: 0.0).toLong(),
            temp = n("temperature_2m") ?: 0.0,
            feels = n("apparent_temperature") ?: n("temperature_2m") ?: 0.0,
            humidity = n("relative_humidity_2m"),
            dewPoint = n("dew_point_2m"),
            pressure = n("pressure_msl"),
            wind = n("wind_speed_10m") ?: 0.0,
            windDir = n("wind_direction_10m"),
            gust = n("wind_gusts_10m"),
            cloud = n("cloud_cover"),
            visibility = n("visibility"),
            uv = n("uv_index"),
            precip = n("precipitation") ?: 0.0,
            cond = Cond.fromWmo((n("weather_code") ?: 3.0).toLong()),
            day = (n("is_day") ?: 1.0) > 0.5,
        )
        val mt = col(v, "minutely_15", "time")
        val mp = col(v, "minutely_15", "precipitation")
        val minutely = mt.mapIndexedNotNull { i, t -> if (t != null && mp.at(i) != null) Minute(t.toLong(), mp.at(i)!!) else null }

        val ht = col(v, "hourly", "time")
        val hcols = HOURLY.split(',').associateWith { col(v, "hourly", it) }
        fun h(name: String, i: Int) = hcols[name]?.at(i)
        val hourly = ht.mapIndexedNotNull { i, t ->
            if (t == null) return@mapIndexedNotNull null
            val temp = h("temperature_2m", i) ?: return@mapIndexedNotNull null
            Hour(
                time = t.toLong(),
                temp = temp,
                feels = h("apparent_temperature", i),
                precip = h("precipitation", i) ?: 0.0,
                precipProb = h("precipitation_probability", i),
                cond = Cond.fromWmo((h("weather_code", i) ?: 3.0).toLong()),
                day = (h("is_day", i) ?: 1.0) > 0.5,
                wind = h("wind_speed_10m", i) ?: 0.0,
                gust = h("wind_gusts_10m", i),
                windDir = h("wind_direction_10m", i),
                humidity = h("relative_humidity_2m", i),
                dewPoint = h("dew_point_2m", i),
                pressure = h("pressure_msl", i),
                cloud = h("cloud_cover", i),
                visibility = h("visibility", i),
                uv = h("uv_index", i),
            )
        }
        val dt = col(v, "daily", "time")
        val dcols = DAILY.split(',').associateWith { col(v, "daily", it) }
        fun d(name: String, i: Int) = dcols[name]?.at(i)
        val daily = dt.mapIndexedNotNull { i, t ->
            if (t == null) return@mapIndexedNotNull null
            val max = d("temperature_2m_max", i) ?: return@mapIndexedNotNull null
            val min = d("temperature_2m_min", i) ?: return@mapIndexedNotNull null
            Day(
                time = t.toLong(),
                cond = Cond.fromWmo((d("weather_code", i) ?: 3.0).toLong()),
                max = max,
                min = min,
                precip = d("precipitation_sum", i) ?: 0.0,
                precipProb = d("precipitation_probability_max", i),
                precipHours = d("precipitation_hours", i),
                wind = d("wind_speed_10m_max", i) ?: 0.0,
                gust = d("wind_gusts_10m_max", i),
                windDir = d("wind_direction_10m_dominant", i),
                uv = d("uv_index_max", i),
            )
        }
        if (hourly.isEmpty()) throw ApiException(Failure.UNEXPECTED)
        return Forecast(
            source = "open-meteo",
            fetched = now,
            tz = v["timezone"].str().orEmpty(),
            utcOffset = v["utc_offset_seconds"].long() ?: 0,
            lat = lat,
            lon = lon,
            elevation = v["elevation"].num(),
            current = current,
            minutely = minutely,
            hourly = hourly,
            daily = daily,
        )
    }

    /** The next two hours from Open-Meteo, to go with MET Norway's forecast (MET's own nowcast only covers the Nordic countries). */
    suspend fun nowcast(lat: Double, lon: Double): List<Minute> {
        val q = "/v1/forecast?latitude=${coord(lat)}&longitude=${coord(lon)}&minutely_15=precipitation&forecast_minutely_15=8&timeformat=unixtime"
        val v = Http.getJson(Http.url("api.open-meteo.com", q))
        val t = v.at("minutely_15", "time").arr().orEmpty()
        val p = v.at("minutely_15", "precipitation").arr().orEmpty()
        return t.zip(p).mapNotNull { (a, b) -> Minute(a.long() ?: return@mapNotNull null, b.num() ?: return@mapNotNull null) }
    }

    /**
     * Air quality and pollen for the next days (CAMS Europe, with CAMS global as a fallback when the European data
     * is missing). Pollen only in Europe.
     */
    suspend fun air(lat: Double, lon: Double, now: Long): Air {
        val base = "/v1/air-quality?latitude=${coord(lat)}&longitude=${coord(lon)}&hourly=$AIR&forecast_days=5&timezone=auto&timeformat=unixtime"
        var a = parseAir(Http.getJson(Http.url("air-quality-api.open-meteo.com", base)), now)
        // CAMS Europe sometimes sends only zeros for a while (an impossible index of 0): then the global model.
        val broken = (a.euAqi ?: 0.0) <= 0.0 && (a.pm25 ?: 0.0) <= 0.0 && (a.pm10 ?: 0.0) <= 0.0
        if (broken) {
            runCatching { parseAir(Http.getJson(Http.url("air-quality-api.open-meteo.com", "$base&domains=cams_global")), now) }.getOrNull()?.let { b ->
                if ((b.euAqi ?: 0.0) > 0.0) a = b.copy(pollen = a.pollen)
            }
        }
        return a
    }

    fun parseAir(v: JsonElement, now: Long): Air {
        val offset = v["utc_offset_seconds"].long() ?: 0
        val zone = Zone.of(v["timezone"].str().orEmpty(), offset)
        val times = col(v, "hourly", "time")
        fun c(name: String) = col(v, "hourly", name)
        val eu = c("european_aqi")
        // The latest hour that has started and has values (the newest hours can be empty).
        val idx = times.indices.reversed().firstOrNull { i -> times[i]?.let { it.toLong() <= now } == true && eu.at(i) != null }
            ?: times.indices.firstOrNull { eu.at(it) != null }
        var a = Air()
        if (idx != null) {
            val pollen = POLLEN.mapNotNull { k ->
                val col = c("${k}_pollen")
                // Pollen is sometimes missing for the latest hours: look a few hours back.
                (idx downTo 0).take(6).firstNotNullOfOrNull { j -> col.at(j) }?.let { Pollen(k, it) }
            }
            a = Air(
                time = (times[idx] ?: 0.0).toLong(),
                euAqi = eu.at(idx),
                usAqi = c("us_aqi").at(idx),
                pm10 = c("pm10").at(idx),
                pm25 = c("pm2_5").at(idx),
                no2 = c("nitrogen_dioxide").at(idx),
                o3 = c("ozone").at(idx),
                so2 = c("sulphur_dioxide").at(idx),
                co = c("carbon_monoxide").at(idx),
                pollen = pollen,
            )
        }
        val hourly = mutableListOf<TimeValue>()
        val daily = mutableListOf<TimeValue>()
        for (i in times.indices) {
            val t = times[i]?.toLong() ?: continue
            val e = eu.at(i) ?: continue
            if (Forecast.satAdd(t, 3600) > now) hourly += TimeValue(t, e)
            val d = zone.dayStart(t)
            val last = daily.lastOrNull()
            if (last != null && last.time == d) daily[daily.size - 1] = last.copy(value = maxOf(last.value, e)) else daily += TimeValue(d, e)
        }
        return a.copy(hourly = hourly, daily = daily.filter { Forecast.satAdd(it.time, 86400) > now })
    }
}
