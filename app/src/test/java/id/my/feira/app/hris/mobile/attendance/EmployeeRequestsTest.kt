package id.my.feira.app.hris.mobile.attendance

import id.my.feira.app.hris.mobile.auth.MobileApiError
import id.my.feira.app.hris.mobile.auth.MobileResult
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.UUID

class EmployeeRequestsTest {
    @Test fun leaveKindsRetainTheirIdentityDespiteSharedIzinStorageType() {
        assertEquals("Cuti", leaveRequestLabel("annual_leave", "izin"))
        assertEquals("Izin", leaveRequestLabel("permission", "izin"))
        assertEquals("Sakit", leaveRequestLabel("sick_leave", "sakit"))
        assertEquals("Izin Khusus", leaveRequestLabel("special_leave", "izin"))
        assertEquals("Izin", leaveRequestLabel(null, "izin"))
        assertEquals("Sakit", leaveRequestLabel("null", "sakit"))
    }

    @Test fun fourCorrectionsAndCancelledStatusStayDistinct() {
        assertEquals(listOf("Error-In", "Error-Out", "Correct-In", "Correct-Out"),
            listOf("missing_checkin", "missing_checkout", "update_checkin", "update_checkout").map(::regularizationLabel))
        assertEquals("Dibatalkan", requestStatusLabel("cancelled"))
        assertEquals("Draft", requestStatusLabel("draft"))
        assertEquals("Status belum dikenali", requestStatusLabel("new_server_state"))
    }

    @Test fun unifiedRegularizationMappingAndReasonFormatting() {
        assertEquals("missing_checkin", resolveRegularizationType("in", "error"))
        assertEquals("missing_checkout", resolveRegularizationType("out", "error"))
        assertEquals("update_checkin", resolveRegularizationType("in", "correct"))
        assertEquals("update_checkout", resolveRegularizationType("out", "correct"))

        assertEquals("[Error device]", formatStandardizedReason("error_device"))
        assertEquals("[Error GPS]", formatStandardizedReason("error_gps"))
        assertEquals("[Error selfie]", formatStandardizedReason("error_selfie"))
        assertEquals("[Lupa]", formatStandardizedReason("forgot"))
        assertEquals("[Tidak ada device]", formatStandardizedReason("no_device"))
        assertEquals("[Lainnya] Sedang pemadaman listrik", formatStandardizedReason("other", "Sedang pemadaman listrik"))
        assertEquals(6, STANDARDIZED_REGULARIZATION_REASONS.size)
        assertEquals("Error device", STANDARDIZED_REGULARIZATION_REASONS[0].label)
        assertEquals("Error GPS", STANDARDIZED_REGULARIZATION_REASONS[1].label)
        assertEquals("Error selfie", STANDARDIZED_REGULARIZATION_REASONS[2].label)
        assertEquals("Lupa", STANDARDIZED_REGULARIZATION_REASONS[3].label)
        assertEquals("Tidak ada device", STANDARDIZED_REGULARIZATION_REASONS[4].label)
        assertEquals("Lainnya", STANDARDIZED_REGULARIZATION_REASONS[5].label)
    }

    @Test fun lostResponseAndScreenRecreationRetryExactPersistedBody() {
        var stored: String? = null
        val bodies = mutableListOf<String>()
        fun controller(success: Boolean) = EmployeeRequestSubmission(
            load = { stored }, save = { stored = it }, send = {
                assertEquals(stored, it.toString()) // durable before any network call
                bodies += it.toString()
                if (success) MobileResult.Success(JSONObject().put("id", 12))
                else MobileResult.Failure(MobileApiError("NETWORK_ERROR", "Timeout", true))
            },
        )
        val candidate = JSONObject().put("regularization_type", "update_checkout")
            .put("date", "2026-09-29").put("time", "17:00").put("reason", "UAT")
            .put("attachment_base64", "data:application/pdf;base64,JVBERg==")
        assertTrue(controller(false).submit(candidate) is MobileResult.Failure)
        assertEquals(4, UUID.fromString(JSONObject(stored!!).getString("client_event_id")).version())
        candidate.put("reason", "edited after timeout")
        assertTrue(controller(true).submit(candidate) is MobileResult.Success)
        assertEquals(bodies[0], bodies[1])
        assertEquals("", stored)
    }

    @Test fun capabilityRejectionAllowsCorrectedSubmissionWithNewId() {
        var stored: String? = null
        val ids = mutableListOf<String>()
        val controller = EmployeeRequestSubmission({ stored }, { stored = it }, {
            ids += it.getString("client_event_id")
            MobileResult.Failure(MobileApiError("CAPABILITY_DISABLED", "Tidak tersedia", false))
        })
        controller.submit(JSONObject().put("permission_type", "annual"))
        assertNull(controller.pending())
        controller.submit(JSONObject().put("permission_type", "izin"))
        assertNotEquals(ids[0], ids[1])
    }

    @Test fun processingAndConflictKeepOriginalSubmissionForReconciliation() {
        for (code in listOf("OPERATION_PROCESSING", "IDEMPOTENCY_CONFLICT")) {
            var stored: String? = null
            val controller = EmployeeRequestSubmission({ stored }, { stored = it }, {
                MobileResult.Failure(MobileApiError(code, "Periksa pengajuan", code == "OPERATION_PROCESSING"))
            })
            controller.submit(JSONObject().put("reason", "UAT"))
            assertNotNull(controller.pending())
        }
    }

    @Test fun storageFailurePreventsSubmission() {
        var sent = false
        val controller = EmployeeRequestSubmission({ null }, { error("disk full") }, {
            sent = true
            MobileResult.Success(JSONObject())
        })
        assertTrue(controller.submit(JSONObject()) is MobileResult.Failure)
        assertFalse(sent)
    }

    @Test fun failedAcknowledgementRetainsAcceptedRequestId() {
        var stored: String? = null
        val controller = EmployeeRequestSubmission({ stored }, {
            if (it.isEmpty()) error("disk full")
            stored = it
        }, { MobileResult.Success(JSONObject().put("id", 12)) })
        assertTrue(controller.submit(JSONObject()) is MobileResult.Failure)
        assertNotNull(controller.pending())
    }

    @Test fun attachmentReadStopsAtLimitAndRejectsEmptyFile() {
        val limit = 2 * 1024 * 1024
        assertEquals(limit, ByteArrayInputStream(ByteArray(limit)).readRequestAttachment().size)
        val oversized = ByteArrayInputStream(ByteArray(limit + 100))
        assertThrows(IllegalArgumentException::class.java) { oversized.readRequestAttachment() }
        assertEquals(99, oversized.available())
        assertThrows(IllegalArgumentException::class.java) { ByteArrayInputStream(byteArrayOf()).readRequestAttachment() }
    }
}
