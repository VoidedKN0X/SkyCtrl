package com.vknxworks.skyctrl.data.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One forecast, whatever the source: what's happening now, the next two hours in 15-minute steps (when the source
 * has them), every hour, every day, air quality and pollen, and weather alerts. Everything is kept in metric units
 * (°C, km/h, mm, hPa, m) and Unix seconds; [Units] converts for display. Saved as JSON (sealed) so the last forecast
 * shows offline. The port of SkyCtrl-Linux's model.rs.
 */
@Serializable
enum class Cond {
    Clear, MostlyClear, PartlyCloudy, Cloudy, Fog, Drizzle, FreezingDrizzle, LightRain, Rain, HeavyRain,
    FreezingRain, Showers, Sleet, LightSnow, Snow, HeavySnow, SnowShowers, Thunder, Hail;

    /** How bad it is, to pick the day's symbol from its hours. */
    val weight: Int
        get() = when (this) {
            Clear -> 0
            MostlyClear -> 1
            PartlyCloudy -> 2
            Cloudy -> 3
            Fog -> 4
            Drizzle -> 5
            LightRain -> 6
            Showers -> 7
            Rain -> 8
            LightSnow -> 9
            SnowShowers -> 10
            Sleet -> 11
            FreezingDrizzle -> 12
            Snow -> 13
            HeavyRain -> 14
            FreezingRain -> 15
            HeavySnow -> 16
            Thunder -> 17
            Hail -> 18
        }

    val isWet: Boolean get() = weight >= 5 && this != Fog
    val isSnowy: Boolean get() = this == LightSnow || this == Snow || this == HeavySnow || this == SnowShowers || this == Sleet

    companion object {
        /** WMO weather interpretation codes (Open-Meteo's `weather_code`). */
        fun fromWmo(code: Long): Cond = when (code) {
            0L -> Clear
            1L -> MostlyClear
            2L -> PartlyCloudy
            3L -> Cloudy
            45L, 48L -> Fog
            51L, 53L, 55L -> Drizzle
            56L, 57L -> FreezingDrizzle
            61L -> LightRain
            63L -> Rain
            65L -> HeavyRain
            66L, 67L -> FreezingRain
            71L -> LightSnow
            73L, 77L -> Snow
            75L -> HeavySnow
            80L, 81L -> Showers
            82L -> HeavyRain
            85L, 86L -> SnowShowers
            95L -> Thunder
            96L, 99L -> Hail
            else -> Cloudy
        }

        /** MET Norway's symbol codes ("lightrainshowers_day", "heavysnowandthunder"). */
        fun fromMet(symbol: String): Cond {
            val s = symbol.substringBefore('_')
            if (s.contains("thunder")) return Thunder
            return when {
                s == "clearsky" -> Clear
                s == "fair" -> MostlyClear
                s == "partlycloudy" -> PartlyCloudy
                s == "cloudy" -> Cloudy
                s == "fog" -> Fog
                s == "lightrain" -> LightRain
                s == "rain" -> Rain
                s == "heavyrain" -> HeavyRain
                s == "lightrainshowers" || s == "rainshowers" -> Showers
                s == "heavyrainshowers" -> HeavyRain
                s.contains("sleet") -> Sleet
                s == "lightsnow" -> LightSnow
                s == "snow" -> Snow
                s == "heavysnow" -> HeavySnow
                s.contains("snowshowers") -> SnowShowers
                else -> Cloudy
            }
        }
    }
}

@Serializable
data class Current(
    val time: Long = 0,
    val temp: Double = 0.0,
    val feels: Double = 0.0,
    val humidity: Double? = null,
    @SerialName("dew_point") val dewPoint: Double? = null,
    val pressure: Double? = null,
    val wind: Double = 0.0,
    @SerialName("wind_dir") val windDir: Double? = null,
    val gust: Double? = null,
    val cloud: Double? = null,
    val visibility: Double? = null,
    val uv: Double? = null,
    val precip: Double = 0.0,
    val cond: Cond = Cond.Clear,
    val day: Boolean = false,
)

