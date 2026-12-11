package com.gamedialer.app.telecom

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.gamedialer.app.gamemode.GameModePrefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class RecordedCallFile(
    val id: String,
    val contentUri: Uri,
    val filePath: String?,
    val displayName: String,
    val rawFileName: String,
    val timestampMillis: Long,
    val sizeBytes: Long,
    val durationMs: Long,
    val phoneNumber: String = "",
    val callerName: String = ""
)

class CallRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentTempFile: File? = null
    private var currentCallerLabel: String = "Call"
    private var currentPhoneNumber: String = ""
    private var currentCallTimestamp: Long = 0L
    var lastError: String? = null
        private set
    var lastActiveSourceLabel: String? = null
        private set
    var isRecording: Boolean = false
        private set

    fun startRecording(
        callerLabel: String,
        phoneNumber: String = "",
        callTimestampMillis: Long = System.currentTimeMillis(),
        isMicTest: Boolean = false
    ): Boolean {
        if (isRecording) return true
        lastError = null
        lastActiveSourceLabel = null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            lastError = "Microphone permission not granted"
            return false
        }

        val dir = tempDir(context)
        val safeName = callerLabel.replace(Regex("[^A-Za-z0-9_+\\-]"), "_").take(28).ifBlank { "Call" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val tempFile = File(dir, "REC_${safeName}_$stamp.m4a")
        currentCallerLabel = callerLabel
        currentPhoneNumber = phoneNumber
        currentCallTimestamp = callTimestampMillis

        GameModePrefs.init(context)
        val hasPrivCapture = hasCaptureAudioOutput(context)
        val preferredSource = GameModePrefs.settings.value.recordAudioSource.androidSource

        val fallbackOrder = if (isMicTest) {
            listOf(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC
            )
        } else if (hasPrivCapture) {
            listOf(
                preferredSource,
                MediaRecorder.AudioSource.VOICE_CALL,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            ).distinct()
        } else {
            // Non-rooted phones lack CAPTURE_AUDIO_OUTPUT; never call VOICE_CALL as it can
            // crash/hang MediaRecorder on strict OEM audio HALs (e.g. Funtouch OS).
            val safePreferred = if (preferredSource == MediaRecorder.AudioSource.VOICE_CALL) {
                MediaRecorder.AudioSource.VOICE_RECOGNITION
            } else {
                preferredSource
            }
            listOf(
                safePreferred,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            ).distinct()
        }

        val accContext = CallRecorderAccessibilityService.instance

        for (source in fallbackOrder) {
            val candidateContexts = if (source == MediaRecorder.AudioSource.VOICE_CALL && hasPrivCapture) {
                listOf(context)
            } else if (accContext != null && accContext !== context) {
                listOf(accContext, context)
            } else {
                listOf(context)
            }
            val sampleRates = if (source == MediaRecorder.AudioSource.VOICE_CALL) {
                listOf(48_000, 16_000, 44_100)
            } else {
                listOf(44_100)
            }

            for (useContext in candidateContexts) {
                for (rate in sampleRates) {
                    var mr: MediaRecorder? = null
                    try {
                        mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            MediaRecorder(useContext)
                        } else {
                            @Suppress("DEPRECATION")
                            MediaRecorder()
                        }
                        mr.setAudioSource(source)
                        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                        mr.setAudioEncodingBitRate(128_000)
                        mr.setAudioSamplingRate(rate)
                        mr.setOutputFile(tempFile.absolutePath)
                        mr.prepare()
                        mr.start()
                        recorder = mr
                        currentTempFile = tempFile
                        isRecording = true
                        lastActiveSourceLabel = sourceDisplayName(source, hasPrivCapture)
                        return true
                    } catch (t: Throwable) {
                        lastError = t.localizedMessage ?: "Recorder failed"
                        runCatching { mr?.release() }
                    }
                }
            }
        }
        runCatching { tempFile.delete() }
        return false
    }

    private fun sourceDisplayName(source: Int, hasPrivCapture: Boolean): String = when (source) {
        MediaRecorder.AudioSource.VOICE_CALL ->
            if (hasPrivCapture) "VOICE_CALL (Root Priv-App)" else "VOICE_CALL (ROM)"
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "VOICE_RECOGNITION"
        MediaRecorder.AudioSource.MIC -> "MIC"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
        else -> "Source $source"
    }

    fun stopRecording(): Uri? {
        if (!isRecording) return null
        isRecording = false
        val outFile = currentTempFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
            outFile?.delete()
            currentTempFile = null
            recorder?.release()
            recorder = null
            return null
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentTempFile = null

        if (outFile == null || !outFile.exists() || outFile.length() == 0L) {
            outFile?.delete()
            return null
        }

        val finalUri = publishToMediaStore(outFile) ?: Uri.fromFile(outFile)
        saveRecordingMeta(
            context = context,
            fileName = outFile.name,
            uriString = finalUri.toString(),
            phoneNumber = currentPhoneNumber,
            callerName = currentCallerLabel,
            timestampMillis = currentCallTimestamp
        )
        return finalUri
    }

    private fun publishToMediaStore(sourceFile: File): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Uri.fromFile(sourceFile)
        }
        return try {
            val relPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "${Environment.DIRECTORY_RECORDINGS}/GameDialer"
            } else {
                "${Environment.DIRECTORY_MUSIC}/GameDialer"
            }
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            sourceFile.delete()
            uri
        } catch (_: Exception) {
            Uri.fromFile(sourceFile)
        }
    }

    companion object {
        private const val META_PREFS = "call_recording_meta_prefs"
        private const val KEY_META_LIST = "meta_list"

        private data class RecMeta(
            val fileName: String,
            val uriString: String,
            val phoneNumber: String,
            val callerName: String,
            val timestampMillis: Long
        )

        private fun saveRecordingMeta(
            context: Context,
            fileName: String,
            uriString: String,
            phoneNumber: String,
            callerName: String,
            timestampMillis: Long
        ) {
            try {
                val list = loadMeta(context).toMutableList()
                list.add(0, RecMeta(fileName, uriString, phoneNumber, callerName, timestampMillis))
                val arr = JSONArray()
                list.take(200).forEach { m ->
                    arr.put(JSONObject().apply {
                        put("fileName", m.fileName)
                        put("uriString", m.uriString)
                        put("phoneNumber", m.phoneNumber)
                        put("callerName", m.callerName)
                        put("timestampMillis", m.timestampMillis)
                    })
                }
                context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_META_LIST, arr.toString()).apply()
            } catch (_: Exception) {
            }
        }

        private fun loadMeta(context: Context): List<RecMeta> {
            val raw = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_META_LIST, null) ?: return emptyList()
            val out = mutableListOf<RecMeta>()
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    out.add(
                        RecMeta(
                            fileName = obj.optString("fileName"),
                            uriString = obj.optString("uriString"),
                            phoneNumber = obj.optString("phoneNumber"),
                            callerName = obj.optString("callerName"),
                            timestampMillis = obj.optLong("timestampMillis")
                        )
                    )
                }
            } catch (_: Exception) {
            }
            return out
        }

        fun tempDir(context: Context): File {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
            val dir = File(base, "CallRecordings")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        fun normalizeDigits(number: String): String {
            val digits = number.filter(Char::isDigit)
            return if (digits.length > 10) digits.takeLast(10) else digits
        }

        fun matchesCall(
            rec: RecordedCallFile,
            number: String,
            callerName: String?,
            callDateMillis: Long,
            callDurationSec: Long
        ): Boolean {
            val normTarget = normalizeDigits(number)
            val normRec = normalizeDigits(rec.phoneNumber)
            val numberMatch = normTarget.isNotEmpty() &&
                (normRec == normTarget || rec.rawFileName.filter(Char::isDigit).contains(normTarget))

            val sanitizedName = callerName?.replace(Regex("[^A-Za-z0-9_+\\-]"), "_")?.take(20)
            val nameMatch = !sanitizedName.isNullOrBlank() &&
                (rec.callerName.equals(callerName, ignoreCase = true) ||
                    rec.rawFileName.contains(sanitizedName, ignoreCase = true))

            if (numberMatch || nameMatch) return true

            if (callDateMillis > 0L) {
                val callEndMillis = callDateMillis + (callDurationSec.coerceAtLeast(0L) * 1000L)
                if (rec.timestampMillis in (callDateMillis - 15_000L)..(callEndMillis + 60_000L)) {
                    return true
                }
            }
            return false
        }

        fun findRecordingsForCall(
            context: Context,
            number: String,
            callerName: String?,
            callDateMillis: Long,
            callDurationSec: Long
        ): List<RecordedCallFile> {
            return listRecordings(context).filter { rec ->
                matchesCall(rec, number, callerName, callDateMillis, callDurationSec)
            }
        }

        fun listRecordings(context: Context): List<RecordedCallFile> {
            val results = mutableListOf<RecordedCallFile>()
            val seenNames = HashSet<String>()
            val metaByFile = loadMeta(context).associateBy { it.fileName }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val projection = arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.DISPLAY_NAME,
                        MediaStore.Audio.Media.DATE_ADDED,
                        MediaStore.Audio.Media.SIZE,
                        MediaStore.Audio.Media.DURATION,
                        MediaStore.Audio.Media.RELATIVE_PATH
                    )
                    val selection = "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
                    val args = arrayOf("%GameDialer%")
                    context.contentResolver.query(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        projection,
                        selection,
                        args,
                        "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                    )?.use { cursor ->
                        val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                        val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                        val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                        val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                        val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(idIdx)
                            val rawName = cursor.getString(nameIdx).orEmpty()
                            if (rawName.isBlank() || !seenNames.add(rawName)) continue
                            val meta = metaByFile[rawName]
                            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                            results.add(
                                RecordedCallFile(
                                    id = "ms_$id",
                                    contentUri = uri,
                                    filePath = null,
                                    displayName = rawName.removeSuffix(".m4a").removePrefix("REC_").replace("_", " "),
                                    rawFileName = rawName,
                                    timestampMillis = meta?.timestampMillis ?: (cursor.getLong(dateIdx) * 1000L),
                                    sizeBytes = cursor.getLong(sizeIdx),
                                    durationMs = cursor.getLong(durIdx),
                                    phoneNumber = meta?.phoneNumber.orEmpty(),
                                    callerName = meta?.callerName.orEmpty()
                                )
                            )
                        }
                    }
                } catch (_: Exception) {
                }
            }

            tempDir(context).listFiles()
                ?.filter { it.isFile && it.name.endsWith(".m4a") && it.length() > 0L }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { file ->
                    if (seenNames.add(file.name)) {
                        val meta = metaByFile[file.name]
                        results.add(
                            RecordedCallFile(
                                id = "file_${file.name}",
                                contentUri = Uri.fromFile(file),
                                filePath = file.absolutePath,
                                displayName = file.nameWithoutExtension.removePrefix("REC_").replace("_", " "),
                                rawFileName = file.name,
                                timestampMillis = meta?.timestampMillis ?: file.lastModified(),
                                sizeBytes = file.length(),
                                durationMs = 0L,
                                phoneNumber = meta?.phoneNumber.orEmpty(),
                                callerName = meta?.callerName.orEmpty()
                            )
                        )
                    }
                }

            return results.sortedByDescending { it.timestampMillis }
        }

        fun hasCaptureAudioOutput(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                "android.permission.CAPTURE_AUDIO_OUTPUT"
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun deleteRecording(context: Context, item: RecordedCallFile): Boolean {
            return try {
                if (item.filePath != null) {
                    File(item.filePath).delete()
                } else {
                    context.contentResolver.delete(item.contentUri, null, null) > 0
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
