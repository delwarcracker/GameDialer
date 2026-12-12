package com.gamedialer.app.ui

import android.accounts.Account
import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gamedialer.app.auth.DialerAuthResult
import com.gamedialer.app.auth.FirebaseAuthManager
import com.gamedialer.app.auth.GoogleContactImporter
import com.gamedialer.app.data.DialerRepository
import com.gamedialer.app.data.local.VoicemailEntity
import com.gamedialer.app.gamemode.AppThemeStyle
import com.gamedialer.app.gamemode.AppUpdateCheckResult
import com.gamedialer.app.gamemode.AppUpdateChecker
import com.gamedialer.app.gamemode.AutoRecordMode
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.gamemode.InstalledAppInfo
import com.gamedialer.app.gamemode.RecordAudioSource
import com.gamedialer.app.protection.CallScreeningMode
import com.gamedialer.app.telecom.CallRecorderManager
import com.gamedialer.app.telecom.PermissionHelper
import com.gamedialer.app.telecom.RecordedCallFile
import com.gamedialer.app.voicemail.VoicemailRepository
import com.gamedialer.app.work.WorkScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DialerUiState(
    val dialNumber: String = "",
    val isKeypadOpen: Boolean = true,
    val recents: List<RecentCallItem> = emptyList(),
    val contacts: List<ContactItem> = emptyList(),
    val recordings: List<RecordedCallFile> = emptyList(),
    val voicemails: List<VoicemailEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val flaggedCallerCount: Int = 0,
    val permissionStatus: PermissionStatus = PermissionStatus(
        isDefaultDialer = false,
        hasOverlayPermission = false,
        hasPhonePermissions = false,
        hasContactsPermission = false,
        hasNotificationPermission = false,
        hasBluetoothPermission = false,
        hasMicrophonePermission = false,
        hasCaptureAudioOutput = false,
        hasAccessibilityHelper = false,
        hasUsageStats = false,
        hasFullScreenIntent = true,
        hasCallScreeningRole = false
    ),
    val currentUser: FirebaseUser? = null,
    val showAuthScreen: Boolean = false,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val authStatus: String? = null,
    val googleSyncedCount: Int = 0,
    val showGoogleSyncDialog: Boolean = false,
    val deviceGoogleAccounts: List<String> = emptyList(),
    val availableUpdateDialog: AppUpdateCheckResult? = null,
    val playingRecordingId: String? = null,
    val playingVoicemailId: String? = null,
    val isTestingMic: Boolean = false,
    val isRecordingGreeting: Boolean = false,
    val isRecordingVoicemailMemo: Boolean = false
)

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = DialerRepository(appContext)
    private val voicemailRepo = VoicemailRepository(appContext)
    private val authManager = FirebaseAuthManager(appContext)
    private val firebaseAuth = Firebase.auth

    private val _uiState = MutableStateFlow(
        DialerUiState(
            permissionStatus = PermissionHelper.checkPermissionsStatus(appContext),
            currentUser = firebaseAuth.currentUser,
            showAuthScreen = !GameModePrefs.hasSeenAuthWelcome(appContext) && firebaseAuth.currentUser == null
        )
    )
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var lastUpdateCheckAtMs: Long = 0L
    private var dismissedUpdateVersion: String? = null

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        _uiState.update { it.copy(currentUser = auth.currentUser) }
    }

    init {
        firebaseAuth.addAuthStateListener(authListener)
        viewModelScope.launch {
            val cached = repository.getCachedRecentCalls()
            if (cached.isNotEmpty() && _uiState.value.recents.isEmpty()) {
                _uiState.update { it.copy(recents = cached) }
            }
            val apps = withContext(Dispatchers.IO) {
                GameModePrefs.getInstalledLaunchableApps(appContext)
            }
            _uiState.update { it.copy(installedApps = apps) }
            reloadDeviceData(PermissionHelper.checkPermissionsStatus(appContext))
        }
    }

    fun applyInitialDialNumber(initialNumber: String) {
        if (initialNumber.isNotBlank()) {
            _uiState.update { it.copy(dialNumber = initialNumber, showAuthScreen = false) }
        }
    }

    fun onResume() {
        GameModePrefs.syncAutoGameModeFromUsageStats(appContext)
        val status = PermissionHelper.checkPermissionsStatus(appContext)
        _uiState.update { it.copy(permissionStatus = status) }
        reloadDeviceData(status)
        triggerAutoUpdateCheck(force = false)
    }

    fun reloadDeviceData(status: PermissionStatus = PermissionHelper.checkPermissionsStatus(appContext)) {
        _uiState.update { it.copy(permissionStatus = status) }
        viewModelScope.launch {
            val loadedContacts = if (status.hasContactsPermission) {
                repository.loadContacts()
            } else {
                emptyList()
            }
            val loadedRecents = if (status.hasPhonePermissions) {
                repository.loadRecentCalls(loadedContacts)
            } else {
                null
            }
            val syncedCount = repository.countGoogleSyncedContacts()
            val loadedRecs = repository.listRecordings()
            val loadedVoicemails = voicemailRepo.loadVoicemails()
            val flagged = repository.getFlaggedCallerIds().size

            _uiState.update { state ->
                state.copy(
                    contacts = if (status.hasContactsPermission) loadedContacts else state.contacts,
                    recents = loadedRecents ?: state.recents,
                    googleSyncedCount = syncedCount,
                    recordings = loadedRecs,
                    voicemails = loadedVoicemails,
                    flaggedCallerCount = flagged
                )
            }
        }
    }

    fun triggerAutoUpdateCheck(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastUpdateCheckAtMs < 30_000L) return
        lastUpdateCheckAtMs = now
        viewModelScope.launch {
            val (curCode, curName) = AppUpdateChecker.getCurrentVersionInfo(appContext)
            val res = AppUpdateChecker.checkForUpdate(appContext, curCode, curName)
            if (res.isUpdateAvailable && res.latestVersionName != dismissedUpdateVersion) {
                _uiState.update { it.copy(availableUpdateDialog = res) }
            }
        }
    }

    fun dismissUpdateDialog(versionName: String?) {
        dismissedUpdateVersion = versionName
        _uiState.update { it.copy(availableUpdateDialog = null) }
    }

    fun setKeypadOpen(open: Boolean) {
        _uiState.update { it.copy(isKeypadOpen = open) }
    }

    fun appendDialDigit(digit: String) {
        _uiState.update { it.copy(dialNumber = it.dialNumber + digit) }
    }

    fun setDialNumber(number: String) {
        _uiState.update { it.copy(dialNumber = number) }
    }

    fun backspaceDialNumber() {
        _uiState.update {
            if (it.dialNumber.isNotEmpty()) it.copy(dialNumber = it.dialNumber.dropLast(1)) else it
        }
    }

    fun clearDialNumber() {
        _uiState.update { it.copy(dialNumber = "") }
    }

    fun openAuthScreen() {
        _uiState.update { it.copy(authError = null, authStatus = null, showAuthScreen = true) }
    }

    fun closeAuthScreen() {
        GameModePrefs.setAuthWelcomeSeen(appContext, true)
        _uiState.update { it.copy(showAuthScreen = false) }
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authStatus = null) }
            when (val res = authManager.signInWithEmail(email, password)) {
                is DialerAuthResult.Success -> {
                    GameModePrefs.setAuthWelcomeSeen(appContext, true)
                    _uiState.update {
                        it.copy(
                            currentUser = res.user,
                            authStatus = "Signed in as ${res.user.email}",
                            authLoading = false
                        )
                    }
                }
                is DialerAuthResult.Error -> _uiState.update { it.copy(authError = res.message, authLoading = false) }
                DialerAuthResult.Cancelled -> _uiState.update { it.copy(authLoading = false) }
            }
        }
    }

    fun signUpWithEmail(name: String, email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authStatus = null) }
            when (val res = authManager.signUpWithEmail(name, email, password)) {
                is DialerAuthResult.Success -> {
                    GameModePrefs.setAuthWelcomeSeen(appContext, true)
                    _uiState.update {
                        it.copy(
                            currentUser = res.user,
                            authStatus = "Account created for ${res.user.email}",
                            authLoading = false
                        )
                    }
                }
                is DialerAuthResult.Error -> _uiState.update { it.copy(authError = res.message, authLoading = false) }
                DialerAuthResult.Cancelled -> _uiState.update { it.copy(authLoading = false) }
            }
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authStatus = null) }
            when (val res = authManager.signInWithGoogle()) {
                is DialerAuthResult.Success -> {
                    GameModePrefs.setAuthWelcomeSeen(appContext, true)
                    _uiState.update {
                        it.copy(
                            currentUser = res.user,
                            authStatus = "Signed in with Google: ${res.user.email}",
                            authLoading = false
                        )
                    }
                }
                is DialerAuthResult.Error -> _uiState.update { it.copy(authError = res.message, authLoading = false) }
                DialerAuthResult.Cancelled -> _uiState.update { it.copy(authStatus = "Google sign-in cancelled.", authLoading = false) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true) }
            authManager.signOut()
            _uiState.update { it.copy(currentUser = null, authStatus = "Signed out.", authLoading = false) }
        }
    }

    fun prepareGoogleAccountSync() {
        viewModelScope.launch {
            val accounts = withContext(Dispatchers.IO) {
                GoogleContactImporter.getDeviceGoogleAccounts(appContext, _uiState.value.currentUser?.email)
            }
            _uiState.update { it.copy(deviceGoogleAccounts = accounts, showGoogleSyncDialog = true) }
        }
    }

    fun dismissGoogleSyncDialog() {
        _uiState.update { it.copy(showGoogleSyncDialog = false) }
    }

    fun syncGoogleAccount(accountName: String) {
        _uiState.update { it.copy(showGoogleSyncDialog = false, authLoading = true) }
        viewModelScope.launch {
            val requested = withContext(Dispatchers.IO) {
                GoogleContactImporter.requestGoogleSync(Account(accountName, "com.google"))
            }
            _uiState.update {
                it.copy(
                    authStatus = if (requested) "Syncing Google contacts for $accountName..."
                    else "Refreshing contacts from device for $accountName..."
                )
            }
            delay(1600L)
            reloadDeviceData()
            _uiState.update {
                it.copy(authStatus = "Contacts refreshed for $accountName!", authLoading = false)
            }
            Toast.makeText(appContext, "Contacts synced for $accountName", Toast.LENGTH_SHORT).show()
        }
    }

    fun importContactsFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            val result = withContext(Dispatchers.IO) {
                GoogleContactImporter.importFromUri(
                    context = appContext,
                    uri = uri,
                    existingContacts = _uiState.value.contacts,
                    targetGoogleAccountName = _uiState.value.currentUser?.email
                )
            }
            _uiState.update { it.copy(authStatus = result.message, authLoading = false) }
            reloadDeviceData()
            Toast.makeText(appContext, result.message, Toast.LENGTH_LONG).show()
        }
    }

    fun refreshRecordingsAndVoicemails() {
        viewModelScope.launch {
            val recs = repository.listRecordings()
            val vms = voicemailRepo.loadVoicemails()
            _uiState.update { it.copy(recordings = recs, voicemails = vms) }
        }
    }

    fun playOrStopRecording(rec: RecordedCallFile) {
        if (_uiState.value.playingRecordingId == rec.id) {
            stopMediaPlayback()
        } else {
            startMediaPlayback(rec.contentUri, recId = rec.id, vmId = null, "Could not play recording")
        }
    }

    fun deleteRecording(rec: RecordedCallFile) {
        if (_uiState.value.playingRecordingId == rec.id) stopMediaPlayback()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                CallRecorderManager.deleteRecording(appContext, rec)
            }
            val updated = repository.listRecordings()
            _uiState.update { it.copy(recordings = updated) }
        }
    }

    fun runMicTest() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingMic = true) }
            val tester = CallRecorderManager(appContext)
            if (tester.startRecording("Mic_Test", "Test", isMicTest = true)) {
                delay(3000L)
                tester.stopRecording()
                val updated = repository.listRecordings()
                _uiState.update { it.copy(recordings = updated, isTestingMic = false) }
                Toast.makeText(appContext, "3s test recording saved! Tap Play to listen.", Toast.LENGTH_SHORT).show()
            } else {
                _uiState.update { it.copy(isTestingMic = false) }
                Toast.makeText(appContext, tester.lastError ?: "Mic test failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun saveVoicemailGreeting(text: String) {
        GameModePrefs.setVoicemailGreetingText(appContext, text)
        Toast.makeText(appContext, "Voicemail greeting updated", Toast.LENGTH_SHORT).show()
    }

    fun toggleRecordVoicemailGreeting() {
        viewModelScope.launch {
            if (_uiState.value.isRecordingGreeting) {
                val res = voicemailRepo.stopVoiceRecording(isGreeting = true)
                _uiState.update { it.copy(isRecordingGreeting = false) }
                Toast.makeText(
                    appContext,
                    if (res != null) "Custom audio greeting saved!" else "Greeting recording empty",
                    Toast.LENGTH_SHORT
                ).show()
            } else if (voicemailRepo.startVoiceRecording(isGreeting = true)) {
                _uiState.update { it.copy(isRecordingGreeting = true) }
                Toast.makeText(appContext, "Recording greeting — tap Stop when done", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(appContext, voicemailRepo.lastError ?: "Mic permission needed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun toggleRecordVoicemailMemo() {
        viewModelScope.launch {
            if (_uiState.value.isRecordingVoicemailMemo) {
                voicemailRepo.stopVoiceRecording(isGreeting = false)
                val vms = voicemailRepo.loadVoicemails()
                _uiState.update { it.copy(isRecordingVoicemailMemo = false, voicemails = vms) }
                Toast.makeText(appContext, "Voice note saved to Voicemail inbox", Toast.LENGTH_SHORT).show()
            } else if (voicemailRepo.startVoiceRecording(isGreeting = false)) {
                _uiState.update { it.copy(isRecordingVoicemailMemo = true) }
                Toast.makeText(appContext, "Recording voice note...", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(appContext, voicemailRepo.lastError ?: "Mic permission needed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun playOrStopVoicemail(vm: VoicemailEntity) {
        val uriStr = vm.audioUri ?: return
        if (_uiState.value.playingVoicemailId == vm.id) {
            stopMediaPlayback()
        } else {
            val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
            startMediaPlayback(uri, recId = null, vmId = vm.id, "Could not play voicemail")
            if (!vm.isRead) {
                markVoicemailRead(vm)
            }
        }
    }

    fun markVoicemailRead(vm: VoicemailEntity) {
        viewModelScope.launch {
            voicemailRepo.markRead(vm.id, true)
            _uiState.update { it.copy(voicemails = voicemailRepo.loadVoicemails()) }
        }
    }

    fun deleteVoicemail(vm: VoicemailEntity) {
        if (_uiState.value.playingVoicemailId == vm.id) stopMediaPlayback()
        viewModelScope.launch {
            voicemailRepo.deleteVoicemail(vm)
            _uiState.update { it.copy(voicemails = voicemailRepo.loadVoicemails()) }
        }
    }

    fun setCallScreeningMode(mode: CallScreeningMode) {
        GameModePrefs.setCallScreeningMode(appContext, mode)
    }

    fun runBackgroundSyncNow() {
        WorkScheduler.enqueueImmediateSync(appContext)
        reloadDeviceData()
        Toast.makeText(appContext, "Room DB & WorkManager sync triggered", Toast.LENGTH_SHORT).show()
    }

    fun selectTheme(style: AppThemeStyle) {
        GameModePrefs.setThemeStyle(appContext, style)
        OneColors.applyTheme(style)
    }

    fun toggleGameMode(enabled: Boolean) = GameModePrefs.setGameModeEnabled(appContext, enabled)
    fun toggleAlwaysBanner(enabled: Boolean) = GameModePrefs.setAlwaysBannerMode(appContext, enabled)
    fun toggleAutoDetect(enabled: Boolean) {
        GameModePrefs.setAutoDetectGames(appContext, enabled)
        if (enabled) GameModePrefs.syncAutoGameModeFromUsageStats(appContext)
    }
    fun toggleAutoSpeaker(enabled: Boolean) = GameModePrefs.setAutoSpeakerOnAnswer(appContext, enabled)
    fun setAutoRecordMode(mode: AutoRecordMode) = GameModePrefs.setAutoRecordMode(appContext, mode)
    fun setRecordAudioSource(src: RecordAudioSource) = GameModePrefs.setRecordAudioSource(appContext, src)
    fun setAutoSpeakerRec(enabled: Boolean) = GameModePrefs.setAutoSpeakerWhenRecording(appContext, enabled)
    fun toggleGamePackage(pkg: String) = GameModePrefs.toggleGamePackage(appContext, pkg)

    private fun startMediaPlayback(uri: Uri, recId: String?, vmId: String?, errText: String) {
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            try {
                setDataSource(appContext, uri)
                prepare()
                start()
                _uiState.update { it.copy(playingRecordingId = recId, playingVoicemailId = vmId) }
                setOnCompletionListener {
                    stopMediaPlayback()
                }
            } catch (_: Exception) {
                stopMediaPlayback()
                Toast.makeText(appContext, errText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun stopMediaPlayback() {
        mediaPlayer?.release()
        mediaPlayer = null
        _uiState.update { it.copy(playingRecordingId = null, playingVoicemailId = null) }
    }

    override fun onCleared() {
        super.onCleared()
        firebaseAuth.removeAuthStateListener(authListener)
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
