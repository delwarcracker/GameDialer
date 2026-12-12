package com.gamedialer.app.protection

import android.content.Context
import com.gamedialer.app.data.local.CallerIdEntity
import com.gamedialer.app.data.local.GameDialerDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CallerIdRepository(context: Context) {

    private val db = GameDialerDatabase.getInstance(context.applicationContext)
    private val callerIdDao = db.callerIdDao()
    private val callHistoryDao = db.callHistoryDao()

    suspend fun inspectNumber(
        rawNumber: String,
        isSavedContact: Boolean,
        savedContactName: String? = null
    ): CallerProtectionInsight = withContext(Dispatchers.IO) {
        val key = SpamProtectionEngine.normalizeKey(rawNumber)
        val tail = SpamProtectionEngine.matchTail(rawNumber)
        val stored = callerIdDao.findByKey(key) ?: callerIdDao.findByKey(tail)
        val thirtyMinAgo = System.currentTimeMillis() - 30 * 60 * 1000L
        val burstCount = if (tail.isNotBlank()) {
            runCatching { callHistoryDao.countRecentBurstCalls(tail, thirtyMinAgo) }.getOrDefault(0)
        } else {
            0
        }
        SpamProtectionEngine.evaluate(
            rawNumber = rawNumber,
            isSavedContact = isSavedContact,
            savedContactName = savedContactName,
            storedEntry = stored,
            recentShortBurstCount = burstCount
        )
    }

    suspend fun getAllCallerIdEntries(): List<CallerIdEntity> = withContext(Dispatchers.IO) {
        callerIdDao.getAll()
    }

    suspend fun saveCustomCallerId(rawNumber: String, label: String, category: String = "User Tagged") =
        withContext(Dispatchers.IO) {
            val key = SpamProtectionEngine.normalizeKey(rawNumber)
            if (key.isBlank()) return@withContext
            val existing = callerIdDao.findByKey(key)
            callerIdDao.upsert(
                (existing ?: CallerIdEntity(normalizedKey = key, rawNumber = rawNumber, callerLabel = label, category = category, region = SpamProtectionEngine.inferRegionOrCarrier(rawNumber)))
                    .copy(
                        rawNumber = rawNumber,
                        callerLabel = label.trim().ifBlank { null },
                        category = category,
                        updatedAtMs = System.currentTimeMillis()
                    )
            )
        }

    suspend fun reportAsSpam(rawNumber: String, isScam: Boolean, blockAlso: Boolean) =
        withContext(Dispatchers.IO) {
            val key = SpamProtectionEngine.normalizeKey(rawNumber)
            if (key.isBlank()) return@withContext
            val existing = callerIdDao.findByKey(key)
            val newReports = (existing?.reportCount ?: 0) + 1
            val newScore = if (isScam) 92 else maxOf(existing?.spamScore ?: 0, minOf(95, 68 + newReports * 8))
            callerIdDao.upsert(
                CallerIdEntity(
                    normalizedKey = key,
                    rawNumber = rawNumber,
                    callerLabel = existing?.callerLabel ?: if (isScam) "Reported Scam" else "Reported Spam",
                    category = if (isScam) "Scam" else "Spam",
                    region = existing?.region ?: SpamProtectionEngine.inferRegionOrCarrier(rawNumber),
                    spamScore = newScore,
                    reportCount = newReports,
                    isBlocked = blockAlso || (existing?.isBlocked == true),
                    isScam = isScam || (existing?.isScam == true),
                    isVerifiedSafe = false,
                    warningNote = if (isScam) {
                        "User-reported Scam: Do NOT share OTP, PIN, or financial details"
                    } else {
                        "User-reported Spam / Telemarketer"
                    },
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }

    suspend fun setBlocked(rawNumber: String, blocked: Boolean) = withContext(Dispatchers.IO) {
        val key = SpamProtectionEngine.normalizeKey(rawNumber)
        if (key.isBlank()) return@withContext
        val existing = callerIdDao.findByKey(key)
        callerIdDao.upsert(
            CallerIdEntity(
                normalizedKey = key,
                rawNumber = rawNumber,
                callerLabel = existing?.callerLabel ?: if (blocked) "Blocked Number" else null,
                category = if (blocked) "Blocked" else existing?.category,
                region = existing?.region ?: SpamProtectionEngine.inferRegionOrCarrier(rawNumber),
                spamScore = if (blocked) maxOf(95, existing?.spamScore ?: 0) else 0,
                reportCount = existing?.reportCount ?: 0,
                isBlocked = blocked,
                isScam = existing?.isScam ?: false,
                isVerifiedSafe = !blocked && (existing?.isVerifiedSafe == true),
                warningNote = if (blocked) "Blocked by user" else null,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun markSafe(rawNumber: String) = withContext(Dispatchers.IO) {
        val key = SpamProtectionEngine.normalizeKey(rawNumber)
        if (key.isBlank()) return@withContext
        val existing = callerIdDao.findByKey(key)
        callerIdDao.upsert(
            CallerIdEntity(
                normalizedKey = key,
                rawNumber = rawNumber,
                callerLabel = existing?.callerLabel,
                category = "Verified Safe",
                region = existing?.region ?: SpamProtectionEngine.inferRegionOrCarrier(rawNumber),
                spamScore = 0,
                reportCount = 0,
                isBlocked = false,
                isScam = false,
                isVerifiedSafe = true,
                warningNote = null,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }
}
