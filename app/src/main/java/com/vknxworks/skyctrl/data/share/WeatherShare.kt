package com.vknxworks.skyctrl.data.share

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.weather.Astro
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.ui.weather.Fmt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.roundToInt

/** An app on the phone that takes weather the way Gadgetbridge does (Gadgetbridge itself, the Kvaesitso launcher...). */
data class ShareApp(val pkg: String, val label: String)

/**
 * "Share weather": hands the weather of one place to the apps you pick, in Gadgetbridge's format, so a watch or a
 * launcher can show it. Off until you pick an app; each app gets its own message (never a broadcast anyone can hear).
 * It holds the place's name and its weather, not its coordinates. Sent whenever SkyCtrl has fresh weather: nothing
 * is fetched for it.
 *
 * The format is Gadgetbridge's WeatherSpec (gadgetbridge.org, "Weather app support"): temperatures in kelvin, wind in
 * km/h, pressure in hPa, visibility in metres, times in Unix seconds, the condition as an OpenWeatherMap code, and
 * the days from tomorrow on. `WeatherGz` is a gzipped list of places; older versions read `WeatherJson`.
 */
object WeatherShare {
    const val ACTION = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER"
    private const val HOURS = 72
    private const val DAYS = 10

    /** What was sent last, so the same weather isn't sent twice. */
    @Volatile private var sent: String? = null

    /** The apps on the phone that listen for shared weather. */
    fun apps(context: Context): List<ShareApp> {
        val pm = context.packageManager
        return pm.queryBroadcastReceivers(Intent(ACTION), PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.activityInfo?.applicationInfo }
            // Kvaesitso listens too, but only uses it while Breezy Weather is installed: it has its own way (KvaesitsoShare).
            .filter { it.packageName != context.packageName && !it.packageName.startsWith("de.mm20.launcher2") }
            .distinctBy { it.packageName }
            .map { ShareApp(it.packageName, it.loadLabel(pm).toString().take(60)) }
            .sortedBy { it.label.lowercase() }
    }

    /** Sends [fc] to the apps picked in Settings. [again]: also when it was already sent (an app was just added). */
    fun send(context: Context, place: Place, fc: Forecast, s: AppSettings, again: Boolean = false) {
        val wanted = s.shareWith
        if (wanted.isEmpty()) return
        val key = "${place.id}|${place.nickname}|${place.name}|${fc.fetched}|${wanted.sorted()}"
        if (!again && key == sent) return
        val to = apps(context).map { it.pkg }.filter { it in wanted }
        if (to.isEmpty()) return
        val one = weather(
            location = Fmt.placeTitle(context, place),
            here = place.isHere,
            fc = fc,
            zone = if (fc.tz.isNotEmpty()) Zone.of(fc.tz, fc.utcOffset) else Zone.local(),
            now = nowSeconds(),
            condition = { context.getString(Fmt.cond(it)) },
        )
        val gz = gzip(JsonArray(listOf(one)).toString())
        for (pkg in to) {
            runCatching {
                context.sendBroadcast(Intent(ACTION).setPackage(pkg).putExtra("WeatherGz", gz).putExtra("WeatherJson", one.toString()))
            }
        }
        sent = key
    }

