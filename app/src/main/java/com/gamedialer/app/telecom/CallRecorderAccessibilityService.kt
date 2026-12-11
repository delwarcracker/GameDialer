package com.gamedialer.app.telecom

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.TileService
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.gamemode.GameModeTileService

/**
 * AccessibilityService providing:
 * 1) Non-root Android 10-16 call recording mic access helper.
 * 2) Real-time Game Mode auto-detection: automatically turns Game Mode ON when
 *    a game opens and turns Game Mode OFF when returning to Home / non-game apps.
 * Does not inspect window text/content (canRetrieveWindowContent=false).
 */
class CallRecorderAccessibilityService : AccessibilityService() {

    private var lastHandledPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        GameModePrefs.init(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (pkg == lastHandledPackage) return
        if (GameModePrefs.isIgnoredSystemPackage(this, pkg)) return

        GameModePrefs.init(this)
        val settings = GameModePrefs.settings.value
        if (!settings.autoDetectGames) return

        val isGame = GameModePrefs.isGamePackage(this, pkg, settings.selectedGamePackages)
        if (!isGame && !isUserOrLauncherApp(pkg)) return

        lastHandledPackage = pkg
        if (settings.isGameModeEnabled != isGame) {
            GameModePrefs.setGameModeEnabled(this, isGame)
            runCatching {
                TileService.requestListeningState(
                    this,
                    ComponentName(this, GameModeTileService::class.java)
                )
            }
        }
    }

    private fun isUserOrLauncherApp(pkg: String): Boolean {
        if (pkg == getDefaultLauncherPackage()) return true
        return packageManager.getLaunchIntentForPackage(pkg) != null
    }

    private fun getDefaultLauncherPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, 0)
        }
        return resolved?.activityInfo?.packageName
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
    }

    companion object {
        @Volatile
        var instance: CallRecorderAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val expected = ComponentName(context, CallRecorderAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) {
                    return true
                }
            }
            return false
        }
    }
}
