package id.my.feira.app.hris.mobile.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutboxTransitionsTest {
    @Test fun retryLifecycleIsAllowed() {
        assertTrue(OutboxTransitions.canMove(OutboxState.LOCAL_SAVED, OutboxState.PENDING_SYNC))
        assertTrue(OutboxTransitions.canMove(OutboxState.PENDING_SYNC, OutboxState.SYNCING))
        assertTrue(OutboxTransitions.canMove(OutboxState.SYNCING, OutboxState.RETRYING))
        assertTrue(OutboxTransitions.canMove(OutboxState.RETRYING, OutboxState.SYNCING))
        assertTrue(OutboxTransitions.canMove(OutboxState.SYNCING, OutboxState.SYNCED))
    }

    @Test fun terminalStateCannotBeResentOrCrossAccountStateIsNotImplied() {
        assertFalse(OutboxTransitions.canMove(OutboxState.SYNCED, OutboxState.SYNCING))
        assertFalse(OutboxTransitions.canMove(OutboxState.REJECTED, OutboxState.PENDING_SYNC))
    }
}