    internal fun gzip(text: String): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) } }.toByteArray()

    internal fun kelvin(c: Double): Int = (c + 273.15).roundToInt()

    /**
     * The OpenWeatherMap code of a condition. Only the codes every known receiver has an icon for: Kvaesitso knows
     * about ten of them and shows "unknown" for the finer ones (501, 502, 300...). The text says it exactly.
     */
    internal fun code(c: Cond): Int = when (c) {
        Cond.Clear -> 800
        Cond.MostlyClear -> 801
        Cond.PartlyCloudy -> 802
        Cond.Cloudy -> 804
        Cond.Fog -> 741
        Cond.Drizzle, Cond.LightRain, Cond.Rain, Cond.HeavyRain, Cond.Showers -> 500
        Cond.FreezingDrizzle, Cond.FreezingRain, Cond.Hail -> 511
        Cond.Sleet -> 611
        Cond.LightSnow, Cond.Snow, Cond.HeavySnow, Cond.SnowShowers -> 600
        Cond.Thunder -> 211
    }

    private fun JsonObjectBuilder.whole(name: String, v: Double?) { if (v != null) put(name, v.roundToInt()) }
    private fun JsonObjectBuilder.number(name: String, v: Double?) { if (v != null) put(name, (v * 10).roundToInt() / 10.0) }

    /** One place's weather as a WeatherSpec. What the forecast doesn't have is left out, never made up. */
    internal fun weather(location: String, here: Boolean, fc: Forecast, zone: Zone, now: Long, condition: (Cond) -> String): JsonObject = buildJsonObject {
        val c = fc.current
        val days = fc.daysFrom(now)
        val today = days.firstOrNull()
        put("timestamp", if (fc.fetched > 0) fc.fetched else now)
        put("location", location)
        put("isCurrentLocation", if (here) 1 else 0)
        put("currentTemp", kelvin(c.temp))
        put("feelsLikeTemp", kelvin(c.feels))
        put("currentCondition", condition(c.cond))
        put("currentConditionCode", code(c.cond))
        put("todayMaxTemp", kelvin(today?.max ?: c.temp))
        put("todayMinTemp", kelvin(today?.min ?: c.temp))
        whole("currentHumidity", c.humidity)
        number("windSpeed", c.wind)
        whole("windDirection", c.windDir)
        number("uvIndex", c.uv)
        whole("precipProbability", today?.precipProb)
        c.dewPoint?.let { put("dewPoint", kelvin(it)) }
        number("pressure", c.pressure)
        whole("cloudCover", c.cloud)
        number("visibility", c.visibility)
        sunAndMoon(zone.dayStart(now), fc)
        fc.air?.let { a ->
            put("airQuality", buildJsonObject {
                whole("aqi", a.usAqi ?: a.euAqi)
                // WeatherSpec has carbon monoxide in mg/m³, the rest in µg/m³.
                a.co?.let { put("co", (it / 10).roundToInt() / 100.0) }
                number("no2", a.no2)
                number("o3", a.o3)
                number("pm10", a.pm10)
                number("pm25", a.pm25)
                number("so2", a.so2)
            })
        }
        put("hourly", buildJsonArray {
            for (h in fc.hoursFrom(now).take(HOURS)) add(buildJsonObject {
                put("timestamp", h.time)
                put("temp", kelvin(h.temp))
                put("conditionCode", code(h.cond))
                whole("humidity", h.humidity)
                number("windSpeed", h.wind)
                whole("windDirection", h.windDir)
                number("uvIndex", h.uv)
                whole("precipProbability", h.precipProb)
                h.dewPoint?.let { put("dewPoint", kelvin(it)) }
                number("pressure", h.pressure)
                whole("cloudCover", h.cloud)
            })
        })
        // From tomorrow on: today is in the fields above.
        put("forecasts", buildJsonArray {
            for (d in days.drop(1).take(DAYS)) add(buildJsonObject {
                put("minTemp", kelvin(d.min))
                put("maxTemp", kelvin(d.max))
                put("conditionCode", code(d.cond))
                number("windSpeed", d.wind)
                whole("windDirection", d.windDir)
                number("uvIndex", d.uv)
                whole("precipProbability", d.precipProb)
                sunAndMoon(d.time, fc)
            })
        })
    }

    private fun JsonObjectBuilder.sunAndMoon(day: Long, fc: Forecast) {
        if (fc.lat == 0.0 && fc.lon == 0.0) return
        val noon = day + 12 * 3600
        (Astro.sun(noon, fc.lat, fc.lon) as? Astro.SunDay.RiseSet)?.let { put("sunRise", it.rise); put("sunSet", it.set) }
        val (rise, set) = Astro.moonTimes(day, fc.lat, fc.lon)
        rise?.let { put("moonRise", it) }
        set?.let { put("moonSet", it) }
        put("moonPhase", ((Astro.moonPhase(noon).second * 360).roundToInt() % 360 + 360) % 360)
    }
}
