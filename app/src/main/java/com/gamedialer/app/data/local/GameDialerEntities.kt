package com.gamedialer.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "call_history_cache",
    indices = [Index(value = ["normalizedNumber"]), Index(value = ["dateMillis"])]
)
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val number: String,
    val normalizedNumber: String,
    val displayName: String?,
    val callType: Int,
    val dateMillis: Long,
    val durationSec: Long,
    val photoUri: String?,
    val contactId: Long,
    val syncedAtMs: Long
)

@Entity(
    tableName = "caller_id_entries",
    indices = [Index(value = ["isBlocked"]), Index(value = ["spamScore"])]
)
data class CallerIdEntity(
    @PrimaryKey val normalizedKey: String,
    val rawNumber: String,
    val callerLabel: String?,
    val category: String?,
    val region: String?,
    val spamScore: Int = 0,
    val reportCount: Int = 0,
    val isBlocked: Boolean = false,
    val isScam: Boolean = false,
    val isVerifiedSafe: Boolean = false,
    val warningNote: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "voicemail_entries",
    indices = [Index(value = ["timestampMillis"]), Index(value = ["isRead"])]
)
data class VoicemailEntity(
    @PrimaryKey val id: String,
    val callerName: String?,
    val phoneNumber: String,
    val normalizedNumber: String,
    val timestampMillis: Long,
    val durationMs: Long,
    val audioUri: String?,
    val transcriptionNote: String?,
    val greetingUsed: String?,
    val isRead: Boolean = false,
    val isSystemVoicemail: Boolean = false
)

@Entity(
    tableName = "recording_metadata",
    indices = [Index(value = ["normalizedNumber"]), Index(value = ["timestampMillis"])]
)
data class RecordingMetadataEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val displayName: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val callerName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val timestampMillis: Long
)

@Entity(
    tableName = "sync_task_logs",
    indices = [Index(value = ["executedAtMs"])]
)
data class SyncTaskLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskName: String,
    val status: String,
    val summary: String,
    val executedAtMs: Long = System.currentTimeMillis()
)
