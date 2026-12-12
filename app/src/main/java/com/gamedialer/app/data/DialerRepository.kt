package com.gamedialer.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.gamedialer.app.auth.GoogleContactImporter
import com.gamedialer.app.data.local.CallHistoryEntity
import com.gamedialer.app.data.local.CallerIdEntity
import com.gamedialer.app.data.local.GameDialerDatabase
import com.gamedialer.app.data.local.RecordingMetadataEntity
import com.gamedialer.app.protection.CallerIdRepository
import com.gamedialer.app.protection.CallerProtectionInsight
import com.gamedialer.app.protection.ScamRiskLevel
import com.gamedialer.app.protection.SpamProtectionEngine
import com.gamedialer.app.telecom.CallRecorderManager
import com.gamedialer.app.telecom.RecordedCallFile
import com.gamedialer.app.ui.ContactItem
import com.gamedialer.app.ui.RecentCallItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SyncSnapshotResult(
    val syncedCalls: Int,
    val syncedRecordings: Int
)

class DialerRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = GameDialerDatabase.getInstance(appContext)
    private val callerIdRepository = CallerIdRepository(appContext)

    suspend fun loadContacts(): List<ContactItem> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }
        val results = mutableListOf<ContactItem>()
        val seen = HashSet<String>()
        try {
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val cidIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                while (cursor.moveToNext()) {
                    val cid = if (cidIdx >= 0) cursor.getLong(cidIdx) else 0L
                    val rawName = cursor.getString(nameIdx)?.trim().orEmpty()
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    val displayName = rawName.ifBlank { num }
                    val thumb = if (thumbIdx >= 0) cursor.getString(thumbIdx)?.takeIf { it.isNotBlank() } else null
                    val fullPhoto = if (photoIdx >= 0) cursor.getString(photoIdx)?.takeIf { it.isNotBlank() } else null
                    val photoUri = thumb ?: fullPhoto
                    val normalizedDigits = num.filter { it.isDigit() || it == '+' }.ifBlank { num }
                    val key = "${displayName.lowercase()}_$normalizedDigits"
                    if (num.isNotBlank() && seen.add(key)) {
                        results.add(
                            ContactItem(
                                name = displayName,
                                number = num,
                                photoUri = photoUri,
                                contactId = cid
                            )
                        )
                    }
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun loadRecentCalls(savedContacts: List<ContactItem>): List<RecentCallItem> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }
        val exactMap = HashMap<String, String>(savedContacts.size)
        val tailMap = HashMap<String, String>(savedContacts.size)
        val exactContactMap = HashMap<String, ContactItem>(savedContacts.size)
        val tailContactMap = HashMap<String, ContactItem>(savedContacts.size)
        for (c in savedContacts) {
            val digits = c.number.filter(Char::isDigit)
            if (digits.isNotBlank() && c.name.isNotBlank()) {
                exactMap.putIfAbsent(digits, c.name)
                exactContactMap.putIfAbsent(digits, c)
                val tail = SpamProtectionEngine.matchTail(digits)
                if (tail.length >= 7) {
                    tailMap.putIfAbsent(tail, c.name)
                    tailContactMap.putIfAbsent(tail, c)
                }
            }
        }

        val callerIdMap = db.callerIdDao().getAll().associateBy { it.normalizedKey }
        val results = mutableListOf<RecentCallItem>()
        val cacheEntities = mutableListOf<CallHistoryEntity>()
        val now = System.currentTimeMillis()
        val thirtyMinAgo = now - 30 * 60 * 1000L

        val burstCounts = HashMap<String, Int>()
        val rawRows = mutableListOf<Triple<String, Int, Long>>()
        val durList = mutableListOf<Long>()
        val namePhotoList = mutableListOf<Pair<String?, String?>>()

        try {
            appContext.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.CACHED_PHOTO_URI
                ),
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val cachedPhotoIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
                while (cursor.moveToNext() && rawRows.size < 1000) {
                    val number = cursor.getString(numIdx).orEmpty()
                    if (number.isNotBlank()) {
                        val type = cursor.getInt(typeIdx)
                        val dateMs = cursor.getLong(dateIdx)
                        val durSec = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                        val cachedName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }
                        val cachedPhoto = if (cachedPhotoIdx >= 0) {
                            cursor.getString(cachedPhotoIdx)?.takeIf { it.isNotBlank() }
                        } else null
                        rawRows.add(Triple(number, type, dateMs))
                        durList.add(durSec)
                        namePhotoList.add(cachedName to cachedPhoto)
                        if (dateMs >= thirtyMinAgo && durSec <= 3L) {
                            val key = SpamProtectionEngine.normalizeKey(number)
                            burstCounts[key] = (burstCounts[key] ?: 0) + 1
                        }
                    }
                }
            }
        } catch (_: Exception) {
            return@withContext getCachedRecentCalls()
        }

        for (i in rawRows.indices) {
            val (number, type, dateMs) = rawRows[i]
            val durSec = durList[i]
            val (cachedName, cachedPhoto) = namePhotoList[i]
            val digits = number.filter(Char::isDigit)
            val tail = SpamProtectionEngine.matchTail(digits)
            val contactMatch = exactContactMap[digits] ?: if (tail.length >= 7) tailContactMap[tail] else null
            val contactName = exactMap[digits] ?: if (tail.length >= 7) tailMap[tail] else null
            val isSaved = contactName != null
            val normKey = SpamProtectionEngine.normalizeKey(number)
            val storedCallerId = callerIdMap[normKey] ?: callerIdMap[tail]

            val insight = SpamProtectionEngine.evaluate(
                rawNumber = number,
                isSavedContact = isSaved,
                savedContactName = contactName,
                storedEntry = storedCallerId,
                recentShortBurstCount = burstCounts[normKey] ?: 0
            )

            val displayTitle = contactName ?: cachedName ?: insight.callerLabel
            results.add(
                RecentCallItem(
                    name = displayTitle,
                    number = number,
                    type = type,
                    dateMillis = dateMs,
                    durationSec = durSec,
                    photoUri = contactMatch?.photoUri ?: cachedPhoto,
                    contactId = contactMatch?.contactId ?: 0L,
                    callerCategory = insight.category,
                    callerRegion = insight.regionOrCarrier,
                    spamScore = insight.spamScore,
                    riskLevel = insight.riskLevel,
                    isBlocked = insight.isBlocked
                )
            )
            if (cacheEntities.size < 400) {
                cacheEntities.add(
                    CallHistoryEntity(
                        number = number,
                        normalizedNumber = tail.ifBlank { normKey },
                        displayName = displayTitle,
                        callType = type,
                        dateMillis = dateMs,
                        durationSec = durSec,
                        photoUri = contactMatch?.photoUri ?: cachedPhoto,
                        contactId = contactMatch?.contactId ?: 0L,
                        syncedAtMs = now
                    )
                )
            }
        }

        runCatching {
            db.callHistoryDao().clearAll()
            if (cacheEntities.isNotEmpty()) {
                db.callHistoryDao().insertAll(cacheEntities)
            }
        }
        results
    }

    suspend fun getCachedRecentCalls(): List<RecentCallItem> = withContext(Dispatchers.IO) {
        val callerIdMap = db.callerIdDao().getAll().associateBy { it.normalizedKey }
        db.callHistoryDao().getRecentCalls(400).map { entity ->
            val key = SpamProtectionEngine.normalizeKey(entity.number)
            val stored = callerIdMap[key] ?: callerIdMap[entity.normalizedNumber]
            val insight = SpamProtectionEngine.evaluate(
                rawNumber = entity.number,
                isSavedContact = !entity.displayName.isNullOrBlank() && stored == null,
                savedContactName = entity.displayName,
                storedEntry = stored
            )
            RecentCallItem(
                name = entity.displayName ?: insight.callerLabel,
                number = entity.number,
                type = entity.callType,
                dateMillis = entity.dateMillis,
                durationSec = entity.durationSec,
                photoUri = entity.photoUri,
                contactId = entity.contactId,
                callerCategory = insight.category,
                callerRegion = insight.regionOrCarrier,
                spamScore = insight.spamScore,
                riskLevel = insight.riskLevel,
                isBlocked = insight.isBlocked
            )
        }
    }

    suspend fun listRecordings(): List<RecordedCallFile> = withContext(Dispatchers.IO) {
        val list = CallRecorderManager.listRecordings(appContext)
        runCatching {
            db.recordingMetadataDao().clearAll()
            db.recordingMetadataDao().upsertAll(
                list.map { rec ->
                    RecordingMetadataEntity(
                        id = rec.id,
                        contentUri = rec.contentUri.toString(),
                        displayName = rec.displayName,
                        phoneNumber = rec.phoneNumber,
                        normalizedNumber = SpamProtectionEngine.normalizeKey(rec.phoneNumber),
                        callerName = rec.callerName,
                        durationMs = rec.durationMs,
                        sizeBytes = rec.sizeBytes,
                        timestampMillis = rec.timestampMillis
                    )
                }
            )
        }
        list
    }

    suspend fun syncAllToRoom(): SyncSnapshotResult = withContext(Dispatchers.IO) {
        val contacts = loadContacts()
        val calls = loadRecentCalls(contacts)
        val recs = listRecordings()
        SyncSnapshotResult(syncedCalls = calls.size, syncedRecordings = recs.size)
    }

    suspend fun inspectNumber(rawNumber: String, isSavedContact: Boolean, savedName: String?): CallerProtectionInsight =
        callerIdRepository.inspectNumber(rawNumber, isSavedContact, savedName)

    suspend fun getFlaggedCallerIds(): List<CallerIdEntity> = withContext(Dispatchers.IO) {
        db.callerIdDao().getFlaggedOrBlocked()
    }

    suspend fun countGoogleSyncedContacts(): Int = withContext(Dispatchers.IO) {
        GoogleContactImporter.countGoogleSyncedContacts(appContext)
    }
}
