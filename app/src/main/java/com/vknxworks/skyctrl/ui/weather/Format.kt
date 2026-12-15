package com.vknxworks.skyctrl.ui.weather

import android.content.Context
import android.text.format.DateFormat
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.data.api.Failure
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Words for the weather in the phone's language (the strings of SkyCtrl for Linux). */
object Fmt {
    fun units(context: Context, s: AppSettings): UnitPrefs = s.units(DateFormat.is24HourFormat(context))

    fun cond(c: Cond): Int = when (c) {
        Cond.Clear -> R.string.cond_clear
        Cond.MostlyClear -> R.string.cond_mostly_clear
        Cond.PartlyCloudy -> R.string.cond_partly_cloudy
        Cond.Cloudy -> R.string.cond_cloudy
        Cond.Fog -> R.string.cond_fog
        Cond.Drizzle -> R.string.cond_drizzle
        Cond.FreezingDrizzle -> R.string.cond_freezing_drizzle
        Cond.LightRain -> R.string.cond_light_rain
        Cond.Rain -> R.string.cond_rain
        Cond.HeavyRain -> R.string.cond_heavy_rain
        Cond.FreezingRain -> R.string.cond_freezing_rain
        Cond.Showers -> R.string.cond_showers
        Cond.Sleet -> R.string.cond_sleet
        Cond.LightSnow -> R.string.cond_light_snow
        Cond.Snow -> R.string.cond_snow
        Cond.HeavySnow -> R.string.cond_heavy_snow
        Cond.SnowShowers -> R.string.cond_snow_showers
        Cond.Thunder -> R.string.cond_thunder
        Cond.Hail -> R.string.cond_hail
    }

    fun compass(deg: Double): Int = listOf(
        R.string.dir_n, R.string.dir_ne, R.string.dir_e, R.string.dir_se, R.string.dir_s, R.string.dir_sw, R.string.dir_w, R.string.dir_nw,
    )[Units.compassIndex(deg)]

    fun uvLevel(uv: Double): Int = listOf(R.string.level_low, R.string.level_moderate, R.string.level_high, R.string.level_very_high, R.string.level_extreme)[Units.uvLevel(uv)]

    fun eaqi(band: Int): Int = listOf(R.string.aqi_good, R.string.aqi_fair, R.string.level_moderate, R.string.aqi_poor, R.string.aqi_very_poor, R.string.aqi_extremely_poor)[band.coerceIn(0, 5)]

    fun usaqi(band: Int): Int = listOf(R.string.aqi_good, R.string.level_moderate, R.string.usaqi_sensitive, R.string.usaqi_unhealthy, R.string.usaqi_very_unhealthy, R.string.usaqi_hazardous)[band.coerceIn(0, 5)]

    fun pollenLevel(band: Int): Int = listOf(R.string.level_none, R.string.level_low, R.string.level_moderate, R.string.level_high, R.string.level_very_high)[band.coerceIn(0, 4)]

    fun pollenName(kind: String): Int = when (kind) {
        "alder" -> R.string.pollen_alder
        "birch" -> R.string.pollen_birch
        "grass" -> R.string.pollen_grass
        "mugwort" -> R.string.pollen_mugwort
        "olive" -> R.string.pollen_olive
        else -> R.string.pollen_ragweed
    }

    fun levelTitle(level: Int): Int = when (level) {
        4 -> R.string.warning_red
        3 -> R.string.warning_orange
        else -> R.string.warning_yellow
    }

    fun moonPhase(index: Int): Int = listOf(
        R.string.moon_new, R.string.moon_waxing_crescent, R.string.moon_first_quarter, R.string.moon_waxing_gibbous,
        R.string.moon_full, R.string.moon_waning_gibbous, R.string.moon_last_quarter, R.string.moon_waning_crescent,
    )[index.coerceIn(0, 7)]

    fun sourceName(s: String): String = if (s == "met") "MET Norway" else "Open-Meteo"

