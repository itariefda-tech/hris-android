package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.*
import org.junit.Test

class DeviceLocationFixTest {
    private fun sample(lat: Double = -6.0, lon: Double = 106.0, accuracy: Float = 12f,
        elapsed: Long = 90_000L, captured: Long = 1_700_000_000_000L) =
        DeviceLocationFix.fromSample(lat, lon, accuracy, captured, elapsed, 100_000L)

    @Test fun preservesSensorTimestampAccuracyAndCoordinates() {
        val fix = sample()!!
        assertEquals(-6.0, fix.latitude, 0.0)
        assertEquals(106.0, fix.longitude, 0.0)
        assertEquals(12f, fix.accuracyMeters, 0f)
        assertEquals("2023-11-14T22:13:20Z", fix.capturedAt)
        assertEquals(90_000L, fix.elapsedRealtimeMillis)
    }

    @Test fun rejectsStaleAndFutureSamplesBeforeCapture() {
        assertNotNull(sample(elapsed = 85_000L))
        assertNull(sample(elapsed = 84_999L))
        assertNull(sample(elapsed = 100_001L))
        assertNull(sample(elapsed = -1L))
    }

    @Test fun expiryUsesOriginalCaptureAgeNotTimeOfReceipt() {
        val fix = sample()!!
        assertTrue(fix.isFresh(150_000L))
        assertFalse(fix.isFresh(150_001L))
        assertFalse(fix.isFresh(89_999L))
    }

    @Test fun rejectsInvalidCoordinatesAccuracyAndTime() {
        assertNull(sample(lat = Double.NaN))
        assertNull(sample(lat = 91.0))
        assertNull(sample(lon = Double.POSITIVE_INFINITY))
        assertNull(sample(lon = -181.0))
        assertNull(sample(accuracy = Float.NaN))
        assertNull(sample(accuracy = -1f))
        assertNull(sample(captured = 0L))
    }

    @Test fun lowerAccuracyIsReportedWithoutInventingGeofencePolicy() {
        assertEquals(900f, sample(accuracy = 900f)!!.accuracyMeters, 0f)
    }
}
