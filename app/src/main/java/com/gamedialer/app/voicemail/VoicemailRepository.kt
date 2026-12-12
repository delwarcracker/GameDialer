package com.gamedialer.app.voicemail

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.VoicemailContract
import androidx.core.content.ContextCompat
import com.gamedialer.app.data.local.GameDialerDatabase
import com.gamedialer.app.data.local.VoicemailEntity
import com.gamedialer.app.protection.SpamProtectionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class VoicemailRepository(private val context: Context) {

    private val appContext = context.applicationContext
    private val db = GameDialerDatabase.getInstance(appContext)
    private val voicemailDao = db.voicemailDao()

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    var lastError: String? = null
        private set

    fun greetingFile(): File {
        val dir = File(appContext.filesDir, "voicemails")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "custom_greeting.m4a")
    }

    suspend fun loadVoicemails(): List<VoicemailEntity> = withContext(Dispatchers.IO) {
        syncSystemVoicemailsSafely()
        voicemailDao.getAllVoicemails()
    }

    suspend fun unreadCount(): Int = withContext(Dispatchers.IO) {
        voicemailDao.countUnread()
    }

    suspend fun markRead(id: String, isRead: Boolean = true) = withContext(Dispatchers.IO) {
        voicemailDao.markRead(id, isRead)
    }

    suspend fun updateNote(id: String, note: String) = withContext(Dispatchers.IO) {
        voicemailDao.updateNote(id, note.trim())
    }

    suspend fun deleteVoicemail(item: VoicemailEntity) = withContext(Dispatchers.IO) {
        if (!item.isSystemVoicemail && !item.audioUri.isNullOrBlank()) {
            runCatching {
                val uri = Uri.parse(item.audioUri)
                if (uri.scheme == "file" && uri.path != null) {
                    File(uri.path!!).delete()
                }
            }
        }
        voicemailDao.deleteById(item.id)
    }

    suspend fun saveMissedCallNote(
        callerName: String?,
        phoneNumber: String,
        note: String,
        greetingUsed: String?
    ) = withContext(Dispatchers.IO) {
        val id = "vm_note_${UUID.randomUUID()}"
        voicemailDao.upsert(
            VoicemailEntity(
                id = id,
                callerName = callerName,
                phoneNumber = phoneNumber.ifBlank { "Unknown" },
                normalizedNumber = SpamProtectionEngine.normalizeKey(phoneNumber),
                timestampMillis = System.currentTimeMillis(),
                durationMs = 0L,
                audioUri = null,
                transcriptionNote = note.trim().ifBlank { "Missed call voicemail log" },
                greetingUsed = greetingUsed,
                isRead = false,
                isSystemVoicemail = false
            )
        )
    }

    fun startVoiceRecording(isGreeting: Boolean): Boolean {
        lastError = null
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            lastError = "Microphone permission required for voicemail recording"
            return false
        }
        val dir = File(appContext.filesDir, "voicemails")
        if (!dir.exists()) dir.mkdirs()
        val outFile = if (isGreeting) {
            greetingFile()
        } else {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            File(dir, "VM_$stamp.m4a")
        }
        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recordingFile = outFile
            true
        } catch (t: Throwable) {
            lastError = t.localizedMessage ?: "Could not start voicemail recorder"
            runCatching { recorder?.release() }
            recorder = null
            recordingFile = null
            false
        }
    }

    suspend fun stopVoiceRecording(
        isGreeting: Boolean,
        phoneNumber: String = "Self Memo",
        callerName: String? = "Voice Note",
        note: String? = null
    ): VoicemailEntity? = withContext(Dispatchers.IO) {
        val mr = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        if (file == null || !file.exists() || file.length() <= 0L) return@withContext null
        val durationMs = extractDurationMs(file)
        if (isGreeting) {
            return@withContext VoicemailEntity(
                id = "greeting",
                callerName = "Custom Greeting",
                phoneNumber = "Greeting",
                normalizedNumber = "greeting",
                timestampMillis = System.currentTimeMillis(),
                durationMs = durationMs,
                audioUri = Uri.fromFile(file).toString(),
                transcriptionNote = note ?: "Active voicemail greeting audio",
                greetingUsed = null,
                isRead = true,
                isSystemVoicemail = false
            )
        }
        val entity = VoicemailEntity(
            id = "vm_audio_${UUID.randomUUID()}",
            callerName = callerName,
            phoneNumber = phoneNumber,
            normalizedNumber = SpamProtectionEngine.normalizeKey(phoneNumber),
            timestampMillis = System.currentTimeMillis(),
            durationMs = durationMs,
            audioUri = Uri.fromFile(file).toString(),
            transcriptionNote = note?.takeIf { it.isNotBlank() } ?: "Recorded voice memo",
            greetingUsed = if (greetingFile().exists()) "Custom audio greeting" else "Default text greeting",
            isRead = false,
            isSystemVoicemail = false
        )
        voicemailDao.upsert(entity)
        entity
    }

    private fun extractDurationMs(file: File): Long {
        return try {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(file.absolutePath)
            val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            mmr.release()
            dur
        } catch (_: Throwable) {
            0L
        }
    }

    private suspend fun syncSystemVoicemailsSafely() {
        val hasPhone = ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasPhone) return
        try {
            appContext.contentResolver.query(
                VoicemailContract.Voicemails.CONTENT_URI,
                arrayOf(
                    VoicemailContract.Voicemails._ID,
                    VoicemailContract.Voicemails.NUMBER,
                    VoicemailContract.Voicemails.DATE,
                    VoicemailContract.Voicemails.DURATION,
                    VoicemailContract.Voicemails.TRANSCRIPTION,
                    VoicemailContract.Voicemails.IS_READ
                ),
                "${VoicemailContract.Voicemails.DELETED} = 0",
                null,
                "${VoicemailContract.Voicemails.DATE} DESC"
            )?.use { cursor ->
                val list = mutableListOf<VoicemailEntity>()
                val idIdx = cursor.getColumnIndex(VoicemailContract.Voicemails._ID)
                val numIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.NUMBER)
                val dateIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.DATE)
                val durIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.DURATION)
                val transIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.TRANSCRIPTION)
                val readIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.IS_READ)
                while (cursor.moveToNext() && list.size < 100) {
                    val sysId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
                    val durSec = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val trans = if (transIdx >= 0) cursor.getString(transIdx) else null
                    val read = if (readIdx >= 0) cursor.getInt(readIdx) == 1 else true
                    val uri = Uri.withAppendedPath(VoicemailContract.Voicemails.CONTENT_URI, sysId.toString())
                    list.add(
                        VoicemailEntity(
                            id = "sys_vm_$sysId",
                            callerName = null,
                            phoneNumber = number.ifBlank { "Carrier Voicemail" },
                            normalizedNumber = SpamProtectionEngine.normalizeKey(number),
                            timestampMillis = date,
                            durationMs = durSec * 1000L,
                            audioUri = uri.toString(),
                            transcriptionNote = trans,
                            greetingUsed = "Carrier Visual Voicemail",
                            isRead = read,
                            isSystemVoicemail = true
                        )
                    )
                }
                if (list.isNotEmpty()) voicemailDao.upsertAll(list)
            }
        } catch (_: SecurityException) {
            // Device/carrier does not allow visual voicemail read without system carrier privileges
        } catch (_: Throwable) {
        }
    }
}
