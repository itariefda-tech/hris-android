package id.my.feira.app.hris.mobile.sync

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class OutboxConverters {
    @TypeConverter fun stateToString(value: OutboxState): String = value.name
    @TypeConverter fun stringToState(value: String): OutboxState = OutboxState.valueOf(value)
}

@Entity(tableName = "mobile_outbox_events")
data class OutboxEventEntity(
    @PrimaryKey val clientEventId: String,
    val accountScope: String,
    val operationType: String,
    val requestJson: String,
    val state: OutboxState,
    val attemptCount: Int,
    val nextAttemptAtEpochMs: Long,
    val leaseUntilEpochMs: Long?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Dao
interface OutboxDao {
    @Query("SELECT * FROM mobile_outbox_events WHERE accountScope=:accountScope ORDER BY createdAtEpochMs DESC LIMIT 30")
    fun recent(accountScope: String): List<OutboxEventEntity>

    @Query("SELECT COUNT(*) FROM mobile_outbox_events WHERE accountScope=:accountScope AND state IN ('LOCAL_SAVED','PENDING_SYNC','RETRYING','SYNCING')")
    fun pendingCount(accountScope: String): Int

    @Query("UPDATE mobile_outbox_events SET state='PENDING_SYNC' WHERE accountScope=:accountScope AND state='LOCAL_SAVED'")
    fun recoverLocal(accountScope: String): Int

    @Query("UPDATE mobile_outbox_events SET requestJson=:encoded WHERE clientEventId=:eventId AND accountScope=:accountScope")
    fun updatePayload(eventId: String, accountScope: String, encoded: String): Int
    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(event: OutboxEventEntity)

    @Query("SELECT * FROM mobile_outbox_events WHERE accountScope = :accountScope AND state IN ('PENDING_SYNC', 'RETRYING') AND nextAttemptAtEpochMs <= :nowEpochMs ORDER BY createdAtEpochMs LIMIT :limit")
    fun due(accountScope: String, nowEpochMs: Long, limit: Int): List<OutboxEventEntity>

    @Query("UPDATE mobile_outbox_events SET state = :toState, leaseUntilEpochMs = :leaseUntilEpochMs, updatedAtEpochMs = :nowEpochMs WHERE clientEventId = :clientEventId AND accountScope = :accountScope AND state = :fromState")
    fun compareAndSetState(clientEventId: String, accountScope: String, fromState: OutboxState, toState: OutboxState, leaseUntilEpochMs: Long?, nowEpochMs: Long): Int

    @Query("UPDATE mobile_outbox_events SET state = 'RETRYING', attemptCount = attemptCount + 1, nextAttemptAtEpochMs = :nextAttemptAtEpochMs, leaseUntilEpochMs = NULL, updatedAtEpochMs = :nowEpochMs WHERE clientEventId = :clientEventId AND accountScope = :accountScope AND state = 'SYNCING'")
    fun scheduleRetry(clientEventId: String, accountScope: String, nextAttemptAtEpochMs: Long, nowEpochMs: Long): Int

    @Query("UPDATE mobile_outbox_events SET state = 'RETRYING', attemptCount = attemptCount + 1, nextAttemptAtEpochMs = :nowEpochMs, leaseUntilEpochMs = NULL, updatedAtEpochMs = :nowEpochMs WHERE accountScope = :accountScope AND state = 'SYNCING' AND leaseUntilEpochMs IS NOT NULL AND leaseUntilEpochMs <= :nowEpochMs")
    fun recoverExpiredLeases(accountScope: String, nowEpochMs: Long): Int

    @Query("UPDATE mobile_outbox_events SET state = :terminalState, leaseUntilEpochMs = NULL, updatedAtEpochMs = :nowEpochMs WHERE clientEventId = :clientEventId AND accountScope = :accountScope AND state = 'SYNCING' AND :terminalState IN ('SYNCED', 'REJECTED', 'CONFLICT', 'EXPIRED')")
    fun completeTerminal(clientEventId: String, accountScope: String, terminalState: OutboxState, nowEpochMs: Long): Int

    @Query("DELETE FROM mobile_outbox_events WHERE accountScope = :accountScope AND state IN ('SYNCED', 'REJECTED', 'CONFLICT', 'EXPIRED') AND updatedAtEpochMs < :olderThanEpochMs")
    fun deleteExpiredTerminal(accountScope: String, olderThanEpochMs: Long): Int
}

@TypeConverters(OutboxConverters::class)
@Database(entities = [OutboxEventEntity::class], version = 1, exportSchema = true)
abstract class OutboxDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao
}