    fun failure(f: Failure): Int = when (f) {
        Failure.TIMEOUT -> R.string.err_timeout
        Failure.OFFLINE -> R.string.err_offline
        Failure.NETWORK -> R.string.err_network
        Failure.BUSY -> R.string.err_busy
        Failure.SERVER -> R.string.err_server
        Failure.TOO_BIG -> R.string.err_too_big
        Failure.UNEXPECTED -> R.string.err_unexpected
        Failure.LOCATION_OFF_APP -> R.string.err_location_off_app
        Failure.LOCATION_OFF_PHONE -> R.string.err_location_off_phone
        Failure.NO_LOCATION -> R.string.err_no_location
        Failure.PLACE_GONE -> R.string.err_place_gone
    }

    fun placeTitle(context: Context, p: Place): String = p.titleOrNull() ?: context.getString(R.string.current_location)

    fun placeSubtitle(context: Context, p: Place): String = p.subtitleOrNull() ?: context.getString(R.string.current_location)

    private fun locale(): Locale = Locale.getDefault()

    fun weekdayShort(wd: Int): String = DayOfWeek.of(wd.coerceIn(1, 7)).getDisplayName(TextStyle.SHORT, locale()).trimEnd('.').replaceFirstChar { it.titlecase(locale()) }

    fun weekdayLong(wd: Int): String = DayOfWeek.of(wd.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, locale()).replaceFirstChar { it.titlecase(locale()) }

    fun monthShort(m: Int): String = Month.of(m.coerceIn(1, 12)).getDisplayName(TextStyle.SHORT, locale()).trimEnd('.')

    /** "Today", "Tomorrow" or the weekday. */
    fun dayName(context: Context, z: Zone, day: Long, now: Long): String {
        val today = z.dayStart(now)
        if (day == today) return context.getString(R.string.today)
        if (z.dayStart(today + 36 * 3600) == day) return context.getString(R.string.tomorrow)
        return weekdayLong(z.parts(day + 12 * 3600).weekday)
    }

    /** "14 Dec". */
    fun dateShort(z: Zone, t: Long): String {
        val p = z.parts(t)
        return "${p.day} ${monthShort(p.month)}"
    }

    /** "Mon 14 Dec, 14:05". */
    fun dateTime(u: UnitPrefs, z: Zone, t: Long): String {
        val p = z.parts(t)
        return "${weekdayShort(p.weekday)} ${p.day} ${monthShort(p.month)}, ${Units.clock(u, z, t)}"
    }

    /** "5 min ago", "2 h ago", or the date; [inline]: in the middle of a sentence (a capital made small). */
    fun ago(context: Context, u: UnitPrefs, t: Long, inline: Boolean = false): String {
        val d = (nowSeconds() - t).coerceAtLeast(0)
        val s = when {
            d < 60 -> context.getString(R.string.just_now)
            d < 3600 -> context.getString(R.string.min_ago, (d / 60).toInt())
            d < 86400 -> context.getString(R.string.h_ago, (d / 3600).toInt())
            // A date keeps its capitals ("Tue 15 Dec") in English, also mid-sentence.
            else -> return dateTime(u, Zone.local(), t)
        }
        if (!inline || s.length < 2) return s
        return if (s[0].isUpperCase() && !s[1].isUpperCase()) s[0].lowercase(locale()) + s.substring(1) else s
    }

    /** "9 h 12 min". */
    fun duration(context: Context, secs: Long): String {
        val m = (secs.coerceAtLeast(0) + 30) / 60
        return context.getString(R.string.duration_h_min, (m / 60).toInt(), (m % 60).toInt())
    }

    /** A plural like SkyCtrl for Linux's: the one form for 1 (also 0 in French), the other otherwise. */
    fun plural(context: Context, one: Int, other: Int, n: Int): String {
        val single = n == 1 || (n == 0 && locale().language == "fr")
        return context.getString(if (single) one else other, n)
    }
}
