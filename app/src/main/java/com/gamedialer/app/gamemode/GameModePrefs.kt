package com.gamedialer.app.gamemode

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import com.gamedialer.app.protection.CallScreeningMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AutoRecordMode(val label: String) {
    OFF("Off"),
    ALL_CALLS("All Calls"),
    UNKNOWN_NUMBERS("Unknown Numbers")
}

enum class RecordAudioSource(val label: String, val androidSource: Int) {
    VOICE_CALL("Voice Call (Root)", MediaRecorder.AudioSource.VOICE_CALL),
    VOICE_RECOGNITION("Voice Recog", MediaRecorder.AudioSource.VOICE_RECOGNITION),
    MIC("Standard Mic", MediaRecorder.AudioSource.MIC),
    VOICE_COMMUNICATION("Voice Comm (VoIP)", MediaRecorder.AudioSource.VOICE_COMMUNICATION)
}

enum class AppThemeStyle(val label: String) {
    OBSIDIAN("Obsidian"),
    EMERALD("Emerald"),
    OCEAN("Ocean"),
    VIOLET("Violet"),
    CRIMSON("Crimson")
}

data class GameModeSettings(
    val isGameModeEnabled: Boolean = true,
    val alwaysBannerMode: Boolean = false,
    val autoDetectGames: Boolean = true,
    val autoSpeakerOnAnswer: Boolean = false,
    val autoRecordMode: AutoRecordMode = AutoRecordMode.OFF,
    val recordAudioSource: RecordAudioSource = RecordAudioSource.VOICE_CALL,
    val autoSpeakerWhenRecording: Boolean = false,
    val themeStyle: AppThemeStyle = AppThemeStyle.OBSIDIAN,
    val selectedGamePackages: Set<String> = emptySet(),
    val callScreeningMode: CallScreeningMode = CallScreeningMode.BLOCK_HIGH_RISK,
    val voicemailGreetingText: String = "Sorry I missed your call. Please leave a voice note or message."
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isCategoryGame: Boolean
)

object GameModePrefs {
    private const val PREFS_NAME = "game_dialer_prefs"
    private const val KEY_GAME_MODE = "game_mode_enabled"
    private const val KEY_ALWAYS_BANNER = "always_banner_mode_v2"
    private const val KEY_AUTO_DETECT = "auto_detect_games"
    private const val KEY_AUTO_SPEAKER = "auto_speaker_on_answer"
    private const val KEY_AUTO_RECORD = "auto_record_mode"
    private const val KEY_RECORD_SOURCE = "record_audio_source_v2"
    private const val KEY_AUTO_SPEAKER_REC = "auto_speaker_when_recording"
    private const val KEY_THEME_STYLE = "app_theme_style"
    private const val KEY_SELECTED_GAMES = "selected_game_packages"
    private const val KEY_AUTH_WELCOME_SEEN = "auth_welcome_seen"
    private const val KEY_CALL_SCREENING_MODE = "call_screening_mode_v1"
    private const val KEY_VOICEMAIL_GREETING = "voicemail_greeting_text_v1"

    private val _settings = MutableStateFlow(GameModeSettings())
    val settings: StateFlow<GameModeSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val recStr = prefs.getString(KEY_AUTO_RECORD, AutoRecordMode.OFF.name) ?: AutoRecordMode.OFF.name
        val recMode = runCatching { AutoRecordMode.valueOf(recStr) }.getOrDefault(AutoRecordMode.OFF)
        val srcStr = prefs.getString(KEY_RECORD_SOURCE, RecordAudioSource.VOICE_CALL.name)
            ?: RecordAudioSource.VOICE_CALL.name
        val recSource = runCatching { RecordAudioSource.valueOf(srcStr) }
            .getOrDefault(RecordAudioSource.VOICE_CALL)
        val themeStr = prefs.getString(KEY_THEME_STYLE, AppThemeStyle.OBSIDIAN.name)
            ?: AppThemeStyle.OBSIDIAN.name
        val themeStyle = runCatching { AppThemeStyle.valueOf(themeStr) }
            .getOrDefault(AppThemeStyle.OBSIDIAN)
        val screenStr = prefs.getString(KEY_CALL_SCREENING_MODE, CallScreeningMode.BLOCK_HIGH_RISK.name)
            ?: CallScreeningMode.BLOCK_HIGH_RISK.name
        val screeningMode = runCatching { CallScreeningMode.valueOf(screenStr) }
            .getOrDefault(CallScreeningMode.BLOCK_HIGH_RISK)
        val greeting = prefs.getString(
            KEY_VOICEMAIL_GREETING,
            "Sorry I missed your call. Please leave a voice note or message."
        ) ?: "Sorry I missed your call. Please leave a voice note or message."

