package id.my.feira.app.hris.mobile.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class OutboxWorkTest {
    @Test fun backoffIsBoundedAndGrows() {
        val first = OutboxBackoff.delayMs(0, 7)
        val later = OutboxBackoff.delayMs(5, 7)
        assertTrue(first in 30_000L..37_500L)
        assertTrue(later > first)
        assertTrue(OutboxBackoff.delayMs(99, Int.MAX_VALUE) <= 21_600_000L)
    }

    @Test fun workNameIsStableAndAccountIsolated() {
        val first = OutboxWorkName.forAccount("usr_alpha")
        assertEquals(first, OutboxWorkName.forAccount("usr_alpha"))
        assertNotEquals(first, OutboxWorkName.forAccount("usr_beta"))
        assertTrue(first.startsWith("hris-outbox-"))
    }

    @Test fun onlySyntheticOperationConstantIsExposed() {
        assertEquals("synthetic.echo", OutboxRepository.SYNTHETIC_OPERATION)
        assertThrows(IllegalArgumentException::class.java) { OutboxWorkName.forAccount("employee@example.test") }
    }
}
