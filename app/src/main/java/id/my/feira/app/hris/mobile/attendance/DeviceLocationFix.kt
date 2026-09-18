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
        nowElapsedMillis - elapsedRealtimeMillis in 0..MAX_AGE_MILLIS

    companion object {
        const val MAX_AGE_MILLIS = 60_000L
        internal const val MAX_SAMPLE_AGE_MILLIS = 15_000L

        internal fun fromSample(
            latitude: Double,
            longitude: Double,
            accuracy: Float,
            capturedAtMillis: Long,
            sampleElapsedMillis: Long,
            nowElapsedMillis: Long,
        ): DeviceLocationFix? {
            if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
                !longitude.isFinite() || longitude !in -180.0..180.0 ||
                !accuracy.isFinite() || accuracy < 0 ||
                capturedAtMillis <= 0 || sampleElapsedMillis < 0 ||
                nowElapsedMillis - sampleElapsedMillis !in 0..MAX_SAMPLE_AGE_MILLIS
            ) return null
            return DeviceLocationFix(latitude, longitude, accuracy, Instant.ofEpochMilli(capturedAtMillis).toString(), sampleElapsedMillis)
        }
    }
}
