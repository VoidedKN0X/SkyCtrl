package com.vknxworks.skyctrl

import android.content.Context
import com.vknxworks.skyctrl.background.BackgroundCheck
import com.vknxworks.skyctrl.background.Notifier
import com.vknxworks.skyctrl.data.crypto.DataKeyStore
import com.vknxworks.skyctrl.data.crypto.KeystoreWrapper
import com.vknxworks.skyctrl.data.crypto.SealedStore
import com.vknxworks.skyctrl.data.lock.LockReset
import com.vknxworks.skyctrl.data.lock.LockVault
import com.vknxworks.skyctrl.data.notify.NotifyState
import com.vknxworks.skyctrl.data.places.Locator
import com.vknxworks.skyctrl.data.places.PlacesRepository
import com.vknxworks.skyctrl.data.share.WeatherShare
import com.vknxworks.skyctrl.data.settings.SettingsRepository
import com.vknxworks.skyctrl.data.weather.WeatherRepository
import com.vknxworks.skyctrl.ui.lock.AppLock
import com.vknxworks.skyctrl.widget.SkyWidgets
import com.vknxworks.skyctrl.widget.WidgetLooks
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.vknxworks.skyctrl.data.share.KvaesitsoShare
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /**
     * Background work that outlives a screen (saving places and settings, refreshing). A failure there (for example a
     * full disk) must never close the app, so it's dropped here instead of crashing.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope)

    /**
     * The key your places and the kept forecasts are encrypted with at rest. Nothing is asked of the phone's secure
     * hardware here: that happens on a background thread, the first time a file is read or saved.
     */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("skyctrl_data_at_rest"))

    /** Your places (encrypted at rest). */
    val places = PlacesRepository(context.filesDir, dataKeys, appScope, onNotSaved = {
        android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(context, R.string.not_saved, android.widget.Toast.LENGTH_LONG).show() }
    })

    /** How each widget on the home screen looks. */
    val looks = WidgetLooks(File(context.filesDir, "widgets"))

    val locator = Locator(context)

    /** The forecasts of your places, kept for offline use (encrypted at rest). */
    val weather = WeatherRepository(context.noBackupFilesDir, dataKeys, places, locator, { settings.settings.value }, appScope)

    private val notifyStore = SealedStore(File(context.noBackupFilesDir, "notify-state.json"), dataKeys)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** What the background check remembers between runs. Off the main thread. */
    suspend fun notifyState(): NotifyState = withContext(Dispatchers.IO) {
        // While the key isn't there: what this run of the app knows (a warning comes twice at most, after a restart).
        lastNotifyState ?: notifyStore.read().bytes?.let { runCatching { json.decodeFromString(NotifyState.serializer(), String(it, Charsets.UTF_8)) }.getOrNull() } ?: NotifyState()
    }

    @Volatile private var lastNotifyState: NotifyState? = null

    suspend fun saveNotifyState(s: NotifyState) = withContext(Dispatchers.IO) {
        lastNotifyState = s
        notifyStore.write(json.encodeToString(NotifyState.serializer(), s).toByteArray(Charsets.UTF_8))
    }

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "skyctrl")

    /** Turns the app lock on with [pin]. */
    suspend fun enableLock(pin: String) {
        // Unlocked first, so the lock screen doesn't flash up while the PIN is being saved.
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    /** After the PIN was confirmed. Nothing is sealed with the lock here. Throws, still on, when it can't or the app locked. */
    fun disableLock() = vault.turnOff()

    /**
     * The key behind the PIN can't be used any more and the fingerprint doesn't open the lock either. Unlike "Forgot
     * PIN?" everything stays: nothing is encrypted with that key. The old lock stays until [pin] is saved, so cut off
     * before that, this can be done again.
     */
    suspend fun replaceLostLock(pin: String): Unit = withContext(Dispatchers.Default) { vault.setUp(pin) }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects (your places and their kept forecasts) and every setting are deleted and the lock turned off.
     * Started here, finished by the next start of the app ([LockReset]).
     */
    fun forgetEverything() = LockReset.start(appScope, context, vault)

    fun onLocked() {
        vault.close()
    }

    fun onUnlocked() {
        AppLock.markUnlocked()
    }

    /** Fresh weather, or something about how it's shown changed: the widgets follow, and the apps you share it with get it. */
    suspend fun freshWeather() {
        runCatching { SkyWidgets.update(context) }
        val place = BackgroundCheck.place(this) ?: return
        weather.state(place.id).forecast?.let { f -> runCatching { WeatherShare.send(context, place, f, settings.settings.value) } }
    }

    init {
        AppLock.onLocked = { onLocked() }
        // When the app itself refreshes the notification place, the "current weather" notification follows.
        appScope.launch {
            combine(settings.settings, places.places, weather.states) { s, ps, st ->
                if (!s.background || !s.notifyCurrent) return@combine null
                val place = ps.find(s.notifyPlace) ?: ps.places.firstOrNull() ?: return@combine null
                val f = st[place.id]?.forecast ?: return@combine null
                Triple(place, f, s)
            }.distinctUntilChanged { a, b -> a?.second?.fetched == b?.second?.fetched && a?.first == b?.first && a?.third == b?.third }
                .collect { t -> if (t != null) Notifier(context).current(t.first, t.second, t.third) }
        }
        // Settings that can be read again: the background check is planned as they say.
        appScope.launch {
            settings.loaded.first { it }
            settings.settings.map { it.own }.distinctUntilChanged().drop(1).collect { own -> if (own) BackgroundCheck.apply(context) }
        }
        // The weather source for Kvaesitso exists only while it is switched on.
        appScope.launch {
            settings.loaded.first { it }
            settings.settings.filter { it.own }.map { it.kvaesitso }.distinctUntilChanged().collect { on -> runCatching { KvaesitsoShare.apply(context, on) } }
        }
        // The widgets and the apps you share the weather with follow what the app itself fetches and shows.
        appScope.launch {
            settings.loaded.first { it }
            places.ready.first { it }
            combine(settings.settings, places.places, weather.states) { s, ps, st ->
                val place = ps.find(s.notifyPlace) ?: ps.places.firstOrNull()
                // Everything a widget shows depends on: the place, its forecast, the units and "Hide in widgets".
                listOf(place?.id, place?.let { it.nickname ?: it.name }, place?.let { st[it.id]?.forecast?.fetched }, s.tempUnit, s.clock, s.hideInWidgets, s.shareWith)
            }.distinctUntilChanged().collect { freshWeather() }
        }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as SkyCtrlApp).container
