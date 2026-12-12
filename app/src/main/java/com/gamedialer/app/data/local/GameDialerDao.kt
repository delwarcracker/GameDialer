package com.gamedialer.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CallHistoryDao {
    @Query("SELECT * FROM call_history_cache ORDER BY dateMillis DESC LIMIT :limit")
    suspend fun getRecentCalls(limit: Int = 500): List<CallHistoryEntity>

    @Query("SELECT * FROM call_history_cache WHERE normalizedNumber = :normalized ORDER BY dateMillis DESC")
    suspend fun getCallsForNumber(normalized: String): List<CallHistoryEntity>

    @Query("SELECT COUNT(*) FROM call_history_cache WHERE normalizedNumber = :normalized AND dateMillis >= :sinceMs AND durationSec <= 3")
    suspend fun countRecentBurstCalls(normalized: String, sinceMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CallHistoryEntity>)

    @Query("DELETE FROM call_history_cache")
    suspend fun clearAll()
}

@Dao
interface CallerIdDao {
    @Query("SELECT * FROM caller_id_entries WHERE normalizedKey = :key LIMIT 1")
    suspend fun findByKey(key: String): CallerIdEntity?

    @Query("SELECT * FROM caller_id_entries ORDER BY updatedAtMs DESC")
    suspend fun getAll(): List<CallerIdEntity>

    @Query("SELECT * FROM caller_id_entries WHERE isBlocked = 1 OR isScam = 1 OR spamScore >= 60 ORDER BY updatedAtMs DESC")
    suspend fun getFlaggedOrBlocked(): List<CallerIdEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CallerIdEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<CallerIdEntity>)

    @Query("DELETE FROM caller_id_entries WHERE normalizedKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface VoicemailDao {
    @Query("SELECT * FROM voicemail_entries ORDER BY timestampMillis DESC")
    suspend fun getAllVoicemails(): List<VoicemailEntity>

    @Query("SELECT COUNT(*) FROM voicemail_entries WHERE isRead = 0")
    suspend fun countUnread(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: VoicemailEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<VoicemailEntity>)

    @Query("UPDATE voicemail_entries SET isRead = :isRead WHERE id = :id")
    suspend fun markRead(id: String, isRead: Boolean)

    @Query("UPDATE voicemail_entries SET transcriptionNote = :note WHERE id = :id")
    suspend fun updateNote(id: String, note: String)

    @Query("DELETE FROM voicemail_entries WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RecordingMetadataDao {
    @Query("SELECT * FROM recording_metadata ORDER BY timestampMillis DESC")
    suspend fun getAll(): List<RecordingMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<RecordingMetadataEntity>)

    @Query("DELETE FROM recording_metadata")
    suspend fun clearAll()
}

@Dao
interface SyncTaskLogDao {
    @Query("SELECT * FROM sync_task_logs ORDER BY executedAtMs DESC LIMIT :limit")
    suspend fun getRecentLogs(limit: Int = 25): List<SyncTaskLogEntity>

    @Insert
    suspend fun insert(log: SyncTaskLogEntity)

    @Query("DELETE FROM sync_task_logs WHERE id NOT IN (SELECT id FROM sync_task_logs ORDER BY executedAtMs DESC LIMIT :keepCount)")
    suspend fun pruneOldLogs(keepCount: Int = 50)
}
