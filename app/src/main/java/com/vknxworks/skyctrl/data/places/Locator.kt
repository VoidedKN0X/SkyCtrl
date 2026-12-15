package com.vknxworks.skyctrl.data.places

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Where you are, from Android's own location service (LocationManager: no Google location services). Only the
 * approximate location permission is asked for: weather needs no more, and SkyCtrl rounds what it gets to about
 * 100 m anyway. Read only when "Current location" is refreshed, and only after you turned it on.
 */
class Locator(private val context: Context) {
    sealed interface Fix {
        data class At(val lat: Double, val lon: Double) : Fix
        /** Location is switched off on the phone. */
        data object PhoneOff : Fix
        /** SkyCtrl isn't allowed to use it. */
        data object NotAllowed : Fix
        /** No position came in time. */
        data object NoFix : Fix
    }

    fun allowed(): Boolean = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** One fix: where you are now (within 30 seconds), else the phone's last known position. */
    suspend fun current(): Fix {
        if (!allowed()) return Fix.NotAllowed
        val lm = context.getSystemService(LocationManager::class.java) ?: return Fix.NoFix
        if (!lm.isLocationEnabled) return Fix.PhoneOff
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        return try {
            for (p in providers) {
                val loc = withTimeoutOrNull(if (p == LocationManager.GPS_PROVIDER) 30_000L else 15_000L) { one(lm, p) }
                if (loc != null) return Fix.At(loc.latitude, loc.longitude)
            }
            val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (last != null) Fix.At(last.latitude, last.longitude) else Fix.NoFix
        } catch (e: SecurityException) {
            // Not allowed in the background (only "while using the app"): the last known spot still works.
            Fix.NotAllowed
        }
    }

    private suspend fun one(lm: LocationManager, provider: String): Location? = suspendCancellableCoroutine { cont ->
        val cancel = CancellationSignal()
        cont.invokeOnCancellation { cancel.cancel() }
        try {
            lm.getCurrentLocation(provider, cancel, context.mainExecutor) { loc -> if (cont.isActive) cont.resume(loc) }
        } catch (e: SecurityException) {
            if (cont.isActive) cont.resume(null)
        } catch (e: IllegalArgumentException) {
            if (cont.isActive) cont.resume(null)
        }
    }
}