/** 15 minutes of the next two hours; [precip] in mm in these 15 minutes. */
@Serializable
data class Minute(val time: Long = 0, val precip: Double = 0.0)

@Serializable
data class Hour(
    val time: Long = 0,
    val temp: Double = 0.0,
    val feels: Double? = null,
    val precip: Double = 0.0,
    @SerialName("precip_prob") val precipProb: Double? = null,
    val cond: Cond = Cond.Clear,
    val day: Boolean = false,
    val wind: Double = 0.0,
    val gust: Double? = null,
    @SerialName("wind_dir") val windDir: Double? = null,
    val humidity: Double? = null,
    @SerialName("dew_point") val dewPoint: Double? = null,
    val pressure: Double? = null,
    val cloud: Double? = null,
    val visibility: Double? = null,
    val uv: Double? = null,
)

@Serializable
data class Day(
    /** Local midnight. */
    val time: Long = 0,
    val cond: Cond = Cond.Clear,
    val max: Double = 0.0,
    val min: Double = 0.0,
    val precip: Double = 0.0,
    @SerialName("precip_prob") val precipProb: Double? = null,
    @SerialName("precip_hours") val precipHours: Double? = null,
    val wind: Double = 0.0,
    val gust: Double? = null,
    @SerialName("wind_dir") val windDir: Double? = null,
    val uv: Double? = null,
)

/** A (time, value) pair: the European AQI of a day or an hour. */
@Serializable
data class TimeValue(val time: Long = 0, val value: Double = 0.0)

/** A pollen kind (alder, birch, grass, mugwort, olive, ragweed) and its grains per m³. */
@Serializable
data class Pollen(val kind: String = "", val value: Double = 0.0)

@Serializable
data class Air(
    val time: Long = 0,
    /** European AQI (0-100+), Europe; US AQI elsewhere too. */
    @SerialName("eu_aqi") val euAqi: Double? = null,
    @SerialName("us_aqi") val usAqi: Double? = null,
    val pm10: Double? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    val no2: Double? = null,
    val o3: Double? = null,
    val so2: Double? = null,
    val co: Double? = null,
    /** Europe only. */
    val pollen: List<Pollen> = emptyList(),
    /** The European AQI for the coming days (local midnight, highest of the day). */
    val daily: List<TimeValue> = emptyList(),
    /** The European AQI per hour (for the chart on the air page). */
    val hourly: List<TimeValue> = emptyList(),
)

@Serializable
data class Alert(
    val id: String = "",
    val event: String = "",
    val headline: String = "",
    val description: String = "",
    val instruction: String = "",
    /** 2 yellow, 3 orange, 4 red (MeteoAlarm's awareness levels; green ones are left out). */
    val level: Int = 0,
    val onset: Long = 0,
    val expires: Long = 0,
    val sender: String = "",
    val web: String = "",
    val area: String = "",
) {
    val title: String get() = event.ifEmpty { headline }
}

