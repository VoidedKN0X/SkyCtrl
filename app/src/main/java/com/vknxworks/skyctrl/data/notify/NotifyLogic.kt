package com.vknxworks.skyctrl.data.notify

import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.weather.Alert
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Zone
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

/** What the background check remembers between runs (as SkyCtrl for Linux's notify-state.json). */
@Serializable
data class NotifyState(
    @SerialName("last_check") val lastCheck: Long = 0,
    /** Warnings already notified (ids of the ones still on). */
    @SerialName("seen_alerts") val seenAlerts: List<String> = emptyList(),
    /** The day ("2026-12-14") the morning forecast was last sent. */
    @SerialName("last_daily") val lastDaily: String = "",
    /** When "rain soon" was last sent. */
    @SerialName("last_rain") val lastRain: Long = 0,
)

/** Rain is about to start: when (no earlier than now) and how much in the next two hours (mm). */
data class RainSoon(val start: Long, val total: Double)

/** The decisions of the background check, without Android: what's due and what to send. */
object NotifyLogic {
    fun dayKey(zone: Zone, t: Long): String {
        val p = zone.parts(t)
        return String.format(Locale.ROOT, "%04d-%02d-%02d", p.year, p.month, p.day)
    }

    /** Seconds until the next thing is due (a check, or the morning forecast). */
    fun nextDue(p: AppSettings, s: NotifyState, now: Long, local: Zone): Long {
        val every = p.refreshMinutes.coerceAtLeast(15).toLong() * 60
        var due = (s.lastCheck + every - now).coerceAtLeast(0)
        if (p.notifyDaily) {
            val hm = AppSettings.parseHm(p.dailyTime)
            if (hm != null) {
                val t = local.parts(now)
                val at = local.make(t.year, t.month, t.day, hm.first, hm.second)
                if (at != null) {
                    val next = if (s.lastDaily == dayKey(local, now) || at <= now - 3 * 3600) at + 86400 else at
                    due = minOf(due, (next - now).coerceAtLeast(0))
                }
            }
        }
        return due
    }

    /** "Rain soon" when it's dry now and rain is coming in the next two hours. */
    fun rainSoon(fc: Forecast, now: Long): RainSoon? {
        val next = fc.minutely.filter { it.time + 900 > now && it.time < now + 2 * 3600 }
        if (next.isEmpty()) return null
        if (next.first().precip >= 0.1 || fc.current.precip >= 0.1) return null
        val start = next.firstOrNull { it.precip >= 0.1 } ?: return null
        return RainSoon(maxOf(start.time, now), next.sumOf { it.precip })
    }

    /** The morning forecast is due: the chosen time has passed (by less than 3 hours) and it wasn't sent today. */
    fun dailyDue(p: AppSettings, s: NotifyState, now: Long, local: Zone): Boolean {
        val hm = AppSettings.parseHm(p.dailyTime) ?: return false
        val t = local.parts(now)
        val at = local.make(t.year, t.month, t.day, hm.first, hm.second) ?: return false
        return now >= at && now - at < 3 * 3600 && s.lastDaily != dayKey(local, now)
    }

    /** The warnings to notify about now (new ones from the chosen level up), and the ids to remember. */
    fun newAlerts(fc: Forecast, minLevel: Int, seen: List<String>, now: Long, all: Boolean = false): Pair<List<Alert>, List<String>> {
        val active = fc.activeAlerts(now).filter { it.level >= minLevel || all }
        return active.filter { it.id !in seen } to active.map { it.id }
    }

    /** A stable notification tag for a warning (its id's last 24 letters and digits). */
    fun alertKey(id: String): String = id.filter { it.isLetterOrDigit() && it.code < 128 }.reversed().take(24)
}
