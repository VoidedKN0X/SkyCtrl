package com.vknxworks.skyctrl.data.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "skyctrl")

/** How long SkyCtrl can be in the background before the app lock asks again (-1: only after a restart). */
enum class LockTimeout(@StringRes val label: Int, val millis: Long) {
    IMMEDIATELY(R.string.lock_again_immediately, 0L),
    MINUTE_1(R.string.lock_again_1m, 60_000L),
    MINUTES_5(R.string.lock_again_5m, 5 * 60_000L),
    MINUTES_15(R.string.lock_again_15m, 15 * 60_000L),
    HOUR_1(R.string.lock_again_1h, 60 * 60_000L),
    RESTART(R.string.lock_again_restart, -1L),
}

/** How often the background check runs, in minutes (as in SkyCtrl for Linux). */
val INTERVALS = listOf(30, 60, 120, 180, 360, 720)

/** The morning forecast's times: 05:00 to 11:30, every half hour. */
val DAILY_TIMES: List<String> = (5..11).flatMap { h -> listOf("%02d:00".format(h), "%02d:30".format(h)) }

/**
 * SkyCtrl's settings. Keys and values as in SkyCtrl for Linux's settings.json, so backups move between the two.
 * The look (colour from wallpaper, reduce transparency) is kept by PulseAccent, like every Ctrl app.
 */
