package com.gamedialer.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameDialerDatabaseTest {

    private lateinit var db: GameDialerDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GameDialerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun callerIdAndCallHistory_persistAndQueryCorrectly() = runBlocking {
        val now = System.currentTimeMillis()
        db.callerIdDao().upsert(
            CallerIdEntity(
                normalizedKey = "9876500001",
                rawNumber = "+919876500001",
                callerLabel = "Courier Scam",
                category = "Scam",
                region = "India Mobile (+91)",
                spamScore = 92,
                reportCount = 2,
                isBlocked = true,
                isScam = true,
                updatedAtMs = now
            )
        )

        val flagged = db.callerIdDao().getFlaggedOrBlocked()
        assertEquals(1, flagged.size)
        assertEquals("Courier Scam", flagged.first().callerLabel)

        val loaded = db.callerIdDao().findByKey("9876500001")
        assertNotNull(loaded)
        assertTrue(loaded!!.isBlocked)

        db.callHistoryDao().insertAll(
            listOf(
                CallHistoryEntity(
                    number = "+919876500001",
                    normalizedNumber = "9876500001",
                    displayName = "Courier Scam",
                    callType = 3,
                    dateMillis = now - 60_000L,
                    durationSec = 0L,
                    photoUri = null,
                    contactId = 0L,
                    syncedAtMs = now
                ),
                CallHistoryEntity(
                    number = "+919876500001",
                    normalizedNumber = "9876500001",
                    displayName = "Courier Scam",
                    callType = 3,
                    dateMillis = now - 30_000L,
                    durationSec = 1L,
                    photoUri = null,
                    contactId = 0L,
                    syncedAtMs = now
                )
            )
        )
        val bursts = db.callHistoryDao().countRecentBurstCalls("9876500001", now - 120_000L)
        assertEquals(2, bursts)
    }

    @Test
    fun voicemailAndSyncLogs_trackUnreadAndPruneLogs() = runBlocking {
        db.voicemailDao().upsert(
            VoicemailEntity(
                id = "vm_test_1",
                callerName = "Unknown",
                phoneNumber = "+919988776655",
                normalizedNumber = "9988776655",
                timestampMillis = 1000L,
                durationMs = 8000L,
                audioUri = null,
                transcriptionNote = "Callback requested",
                greetingUsed = "Default",
                isRead = false
            )
        )
        assertEquals(1, db.voicemailDao().countUnread())
        db.voicemailDao().markRead("vm_test_1", true)
        assertEquals(0, db.voicemailDao().countUnread())

        repeat(5) { idx ->
            db.syncTaskLogDao().insert(
                SyncTaskLogEntity(
                    taskName = "Worker$idx",
                    status = "SUCCESS",
                    summary = "OK",
                    executedAtMs = 100L + idx
                )
            )
        }
        db.syncTaskLogDao().pruneOldLogs(keepCount = 3)
        assertEquals(3, db.syncTaskLogDao().getRecentLogs(10).size)
    }
}