        _settings.value = GameModeSettings(
            isGameModeEnabled = prefs.getBoolean(KEY_GAME_MODE, true),
            alwaysBannerMode = prefs.getBoolean(KEY_ALWAYS_BANNER, false),
            autoDetectGames = prefs.getBoolean(KEY_AUTO_DETECT, true),
            autoSpeakerOnAnswer = prefs.getBoolean(KEY_AUTO_SPEAKER, false),
            autoRecordMode = recMode,
            recordAudioSource = recSource,
            autoSpeakerWhenRecording = prefs.getBoolean(KEY_AUTO_SPEAKER_REC, false),
            themeStyle = themeStyle,
            selectedGamePackages = prefs.getStringSet(KEY_SELECTED_GAMES, emptySet())?.toSet() ?: emptySet(),
            callScreeningMode = screeningMode,
            voicemailGreetingText = greeting
        )
    }

    fun setGameModeEnabled(context: Context, enabled: Boolean) {
        update(context) { it.copy(isGameModeEnabled = enabled) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_GAME_MODE, enabled).apply()
    }

    fun setAlwaysBannerMode(context: Context, enabled: Boolean) {
        update(context) { it.copy(alwaysBannerMode = enabled) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ALWAYS_BANNER, enabled).apply()
    }

    fun setAutoDetectGames(context: Context, enabled: Boolean) {
        update(context) { it.copy(autoDetectGames = enabled) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_DETECT, enabled).apply()
    }

    fun setAutoSpeakerOnAnswer(context: Context, enabled: Boolean) {
        update(context) { it.copy(autoSpeakerOnAnswer = enabled) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_SPEAKER, enabled).apply()
    }

    fun setAutoRecordMode(context: Context, mode: AutoRecordMode) {
        update(context) { it.copy(autoRecordMode = mode) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_AUTO_RECORD, mode.name).apply()
    }

    fun setRecordAudioSource(context: Context, source: RecordAudioSource) {
        update(context) { it.copy(recordAudioSource = source) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RECORD_SOURCE, source.name).apply()
    }

    fun setAutoSpeakerWhenRecording(context: Context, enabled: Boolean) {
        update(context) { it.copy(autoSpeakerWhenRecording = enabled) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_SPEAKER_REC, enabled).apply()
    }

    fun setThemeStyle(context: Context, style: AppThemeStyle) {
        update(context) { it.copy(themeStyle = style) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME_STYLE, style.name).apply()
    }

    fun setCallScreeningMode(context: Context, mode: CallScreeningMode) {
        update(context) { it.copy(callScreeningMode = mode) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CALL_SCREENING_MODE, mode.name).apply()
    }

    fun setVoicemailGreetingText(context: Context, greeting: String) {
        val clean = greeting.trim().ifBlank {
            "Sorry I missed your call. Please leave a voice note or message."
        }
        update(context) { it.copy(voicemailGreetingText = clean) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_VOICEMAIL_GREETING, clean).apply()
    }

    fun hasSeenAuthWelcome(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTH_WELCOME_SEEN, false)
    }

    fun setAuthWelcomeSeen(context: Context, seen: Boolean = true) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTH_WELCOME_SEEN, seen).apply()
    }

    fun toggleGamePackage(context: Context, packageName: String) {
        val current = _settings.value.selectedGamePackages
        val updated = if (current.contains(packageName)) current - packageName else current + packageName
        update(context) { it.copy(selectedGamePackages = updated) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_SELECTED_GAMES, updated).apply()
    }

    private fun update(context: Context, transform: (GameModeSettings) -> GameModeSettings) {
        initIfNeeded(context)
        _settings.value = transform(_settings.value)
    }

    private fun initIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (_settings.value.selectedGamePackages.isEmpty() && prefs.contains(KEY_SELECTED_GAMES)) {
            init(context)
        }
    }

    fun shouldUseBannerOnly(context: Context): Boolean {
        init(context)
        val current = _settings.value
        if (current.alwaysBannerMode) return true
        if (current.autoDetectGames) {
            syncAutoGameModeFromUsageStats(context)
        }
        val updated = _settings.value
        if (updated.isGameModeEnabled) return true
        if (updated.autoDetectGames && isForegroundAppAGame(context, updated.selectedGamePackages)) {
            return true
        }
        return false
    }

    fun syncAutoGameModeFromUsageStats(context: Context): Boolean {
        init(context)
        val current = _settings.value
        if (!current.autoDetectGames || !hasUsageStatsPermission(context)) {
            return current.isGameModeEnabled
        }
        val fgPkg = getForegroundPackageName(context) ?: return current.isGameModeEnabled
        if (fgPkg == context.packageName || isIgnoredSystemPackage(context, fgPkg)) {
            return current.isGameModeEnabled
        }
        val isGame = isGamePackage(context, fgPkg, current.selectedGamePackages)
        if (current.isGameModeEnabled != isGame) {
            setGameModeEnabled(context, isGame)
        }
        return isGame
    }

    fun isIgnoredSystemPackage(context: Context, packageName: String): Boolean {
        if (packageName == context.packageName) return true
        if (packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName == "com.google.android.permissioncontroller" ||
            packageName == "com.android.permissioncontroller" ||
            packageName == "com.miui.securitycenter"
        ) {
            return true
        }
        return try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.enabledInputMethodList?.any { it.packageName == packageName } == true
        } catch (_: Exception) {
            false
        }
    }

    fun isGamePackage(context: Context, packageName: String, selectedPackages: Set<String>): Boolean {
        if (selectedPackages.contains(packageName)) return true
        if (KNOWN_GAME_PREFIXES.any { packageName.startsWith(it) }) return true
        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            @Suppress("DEPRECATION")
            appInfo.category == ApplicationInfo.CATEGORY_GAME ||
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        } catch (_: Exception) {
            false
        }
    }

    private val KNOWN_GAME_PREFIXES = listOf(
        "com.tencent.ig",
        "com.pubg.",
        "com.dts.freefire",
        "com.activision.callofduty",
        "com.supercell.",
        "com.mobile.legends",
        "com.miHoYo.",
        "com.HoYoverse.",
        "com.roblox.",
        "com.mojang.",
        "com.ea.game.",
        "com.gameloft.",
        "com.garena.",
        "com.krafton.",
        "com.epicgames.",
        "com.innersloth.",
        "com.kitkagames."
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun getForegroundPackageName(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val endTime = System.currentTimeMillis()
            val startTime = endTime - 12 * 60 * 60 * 1000L
            val events = usm.queryEvents(startTime, endTime)
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                @Suppress("DEPRECATION")
                val isResume = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (isResume) {
                    val pkg = event.packageName
                    if (!pkg.isNullOrBlank() && !isIgnoredSystemPackage(context, pkg)) {
                        lastPkg = pkg
                    }
                }
            }
            if (!lastPkg.isNullOrBlank()) return lastPkg

            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                endTime - 24 * 60 * 60 * 1000L,
                endTime
            )
            stats
                ?.filter { !isIgnoredSystemPackage(context, it.packageName) }
                ?.maxByOrNull { it.lastTimeUsed }
                ?.packageName
        } catch (_: Throwable) {
            null
        }
    }

    fun isForegroundAppAGame(context: Context, selectedPackages: Set<String>): Boolean {
        val pkg = getForegroundPackageName(context) ?: return false
        return isGamePackage(context, pkg, selectedPackages)
    }

    fun getInstalledLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val ownPkg = context.packageName
        return resolved
            .mapNotNull { info ->
                val appInfo = info.activityInfo?.applicationInfo ?: return@mapNotNull null
                if (appInfo.packageName == ownPkg) return@mapNotNull null
                val label = info.loadLabel(pm).toString()
                val isGame = isGamePackage(context, appInfo.packageName, emptySet())
                InstalledAppInfo(
                    packageName = appInfo.packageName,
                    label = label,
                    isCategoryGame = isGame
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<InstalledAppInfo> { it.isCategoryGame }.thenBy { it.label.lowercase() })
    }
}