@Serializable
data class Forecast(
    /** "open-meteo" or "met". */
    val source: String = "",
    val fetched: Long = 0,
    /** The IANA time zone of the place ("Europe/Brussels"). */
    val tz: String = "",
    @SerialName("utc_offset") val utcOffset: Long = 0,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val elevation: Double? = null,
    val current: Current = Current(),
    val minutely: List<Minute> = emptyList(),
    val hourly: List<Hour> = emptyList(),
    val daily: List<Day> = emptyList(),
    val air: Air? = null,
    val alerts: List<Alert> = emptyList(),
    /** The alerts couldn't be checked this time (shown as such, older ones kept). */
    @SerialName("alerts_failed") val alertsFailed: Boolean = false,
) {
    /** The hours from the current one on. */
    fun hoursFrom(now: Long): List<Hour> {
        val i = hourly.indexOfFirst { satAdd(it.time, 3600) > now }
        return if (i < 0) emptyList() else hourly.subList(i, hourly.size)
    }

    /** Today (the day that contains [now]) and the days after it. */
    fun daysFrom(now: Long): List<Day> {
        val i = daily.indexOfFirst { satAdd(it.time, 86400) > now }
        return if (i < 0) emptyList() else daily.subList(i, daily.size)
    }

    fun today(now: Long): Day? = daysFrom(now).firstOrNull()

    /** Alerts that haven't expired, worst first. */
    fun activeAlerts(now: Long): List<Alert> =
        alerts.filter { it.expires == 0L || it.expires > now }.sortedWith(compareByDescending<Alert> { it.level }.thenBy { it.onset })

    /**
     * Drops entries with impossible times and keeps numbers in a range the screens can show, so a broken answer
     * from a weather service can't produce absurd text or overflowing sums.
     */
    fun sanitized(): Forecast {
        val c = current
        return copy(
            utcOffset = utcOffset.coerceIn(-14L * 3600, 14L * 3600),
            current = c.copy(
                time = if (saneTime(c.time)) c.time else 0,
                temp = clamp(c.temp, -100.0, 70.0),
                feels = clamp(c.feels, -100.0, 70.0),
                wind = clamp(c.wind, 0.0, 500.0),
                precip = clamp(c.precip, 0.0, 1000.0),
                gust = clampOpt(c.gust, 0.0, 500.0),
                humidity = clampOpt(c.humidity, 0.0, 100.0),
                cloud = clampOpt(c.cloud, 0.0, 100.0),
                uv = clampOpt(c.uv, 0.0, 20.0),
                pressure = clampOpt(c.pressure, 800.0, 1100.0),
                visibility = clampOpt(c.visibility, 0.0, 1_000_000.0),
                dewPoint = clampOpt(c.dewPoint, -100.0, 70.0),
                windDir = clampOpt(c.windDir, 0.0, 360.0),
            ),
            minutely = minutely.filter { saneTime(it.time) }.map { it.copy(precip = clamp(it.precip, 0.0, 1000.0)) }.take(96),
            hourly = hourly.filter { saneTime(it.time) }.map { h ->
                h.copy(
                    temp = clamp(h.temp, -100.0, 70.0),
                    feels = clampOpt(h.feels, -100.0, 70.0),
                    precip = clamp(h.precip, 0.0, 1000.0),
                    precipProb = clampOpt(h.precipProb, 0.0, 100.0),
                    wind = clamp(h.wind, 0.0, 500.0),
                    gust = clampOpt(h.gust, 0.0, 500.0),
                    windDir = clampOpt(h.windDir, 0.0, 360.0),
                    humidity = clampOpt(h.humidity, 0.0, 100.0),
                    dewPoint = clampOpt(h.dewPoint, -100.0, 70.0),
                    pressure = clampOpt(h.pressure, 800.0, 1100.0),
                    cloud = clampOpt(h.cloud, 0.0, 100.0),
                    visibility = clampOpt(h.visibility, 0.0, 1_000_000.0),
                    uv = clampOpt(h.uv, 0.0, 20.0),
                )
            }.sortedBy { it.time }.take(24 * 17),
            daily = daily.filter { saneTime(it.time) }.map { d ->
                d.copy(
                    max = clamp(d.max, -100.0, 70.0),
                    min = clamp(d.min, -100.0, 70.0),
                    precip = clamp(d.precip, 0.0, 5000.0),
                    precipProb = clampOpt(d.precipProb, 0.0, 100.0),
                    precipHours = clampOpt(d.precipHours, 0.0, 24.0),
                    wind = clamp(d.wind, 0.0, 500.0),
                    gust = clampOpt(d.gust, 0.0, 500.0),
                    windDir = clampOpt(d.windDir, 0.0, 360.0),
                    uv = clampOpt(d.uv, 0.0, 20.0),
                )
            }.sortedBy { it.time }.take(17),
            alerts = alerts.map { a ->
                a.copy(onset = if (saneTime(a.onset)) a.onset else 0, expires = if (saneTime(a.expires)) a.expires else 0)
            }.take(50),
            air = air?.let { a ->
                a.copy(
                    euAqi = clampOpt(a.euAqi, 0.0, 999.0),
                    usAqi = clampOpt(a.usAqi, 0.0, 999.0),
                    pm10 = clampOpt(a.pm10, 0.0, 99_999.0),
                    pm25 = clampOpt(a.pm25, 0.0, 99_999.0),
                    no2 = clampOpt(a.no2, 0.0, 99_999.0),
                    o3 = clampOpt(a.o3, 0.0, 99_999.0),
                    so2 = clampOpt(a.so2, 0.0, 99_999.0),
                    co = clampOpt(a.co, 0.0, 99_999.0),
                    pollen = a.pollen.map { it.copy(value = clamp(it.value, 0.0, 99_999.0)) },
                    daily = a.daily.filter { saneTime(it.time) }.map { it.copy(value = clamp(it.value, 0.0, 999.0)) },
                    hourly = a.hourly.filter { saneTime(it.time) }.map { it.copy(value = clamp(it.value, 0.0, 999.0)) },
                )
            },
        )
    }

    companion object {
        /** Times a forecast can hold (1970 to 2100): anything else is broken data. */
        fun saneTime(t: Long): Boolean = t in 0 until 4_102_444_800L

        fun clamp(v: Double, lo: Double, hi: Double): Double = if (v.isFinite()) v.coerceIn(lo, hi) else 0.0
        fun clampOpt(v: Double?, lo: Double, hi: Double): Double? = v?.takeIf { it.isFinite() }?.coerceIn(lo, hi)
        fun satAdd(a: Long, b: Long): Long = if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
    }
}