data class AppSettings(
    /** "system", "light", "dark" or "black" on Linux. Android follows the phone; kept for backups. */
    val theme: String = "system",
    /** Where forecasts come from: "open-meteo" or "met". */
    val source: String = "open-meteo",
    val tempUnit: String = "c",
    val windUnit: String = "kmh",
    val precipUnit: String = "mm",
    val pressureUnit: String = "hpa",
    val distanceUnit: String = "km",
    /** "system", "24" or "12". */
    val clock: String = "system",
    /** The moving sky behind the current weather. */
    val animations: Boolean = true,
    /** Air quality and pollen (one more request per refresh). */
    val airQuality: Boolean = true,
    /** Official warnings from MeteoAlarm. */
    val alertsShown: Boolean = true,
    /** "Current location": you allowed SkyCtrl to use where you are (off until you turn it on). */
    val useLocation: Boolean = false,
    /** "Run in the background": check the weather now and then while SkyCtrl is closed. */
    val background: Boolean = false,
    val refreshMinutes: Int = 60,
    val notifyAlerts: Boolean = true,
    /** Only warnings from this level up: 2 yellow, 3 orange, 4 red. */
    val notifyAlertLevel: Int = 2,
    val notifyDaily: Boolean = false,
    /** When ("07:00"). */
    val dailyTime: String = "07:00",
    val notifyCurrent: Boolean = false,
    val notifyRain: Boolean = false,
    /** The place the notifications are about (empty: the first place). */
    val notifyPlace: String = "",
    /** App lock: when it asks again after SkyCtrl was in the background. */
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATELY,
    /** "Hide in screenshots": FLAG_SECURE on the app's windows (screenshots, recordings and the Recents preview). */
    val hideScreenshots: Boolean = false,
    /** "Hide in recent apps": the Recents view shows a blank card. Screenshots still work. */
    val hideRecents: Boolean = false,
    /** "Hide in widgets": the home-screen widgets show no place and no weather (the clock stays). */
    val hideInWidgets: Boolean = false,
    /** "Share weather": the package names of the apps that get it (none until you pick one; not in backups). */
    val shareWith: Set<String> = emptySet(),
    /** The Kvaesitso launchers that may read the weather ("package/certificate"). Not in a backup either. */
    val kvaesitso: Set<String> = emptySet(),
    /** The user's own settings; false for the cautious ones that count while those can't be read. Never saved. */
    val own: Boolean = true,
) {
    val anyNotifications: Boolean get() = notifyAlerts || notifyDaily || notifyCurrent || notifyRain

    fun units(phone24h: Boolean): UnitPrefs = UnitPrefs(
        temp = tempUnit,
        wind = windUnit,
        precip = precipUnit,
        pressure = pressureUnit,
        distance = distanceUnit,
        clock24 = when (clock) {
            "12" -> false
            "24" -> true
            else -> phone24h
        },
    )

    /** Only known values (anything else falls back to the default). */
    fun checked(): AppSettings {
        val d = AppSettings()
        fun pick(v: String, allowed: List<String>, def: String) = if (v in allowed) v else def
        return copy(
            theme = pick(theme, THEMES, d.theme),
            source = pick(source, SOURCES, d.source),
            tempUnit = pick(tempUnit, Units.TEMP.map { it.first }, d.tempUnit),
            windUnit = pick(windUnit, Units.WIND.map { it.first }, d.windUnit),
            precipUnit = pick(precipUnit, Units.PRECIP.map { it.first }, d.precipUnit),
            pressureUnit = pick(pressureUnit, Units.PRESSURE.map { it.first }, d.pressureUnit),
            distanceUnit = pick(distanceUnit, Units.DISTANCE.map { it.first }, d.distanceUnit),
            clock = pick(clock, CLOCKS, d.clock),
            refreshMinutes = if (refreshMinutes in INTERVALS) refreshMinutes else d.refreshMinutes,
            notifyAlertLevel = if (notifyAlertLevel in 2..4) notifyAlertLevel else d.notifyAlertLevel,
            dailyTime = if (parseHm(dailyTime) != null) dailyTime else d.dailyTime,
        )
    }

    companion object {
        val THEMES = listOf("system", "light", "dark", "black")
        val SOURCES = listOf("open-meteo", "met")
        val CLOCKS = listOf("system", "24", "12")

        /** "07:30" → (7, 30). */
        fun parseHm(s: String): Pair<Int, Int>? {
            val i = s.indexOf(':')
            if (i < 0) return null
            val h = s.substring(0, i).trim().toIntOrNull() ?: return null
            val m = s.substring(i + 1).trim().toIntOrNull() ?: return null
            return if (h in 0..23 && m in 0..59) h to m else null
        }
    }
}

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val source = stringPreferencesKey("source")
        val tempUnit = stringPreferencesKey("temp_unit")
        val windUnit = stringPreferencesKey("wind_unit")
        val precipUnit = stringPreferencesKey("precip_unit")
        val pressureUnit = stringPreferencesKey("pressure_unit")
        val distanceUnit = stringPreferencesKey("distance_unit")
        val clock = stringPreferencesKey("clock")
        val animations = booleanPreferencesKey("animations")
        val airQuality = booleanPreferencesKey("air_quality")
        val alertsShown = booleanPreferencesKey("alerts_shown")
        val useLocation = booleanPreferencesKey("use_location")
        val background = booleanPreferencesKey("background")
        val refreshMinutes = intPreferencesKey("refresh_minutes")
        val notifyAlerts = booleanPreferencesKey("notify_alerts")
        val notifyAlertLevel = intPreferencesKey("notify_alert_level")
        val notifyDaily = booleanPreferencesKey("notify_daily")
        val dailyTime = stringPreferencesKey("daily_time")
        val notifyCurrent = booleanPreferencesKey("notify_current")
        val notifyRain = booleanPreferencesKey("notify_rain")
        val notifyPlace = stringPreferencesKey("notify_place")
        val lockTimeout = stringPreferencesKey("lock_timeout")
        val hideScreenshots = booleanPreferencesKey("hide_screenshots")
        val hideRecents = booleanPreferencesKey("hide_recents")
        val hideInWidgets = booleanPreferencesKey("hide_in_widgets")
        val shareWith = stringSetPreferencesKey("share_with")
        val kvaesitso = stringSetPreferencesKey("kvaesitso")
    }

    /**
     * The settings file. While it can't be read, what hides something is on, and what shares, asks for your location or
     * fetches more than the forecast is off.
     */
    val safe = SafePrefs(context.appDataStore, File(context.filesDir, "datastore/skyctrl.preferences_pb")) {
        it[K.hideScreenshots] = true
        it[K.hideRecents] = true
        it[K.hideInWidgets] = true
        it[K.lockTimeout] = LockTimeout.IMMEDIATELY.name
        it[K.useLocation] = false
        it[K.airQuality] = false
        it[K.background] = false
        it[K.notifyAlerts] = false
        it[K.notifyDaily] = false
        it[K.notifyCurrent] = false
        it[K.notifyRain] = false
        it[K.shareWith] = emptySet()
        it[K.kvaesitso] = emptySet()
    }

    private val cautious = safe.cautious.toSettings().copy(own = false)
    private val current = MutableStateFlow(cautious)
    private val read = MutableStateFlow(false)

    /** The settings; the cautious ones until the saved ones have been read (see [loaded]), or while they can't be. */
    val settings: StateFlow<AppSettings> = current

    /**
     * True once the saved settings have been read from storage. Always set after [settings] got its first
     * saved value, so whoever sees `true` here also sees the saved settings, or the cautious ones when they can't be read.
     */
    val loaded: StateFlow<Boolean> = read

    init {
        scope.launch {
            safe.dataOrCautious.map { if (it === safe.cautious) cautious else it.toSettings() }.collect { s ->
                current.value = s
                read.value = true
            }
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            theme = this[K.theme] ?: d.theme,
            source = this[K.source] ?: d.source,
            tempUnit = this[K.tempUnit] ?: d.tempUnit,
            windUnit = this[K.windUnit] ?: d.windUnit,
            precipUnit = this[K.precipUnit] ?: d.precipUnit,
            pressureUnit = this[K.pressureUnit] ?: d.pressureUnit,
            distanceUnit = this[K.distanceUnit] ?: d.distanceUnit,
            clock = this[K.clock] ?: d.clock,
            animations = this[K.animations] ?: d.animations,
            airQuality = this[K.airQuality] ?: d.airQuality,
            alertsShown = this[K.alertsShown] ?: d.alertsShown,
            useLocation = this[K.useLocation] ?: d.useLocation,
            background = this[K.background] ?: d.background,
            refreshMinutes = this[K.refreshMinutes] ?: d.refreshMinutes,
            notifyAlerts = this[K.notifyAlerts] ?: d.notifyAlerts,
            notifyAlertLevel = this[K.notifyAlertLevel] ?: d.notifyAlertLevel,
            notifyDaily = this[K.notifyDaily] ?: d.notifyDaily,
            dailyTime = this[K.dailyTime] ?: d.dailyTime,
            notifyCurrent = this[K.notifyCurrent] ?: d.notifyCurrent,
            notifyRain = this[K.notifyRain] ?: d.notifyRain,
            notifyPlace = this[K.notifyPlace] ?: d.notifyPlace,
            lockTimeout = enumOr(this[K.lockTimeout], LockTimeout.IMMEDIATELY),
            hideScreenshots = this[K.hideScreenshots] ?: false,
            hideRecents = this[K.hideRecents] ?: false,
            hideInWidgets = this[K.hideInWidgets] ?: false,
            shareWith = this[K.shareWith] ?: emptySet(),
            kvaesitso = this[K.kvaesitso] ?: emptySet(),
        ).checked()
    }

    /** Saves a change. False, with nothing changed, when that isn't possible (settings that can't be read, a full storage). */
    suspend fun update(transform: (AppSettings) -> AppSettings): Boolean {
        return try {
            var saved: AppSettings? = null
            safe.edit { p ->
                val s = transform(p.toSettings()).checked()
                saved = s
                p[K.theme] = s.theme
                p[K.source] = s.source
                p[K.tempUnit] = s.tempUnit
                p[K.windUnit] = s.windUnit
                p[K.precipUnit] = s.precipUnit
                p[K.pressureUnit] = s.pressureUnit
                p[K.distanceUnit] = s.distanceUnit
                p[K.clock] = s.clock
                p[K.animations] = s.animations
                p[K.airQuality] = s.airQuality
                p[K.alertsShown] = s.alertsShown
                p[K.useLocation] = s.useLocation
                p[K.background] = s.background
                p[K.refreshMinutes] = s.refreshMinutes
                p[K.notifyAlerts] = s.notifyAlerts
                p[K.notifyAlertLevel] = s.notifyAlertLevel
                p[K.notifyDaily] = s.notifyDaily
                p[K.dailyTime] = s.dailyTime
                p[K.notifyCurrent] = s.notifyCurrent
                p[K.notifyRain] = s.notifyRain
                p[K.notifyPlace] = s.notifyPlace
                p[K.lockTimeout] = s.lockTimeout.name
                p[K.hideScreenshots] = s.hideScreenshots
                p[K.hideRecents] = s.hideRecents
                p[K.hideInWidgets] = s.hideInWidgets
                p[K.shareWith] = s.shareWith
                p[K.kvaesitso] = s.kvaesitso
            }
            // Whoever reads the settings right after this sees the change (the store's own update follows).
            saved?.let { current.value = it }
            true
        } catch (e: IOException) {
            false
        }
    }
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
