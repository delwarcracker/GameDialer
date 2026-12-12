package com.gamedialer.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gamedialer.app.gamemode.AppUpdateChecker
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.telecom.BannerPreviewController
import com.gamedialer.app.telecom.CallStateStore
import com.gamedialer.app.telecom.PermissionHelper
import com.gamedialer.app.ui.CallDetailActivity
import com.gamedialer.app.ui.DialerViewModel
import com.gamedialer.app.ui.OneColors
import com.gamedialer.app.ui.navigation.GameDialerAppHost

class MainActivity : ComponentActivity() {

    private lateinit var previewController: BannerPreviewController
    private val viewModel: DialerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        GameModePrefs.init(this)
        OneColors.applyTheme(GameModePrefs.settings.value.themeStyle)
        previewController = BannerPreviewController(this)

        val initialDialNumber = intent?.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart.orEmpty()
        viewModel.applyInitialDialNumber(initialDialNumber)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val uiState by viewModel.uiState.collectAsState()
                val settings by GameModePrefs.settings.collectAsState()
                val callState by CallStateStore.callState.collectAsState()
                val (curCode, curName) = remember { AppUpdateChecker.getCurrentVersionInfo(this@MainActivity) }

                LaunchedEffect(settings.themeStyle) {
                    OneColors.applyTheme(settings.themeStyle)
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.onResume()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(Unit) {
                    viewModel.triggerAutoUpdateCheck(force = true)
                }

                val roleLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) {
                    viewModel.reloadDeviceData(PermissionHelper.checkPermissionsStatus(this@MainActivity))
                }

                val permsLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.reloadDeviceData(PermissionHelper.checkPermissionsStatus(this@MainActivity))
                }

                val importFileLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importContactsFromUri(uri)
                    }
                }

                val writeContactsLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        runCatching {
                            importFileLauncher.launch(
                                arrayOf("text/x-vcard", "text/vcard", "text/csv", "text/comma-separated-values", "*/*")
                            )
                        }.onFailure {
                            Toast.makeText(this@MainActivity, "No file picker available", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "Allow Contacts write permission to import .vcf/.csv files",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                val requestRuntimePermissions: () -> Unit = {
                    permsLauncher.launch(PermissionHelper.coreRuntimePermissions())
                }

                val placeCall: (String) -> Unit = { numberToCall ->
                    val cleaned = numberToCall.trim()
                    if (cleaned.isNotEmpty()) {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CALL_PHONE)
                            == PackageManager.PERMISSION_GRANTED
                        ) {
                            val tm = getSystemService(TelecomManager::class.java)
                            tm?.placeCall(Uri.fromParts("tel", cleaned, null), Bundle())
                        } else {
                            requestRuntimePermissions()
                            Toast.makeText(this@MainActivity, "Please allow Phone permission to place calls", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                GameDialerAppHost(
                    uiState = uiState,
                    settings = settings,
                    callState = callState,
                    currentVersionCode = curCode,
                    currentVersionName = curName,
                    viewModel = viewModel,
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
                    onShareRecording = { rec ->
                        runCatching {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "audio/mp4"
                                putExtra(Intent.EXTRA_STREAM, rec.contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(shareIntent, "Share Call Recording"))
                        }.onFailure {
                            Toast.makeText(this@MainActivity, "Unable to share this file", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRequestDefaultDialer = {
                        PermissionHelper.buildRoleDialerIntent(this@MainActivity)?.let { roleLauncher.launch(it) }
                    },
                    onRequestCallScreeningRole = {
                        val intent = PermissionHelper.buildRoleCallScreeningIntent(this@MainActivity)
                        if (intent != null) {
                            roleLauncher.launch(intent)
                        } else {
                            Toast.makeText(
                                this@MainActivity,
                                if (uiState.permissionStatus.hasCallScreeningRole) {
                                    "Call Screening is already active"
                                } else {
                                    "Call Screening role uses Default Phone App on this Android version"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onRequestOverlayPermission = {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                        )
                    },
                    onRequestRuntimePermissions = requestRuntimePermissions,
                    onRequestMicPermission = {
                        permsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    },
                    onRequestUsageStats = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onOpenAccessibilitySettings = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onRequestFullScreenIntent = {
                        PermissionHelper.openFullScreenIntentSettings(this@MainActivity)
                    },
                    onOpenOemBackgroundSettings = {
                        PermissionHelper.openOemBackgroundSettings(this@MainActivity)
                    },
                    onOpenAppInfo = {
                        PermissionHelper.openAppInfo(this@MainActivity)
                    },
                    onTriggerSyncGoogleAccount = {
                        if (!uiState.permissionStatus.hasContactsPermission) {
                            requestRuntimePermissions()
                            Toast.makeText(this@MainActivity, "Please allow Contacts permission first", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.prepareGoogleAccountSync()
                        }
                    },
                    onTriggerImportFile = {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.WRITE_CONTACTS)
                            == PackageManager.PERMISSION_GRANTED
                        ) {
                            runCatching {
                                importFileLauncher.launch(
                                    arrayOf("text/x-vcard", "text/vcard", "text/csv", "text/comma-separated-values", "*/*")
                                )
                            }.onFailure {
                                Toast.makeText(this@MainActivity, "No file picker available", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            writeContactsLauncher.launch(Manifest.permission.WRITE_CONTACTS)
                        }
                    },
                    onOpenSyncSettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_SYNC_SETTINGS)) }
                            .onFailure { PermissionHelper.openAppInfo(this@MainActivity) }
                    },
                    onPreviewBanner = {
                        if (!Settings.canDrawOverlays(this@MainActivity)) {
                            Toast.makeText(this@MainActivity, "Enable 'Display over other apps' first", Toast.LENGTH_LONG).show()
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        } else {
                            previewController.startPreview(fullScreen = false)
                        }
                    },
                    onPreviewFullScreen = {
                        previewController.startPreview(fullScreen = true)
                    },
                    onShowKernelSuInfo = {
                        Toast.makeText(
                            this@MainActivity,
                            "Rooted only: flash /Download/GameDialer-v3.0-KernelSU.zip in KernelSU/Magisk & reboot",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            }
        }
    }
}
