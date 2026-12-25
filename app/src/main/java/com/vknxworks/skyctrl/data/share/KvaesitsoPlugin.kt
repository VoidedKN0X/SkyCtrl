package com.vknxworks.skyctrl.data.share

import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import com.vknxworks.skyctrl.R
import com.vknxworks.skyctrl.SkyCtrlApp
import com.vknxworks.skyctrl.background.BackgroundCheck
import com.vknxworks.skyctrl.data.weather.Cond
import com.vknxworks.skyctrl.data.weather.Forecast
import com.vknxworks.skyctrl.ui.weather.Fmt
import com.vknxworks.skyctrl.data.weather.nowSeconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import kotlin.math.roundToInt

/** A Kvaesitso launcher on the phone. [approval] is what's kept when you switch it on: its package and certificate. */
data class Launcher(val label: String, val approval: String)

/**
 * The weather source for the Kvaesitso launcher (its plugin interface, written here without its SDK: three small
 * calls and one table). Off until you switch it on: the provider in the manifest is disabled until then, so no app
 * can even see it. Only the launcher you switched on gets an answer, recognised by its package and its certificate.
 *
 * It only reads: the forecast SkyCtrl already has of the place your notifications are about. Nothing is fetched, and
 * nothing of SkyCtrl runs besides that one answer. `managedLocation` says that SkyCtrl picks the place, so there are
 * no coordinates in the answer; if the launcher sends any with its question, they are not read.
 */
object KvaesitsoShare {
    /** The launcher's own builds: from its releases and F-Droid, and its nightly build. */
    private val PACKAGES = listOf("de.mm20.launcher2.release", "de.mm20.launcher2.nightly")

    fun launchers(context: Context): List<Launcher> = PACKAGES.mapNotNull { pkg ->
        runCatching {
            val pm = context.packageManager
            val info = pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
            val cert = info.signingInfo!!.apkContentsSigners.first().toByteArray()
            Launcher(info.applicationInfo!!.loadLabel(pm).toString().take(60), approval(pkg, cert))
        }.getOrNull()
    }

    internal fun approval(pkg: String, cert: ByteArray): String =
        pkg + "/" + MessageDigest.getInstance("SHA-256").digest(cert).toHexString()

    /** Is [caller] one of the [approved] launchers? [signedBy] tells whether a package has a certificate (SHA-256). */
    internal fun allowed(caller: String?, approved: Set<String>, signedBy: (String, ByteArray) -> Boolean): Boolean {
        val entry = approved.firstOrNull { caller != null && it.substringBefore('/') == caller } ?: return false
        val cert = runCatching { entry.substringAfter('/').hexToByteArray() }.getOrNull() ?: return false
        return cert.size == 32 && signedBy(entry.substringBefore('/'), cert)
    }

    /** The provider exists for other apps only while a launcher is switched on. */
    fun apply(context: Context, approved: Set<String>) {
        val pm = context.packageManager
        val me = ComponentName(context, KvaesitsoPlugin::class.java)
        val want = if (approved.isEmpty()) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        if (pm.getComponentEnabledSetting(me) != want) pm.setComponentEnabledSetting(me, want, PackageManager.DONT_KILL_APP)
    }

    /** The columns of the launcher's weather table, in the order of [rows]. */
    internal val COLUMNS = arrayOf(
        "timestamp", "created_at", "temperature", "temperature_min", "temperature_max", "pressure", "humidity",
        "wind_speed", "wind_direction", "precipitation", "rain_probability", "clouds", "uv_index", "location",
        "provider", "provider_url", "night", "icon", "condition",
    )
    private const val HOURS = 7 * 24

    /** The launcher's place search: its own columns, the coordinates always empty. */
    internal val PLACE_COLUMNS = arrayOf("id", "lat", "lon", "name")
    internal fun place(name: String): Array<Any?> = arrayOf("skyctrl", null, null, name)

    /** One row per hour, from the current one on. Kelvin, m/s, hPa, mm, percent, milliseconds; unknown stays empty. */
    internal fun rows(location: String, fc: Forecast, now: Long, condition: (Cond) -> String): List<Array<Any?>> {
        val days = fc.daily.sortedBy { it.time }
        val (name, url) = if (fc.source == "met") "SkyCtrl (MET Norway)" to "https://www.met.no" else "SkyCtrl (Open-Meteo)" to "https://open-meteo.com"
        return fc.hoursFrom(now).take(HOURS).map { h ->
            val day = days.lastOrNull { it.time <= h.time }?.takeIf { h.time - it.time < 25 * 3600 }
            arrayOf(
                h.time * 1000, fc.fetched * 1000, h.temp + KELVIN, day?.let { it.min + KELVIN }, day?.let { it.max + KELVIN },
                h.pressure, h.humidity?.roundToInt(), h.wind / 3.6, h.windDir, h.precip, h.precipProb?.roundToInt(),
                h.cloud?.roundToInt(), h.uv, location, name, url, if (h.day) 0 else 1, icon(h.cond), condition(h.cond),
            )
        }
    }

