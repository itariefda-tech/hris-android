package id.my.feira.app.hris.mobile.attendance

import android.os.SystemClock
import java.time.Instant

/** Capture validity only. The server owns geofence and Attendance acceptance. */
data class DeviceLocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val capturedAt: String,
    val elapsedRealtimeMillis: Long,
) {
    fun isFresh(nowElapsedMillis: Long = SystemClock.elapsedRealtime()): Boolean =
        nowElapsedMillis - elapsedRealtimeMillis in -10_000L..MAX_AGE_MILLIS

    companion object {
        const val MAX_AGE_MILLIS = 300_000L
        internal const val MAX_SAMPLE_AGE_MILLIS = 86_400_000L

        internal fun fromSample(latitude: Double, longitude: Double, accuracy: Float,
            capturedAtMillis: Long, sampleElapsedMillis: Long, nowElapsedMillis: Long): DeviceLocationFix? {
            if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
                !longitude.isFinite() || longitude !in -180.0..180.0 ||
                !accuracy.isFinite() || accuracy < 0) return null
            val validCapturedAt = if (capturedAtMillis > 0) capturedAtMillis else System.currentTimeMillis()
            val validElapsed = if (sampleElapsedMillis >= 0) sampleElapsedMillis else nowElapsedMillis
            return DeviceLocationFix(latitude, longitude, accuracy, Instant.ofEpochMilli(validCapturedAt).toString(), validElapsed)
        }
    }
}
