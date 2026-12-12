package com.gamedialer.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object WorkScheduler {
    const val SYNC_PERIODIC_NAME = "gamedialer_periodic_sync"
    const val MAINTENANCE_PERIODIC_NAME = "gamedialer_periodic_maintenance"
    const val SYNC_NOW_NAME = "gamedialer_sync_now"

    fun schedulePeriodicMaintenance(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)

        val localSyncRequest = PeriodicWorkRequestBuilder<CallLogAndRecordingSyncWorker>(
            15, TimeUnit.MINUTES
        ).build()

        wm.enqueueUniquePeriodicWork(
            SYNC_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            localSyncRequest
        )

        val networkMaintenanceRequest = PeriodicWorkRequestBuilder<GameModeMaintenanceWorker>(
            6, TimeUnit.HOURS
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()

        wm.enqueueUniquePeriodicWork(
            MAINTENANCE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            networkMaintenanceRequest
        )
    }

    fun enqueueImmediateSync(context: Context) {
        val request = OneTimeWorkRequestBuilder<CallLogAndRecordingSyncWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            SYNC_NOW_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
