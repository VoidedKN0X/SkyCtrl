package com.vknxworks.skyctrl.background

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.vknxworks.skyctrl.AppContainer
import com.vknxworks.skyctrl.container
import com.vknxworks.skyctrl.data.notify.NotifyLogic
import com.vknxworks.skyctrl.data.notify.NotifyState
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.weather.Alert
import com.vknxworks.skyctrl.data.weather.Zone
import com.vknxworks.skyctrl.data.weather.nowSeconds
import com.vknxworks.skyctrl.widget.SkyWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The background check ("Run in the background", off until you turn it on), as in SkyCtrl for Linux: it sleeps until
 * something is due (the next check, every 30 minutes to 12 hours, or the morning forecast), then refreshes one place
 * (the first, or the one you picked) and sends what's due. Android's JobScheduler runs it: only with a network, and
 * batched with other work when the phone is idle, so it costs very little battery. No service keeps running.
 */
object BackgroundCheck {
    private const val JOB_ID = 4201
    private val running = Mutex()

    /** Plans the next check (or cancels it when the switch is off) and takes back what shouldn't show any more.
     * [again]: from the check itself, which has to come back also while the settings can't be read. */
    fun apply(context: Context, again: Boolean = false) {
        val c = context.container
        c.appScope.launch {
            // The saved settings, not the defaults before they're read.
            c.settings.loaded.first { it }
            val s = c.settings.settings.value
            // They can't be read: a check that was planned stays, and what is shown stays too.
            if (!s.own) {
                if (again) schedule(context, 3600)
                return@launch
            }
            val js = context.getSystemService(JobScheduler::class.java)
            if (!s.background || !s.notifyCurrent) Notifier(context).cancelCurrent()
            if (!s.background) {
                js.cancel(JOB_ID)
                return@launch
            }
            val wait = NotifyLogic.nextDue(s, c.notifyState(), nowSeconds(), Zone.local()).coerceIn(60, 6 * 3600)
            schedule(context, wait)
        }
    }

    private fun schedule(context: Context, waitSecs: Long) {
        val js = context.getSystemService(JobScheduler::class.java)
        val info = JobInfo.Builder(JOB_ID, ComponentName(context, CheckJobService::class.java))
            .setMinimumLatency(waitSecs * 1000)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        runCatching { js.schedule(info) }
    }

    /** The place the notifications are about: the one you picked, else the first. */
    fun place(c: AppContainer): Place? {
        val ps = c.places.places.value
        return ps.find(c.settings.settings.value.notifyPlace) ?: ps.places.firstOrNull()
    }

    /** Refreshes the notification place and sends what's due. [test]: sends everything once (debug builds). */
    suspend fun run(context: Context, test: Boolean = false) {
        val c = context.container
        if (!running.tryLock()) return
        try {
            c.settings.loaded.first { it }
            c.places.load()
            val p = c.settings.settings.value
            // Nobody knows what to tell, or to whom.
            if (!p.own && !test) {
                SkyWidgets.update(context)
                return
            }
            val now0 = nowSeconds()
            var st = c.notifyState()
            val place = place(c)
            // Not in the check's own notes: those can't be saved without the key.
            val told = context.getSharedPreferences("told", Context.MODE_PRIVATE)
            // Said once until they open again: no warning, rain or widget can tell anything without the places.
            if (c.places.unreadable.value) {
                if (p.anyNotifications || SkyWidgets.placed(context) || p.shareWith.isNotEmpty()) {
                    if (!told.getBoolean("unreadable", false)) Notifier(context).unreadable()
                    told.edit().putBoolean("unreadable", true).apply()
                    SkyWidgets.update(context)
                    c.saveNotifyState(st.copy(lastCheck = now0))
                }
                return
            }
            if (told.contains("unreadable")) {
                Notifier(context).readable()
                told.edit().remove("unreadable").apply()
            }
            // Something has to want the weather: a notification, a widget on the home screen, or an app it is shared with.
            if (place == null || (!p.anyNotifications && !test && p.shareWith.isEmpty() && !SkyWidgets.placed(context))) {
                c.saveNotifyState(st.copy(lastCheck = now0))
                return
            }
            c.weather.refreshNow(place.id, force = true, background = true)
            st = st.copy(lastCheck = nowSeconds())
            var fc = c.weather.state(place.id).forecast
            if (fc == null) {
                c.saveNotifyState(st)
                return
            }
            c.freshWeather()
            if (DebugHooks.fakeAlert) fc = fc.copy(alerts = listOf(DebugHooks.alert()) + fc.alerts)
            val now = nowSeconds()
            val zone = c.weather.zone(place)
            val n = Notifier(context)
            if (p.notifyAlerts || test) {
                val (fresh, ids) = NotifyLogic.newAlerts(fc, p.notifyAlertLevel, st.seenAlerts, now, all = test)
                fresh.forEach { n.alert(place, it, p, zone) }
                st = st.copy(seenAlerts = ids)
            }
            if (p.notifyRain || test) {
                NotifyLogic.rainSoon(fc, now)?.let { r ->
                    if (now - st.lastRain > 2 * 3600 || test) {
                        st = st.copy(lastRain = now)
                        n.rain(place, r, p, zone)
                    }
                }
            }
            if ((p.notifyCurrent && p.background) || test) n.current(place, fc, p)
            if (p.notifyDaily || test) {
                val local = Zone.local()
                if (NotifyLogic.dailyDue(p, st, now, local) || test) {
                    st = st.copy(lastDaily = NotifyLogic.dayKey(local, now))
                    n.daily(place, fc, p)
                }
            }
            c.saveNotifyState(st)
        } finally {
            running.unlock()
            apply(context, again = true)
        }
    }
}

class CheckJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        job = scope.launch {
            runCatching { BackgroundCheck.run(applicationContext) }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        job?.cancel()
        // Asked to stop early (no network any more, low battery): plan the next one as usual.
        BackgroundCheck.apply(applicationContext, again = true)
        return false
    }
}

/** Test hooks for debug builds only (set from MainActivity's intent extras); never in a release. */
object DebugHooks {
    @Volatile
    var fakeAlert = false

    /** A made-up warning for testing (debug builds). Never shown otherwise. */
    fun alert(): Alert {
        val now = nowSeconds()
        return Alert(
            id = "skyctrl-test-alert",
            event = "Test warning for wind",
            headline = "Test warning (not real)",
            description = "This warning was made up by SkyCtrl's test mode.",
            level = 3,
            onset = now - 600,
            expires = now + 6 * 3600,
            sender = "SkyCtrl test",
            area = "Test area",
        )
    }
}
