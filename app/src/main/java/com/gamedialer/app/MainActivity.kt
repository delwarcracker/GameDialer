package com.gamedialer.app

import android.Manifest
import android.accounts.Account
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gamedialer.app.auth.DialerAuthResult
import com.gamedialer.app.auth.FirebaseAuthManager
import com.gamedialer.app.auth.GoogleContactImporter
import com.gamedialer.app.gamemode.AppUpdateCheckResult
import com.gamedialer.app.gamemode.AppUpdateChecker
import com.gamedialer.app.gamemode.AutoRecordMode
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.gamemode.InstalledAppInfo
import com.gamedialer.app.telecom.BannerPreviewController
import com.gamedialer.app.telecom.CallRecorderAccessibilityService
import com.gamedialer.app.telecom.CallRecorderManager
import com.gamedialer.app.telecom.CallStateStore
import com.gamedialer.app.telecom.RecordedCallFile
import com.gamedialer.app.ui.AuthAndImportScreen
import com.gamedialer.app.ui.CallDetailActivity
import com.gamedialer.app.ui.CallsAndKeypadTab
import com.gamedialer.app.ui.ContactItem
import com.gamedialer.app.ui.ContactsTab
import com.gamedialer.app.ui.GameModeAndPermissionsTab
import com.gamedialer.app.ui.GoogleAccountSyncDialog
import com.gamedialer.app.ui.LiquidGlassActionButton
import com.gamedialer.app.ui.LiquidGlassBackdrop
import com.gamedialer.app.ui.LiquidGlassCard
import com.gamedialer.app.ui.OneColors
import com.gamedialer.app.ui.PermissionStatus
import com.gamedialer.app.ui.RecentCallItem
import com.gamedialer.app.ui.RecordingsTab
import com.gamedialer.app.ui.UpdateAvailableDialog
import androidx.compose.ui.graphics.Brush
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private lateinit var previewController: BannerPreviewController
    private var mediaPlayer: MediaPlayer? = null

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        GameModePrefs.init(this)
        OneColors.applyTheme(GameModePrefs.settings.value.themeStyle)
        previewController = BannerPreviewController(this)
        val authManager = FirebaseAuthManager(this)

        val initialDialNumber = intent?.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart.orEmpty()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val firebaseAuth = remember { Firebase.auth }
                var currentUser by remember { mutableStateOf(firebaseAuth.currentUser) }
                var showAuthScreen by remember {
                    mutableStateOf(
                        !GameModePrefs.hasSeenAuthWelcome(this@MainActivity) &&
                            firebaseAuth.currentUser == null &&
                            initialDialNumber.isBlank()
                    )
                }
                var authLoading by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }
                var authStatus by remember { mutableStateOf<String?>(null) }
                var googleSyncedCount by remember { mutableIntStateOf(0) }
                var showGoogleSyncDialog by remember { mutableStateOf(false) }
                var deviceGoogleAccounts by remember { mutableStateOf<List<String>>(emptyList()) }
                var availableUpdateDialog by remember { mutableStateOf<AppUpdateCheckResult?>(null) }
                var dismissedUpdateVersion by remember { mutableStateOf<String?>(null) }
                var lastUpdateCheckAtMs by remember { mutableStateOf(0L) }

                val settings by GameModePrefs.settings.collectAsState()
                LaunchedEffect(settings.themeStyle) {
                    OneColors.applyTheme(settings.themeStyle)
                }
                val callState by CallStateStore.callState.collectAsState()
                var selectedTab by remember { mutableIntStateOf(0) }
                var isKeypadOpen by remember { mutableStateOf(true) }
                var dialNumber by remember { mutableStateOf(initialDialNumber) }
                var permissionStatus by remember { mutableStateOf(checkPermissionsStatus()) }
                var recents by remember { mutableStateOf<List<RecentCallItem>>(emptyList()) }
                var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
                var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
                var recordings by remember { mutableStateOf<List<RecordedCallFile>>(emptyList()) }
                var playingRecId by remember { mutableStateOf<String?>(null) }
                var isTestingMic by remember { mutableStateOf(false) }
                val uiScope = rememberCoroutineScope()

                DisposableEffect(firebaseAuth) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    firebaseAuth.addAuthStateListener(listener)
                    onDispose { firebaseAuth.removeAuthStateListener(listener) }
                }

                val playOrStopRecording: (RecordedCallFile) -> Unit = { rec ->
                    if (playingRecId == rec.id) {
                        mediaPlayer?.release()
                        mediaPlayer = null
                        playingRecId = null
                    } else {
                        mediaPlayer?.release()
                        mediaPlayer = MediaPlayer().apply {
                            try {
                                setDataSource(this@MainActivity, rec.contentUri)
                                prepare()
                                start()
                                playingRecId = rec.id
                                setOnCompletionListener {
                                    playingRecId = null
                                    release()
                                    mediaPlayer = null
                                }
                            } catch (e: Exception) {
                                playingRecId = null
                                release()
                                mediaPlayer = null
                                Toast.makeText(
                                    this@MainActivity,
                                    "Could not play recording",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }

                val deleteRecordingItem: (RecordedCallFile) -> Unit = { rec ->
                    if (playingRecId == rec.id) {
                        mediaPlayer?.release()
                        mediaPlayer = null
                        playingRecId = null
                    }
                    CallRecorderManager.deleteRecording(this@MainActivity, rec)
                    recordings = CallRecorderManager.listRecordings(this@MainActivity)
                }

                val shareRecordingItem: (RecordedCallFile) -> Unit = { rec ->
                    try {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "audio/mp4"
                            putExtra(Intent.EXTRA_STREAM, rec.contentUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(Intent.createChooser(shareIntent, "Share Call Recording"))
                    } catch (_: Exception) {
                        Toast.makeText(this@MainActivity, "Unable to share this file", Toast.LENGTH_SHORT).show()
                    }
                }

                fun reloadDeviceData(status: PermissionStatus) {
                    uiScope.launch {
                        val loadedContacts = if (status.hasContactsPermission) {
                            withContext(Dispatchers.IO) { loadContacts() }
                        } else {
                            emptyList()
                        }
                        val loadedRecents = if (status.hasPhonePermissions) {
                            withContext(Dispatchers.IO) { loadRecentCalls(loadedContacts) }
                        } else {
                            null
                        }
                        val syncedCount = withContext(Dispatchers.IO) {
                            GoogleContactImporter.countGoogleSyncedContacts(this@MainActivity)
                        }
                        val loadedRecs = withContext(Dispatchers.IO) {
                            CallRecorderManager.listRecordings(this@MainActivity)
                        }
                        if (status.hasContactsPermission) contacts = loadedContacts
                        if (loadedRecents != null) recents = loadedRecents
                        googleSyncedCount = syncedCount
                        recordings = loadedRecs
                    }
                }

                fun triggerAutoUpdateCheck(force: Boolean = false) {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (!force && now - lastUpdateCheckAtMs < 30_000L) return
                    lastUpdateCheckAtMs = now
                    uiScope.launch {
                        val (curCode, curName) = AppUpdateChecker.getCurrentVersionInfo(this@MainActivity)
                        val res = AppUpdateChecker.checkForUpdate(this@MainActivity, curCode, curName)
                        if (res.isUpdateAvailable && res.latestVersionName != dismissedUpdateVersion) {
                            availableUpdateDialog = res
                        }
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            GameModePrefs.syncAutoGameModeFromUsageStats(this@MainActivity)
                            val updated = checkPermissionsStatus()
                            permissionStatus = updated
                            reloadDeviceData(updated)
                            triggerAutoUpdateCheck(force = false)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(Unit) {
                    installedApps = GameModePrefs.getInstalledLaunchableApps(this@MainActivity)
                    reloadDeviceData(permissionStatus)
                    triggerAutoUpdateCheck(force = true)
                }

                val roleLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) {
                    permissionStatus = checkPermissionsStatus()
                }

                val permsLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    val updated = checkPermissionsStatus()
                    permissionStatus = updated
                    reloadDeviceData(updated)
                }

                val requestDefaultDialer: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val rm = getSystemService(RoleManager::class.java)
                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                            roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        val intent = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                            putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, packageName)
                        }
                        roleLauncher.launch(intent)
                    }
                }

                val requestOverlay: () -> Unit = {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }

                val openAppInfo: () -> Unit = {
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")
                        )
                    )
                }

                val requestFullScreenIntent: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        runCatching {
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        }.onFailure { openAppInfo() }
                    } else {
                        openAppInfo()
                    }
                }

                val openOemBackgroundSettings: () -> Unit = {
                    Toast.makeText(
                        this@MainActivity,
                        "Enable Display in background, Lock screen display, Autostart & Unrestricted battery",
                        Toast.LENGTH_LONG
                    ).show()
                    val mfg = Build.MANUFACTURER.lowercase()
                    val openedVivo = if (mfg.contains("vivo") || mfg.contains("iqoo")) {
                        runCatching {
                            startActivity(
                                Intent().apply {
                                    setClassName("com.iqoo.secure", "com.iqoo.secure.safeguard.SoftPermissionDetailActivity")
                                    putExtra("packagename", packageName)
                                    putExtra("package_name", packageName)
                                }
                            )
                        }.isSuccess || runCatching {
                            startActivity(
                                Intent().apply {
                                    setClassName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")
                                }
                            )
                        }.isSuccess
                    } else {
                        false
                    }
                    if (!openedVivo) {
                        openAppInfo()
                    }
                }

                val importFileLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        uiScope.launch {
                            authLoading = true
                            authError = null
                            val result = withContext(Dispatchers.IO) {
                                GoogleContactImporter.importFromUri(
                                    context = this@MainActivity,
                                    uri = uri,
                                    existingContacts = contacts,
                                    targetGoogleAccountName = currentUser?.email
                                )
                            }
                            authStatus = result.message
                            reloadDeviceData(checkPermissionsStatus())
                            authLoading = false
                            Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }

                val requestRuntimePermissions: () -> Unit = {
                    val list = mutableListOf(
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.ANSWER_PHONE_CALLS,
                        Manifest.permission.READ_CALL_LOG,
                        Manifest.permission.WRITE_CALL_LOG,
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.WRITE_CONTACTS
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        list.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        list.add(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                    permsLauncher.launch(list.toTypedArray())
                }

                val requestMicPermission: () -> Unit = {
                    permsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                }

                val requestUsageStats: () -> Unit = {
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }

                val placeCall: (String) -> Unit = { numberToCall ->
                    val cleaned = numberToCall.trim()
                    if (cleaned.isNotEmpty()) {
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                            val tm = getSystemService(TelecomManager::class.java)
                            val uri = Uri.fromParts("tel", cleaned, null)
                            tm?.placeCall(uri, Bundle())
                        } else {
                            requestRuntimePermissions()
                            Toast.makeText(this, "Please allow Phone permission to place calls", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                val triggerSyncGoogleAccount: () -> Unit = {
                    if (!permissionStatus.hasContactsPermission) {
                        requestRuntimePermissions()
                        Toast.makeText(this, "Please allow Contacts permission first", Toast.LENGTH_SHORT).show()
                    } else {
                        uiScope.launch {
                            val accounts = withContext(Dispatchers.IO) {
                                GoogleContactImporter.getDeviceGoogleAccounts(
                                    this@MainActivity,
                                    currentUser?.email
                                )
                            }
                            deviceGoogleAccounts = accounts
                            showGoogleSyncDialog = true
                        }
                    }
                }

                val triggerImportFile: () -> Unit = {
                    val hasWrite = ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.WRITE_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasWrite) {
                        requestRuntimePermissions()
                        Toast.makeText(this, "Allow Contacts permission then select your .vcf or .csv file", Toast.LENGTH_LONG).show()
                    } else {
                        try {
                            importFileLauncher.launch(
                                arrayOf("text/x-vcard", "text/vcard", "text/csv", "text/comma-separated-values", "*/*")
                            )
                        } catch (_: Throwable) {
                            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                if (showGoogleSyncDialog) {
                    GoogleAccountSyncDialog(
                        accounts = deviceGoogleAccounts,
                        onSyncAccount = { acctName ->
                            showGoogleSyncDialog = false
                            uiScope.launch {
                                authLoading = true
                                val requested = withContext(Dispatchers.IO) {
                                    GoogleContactImporter.requestGoogleSync(Account(acctName, "com.google"))
                                }
                                authStatus = if (requested) {
                                    "Syncing Google contacts for $acctName..."
                                } else {
                                    "Refreshing contacts from device for $acctName..."
                                }
                                delay(1600L)
                                reloadDeviceData(checkPermissionsStatus())
                                authStatus = "Contacts refreshed for $acctName!"
                                authLoading = false
                                Toast.makeText(this@MainActivity, "Contacts synced for $acctName", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenSyncSettings = {
                            showGoogleSyncDialog = false
                            runCatching {
                                startActivity(Intent(Settings.ACTION_SYNC_SETTINGS))
                            }.onFailure {
                                Toast.makeText(this@MainActivity, "Unable to open Sync Settings", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onImportFile = {
                            showGoogleSyncDialog = false
                            triggerImportFile()
                        },
                        onDismiss = { showGoogleSyncDialog = false }
                    )
                }

                availableUpdateDialog?.let { updateRes ->
                    val (curCode, curName) = remember { AppUpdateChecker.getCurrentVersionInfo(this@MainActivity) }
                    UpdateAvailableDialog(
                        updateResult = updateRes,
                        currentVersionCode = curCode,
                        currentVersionName = curName,
                        onDismiss = {
                            dismissedUpdateVersion = updateRes.latestVersionName
                            availableUpdateDialog = null
                        }
                    )
                }

                if (showAuthScreen) {
                    AuthAndImportScreen(
                        currentUser = currentUser,
                        isLoading = authLoading,
                        errorMessage = authError,
                        statusMessage = authStatus,
                        googleSyncedCount = googleSyncedCount,
                        onEmailSignIn = { emailInput, passInput ->
                            uiScope.launch {
                                authLoading = true
                                authError = null
                                authStatus = null
                                when (val res = authManager.signInWithEmail(emailInput, passInput)) {
                                    is DialerAuthResult.Success -> {
                                        currentUser = res.user
                                        GameModePrefs.setAuthWelcomeSeen(this@MainActivity, true)
                                        authStatus = "Signed in as ${res.user.email}"
                                    }
                                    is DialerAuthResult.Error -> authError = res.message
                                    DialerAuthResult.Cancelled -> Unit
                                }
                                authLoading = false
                            }
                        },
                        onEmailSignUp = { nameInput, emailInput, passInput ->
                            uiScope.launch {
                                authLoading = true
                                authError = null
                                authStatus = null
                                when (val res = authManager.signUpWithEmail(nameInput, emailInput, passInput)) {
                                    is DialerAuthResult.Success -> {
                                        currentUser = res.user
                                        GameModePrefs.setAuthWelcomeSeen(this@MainActivity, true)
                                        authStatus = "Account created for ${res.user.email}"
                                    }
                                    is DialerAuthResult.Error -> authError = res.message
                                    DialerAuthResult.Cancelled -> Unit
                                }
                                authLoading = false
                            }
                        },
                        onGoogleSignIn = {
                            uiScope.launch {
                                authLoading = true
                                authError = null
                                authStatus = null
                                when (val res = authManager.signInWithGoogle()) {
                                    is DialerAuthResult.Success -> {
                                        currentUser = res.user
                                        GameModePrefs.setAuthWelcomeSeen(this@MainActivity, true)
                                        authStatus = "Signed in with Google: ${res.user.email}"
                                    }
                                    is DialerAuthResult.Error -> authError = res.message
                                    DialerAuthResult.Cancelled -> authStatus = "Google sign-in cancelled."
                                }
                                authLoading = false
                            }
                        },
                        onSignOut = {
                            uiScope.launch {
                                authLoading = true
                                authManager.signOut()
                                currentUser = null
                                authStatus = "Signed out."
                                authLoading = false
                            }
                        },
                        onSyncGoogleAccount = triggerSyncGoogleAccount,
                        onImportContactsFile = triggerImportFile,
                        onSkipOrClose = {
                            GameModePrefs.setAuthWelcomeSeen(this@MainActivity, true)
                            showAuthScreen = false
                        }
                    )
                } else {
                LiquidGlassBackdrop {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        when (selectedTab) {
                            0 -> CallsAndKeypadTab(
                                number = dialNumber,
                                isKeypadOpen = isKeypadOpen,
                                onKeypadOpenChange = { isKeypadOpen = it },
                                recents = recents,
                                contacts = contacts,
                                recordings = recordings,
                                permissionStatus = permissionStatus,
                                isGameModeEnabled = settings.isGameModeEnabled,
                                onToggleGameMode = {
                                    GameModePrefs.setGameModeEnabled(this@MainActivity, !settings.isGameModeEnabled)
                                },
                                onAppendDigit = { dialNumber += it },
                                onSetNumber = { dialNumber = it },
                                onBackspace = { if (dialNumber.isNotEmpty()) dialNumber = dialNumber.dropLast(1) },
                                onClearNumber = { dialNumber = "" },
                                onPlaceCall = placeCall,
                                onOpenCallDetail = { item ->
                                    startActivity(
                                        Intent(this@MainActivity, CallDetailActivity::class.java).apply {
                                            putExtra(CallDetailActivity.EXTRA_NAME, item.name)
                                            putExtra(CallDetailActivity.EXTRA_NUMBER, item.number)
                                            putExtra(CallDetailActivity.EXTRA_TYPE, item.type)
                                            putExtra(CallDetailActivity.EXTRA_DATE_MILLIS, item.dateMillis)
                                            putExtra(CallDetailActivity.EXTRA_DURATION_SEC, item.durationSec)
                                            putExtra(CallDetailActivity.EXTRA_PHOTO_URI, item.photoUri)
                                            putExtra(CallDetailActivity.EXTRA_CONTACT_ID, item.contactId)
                                        }
                                    )
                                },
                                onOpenContactDetail = { contact ->
                                    startActivity(
                                        Intent(this@MainActivity, CallDetailActivity::class.java).apply {
                                            putExtra(CallDetailActivity.EXTRA_NAME, contact.name)
                                            putExtra(CallDetailActivity.EXTRA_NUMBER, contact.number)
                                            putExtra(CallDetailActivity.EXTRA_TYPE, CallLog.Calls.OUTGOING_TYPE)
                                            putExtra(CallDetailActivity.EXTRA_PHOTO_URI, contact.photoUri)
                                            putExtra(CallDetailActivity.EXTRA_CONTACT_ID, contact.contactId)
                                        }
                                    )
                                },
                                onRequestPermissions = requestRuntimePermissions,
                                onOpenSetupTab = { selectedTab = 3 }
                            )
                            1 -> ContactsTab(
                                contacts = contacts,
                                hasContactsPermission = permissionStatus.hasContactsPermission,
                                signedInEmail = currentUser?.email,
                                onRequestPermissions = requestRuntimePermissions,
                                onOpenAuthOrImport = {
                                    authError = null
                                    authStatus = null
                                    showAuthScreen = true
                                },
                                onCallNumber = placeCall
                            )
                            2 -> RecordingsTab(
                                settings = settings,
                                hasMicPermission = permissionStatus.hasMicrophonePermission,
                                hasCaptureAudioOutput = permissionStatus.hasCaptureAudioOutput,
                                hasAccessibilityHelper = permissionStatus.hasAccessibilityHelper,
                                isTestingMic = isTestingMic,
                                recordings = recordings,
                                playingRecordingId = playingRecId,
                                onSelectAutoRecordMode = { mode ->
                                    GameModePrefs.setAutoRecordMode(this@MainActivity, mode)
                                    if (mode != AutoRecordMode.OFF && !permissionStatus.hasMicrophonePermission) {
                                        requestMicPermission()
                                    }
                                },
                                onSelectAudioSource = { src ->
                                    GameModePrefs.setRecordAudioSource(this@MainActivity, src)
                                },
                                onToggleAutoSpeakerRec = { enabled ->
                                    GameModePrefs.setAutoSpeakerWhenRecording(this@MainActivity, enabled)
                                },
                                onShowKernelSuInfo = {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Rooted only: flash /Download/GameDialer-v2.9-KernelSU.zip in KernelSU/Magisk & reboot",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onOpenAccessibilitySettings = {
                                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                },
                                onRequestMicPermission = requestMicPermission,
                                onTestMicRecording = {
                                    if (!permissionStatus.hasMicrophonePermission) {
                                        requestMicPermission()
                                    } else {
                                        uiScope.launch {
                                            isTestingMic = true
                                            val tester = CallRecorderManager(this@MainActivity)
                                            if (tester.startRecording("Mic_Test", "Test", isMicTest = true)) {
                                                delay(3000L)
                                                tester.stopRecording()
                                                recordings = CallRecorderManager.listRecordings(this@MainActivity)
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "3s test recording saved! Tap Play to listen.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    tester.lastError ?: "Mic test failed",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            isTestingMic = false
                                        }
                                    }
                                },
                                onRefresh = {
                                    recordings = CallRecorderManager.listRecordings(this@MainActivity)
                                },
                                onPlayOrStopRecording = playOrStopRecording,
                                onShareRecording = shareRecordingItem,
                                onDeleteRecording = deleteRecordingItem
                            )
                            else -> GameModeAndPermissionsTab(
                                settings = settings,
                                permissionStatus = permissionStatus,
                                installedApps = installedApps,
                                recordings = recordings,
                                playingRecordingId = playingRecId,
                                isPreviewActive = callState?.isSimulated == true,
                                currentUserEmail = currentUser?.email,
                                onOpenAccountScreen = {
                                    authError = null
                                    authStatus = null
                                    showAuthScreen = true
                                },
                                onToggleGameMode = { GameModePrefs.setGameModeEnabled(this@MainActivity, it) },
                                onToggleAlwaysBanner = { GameModePrefs.setAlwaysBannerMode(this@MainActivity, it) },
                                onToggleAutoDetect = { enabled ->
                                    GameModePrefs.setAutoDetectGames(this@MainActivity, enabled)
                                    if (enabled) {
                                        GameModePrefs.syncAutoGameModeFromUsageStats(this@MainActivity)
                                    }
                                },
                                onToggleAutoSpeaker = { GameModePrefs.setAutoSpeakerOnAnswer(this@MainActivity, it) },
                                onSelectThemeStyle = { style ->
                                    GameModePrefs.setThemeStyle(this@MainActivity, style)
                                    OneColors.applyTheme(style)
                                },
                                onSelectAutoRecordMode = { mode ->
                                    GameModePrefs.setAutoRecordMode(this@MainActivity, mode)
                                    if (mode != AutoRecordMode.OFF && !permissionStatus.hasMicrophonePermission) {
                                        requestMicPermission()
                                    }
                                },
                                onPlayOrStopRecording = playOrStopRecording,
                                onDeleteRecording = deleteRecordingItem,
                                onToggleGamePackage = { GameModePrefs.toggleGamePackage(this@MainActivity, it) },
                                onPreviewBanner = {
                                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Enable 'Display over other apps' first",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        requestOverlay()
                                    } else {
                                        previewController.startPreview(fullScreen = false)
                                    }
                                },
                                onPreviewFullScreen = {
                                    previewController.startPreview(fullScreen = true)
                                },
                                onRequestDefaultDialer = requestDefaultDialer,
                                onRequestOverlayPermission = requestOverlay,
                                onRequestRuntimePermissions = requestRuntimePermissions,
                                onRequestMicPermission = requestMicPermission,
                                onRequestUsageStats = requestUsageStats,
                                onOpenAccessibilitySettings = {
                                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                },
                                onRequestFullScreenIntent = requestFullScreenIntent,
                                onOpenOemBackgroundSettings = openOemBackgroundSettings,
                                onOpenAppInfo = openAppInfo
                            )
                        }

                        // Compact OneDialer-style floating glass bottom pill dock + non-overlapping Dialpad FAB
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassCard(
                                cornerRadius = 50.dp,
                                tintAlpha = 0.94f
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DockItem(
                                        icon = Icons.Rounded.Call,
                                        label = "Calls",
                                        selected = selectedTab == 0,
                                        onClick = { selectedTab = 0 }
                                    )
                                    DockItem(
                                        icon = Icons.Rounded.Contacts,
                                        label = "Contacts",
                                        selected = selectedTab == 1,
                                        onClick = { selectedTab = 1 }
                                    )
                                    DockItem(
                                        icon = Icons.Rounded.Mic,
                                        label = "Recordings",
                                        selected = selectedTab == 2,
                                        onClick = {
                                            recordings = CallRecorderManager.listRecordings(this@MainActivity)
                                            selectedTab = 2
                                        }
                                    )
                                    DockItem(
                                        icon = Icons.Rounded.SportsEsports,
                                        label = "Setup",
                                        selected = selectedTab == 3,
                                        onClick = { selectedTab = 3 }
                                    )
                                }
                            }

                            if (selectedTab == 0 && !isKeypadOpen) {
                                LiquidGlassActionButton(
                                    onClick = { isKeypadOpen = true },
                                    modifier = Modifier.size(56.dp),
                                    shape = CircleShape,
                                    containerBrush = Brush.verticalGradient(
                                        listOf(OneColors.Green, OneColors.GreenDark)
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Dialpad,
                                        contentDescription = "Open Keypad",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    private fun checkPermissionsStatus(): PermissionStatus {
        val isDefault = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            val tm = getSystemService(TelecomManager::class.java)
            tm?.defaultDialerPackage == packageName
        }

        val hasOverlay = Settings.canDrawOverlays(this)
        val hasPhone = listOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_CALL_LOG
        ).all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        val hasContacts = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasBt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasCapture = CallRecorderManager.hasCaptureAudioOutput(this)
        val hasAcc = CallRecorderAccessibilityService.isEnabled(this)
        val hasUsage = GameModePrefs.hasUsageStatsPermission(this)
        val hasFullScreenIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val nm = getSystemService(android.app.NotificationManager::class.java)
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
            hasFullScreenIntent = hasFullScreenIntent
        )
    }

    private fun loadRecentCalls(savedContacts: List<ContactItem>): List<RecentCallItem> {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val exactMap = HashMap<String, String>(savedContacts.size)
        val tailMap = HashMap<String, String>(savedContacts.size)
        val exactContactMap = HashMap<String, ContactItem>(savedContacts.size)
        val tailContactMap = HashMap<String, ContactItem>(savedContacts.size)
        for (c in savedContacts) {
            val digits = c.number.filter(Char::isDigit)
            if (digits.isNotBlank() && c.name.isNotBlank()) {
                exactMap.putIfAbsent(digits, c.name)
                exactContactMap.putIfAbsent(digits, c)
                val tail = if (digits.length >= 10) digits.takeLast(10) else digits
                if (tail.length >= 7) {
                    tailMap.putIfAbsent(tail, c.name)
                    tailContactMap.putIfAbsent(tail, c)
                }
            }
        }

        val results = mutableListOf<RecentCallItem>()
        return try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.CACHED_PHOTO_URI
                ),
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val cachedPhotoIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
                while (cursor.moveToNext() && results.size < 1000) {
                    val number = cursor.getString(numIdx).orEmpty()
                    if (number.isNotBlank()) {
                        val digits = number.filter(Char::isDigit)
                        val tail = if (digits.length >= 10) digits.takeLast(10) else digits
                        val contactMatch = exactContactMap[digits] ?: if (tail.length >= 7) tailContactMap[tail] else null
                        val contactName = exactMap[digits] ?: if (tail.length >= 7) tailMap[tail] else null
                        val cachedName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }
                        val cachedPhoto = if (cachedPhotoIdx >= 0) {
                            cursor.getString(cachedPhotoIdx)?.takeIf { it.isNotBlank() }
                        } else null
                        results.add(
                            RecentCallItem(
                                name = contactName ?: cachedName,
                                number = number,
                                type = cursor.getInt(typeIdx),
                                dateMillis = cursor.getLong(dateIdx),
                                durationSec = if (durIdx >= 0) cursor.getLong(durIdx) else 0L,
                                photoUri = contactMatch?.photoUri ?: cachedPhoto,
                                contactId = contactMatch?.contactId ?: 0L
                            )
                        )
                    }
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadContacts(): List<ContactItem> {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val results = mutableListOf<ContactItem>()
        val seen = HashSet<String>()
        return try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val cidIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                while (cursor.moveToNext()) {
                    val cid = if (cidIdx >= 0) cursor.getLong(cidIdx) else 0L
                    val rawName = cursor.getString(nameIdx)?.trim().orEmpty()
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    val displayName = rawName.ifBlank { num }
                    val thumb = if (thumbIdx >= 0) cursor.getString(thumbIdx)?.takeIf { it.isNotBlank() } else null
                    val fullPhoto = if (photoIdx >= 0) cursor.getString(photoIdx)?.takeIf { it.isNotBlank() } else null
                    val photoUri = thumb ?: fullPhoto
                    val normalizedDigits = num.filter { it.isDigit() || it == '+' }.ifBlank { num }
                    val key = "${displayName.lowercase()}_$normalizedDigits"
                    if (num.isNotBlank() && seen.add(key)) {
                        results.add(
                            ContactItem(
                                name = displayName,
                                number = num,
                                photoUri = photoUri,
                                contactId = cid
                            )
                        )
                    }
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Composable
private fun DockItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color.White else OneColors.TextSecondary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) Color.White else OneColors.TextSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        )
    }
}
