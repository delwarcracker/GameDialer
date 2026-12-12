package com.gamedialer.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gamedialer.app.data.DialerRepository
import com.gamedialer.app.data.local.GameDialerDatabase
import com.gamedialer.app.data.local.SyncTaskLogEntity
import com.gamedialer.app.voicemail.VoicemailRepository

/**
 * Reliable WorkManager worker synchronizing call logs, recordings,
 * caller protection heuristics, and voicemail metadata into Room DB.
 */
class CallLogAndRecordingSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val repo = DialerRepository(applicationContext)
            val snapshot = repo.syncAllToRoom()
            val voicemails = VoicemailRepository(applicationContext).loadVoicemails()

            val logDao = GameDialerDatabase.getInstance(applicationContext).syncTaskLogDao()
            logDao.insert(
                SyncTaskLogEntity(
                    taskName = "CallLogAndRecordingSyncWorker",
                    status = "SUCCESS",
                    summary = "Synced ${snapshot.syncedCalls} calls, ${snapshot.syncedRecordings} recordings, ${voicemails.size} voicemails"
                )
            )
            logDao.pruneOldLogs(keepCount = 50)
            Result.success()
        } catch (t: Throwable) {
            runCatching {
                GameDialerDatabase.getInstance(applicationContext).syncTaskLogDao().insert(
                    SyncTaskLogEntity(
                        taskName = "CallLogAndRecordingSyncWorker",
                        status = "RETRY",
                        summary = t.localizedMessage ?: "Transient sync failure"
                    )
                )
            }
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
