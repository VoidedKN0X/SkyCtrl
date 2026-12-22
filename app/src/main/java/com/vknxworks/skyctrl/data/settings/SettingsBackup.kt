package com.vknxworks.skyctrl.data.settings

import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.places.Places
import com.vknxworks.skyctrl.data.weather.Units
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * The settings of a backup: the same fields as SkyCtrl for Linux's (camelCase), plus Android's own privacy
 * switches, which SkyCtrl for Linux ignores. Every field is optional, so files from older or newer versions restore
 * what they can.
 */
@Serializable
data class ExportedSettings(
    val theme: String? = null,
    val wallpaperColour: Boolean? = null,
    val reduceTransparency: Boolean? = null,
    val source: String? = null,
    val tempUnit: String? = null,
    val windUnit: String? = null,
    val precipUnit: String? = null,
    val pressureUnit: String? = null,
    val distanceUnit: String? = null,
    val clock: String? = null,
    val animations: Boolean? = null,
    val airQuality: Boolean? = null,
    val alertsShown: Boolean? = null,
    val refreshMinutes: Int? = null,
    val notifyAlerts: Boolean? = null,
    val notifyAlertLevel: Int? = null,
    val notifyDaily: Boolean? = null,
    val dailyTime: String? = null,
    val notifyCurrent: Boolean? = null,
    val notifyRain: Boolean? = null,
    /** Android only. Restoring can only make it sooner. */
    val lockTimeout: String? = null,
    /** Android only. Restoring can only turn these on, never off. */
    val hideScreenshots: Boolean? = null,
    val hideRecents: Boolean? = null,
    val hideInWidgets: Boolean? = null,
)

/**
 * A SkyCtrl backup: your places (never "Current location") and the settings, in SkyCtrl for Linux's format
 * (`{"app": "SkyCtrl", "format": 1, …}`), so a file from either restores on the other. Never the PIN, the app lock's
 * keys or where you are.
 */
@Serializable
data class SettingsBackup(
    val app: String = APP,
    val format: Long = FORMAT,
    val created: String? = null,
    val appVersion: String? = null,
    val places: List<Place> = emptyList(),
    val settings: ExportedSettings = ExportedSettings(),
) {
    companion object {
        const val APP = "SkyCtrl"
        const val FORMAT = 1L
    }
}

class BackupFormatException(val newer: Boolean) : Exception()

object SettingsBackups {
    const val MAX_BYTES = 512 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun from(places: Places, s: AppSettings, wallpaperColour: Boolean, reduceTransparency: Boolean, appVersion: String, now: String) = SettingsBackup(
        created = now,
        appVersion = appVersion,
        places = places.places.filter { !it.isHere },
        settings = ExportedSettings(
            theme = s.theme,
            wallpaperColour = wallpaperColour,
            reduceTransparency = reduceTransparency,
            source = s.source,
            tempUnit = s.tempUnit,
            windUnit = s.windUnit,
            precipUnit = s.precipUnit,
            pressureUnit = s.pressureUnit,
            distanceUnit = s.distanceUnit,
            clock = s.clock,
            animations = s.animations,
            airQuality = s.airQuality,
            alertsShown = s.alertsShown,
            refreshMinutes = s.refreshMinutes,
            notifyAlerts = s.notifyAlerts,
            notifyAlertLevel = s.notifyAlertLevel,
            notifyDaily = s.notifyDaily,
            dailyTime = s.dailyTime,
            notifyCurrent = s.notifyCurrent,
            notifyRain = s.notifyRain,
            lockTimeout = s.lockTimeout.name,
            hideScreenshots = s.hideScreenshots,
            hideRecents = s.hideRecents,
            hideInWidgets = s.hideInWidgets,
        ),
    )

    fun export(b: SettingsBackup): String = json.encodeToString(SettingsBackup.serializer(), b)