    private const val KELVIN = 273.15

    internal fun icon(c: Cond): String = when (c) {
        Cond.Clear -> "Clear"
        Cond.MostlyClear, Cond.PartlyCloudy -> "PartlyCloudy"
        Cond.Cloudy -> "Overcast"
        Cond.Fog -> "Fog"
        Cond.Drizzle, Cond.LightRain -> "LightRain"
        Cond.Rain, Cond.Showers -> "Rain"
        Cond.HeavyRain -> "HeavyRain"
        Cond.FreezingDrizzle, Cond.FreezingRain, Cond.Sleet -> "Sleet"
        Cond.LightSnow, Cond.Snow, Cond.HeavySnow, Cond.SnowShowers -> "Snow"
        Cond.Thunder -> "Thunderstorm"
        Cond.Hail -> "Hail"
    }
}

/** What Kvaesitso talks to; see [KvaesitsoShare]. Read-only. */
class KvaesitsoPlugin : ContentProvider() {
    override fun onCreate() = true

    /** The app, once it has started (this can be asked a moment before that) and read its settings and places. */
    private fun container() = (context?.applicationContext as? SkyCtrlApp)?.let { app ->
        var tries = 0
        while (!app.started && tries++ < 100) Thread.sleep(20)
        if (app.started) app.container else null
    }

    private suspend fun check(c: com.vknxworks.skyctrl.AppContainer) {
        c.settings.loaded.first { it }
        val ok = KvaesitsoShare.allowed(callingPackage, c.settings.settings.value.kvaesitso) { pkg, cert ->
            c.context.packageManager.hasSigningCertificate(pkg, cert, PackageManager.CERT_INPUT_SHA256)
        }
        // The launcher reads this as "not allowed yet".
        if (!ok) throw SecurityException("Not switched on in SkyCtrl")
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != "getType" && method != "getState" && method != "getConfig") return null
        val c = container() ?: return null
        return runBlocking {
            withTimeoutOrNull(5_000) {
                check(c)
                Bundle().apply {
                    when (method) {
                        "getType" -> putString("type", "Weather")
                        "getConfig" -> {
                            putLong("minUpdateInterval", 30 * 60 * 1000L)
                            putBoolean("managedLocation", true)
                        }
                        "getState" -> {
                            c.places.load()
                            putString("type", "Ready")
                            putString("text", BackgroundCheck.place(c)?.let { Fmt.placeTitle(c.context, it) } ?: c.context.getString(if (c.places.unreadable.value) R.string.widget_unreadable else R.string.kvaesitso_no_place))
                        }
                    }
                }
            }
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val c = container() ?: return null
        return runBlocking {
            withTimeoutOrNull(10_000) {
                check(c)
                val table = uri.pathSegments.singleOrNull()
                if (table != "forecasts" && table != "locations") return@withTimeoutOrNull null
                c.places.load()
                val place = BackgroundCheck.place(c) ?: return@withTimeoutOrNull null
                // The launcher won't ask for weather before it has a location of its own or a place picked in its
                // search. Whatever is typed there, SkyCtrl offers its place: a name and a fixed id, no coordinates.
                if (table == "locations") {
                    return@withTimeoutOrNull MatrixCursor(KvaesitsoShare.PLACE_COLUMNS, 1).apply { addRow(KvaesitsoShare.place(Fmt.placeTitle(c.context, place))) }
                }
                c.weather.ensureLoaded(place.id)
                val fc = c.weather.state(place.id).forecast ?: return@withTimeoutOrNull null
                val rows = KvaesitsoShare.rows(Fmt.placeTitle(c.context, place), fc, nowSeconds()) { c.context.getString(Fmt.cond(it)) }
                // No answer keeps what the launcher has; an empty table would clear it.
                if (rows.isEmpty()) null else MatrixCursor(KvaesitsoShare.COLUMNS, rows.size).apply { rows.forEach { addRow(it) } }
            }
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
}
