package com.vknxworks.skyctrl.background

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.vknxworks.skyctrl.MainActivity
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.data.notify.NotifyLogic
import com.vknxworks.skyctrl.data.notify.RainSoon
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.settings.AppSettings
import com.vknxworks.skyctrl.data.weather.Alert
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.data.weather.roundHalfAway
import com.vknxworks.skyctrl.ui.weather.Fmt

/**
 * SkyCtrl's notifications, as in SkyCtrl for Linux: new weather warnings, "rain soon", one quiet "current weather"
 * notification that is always up to date (on the lock screen too), and the morning forecast. Each kind has its own
 * channel, so you can tune or silence it in Android's settings. Tapping one opens the place (or its warnings).
 */
class Notifier(private val context: Context) {
    private val nm = context.getSystemService(NotificationManager::class.java)

    fun allowed(): Boolean =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED && nm.areNotificationsEnabled()

    fun ensureChannels() {
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_ALERTS, context.getString(R.string.weather_warnings), NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_RAIN, context.getString(R.string.rain_soon), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(CH_CURRENT, context.getString(R.string.current_weather), NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
                NotificationChannel(CH_DAILY, context.getString(R.string.morning_forecast), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    private fun open(target: String, code: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN)
            .putExtra(MainActivity.EXTRA_TARGET, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** The saved places can't be opened, so the background check can't tell anything. */
    fun unreadable() = send(TAG_UNREADABLE, CH_ALERTS, context.getString(R.string.unreadable_title), context.getString(R.string.unreadable_notify), "today")

    fun readable() = nm.cancel(TAG_UNREADABLE, ID)

    private fun send(tag: String, channel: String, title: String, body: String, target: String, ongoing: Boolean = false, public: Boolean = false) {
        if (!allowed()) return
        ensureChannels()
        val n = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_sky)
            .setContentTitle(title)
            .setContentText(body.substringBefore('\n'))
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open(target, tag.hashCode()))
            .setAutoCancel(!ongoing)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(ongoing)
            .setShowWhen(!ongoing)
            .setCategory(if (channel == CH_ALERTS) Notification.CATEGORY_EVENT else Notification.CATEGORY_STATUS)
            .setVisibility(if (public) Notification.VISIBILITY_PUBLIC else Notification.VISIBILITY_PRIVATE)
            .build()
        try {
            nm.notify(tag, ID, n)
        } catch (e: SecurityException) {
        }
    }

    fun cancel(tag: String) = nm.cancel(tag, ID)

    fun cancelCurrent() = cancel(TAG_CURRENT)

    private fun levelName(level: Int) = context.getString(Fmt.levelTitle(level))

    fun alert(place: Place, a: Alert, s: AppSettings, zone: Zone) {
        val u = Fmt.units(context, s)
        val title = "${levelName(a.level)}: ${a.title}"
        var body = "${Fmt.placeTitle(context, place)} · " +
            context.getString(R.string.from_to_plain, Fmt.dateTime(u, zone, a.onset), Fmt.dateTime(u, zone, a.expires))
        if (a.description.isNotEmpty()) body += "\n" + a.description.take(240)
        send("alert-" + NotifyLogic.alertKey(a.id), CH_ALERTS, title, body, "alerts/${place.id}")
    }

    fun rain(place: Place, r: RainSoon, s: AppSettings, zone: Zone) {
        val u = Fmt.units(context, s)
        send(
            TAG_RAIN, CH_RAIN,
            context.getString(R.string.rain_soon_in, Fmt.placeTitle(context, place)),
            context.getString(R.string.rain_from_about, Units.clock(u, zone, r.start), Units.precip(u, r.total)),
            "place/${place.id}",
        )
    }

    fun current(place: Place, fc: Forecast, s: AppSettings) {
        val u = Fmt.units(context, s)
        val now = nowSeconds()
        val c = fc.current
        val title = "${Units.temp(u, c.temp)} · ${context.getString(Fmt.cond(c.cond))} · ${Fmt.placeTitle(context, place)}"
        var body = context.getString(R.string.feels_like, Units.temp(u, c.feels))
        fc.today(now)?.let { d ->
            body += " · ${context.getString(R.string.today)} ${Units.temp(u, d.max)} / ${Units.temp(u, d.min)}"
            d.precipProb?.takeIf { it >= 10.0 }?.let { body += " · ${context.getString(R.string.rain)} ${Units.percent(it)}" }
        }
        fc.activeAlerts(now).firstOrNull()?.let { body += "\n${levelName(it.level)}: ${it.event}" }
        send(TAG_CURRENT, CH_CURRENT, title, body, "place/${place.id}", ongoing = true, public = true)
    }

    fun daily(place: Place, fc: Forecast, s: AppSettings) {
        val u = Fmt.units(context, s)
        val now = nowSeconds()
        val d = fc.today(now) ?: return
        val title = context.getString(R.string.today_in, Fmt.placeTitle(context, place), context.getString(Fmt.cond(d.cond)))
        val parts = mutableListOf("${Units.temp(u, d.max)} / ${Units.temp(u, d.min)}")
        d.precipProb?.let { parts += context.getString(R.string.rain_chance_amount, Units.percent(it), Units.precip(u, d.precip)) }
        parts += context.getString(R.string.wind_up_to, Units.wind(u, maxOf(d.gust ?: d.wind, d.wind)))
        d.uv?.takeIf { it >= 3.0 }?.let { parts += context.getString(R.string.uv_level_line, roundHalfAway(it).toLong().toString(), context.getString(Fmt.uvLevel(it))) }
        var body = parts.joinToString(" · ")
        val n = fc.activeAlerts(now).size
        if (n > 0) body += "\n" + Fmt.plural(context, R.string.n_weather_warnings_one, R.string.n_weather_warnings_other, n)
        send(TAG_DAILY, CH_DAILY, title, body, "place/${place.id}")
    }

    companion object {
        private const val TAG_UNREADABLE = "unreadable"
        private const val ID = 1
        const val CH_ALERTS = "alerts"
        const val CH_RAIN = "rain"
        const val CH_CURRENT = "current"
        const val CH_DAILY = "daily"
        const val TAG_CURRENT = "current"
        const val TAG_RAIN = "rain"
        const val TAG_DAILY = "daily"
    }
}
