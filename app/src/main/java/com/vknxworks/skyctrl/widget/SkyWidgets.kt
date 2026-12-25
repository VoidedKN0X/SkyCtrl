package com.vknxworks.skyctrl.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.vknxworks.skyctrl.MainActivity
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.background.BackgroundCheck
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.data.weather.UnitPrefs
import com.vknxworks.skyctrl.data.weather.Units
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.ui.weather.Fmt
import com.vknxworks.skyctrl.ui.weather.Sky
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * The two home-screen widgets: the weather, and the weather with the clock and the date.
 *
 * They only draw what SkyCtrl already has. They are redrawn after the app or its background check ("Run in the
 * background") fetched the weather, or when you tap the refresh sign on them; there's no timer of their own. The time
 * and date are Android's own TextClock, which the launcher keeps running, so SkyCtrl isn't woken for them.
 */
object SkyWidgets {
    const val ACTION_REFRESH = "com.vknxworks.skyctrl.widget.REFRESH"
    private val drawing = Mutex()

    private val providers = listOf(WeatherWidget::class.java, ClockWidget::class.java)

    private fun ids(context: Context, c: Class<*>): IntArray =
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, c)) ?: IntArray(0)

    /** Whether one of the widgets is on the home screen (then the background check has something to do). */
    fun placed(context: Context): Boolean = runCatching { providers.any { ids(context, it).isNotEmpty() } }.getOrDefault(false)

    /** Draws every widget again from the kept forecast. Does nothing while none is on the home screen. */
    suspend fun update(context: Context) = drawing.withLock {
        val manager = AppWidgetManager.getInstance(context) ?: return@withLock
        if (!placed(context)) return@withLock
        val c = context.container
        c.settings.loaded.first { it }
        c.places.load()
        val s = c.settings.settings.value
        val place = if (s.hideInWidgets) null else BackgroundCheck.place(c)
        if (place != null) c.weather.ensureLoaded(place.id)
        val fc = place?.let { c.weather.state(it.id).forecast }
        val d = Drawing(context, place, fc, Fmt.units(context, s), s.hideInWidgets, c.places.unreadable.value)
        for (p in providers) {
            val w = ids(context, p)
            if (w.isNotEmpty()) manager.updateAppWidget(w, if (p == ClockWidget::class.java) d.clock() else d.weather())
        }
    }

    /** The refresh sign was tapped: fetches the weather now and shows it (also shares it and updates the notification). */
    suspend fun refresh(context: Context) {
        val c = context.container
        c.settings.loaded.first { it }
        c.places.load()
        if (c.settings.settings.value.hideInWidgets) return
        val place = BackgroundCheck.place(c) ?: return
        c.weather.refreshNow(place.id, force = true, background = true)
        c.freshWeather()
    }
}

/** Builds the RemoteViews of both widgets for one state of the weather. */
private class Drawing(private val context: Context, private val place: Place?, private val fc: Forecast?, private val units: UnitPrefs, private val hidden: Boolean, private val unreadable: Boolean) {
    private val now = nowSeconds()
    private val w = fc?.let { WidgetWeather.of(it, now) }
    private val zone = when {
        fc != null && fc.tz.isNotEmpty() -> Zone.of(fc.tz, fc.utcOffset)
        else -> Zone.local()
    }
    private val icons = HashMap<Triple<Cond, Boolean, Int>, Pair<Icon, Icon>>()

    /** What to say instead of the weather, when there is none to show. */
    private val instead: Int? = when {
        hidden -> R.string.widget_hidden
        unreadable -> R.string.widget_unreadable
        place == null -> R.string.widget_no_place
        w == null -> R.string.widget_no_forecast
        else -> null
    }

