package com.gamedialer.app.telecom

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.ui.PermissionStatus

object PermissionHelper {

    /**
     * Least-privilege runtime permission list: requests only core Phone, Call Log (read-only),
     * Contacts (read-only), Notification, and Bluetooth permissions.
     * WRITE_CONTACTS and RECORD_AUDIO are requested on-demand when actually invoked.
     */
    fun coreRuntimePermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        return list.toTypedArray()
    }

    fun checkPermissionsStatus(context: Context): PermissionStatus {
        val packageName = context.packageName
        val isDefault = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            val tm = context.getSystemService(TelecomManager::class.java)
            tm?.defaultDialerPackage == packageName
        }

        val hasScreening = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true || isDefault
        } else {
            isDefault
        }

        val hasOverlay = Settings.canDrawOverlays(context)
        val hasPhone = listOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_CALL_LOG
        ).all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        val hasContacts = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasBt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasCapture = CallRecorderManager.hasCaptureAudioOutput(context)
        val hasAcc = CallRecorderAccessibilityService.isEnabled(context)
        val hasUsage = GameModePrefs.hasUsageStatsPermission(context)
        val hasFullScreenIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.canUseFullScreenIntent() ?: true
            }.getOrDefault(true)
        } else {
            true
        }

        return PermissionStatus(
            isDefaultDialer = isDefault,
            hasOverlayPermission = hasOverlay,
            hasPhonePermissions = hasPhone,
            hasContactsPermission = hasContacts,
            hasNotificationPermission = hasNotif,
            hasBluetoothPermission = hasBt,
            hasMicrophonePermission = hasMic,
            hasCaptureAudioOutput = hasCapture,
            hasAccessibilityHelper = hasAcc,
            hasUsageStats = hasUsage,
            hasFullScreenIntent = hasFullScreenIntent,
            hasCallScreeningRole = hasScreening
        )
    }

    fun buildRoleDialerIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            } else null
        } else {
            @Suppress("DEPRECATION")
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            }
        }
    }

    fun buildRoleCallScreeningIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val rm = context.getSystemService(RoleManager::class.java) ?: return null
        return if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        } else null
    }

    fun openAppInfo(context: Context) {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }.onFailure { openAppInfo(context) }
        } else {
            openAppInfo(context)
        }
    }

    fun openOemBackgroundSettings(context: Context) {
        Toast.makeText(
            context,
            "Enable Display in background, Lock screen display, Autostart & Unrestricted battery",
            Toast.LENGTH_LONG
        ).show()
        val mfg = Build.MANUFACTURER.lowercase()
        val pkg = context.packageName
        val openedVivo = if (mfg.contains("vivo") || mfg.contains("iqoo")) {
            runCatching {
                context.startActivity(
                    Intent().apply {
                        setClassName("com.iqoo.secure", "com.iqoo.secure.safeguard.SoftPermissionDetailActivity")
                        putExtra("packagename", pkg)
                        putExtra("package_name", pkg)
                    }
                )
            }.isSuccess || runCatching {
                context.startActivity(
                    Intent().apply {
                        setClassName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")
                    }
                )
            }.isSuccess
        } else {
            false
        }
        if (!openedVivo) {
            openAppInfo(context)
        }
    }
}