/** Builds days from hours (for sources without daily values): local days in the place's time zone. */
fun daysFromHours(hours: List<Hour>, zone: Zone): List<Day> {
    val out = mutableListOf<Day>()
    fun flush(day: Long, hs: List<Hour>) {
        // Only whole-ish days (the last one is often a few hours).
        if (hs.size < 4) return
        val max = hs.maxOf { it.temp }
        val min = hs.minOf { it.temp }
        // The day's symbol: the worst weather in the daytime hours (all hours when there are none).
        val pool = hs.filter { it.day }.ifEmpty { hs }
        var cond = pool.maxByOrNull { it.cond.weight }?.cond ?: Cond.Clear
        // One wet hour doesn't make a rainy day: then the worst dry condition.
        val wet = pool.count { it.cond.isWet }
        if (cond.isWet && wet < 2) {
            cond = pool.map { it.cond }.filter { !it.isWet }.maxByOrNull { it.weight } ?: cond
        }
        out += Day(
            time = day,
            cond = cond,
            max = max,
            min = min,
            precip = hs.sumOf { it.precip },
            precipProb = hs.mapNotNull { it.precipProb }.maxOrNull(),
            precipHours = hs.count { it.precip >= 0.1 }.toDouble(),
            wind = hs.maxOf { it.wind }.coerceAtLeast(0.0),
            gust = hs.mapNotNull { it.gust }.maxOrNull(),
            windDir = hs.maxByOrNull { it.wind }?.windDir,
            uv = hs.mapNotNull { it.uv }.maxOrNull(),
        )
    }
    var cur = mutableListOf<Hour>()
    var curDay = Long.MIN_VALUE
    for (h in hours) {
        val d = zone.dayStart(h.time)
        if (d != curDay) {
            if (curDay != Long.MIN_VALUE) flush(curDay, cur)
            cur = mutableListOf()
            curDay = d
        }
        cur += h
    }
    if (curDay != Long.MIN_VALUE) flush(curDay, cur)
    return out
}