    private fun plausible(p: Place): Boolean =
        !p.isHere && p.id.isNotEmpty() && p.id.length <= 40 && p.name.isNotBlank() && p.name.codePointCount(0, p.name.length) <= 200 &&
            p.lat in -90.0..90.0 && p.lon in -180.0..180.0 && p.tz.length <= 64

    /** Reads and checks a backup. Nothing changes here. */
    fun parse(text: String): SettingsBackup {
        // The app's name has to be in the file itself, not just the default of a missing field.
        val raw = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: throw BackupFormatException(newer = false)
        val app = runCatching { raw["app"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        if (app != SettingsBackup.APP) throw BackupFormatException(newer = false)
        val format = runCatching { raw["format"]?.jsonPrimitive?.longOrNull }.getOrNull()
        if (format != null && format > SettingsBackup.FORMAT) throw BackupFormatException(newer = true)
        val b = runCatching { json.decodeFromString(SettingsBackup.serializer(), text) }.getOrNull()
            ?: throw BackupFormatException(newer = false)
        if (b.places.size > Places.MAX_PLACES || !b.places.all(::plausible)) throw BackupFormatException(newer = false)
        return b
    }

    /** Your places become the backup's ("Current location" stays as it is). */
    fun applyPlaces(d: Places, b: SettingsBackup): Places {
        val list = d.places.filter { it.isHere }.toMutableList()
        for (p in b.places) if (list.none { it.id == p.id }) list += p
        return d.copy(places = list).normalized()
    }

    /**
     * [s] applied to [cur]: anything missing or unknown keeps its value. Privacy only gets stricter: the file can make
     * "Lock again" sooner, never later, and turn the hide switches on, never off.
     */
    fun apply(s: ExportedSettings, cur: AppSettings): AppSettings {
        fun pick(v: String?, allowed: List<String>, old: String) = v?.takeIf { it in allowed } ?: old
        val lock = LockTimeout.entries.firstOrNull { it.name == s.lockTimeout }
        return cur.copy(
            theme = pick(s.theme, AppSettings.THEMES, cur.theme),
            source = pick(s.source, AppSettings.SOURCES, cur.source),
            tempUnit = pick(s.tempUnit, Units.TEMP.map { it.first }, cur.tempUnit),
            windUnit = pick(s.windUnit, Units.WIND.map { it.first }, cur.windUnit),
            precipUnit = pick(s.precipUnit, Units.PRECIP.map { it.first }, cur.precipUnit),
            pressureUnit = pick(s.pressureUnit, Units.PRESSURE.map { it.first }, cur.pressureUnit),
            distanceUnit = pick(s.distanceUnit, Units.DISTANCE.map { it.first }, cur.distanceUnit),
            clock = pick(s.clock, AppSettings.CLOCKS, cur.clock),
            dailyTime = s.dailyTime?.takeIf { AppSettings.parseHm(it) != null } ?: cur.dailyTime,
            refreshMinutes = s.refreshMinutes?.takeIf { it in INTERVALS } ?: cur.refreshMinutes,
            notifyAlertLevel = s.notifyAlertLevel?.takeIf { it in 2..4 } ?: cur.notifyAlertLevel,
            animations = s.animations ?: cur.animations,
            airQuality = s.airQuality ?: cur.airQuality,
            alertsShown = s.alertsShown ?: cur.alertsShown,
            notifyAlerts = s.notifyAlerts ?: cur.notifyAlerts,
            notifyDaily = s.notifyDaily ?: cur.notifyDaily,
            notifyCurrent = s.notifyCurrent ?: cur.notifyCurrent,
            notifyRain = s.notifyRain ?: cur.notifyRain,
            lockTimeout = if (lock != null && lock.ordinal <= cur.lockTimeout.ordinal) lock else cur.lockTimeout,
            hideScreenshots = cur.hideScreenshots || s.hideScreenshots == true,
            hideRecents = cur.hideRecents || s.hideRecents == true,
            hideInWidgets = cur.hideInWidgets || s.hideInWidgets == true,
        )
    }
}
