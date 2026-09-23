package id.my.feira.app.hris.mobile.sync

/** Local transport lifecycle only; it never expresses Attendance business decisions. */
enum class OutboxState {
    LOCAL_SAVED,
    PENDING_SYNC,
    SYNCING,
    RETRYING,
    SYNCED,
    REJECTED,
    CONFLICT,
    EXPIRED,
    ;

    val isTerminal: Boolean get() = this in setOf(SYNCED, REJECTED, CONFLICT, EXPIRED)
    val isPending: Boolean get() = !isTerminal
}

object OutboxTransitions {
    private val terminal = setOf(OutboxState.SYNCED, OutboxState.REJECTED, OutboxState.CONFLICT, OutboxState.EXPIRED)

    fun canMove(from: OutboxState, to: OutboxState): Boolean = when {
        from in terminal -> false
        from == OutboxState.LOCAL_SAVED -> to == OutboxState.PENDING_SYNC || to == OutboxState.EXPIRED
        from == OutboxState.PENDING_SYNC || from == OutboxState.RETRYING -> to == OutboxState.SYNCING || to == OutboxState.EXPIRED
        from == OutboxState.SYNCING -> to in setOf(OutboxState.RETRYING, OutboxState.SYNCED, OutboxState.REJECTED, OutboxState.CONFLICT, OutboxState.EXPIRED)
        else -> false
    }

    fun requireMove(from: OutboxState, to: OutboxState) {
        require(canMove(from, to)) { "Invalid outbox transition: $from -> $to" }
    }
}
