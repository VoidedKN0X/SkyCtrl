package com.vknxworks.skyctrl.data.weather

import com.vknxworks.skyctrl.data.api.ApiException
import com.vknxworks.skyctrl.data.api.Failure
import com.vknxworks.skyctrl.data.api.Geocode
import com.vknxworks.skyctrl.data.api.Met
import com.vknxworks.skyctrl.data.api.MeteoAlarm
import com.vknxworks.skyctrl.data.api.OpenMeteo
import com.vknxworks.skyctrl.data.crypto.DataKeyStore
import com.vknxworks.skyctrl.data.crypto.SealedStore
import com.vknxworks.skyctrl.data.places.Locator
import com.vknxworks.skyctrl.data.places.Place
import com.vknxworks.skyctrl.data.places.PlacesRepository
import com.vknxworks.skyctrl.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

/** What's known for one place: its last forecast, whether it's being fetched, and why the last refresh failed. */
data class PlaceState(val forecast: Forecast? = null, val loading: Boolean = false, val error: Failure? = null)

/**
 * Forecasts for your places: the last one of each is kept (encrypted at rest), so it shows offline and at once on
 * start, and fetched again when it's older than 15 minutes or you ask. One refresh gets the forecast from the source
 * you picked, air quality and pollen from Open-Meteo, and warnings from MeteoAlarm.
 */
