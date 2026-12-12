package com.gamedialer.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gamedialer.app.data.local.GameDialerDatabase
import com.gamedialer.app.data.local.SyncTaskLogEntity
import com.gamedialer.app.gamemode.AppUpdateChecker
import com.gamedialer.app.gamemode.GameModePrefs

/**
 * Periodic WorkManager maintenance task that keeps Game Mode auto-detection
 * reconciled and records background update check health without draining battery.
 */
class GameModeMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            GameModePrefs.init(applicationContext)
            val isGameActive = GameModePrefs.syncAutoGameModeFromUsageStats(applicationContext)
            val (curCode, curName) = AppUpdateChecker.getCurrentVersionInfo(applicationContext)
            val updateRes = AppUpdateChecker.checkForUpdate(applicationContext, curCode, curName)

            val logDao = GameDialerDatabase.getInstance(applicationContext).syncTaskLogDao()
            logDao.insert(
                SyncTaskLogEntity(
                    taskName = "GameModeMaintenanceWorker",
                    status = "SUCCESS",
                    summary = "GameMode=$isGameActive, UpdateAvailable=${updateRes.isUpdateAvailable}"
                )
            )
            logDao.pruneOldLogs(keepCount = 50)
            Result.success()
        } catch (t: Throwable) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
