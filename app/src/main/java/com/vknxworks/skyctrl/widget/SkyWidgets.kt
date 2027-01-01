package com.vknxworks.skyctrl.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import com.vknxworks.skyctrl.background.BackgroundCheck
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.ui.weather.Fmt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The two home-screen widgets: the weather, and the weather with the clock and the date.
 *
 * They only draw what SkyCtrl already has. They are redrawn after the app or its background check ("Run in the
 * background") fetched the weather, or when you tap the refresh sign on them; there's no timer of their own. The time
 * and date are Android's own TextClock, which the launcher keeps running, so SkyCtrl isn't woken for them.
 */
object SkyWidgets {
    const val ACTION_REFRESH = "com.vknxworks.skyctrl.widget.REFRESH"
    private const val MAX_SIZES = 6
    private val drawing = Mutex()

    private val providers = listOf(WeatherWidget::class.java, ClockWidget::class.java)

    private fun ids(context: Context, c: Class<*>): IntArray =
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, c)) ?: IntArray(0)

    /** Whether one of the widgets is on the home screen (then the background check has something to do). */
    fun placed(context: Context): Boolean = runCatching { providers.any { ids(context, it).isNotEmpty() } }.getOrDefault(false)

    /** A widget on the home screen: its number, and whether it is the one with the clock. */
    data class Placed(val id: Int, val clock: Boolean)

    fun all(context: Context): List<Placed> = runCatching { providers.flatMap { p -> ids(context, p).sorted().map { Placed(it, p == ClockWidget::class.java) } } }.getOrDefault(emptyList())

    /** What the widgets have to show now. */
    suspend fun state(context: Context): WidgetState {
        val c = context.container
        c.settings.loaded.first { it }
        c.places.load()
        val s = c.settings.settings.value
        val place = if (s.hideInWidgets) null else BackgroundCheck.place(c)
        if (place != null) c.weather.ensureLoaded(place.id)
        val fc = place?.let { c.weather.state(it.id).forecast }
        return WidgetState(place, fc, Fmt.units(context, s), s.hideInWidgets, c.places.unreadable.value)
    }

    /** Draws every widget again from the kept forecast ([only]: just these). Does nothing while none is on the home screen. */
    suspend fun update(context: Context, only: IntArray? = null) = drawing.withLock {
        val manager = AppWidgetManager.getInstance(context) ?: return@withLock
        if (!placed(context)) return@withLock
        val pen = WidgetPen(context, state(context))
        for (w in all(context)) {
            if (only != null && w.id !in only) continue
            runCatching { manager.updateAppWidget(w.id, pen.draw(w.clock, context.container.looks.read(w.id), sizes(manager, w.id, w.clock))) }
        }
    }

    /** The sizes the launcher shows a widget in (upright and on its side); usual ones when it doesn't say. */
    fun sizes(manager: AppWidgetManager, id: Int, clock: Boolean): List<SizeF> {
        val told = runCatching { manager.getAppWidgetOptions(id).getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java) }.getOrNull()
            .orEmpty().filter { it.width >= 40f && it.height >= 30f }.distinct().take(MAX_SIZES)
        if (told.isNotEmpty()) return told
        return if (clock) listOf(SizeF(180f, 50f), SizeF(180f, 110f), SizeF(270f, 50f), SizeF(270f, 110f))
        else listOf(SizeF(110f, 50f), SizeF(220f, 50f), SizeF(110f, 160f), SizeF(220f, 160f))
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

    /** Made larger or smaller, or the launcher turned on its side for the first time: what has room is chosen again. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        work(context) { SkyWidgets.update(context, intArrayOf(id)) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        work(context) { context.container.looks.delete(ids) }
    }

    override fun onRestored(context: Context, old: IntArray, new: IntArray) {
        work(context) {
            context.container.looks.move(old, new)
            SkyWidgets.update(context, new)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SkyWidgets.ACTION_REFRESH -> work(context) { SkyWidgets.refresh(context) }
            // Weekdays and weather names in the new language.
            Intent.ACTION_LOCALE_CHANGED -> work(context) { SkyWidgets.update(context) }
            // Only when the phone was set to 12 or 24 hours, not when its clock was put right: AM and PM need their room.
            Intent.ACTION_TIME_CHANGED -> if (intent.hasExtra(EXTRA_24_HOURS)) work(context) { SkyWidgets.update(context) }
            else -> super.onReceive(context, intent)
        }
    }

    private companion object {
        /** Android's own name for it; it has no public constant. */
        const val EXTRA_24_HOURS = "android.intent.extra.TIME_PREF_24_HOUR_FORMAT"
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
