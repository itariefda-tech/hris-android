package id.my.feira.app.hris.mobile.attendance

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val LOCATION_TIMEOUT_MILLIS = 15_000L
internal const val LOCATION_TIMEOUT_SECONDS = LOCATION_TIMEOUT_MILLIS / 1000

internal fun hasPreciseLocation(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** Foreground only. Prefer fused sensors; do not require a satellite-only fix. */
internal suspend fun captureForegroundLocation(context: Context): DeviceLocationFix {
    check(hasPreciseLocation(context)) { "Izinkan lokasi presisi untuk mengambil GPS." }
    val manager = context.getSystemService(LocationManager::class.java)
        ?: error("Layanan lokasi tidak tersedia pada perangkat ini.")
    check(LocationManagerCompat.isLocationEnabled(manager)) {
        "Lokasi belum aktif. Aktifkan Lokasi di pengaturan perangkat lalu coba lagi."
    }

    // Coba periksa lokasi terakhir yang tersimpan di sistem secara instan (0-50ms)
    val cached = getFastCachedLocation(context, manager)
    if (cached != null) return cached

    val fix = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
        coroutineScope {
            val fused = async { captureFusedLocation(context) }
            val platform = async { capturePlatformLocation(manager) }
            try {
                select<DeviceLocationFix?> {
                    fused.onAwait { it ?: platform.await() }
                    platform.onAwait { it ?: fused.await() }
                }
            } finally {
                fused.cancel()
                platform.cancel()
            }
        }
    }
    check(hasPreciseLocation(context)) { "Izin lokasi berubah. Izinkan lokasi presisi lalu coba lagi." }
    check(LocationManagerCompat.isLocationEnabled(manager)) { "Lokasi dimatikan. Aktifkan Lokasi lalu coba lagi." }
    return fix
        ?: getFastCachedLocation(context, manager)
        ?: error("Lokasi belum diperoleh. Pastikan Lokasi dan Akurasi Lokasi Google aktif, lalu coba lagi.")
}

@SuppressLint("MissingPermission")
private suspend fun getFastCachedLocation(context: Context, manager: LocationManager): DeviceLocationFix? {
    if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS) {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val fusedLast = suspendCancellableCoroutine<Location?> { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
        }
        val fix = fusedLast?.toDeviceFix()
        if (fix != null) return fix
    }
    val enabled = manager.getProviders(true)
    for (provider in listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "passive")) {
        if (provider in enabled) {
            try {
                val loc = manager.getLastKnownLocation(provider)
                val fix = loc?.toDeviceFix()
                if (fix != null) return fix
            } catch (_: Exception) {}
        }
    }
    return null
}

@SuppressLint("MissingPermission") // Precise permission checked at entry; revocation propagates.
private suspend fun captureFusedLocation(context: Context): DeviceLocationFix? {
    if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) return null
    val cancellation = CancellationTokenSource()
    try {
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancellation.cancel() }
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setGranularity(Granularity.GRANULARITY_FINE)
                .setMaxUpdateAgeMillis(120_000L) // Memperbolehkan lokasi fresh yang tersedia dari sistem
                .setDurationMillis(LOCATION_TIMEOUT_MILLIS)
                .build()
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(request, cancellation.token)
                .addOnSuccessListener { location ->
                    if (continuation.isActive) continuation.resume(location?.toDeviceFix())
                }
                .addOnFailureListener { failure ->
                    if (continuation.isActive) {
                        if (failure is SecurityException) continuation.resumeWithException(failure)
                        else continuation.resume(null) // Platform acquisition remains available.
                    }
                }
                .addOnCanceledListener { if (continuation.isActive) continuation.resume(null) }
        }
    } finally {
        cancellation.cancel()
    }
}

@SuppressLint("MissingPermission")
private suspend fun capturePlatformLocation(manager: LocationManager): DeviceLocationFix? {
    // "fused" is optional, including on devices without Play services.
    val enabled = manager.getProviders(true)
    val providers = listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "passive")
        .filter { it in enabled }
    if (providers.isEmpty()) return null
    var listener: LocationListener? = null
    try {
        return suspendCancellableCoroutine { continuation ->
            val activeProviders = mutableSetOf<String>()
            val callback = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val fix = location.toDeviceFix() ?: return
                    if (continuation.isActive) continuation.resume(fix)
                }
                override fun onProviderDisabled(provider: String) {
                    activeProviders.remove(provider)
                    if (activeProviders.isEmpty() && continuation.isActive) continuation.resume(null)
                }
                override fun onProviderEnabled(provider: String) = Unit
                @Deprecated("Legacy provider callback")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            listener = callback
            for (provider in providers) {
                try {
                    manager.requestLocationUpdates(provider, 1_000L, 0f, callback, Looper.getMainLooper())
                    activeProviders.add(provider)
                } catch (_: IllegalArgumentException) {
                    // A disappearing/unsupported provider must not disable the others.
                }
            }
            if (activeProviders.isEmpty() && continuation.isActive) continuation.resume(null)
        }
    } finally {
        listener?.let { manager.removeUpdates(it) }
    }
}

private fun Location.toDeviceFix(): DeviceLocationFix? {
    val acc = if (hasAccuracy()) accuracy else 25.0f
    return DeviceLocationFix.fromSample(
        latitude = latitude,
        longitude = longitude,
        accuracy = acc,
        capturedAtMillis = if (time > 0) time else System.currentTimeMillis(),
        sampleElapsedMillis = SystemClock.elapsedRealtime(),
        nowElapsedMillis = SystemClock.elapsedRealtime()
    )
}