class WeatherRepository(
    private val dir: File,
    private val keys: DataKeyStore,
    private val places: PlacesRepository,
    private val locator: Locator,
    private val settings: () -> AppSettings,
    private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val forecastDir = File(dir, "forecasts")
    private val running = HashSet<String>()

    private val _states = MutableStateFlow<Map<String, PlaceState>>(emptyMap())
    val states: StateFlow<Map<String, PlaceState>> = _states.asStateFlow()

    private fun store(id: String): SealedStore {
        val safe = id.filter { it.isLetterOrDigit() && it.code < 128 || it == '-' || it == '_' }
        return SealedStore(File(forecastDir, "$safe.json"), keys)
    }

    /** Reads the kept forecast of [id] the first time it's asked for. */
    suspend fun ensureLoaded(id: String) {
        if (_states.value.containsKey(id)) return
        val f = withContext(Dispatchers.IO) {
            store(id).read().bytes?.let { runCatching { json.decodeFromString(Forecast.serializer(), String(it, Charsets.UTF_8)) }.getOrNull()?.sanitized() }
        }
        _states.update { m -> if (m.containsKey(id)) m else m + (id to PlaceState(forecast = f)) }
    }

    fun state(id: String): PlaceState = _states.value[id] ?: PlaceState()

    private fun set(id: String, f: (PlaceState) -> PlaceState) = _states.update { m -> m + (id to f(m[id] ?: PlaceState())) }

    /** Forgets a removed place's forecast. */
    fun forget(id: String) {
        _states.update { it - id }
        scope.launch(Dispatchers.IO) { store(id).run { asides().values.forEach { it.delete() }; delete() } }
    }

    /** Clears every kept forecast (Settings → "Clear saved forecasts"). */
    fun clearAll() {
        _states.value = emptyMap()
        scope.launch(Dispatchers.IO) { forecastDir.deleteRecursively() }
    }

    suspend fun isStale(id: String, now: Long = nowSeconds()): Boolean {
        ensureLoaded(id)
        val f = state(id).forecast ?: return true
        return now - f.fetched > FRESH_SECS || f.source != settings().source
    }

    /** Refreshes in the background when stale (or always with [force]); [done] gets whether it worked. */
    fun refresh(id: String, force: Boolean, done: (Boolean) -> Unit = {}) {
        scope.launch {
            val ok = refreshNow(id, force)
            withContext(Dispatchers.Main) { done(ok) }
        }
    }

    /** Refreshes [id] now when stale (or always with [force]). [background]: from the background check. */
    suspend fun refreshNow(id: String, force: Boolean, background: Boolean = false): Boolean {
        if (!force && !isStale(id)) return true
        synchronized(running) { if (!running.add(id)) return true }
        ensureLoaded(id)
        set(id) { it.copy(loading = true) }
        try {
            val f = fetchPlace(id, background)
            withContext(Dispatchers.IO) { store(id).write(json.encodeToString(Forecast.serializer(), f).toByteArray(Charsets.UTF_8)) }
            set(id) { PlaceState(forecast = f) }
            return true
        } catch (e: Exception) {
            val failure = (e as? ApiException)?.failure ?: Failure.NETWORK
            set(id) { it.copy(loading = false, error = failure) }
            return false
        } finally {
            synchronized(running) { running.remove(id) }
        }
    }

    /** Finds out where you are for "Current location" (when you allow it), moving it when you've moved. */
    private suspend fun locateHere(background: Boolean) {
        if (!settings().useLocation) throw ApiException(Failure.LOCATION_OFF_APP)
        fun lastKnownOr(f: Failure) {
            val p = places.find(Place.HERE)
            if (p == null || (p.lat == 0.0 && p.lon == 0.0)) throw ApiException(f)
        }
        // In the background Android only lets SkyCtrl ask while it's open: the last known spot.
        if (background) return lastKnownOr(Failure.NO_LOCATION)
        when (val fix = locator.current()) {
            is Locator.Fix.At -> places.update { ps -> ps.movedHere(fix.lat, fix.lon) ?: ps }
            Locator.Fix.PhoneOff -> throw ApiException(Failure.LOCATION_OFF_PHONE)
            Locator.Fix.NotAllowed -> throw ApiException(Failure.LOCATION_OFF_APP)
            Locator.Fix.NoFix -> lastKnownOr(Failure.NO_LOCATION)
        }
    }

    /** Looks up what warnings need (the NUTS region, and the country for "Current location"). */
    private suspend fun fillRegion(p0: Place): Place {
        var p = p0
        val europe = p.countryCode.isEmpty() || MeteoAlarm.feedFor(p.countryCode) != null
        if (p.nuts == null && europe) {
            // Outside the EU's regions: remember that it was looked up (an empty code).
            val found = runCatching { Geocode.nuts(p.lat, p.lon) ?: "" }.getOrNull() ?: return p
            if (p.countryCode.isEmpty() && found.length >= 2) {
                p = p.copy(countryCode = when (val c = found.substring(0, 2)) {
                    "EL" -> "GR"
                    "UK" -> "GB"
                    else -> c
                })
            }
            p = p.copy(nuts = found)
            val (id, cc) = p.id to p.countryCode
            places.update { ps -> ps.copy(places = ps.places.map { if (it.id == id) it.copy(nuts = found, countryCode = cc) else it }) }
        }
        return p
    }

    private suspend fun fetchPlace(id: String, background: Boolean): Forecast {
        places.load()
        if (id == Place.HERE) locateHere(background)
        val found = places.find(id) ?: throw ApiException(Failure.PLACE_GONE)
        if (found.isHere && found.lat == 0.0 && found.lon == 0.0) throw ApiException(Failure.NO_LOCATION)
        val place = fillRegion(found)
        val p = settings()
        val now = nowSeconds()
        val old = state(id).forecast
        val (lat, lon) = place.lat to place.lon
        var f = coroutineScope {
            val main = async {
                if (p.source == "met") {
                    Met.forecast(lat, lon, place.tz, now).copy(minutely = runCatching { OpenMeteo.nowcast(lat, lon) }.getOrDefault(emptyList()))
                } else {
                    OpenMeteo.forecast(lat, lon, now)
                }
            }
            val air = async { if (p.airQuality) runCatching { OpenMeteo.air(lat, lon, now) }.getOrNull() else null }
            val alerts = async { if (p.alertsShown) runCatching { MeteoAlarm.alerts(place, language(), now) } else Result.success(emptyList()) }
            val f = main.await()
            val a = alerts.await()
            f.copy(air = air.await(), alerts = a.getOrDefault(emptyList()), alertsFailed = a.isFailure)
        }
        // A failed alert check keeps the warnings we had.
        if (f.alertsFailed && old != null) f = f.copy(alerts = old.alerts)
        if (f.tz.isEmpty() && place.tz.isNotEmpty()) f = f.copy(tz = place.tz)
        return f.sanitized()
    }

    /** The place's time zone, preferring the forecast's own. */
    fun zone(place: Place): Zone {
        val f = state(place.id).forecast
        return when {
            f != null && f.tz.isNotEmpty() -> Zone.of(f.tz, f.utcOffset)
            place.tz.isEmpty() -> Zone.local()
            else -> Zone.of(place.tz, 0)
        }
    }

    companion object {
        /** Fetched again when older than this (when you look at it). */
        const val FRESH_SECS = 15 * 60L

        /** The app's language for the services (place names, warnings): nl, fr, de or en. */
        fun language(): String = Locale.getDefault().language.takeIf { it in listOf("nl", "fr", "de") } ?: "en"
    }
}
