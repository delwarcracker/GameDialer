package com.gamedialer.app.security

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.TestListenableWorkerBuilder
import com.gamedialer.app.telecom.PermissionHelper
import com.gamedialer.app.work.CallLogAndRecordingSyncWorker
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecurityAndWorkManagerTest {

    @Test
    fun appBackupIsDisabledInManifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val allowBackup = (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        assertFalse("android:allowBackup must be false for sensitive dialer data", allowBackup)
    }

    @Test
    fun coreRuntimePermissions_followLeastPrivilege() {
        val core = PermissionHelper.coreRuntimePermissions().toSet()
        assertFalse(core.contains(Manifest.permission.WRITE_CONTACTS))
        @Suppress("DEPRECATION")
        assertFalse(core.contains(Manifest.permission.WRITE_CALL_LOG))
        assertFalse(core.contains(Manifest.permission.RECORD_AUDIO))
    }

    @Test
    fun syncWorker_executesCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val worker = TestListenableWorkerBuilder<CallLogAndRecordingSyncWorker>(context).build()
        val result = worker.doWork()
        assertNotNull(result)
        assertEquals(androidx.work.ListenableWorker.Result.success(), result)
    }
}