    /** The drawn weather symbol for a light and a dark home screen (the same art as in the app). */
    private fun icon(cond: Cond, day: Boolean, dp: Int): Pair<Icon, Icon> = icons.getOrPut(Triple(cond, day, dp)) {
        val px = (dp * context.resources.displayMetrics.density).toInt().coerceIn(24, 256)
        fun draw(onLight: Boolean): Icon {
            val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(px / dp.toFloat()), LayoutDirection.Ltr, Canvas(b.asImageBitmap()), Size(px.toFloat(), px.toFloat())) {
                with(Sky) { art(cond, day, 0f, 0f, px.toFloat(), onLight) }
            }
            return Icon.createWithBitmap(b)
        }
        draw(true) to draw(false)
    }

    private fun RemoteViews.symbol(id: Int, cond: Cond, day: Boolean, dp: Int) {
        val (light, dark) = icon(cond, day, dp)
        setIcon(id, "setImageIcon", light, dark)
        setContentDescription(id, context.getString(Fmt.cond(cond)))
    }

    private fun RemoteViews.show(id: Int, on: Boolean) = setViewVisibility(id, if (on) View.VISIBLE else View.GONE)

    private fun open(): PendingIntent = PendingIntent.getActivity(
        context, 42_001,
        Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN)
            .putExtra(MainActivity.EXTRA_TARGET, place?.let { "place/${it.id}" } ?: "")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun refresh(): PendingIntent = PendingIntent.getBroadcast(
        context, 42_002,
        Intent(context, WeatherWidget::class.java).setAction(SkyWidgets.ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** ClockCtrl when it's on the phone, else the phone's own clock app; null when there is none. */
    private fun clockApp(): PendingIntent? {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage("com.vknxworks.clockctrl")
            ?: pm.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                .firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
            ?: return null
        return PendingIntent.getActivity(context, 42_003, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** "19:00" today, "Mon 14 Dec, 19:00" for an older forecast. */
    private fun time(): String {
        val t = fc?.fetched ?: return ""
        val z = Zone.local()
        return if (z.dayStart(t) == z.dayStart(now)) Units.clock(units, z, t) else Fmt.dateTime(units, z, t)
    }

    /** Symbol, temperature, two lines and today's high and low: the same part in both widgets. */
    private fun RemoteViews.now(iconDp: Int) {
        setOnClickPendingIntent(R.id.widget_weather, open())
        show(R.id.widget_icon, instead == null)
        show(R.id.widget_temp, instead == null)
        show(R.id.widget_range, instead == null && w?.max != null)
        if (instead != null || w == null || place == null) {
            setTextViewText(R.id.widget_place, context.getString(R.string.app_name))
            setTextViewText(R.id.widget_cond, context.getString(instead ?: R.string.widget_no_forecast))
            return
        }
        symbol(R.id.widget_icon, w.cond, w.day, iconDp)
        setTextViewText(R.id.widget_temp, Units.temp(units, w.temp))
        setTextViewText(R.id.widget_place, Fmt.placeTitle(context, place))
        setTextViewText(R.id.widget_cond, if (w.old) context.getString(R.string.widget_as_of, time()) else context.getString(Fmt.cond(w.cond)))
        if (w.max != null && w.min != null) setTextViewText(R.id.widget_range, "${Units.temp(units, w.max)}\n${Units.temp(units, w.min)}")
    }

    private fun weatherOf(tall: Boolean, narrow: Boolean): RemoteViews = RemoteViews(context.packageName, R.layout.widget_weather).apply {
        now(44)
        if (narrow) show(R.id.widget_range, false)
        val rows = tall && instead == null && w != null && w.hours.isNotEmpty()
        show(R.id.widget_hours, rows)
        show(R.id.widget_footer, tall && !hidden && place != null)
        setOnClickPendingIntent(R.id.widget_footer, refresh())
        setTextViewText(R.id.widget_updated, if (w == null) context.getString(R.string.widget_refresh) else context.getString(R.string.widget_as_of, time()))
        removeAllViews(R.id.widget_hours)
        if (rows) for (h in w!!.hours.take(if (narrow) 3 else WidgetWeather.HOURS)) {
            addView(R.id.widget_hours, RemoteViews(context.packageName, R.layout.widget_hour).apply {
                setTextViewText(R.id.widget_hour_time, Units.hour(units, zone, h.time))
                symbol(R.id.widget_hour_icon, h.cond, h.day, 26)
                setTextViewText(R.id.widget_hour_temp, Units.temp(units, h.temp))
            })
        }
    }

    /** The launcher picks the layout that fits the size you give the widget. */
    fun weather() = RemoteViews(
        mapOf(
            SizeF(110f, 50f) to weatherOf(tall = false, narrow = true),
            SizeF(220f, 50f) to weatherOf(tall = false, narrow = false),
            SizeF(110f, 160f) to weatherOf(tall = true, narrow = true),
            SizeF(220f, 160f) to weatherOf(tall = true, narrow = false),
        ),
    )

    private fun clockOf(layout: Int): RemoteViews = RemoteViews(context.packageName, layout).apply {
        now(32)
        show(R.id.widget_range, false)
        val l = Locale.getDefault()
        val date = DateFormat.getBestDateTimePattern(l, "EEEEdMMMM")
        setCharSequence(R.id.widget_date, "setFormat12Hour", date)
        setCharSequence(R.id.widget_date, "setFormat24Hour", date)
        clockApp()?.let {
            setOnClickPendingIntent(R.id.widget_clock, it)
            setOnClickPendingIntent(R.id.widget_date, it)
        }
    }

    fun clock() = RemoteViews(
        mapOf(
            SizeF(180f, 50f) to clockOf(R.layout.widget_clock_low),
            SizeF(180f, 120f) to clockOf(R.layout.widget_clock),
        ),
    )
}

/** "Weather" on the home screen. Also gets the tap on the refresh sign. Only Android and SkyCtrl itself reach it. */
class WeatherWidget : SkyWidget()

/** "Weather and clock" on the home screen. */
class ClockWidget : SkyWidget()

abstract class SkyWidget : AppWidgetProvider() {
    /** A new widget, the phone started, or SkyCtrl was updated: draw from the kept forecast. Nothing is fetched. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        work(context) {
            SkyWidgets.update(context)
            // The background check now has a widget to keep fresh (when it's on).
            BackgroundCheck.apply(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SkyWidgets.ACTION_REFRESH -> work(context) { SkyWidgets.refresh(context) }
            // Weekdays and weather names in the new language.
            Intent.ACTION_LOCALE_CHANGED -> work(context) { SkyWidgets.update(context) }
            else -> super.onReceive(context, intent)
        }
    }

    private fun work(context: Context, f: suspend () -> Unit) {
        val done = goAsync()
        val app = context.applicationContext
        app.container.appScope.launch {
            try {
                withTimeoutOrNull(9_000) { f() }
            } finally {
                done.finish()
            }
        }
    }
}
