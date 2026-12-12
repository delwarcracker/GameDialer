package com.gamedialer.app.ui.navigation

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gamedialer.app.gamemode.AutoRecordMode
import com.gamedialer.app.gamemode.GameModeSettings
import com.gamedialer.app.telecom.CallUiState
import com.gamedialer.app.telecom.RecordedCallFile
import com.gamedialer.app.ui.AuthAndImportScreen
import com.gamedialer.app.ui.CallsAndKeypadTab
import com.gamedialer.app.ui.ContactItem
import com.gamedialer.app.ui.ContactsTab
import com.gamedialer.app.ui.DialerUiState
import com.gamedialer.app.ui.DialerViewModel
import com.gamedialer.app.ui.GameModeAndPermissionsTab
import com.gamedialer.app.ui.GoogleAccountSyncDialog
import com.gamedialer.app.ui.LiquidGlassActionButton
import com.gamedialer.app.ui.LiquidGlassBackdrop
import com.gamedialer.app.ui.LiquidGlassCard
import com.gamedialer.app.ui.OneColors
import com.gamedialer.app.ui.RecentCallItem
import com.gamedialer.app.ui.RecordingsTab
import com.gamedialer.app.ui.UpdateAvailableDialog

enum class DialerRoute(val route: String, val label: String, val icon: ImageVector) {
    CALLS("calls", "Calls", Icons.Rounded.Call),
    CONTACTS("contacts", "Contacts", Icons.Rounded.Contacts),
    RECORDINGS("recordings", "Recordings", Icons.Rounded.Mic),
    SETUP("setup", "Setup", Icons.Rounded.SportsEsports)
}

@Composable
fun GameDialerAppHost(
    uiState: DialerUiState,
    settings: GameModeSettings,
    callState: CallUiState?,
    currentVersionCode: Int,
    currentVersionName: String,
    viewModel: DialerViewModel,
    onPlaceCall: (String) -> Unit,
    onOpenCallDetail: (RecentCallItem) -> Unit,
    onOpenContactDetail: (ContactItem) -> Unit,
    onShareRecording: (RecordedCallFile) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestUsageStats: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestFullScreenIntent: () -> Unit,
    onOpenOemBackgroundSettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onTriggerSyncGoogleAccount: () -> Unit,
    onTriggerImportFile: () -> Unit,
    onOpenSyncSettings: () -> Unit,
    onPreviewBanner: () -> Unit,
    onPreviewFullScreen: () -> Unit,
    onShowKernelSuInfo: () -> Unit
) {
    if (uiState.showGoogleSyncDialog) {
        GoogleAccountSyncDialog(
            accounts = uiState.deviceGoogleAccounts,
            onSyncAccount = { viewModel.syncGoogleAccount(it) },
            onOpenSyncSettings = {
                viewModel.dismissGoogleSyncDialog()
                onOpenSyncSettings()
            },
            onImportFile = {
                viewModel.dismissGoogleSyncDialog()
                onTriggerImportFile()
            },
            onDismiss = { viewModel.dismissGoogleSyncDialog() }
        )
    }

    uiState.availableUpdateDialog?.let { updateRes ->
        UpdateAvailableDialog(
            updateResult = updateRes,
            currentVersionCode = currentVersionCode,
            currentVersionName = currentVersionName,
            onDismiss = { viewModel.dismissUpdateDialog(updateRes.latestVersionName) }
        )
    }

    if (uiState.showAuthScreen) {
        AuthAndImportScreen(
            currentUser = uiState.currentUser,
            isLoading = uiState.authLoading,
            errorMessage = uiState.authError,
            statusMessage = uiState.authStatus,
            googleSyncedCount = uiState.googleSyncedCount,
            onEmailSignIn = viewModel::signInWithEmail,
            onEmailSignUp = viewModel::signUpWithEmail,
            onGoogleSignIn = viewModel::signInWithGoogle,
            onSignOut = viewModel::signOut,
            onSyncGoogleAccount = onTriggerSyncGoogleAccount,
            onImportContactsFile = onTriggerImportFile,
            onSkipOrClose = viewModel::closeAuthScreen
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DialerRoute.CALLS.route

    val navigateTo: (DialerRoute) -> Unit = { dest ->
        if (dest == DialerRoute.RECORDINGS) {
            viewModel.refreshRecordingsAndVoicemails()
        }
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LiquidGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            NavHost(
                navController = navController,
                startDestination = DialerRoute.CALLS.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(DialerRoute.CALLS.route) {
                    CallsAndKeypadTab(
                        number = uiState.dialNumber,
                        isKeypadOpen = uiState.isKeypadOpen,
                        onKeypadOpenChange = viewModel::setKeypadOpen,
                        recents = uiState.recents,
                        contacts = uiState.contacts,
                        recordings = uiState.recordings,
                        permissionStatus = uiState.permissionStatus,
                        isGameModeEnabled = settings.isGameModeEnabled,
                        onToggleGameMode = { viewModel.toggleGameMode(!settings.isGameModeEnabled) },
                        onAppendDigit = viewModel::appendDialDigit,
                        onSetNumber = viewModel::setDialNumber,
                        onBackspace = viewModel::backspaceDialNumber,
                        onClearNumber = viewModel::clearDialNumber,
                        onPlaceCall = onPlaceCall,
                        onOpenCallDetail = onOpenCallDetail,
                        onOpenContactDetail = onOpenContactDetail,
                        onRequestPermissions = onRequestRuntimePermissions,
                        onOpenSetupTab = { navigateTo(DialerRoute.SETUP) }
                    )
                }

                composable(DialerRoute.CONTACTS.route) {
                    ContactsTab(
                        contacts = uiState.contacts,
                        hasContactsPermission = uiState.permissionStatus.hasContactsPermission,
                        signedInEmail = uiState.currentUser?.email,
                        onRequestPermissions = onRequestRuntimePermissions,
                        onOpenAuthOrImport = viewModel::openAuthScreen,
                        onCallNumber = onPlaceCall
                    )
                }

                composable(DialerRoute.RECORDINGS.route) {
                    RecordingsTab(
                        settings = settings,
                        hasMicPermission = uiState.permissionStatus.hasMicrophonePermission,
                        hasCaptureAudioOutput = uiState.permissionStatus.hasCaptureAudioOutput,
                        hasAccessibilityHelper = uiState.permissionStatus.hasAccessibilityHelper,
                        isTestingMic = uiState.isTestingMic,
                        recordings = uiState.recordings,
                        playingRecordingId = uiState.playingRecordingId,
                        voicemails = uiState.voicemails,
                        isRecordingGreeting = uiState.isRecordingGreeting,
                        isRecordingMemo = uiState.isRecordingVoicemailMemo,
                        playingVoicemailId = uiState.playingVoicemailId,
                        onSelectAutoRecordMode = { mode ->
                            viewModel.setAutoRecordMode(mode)
                            if (mode != AutoRecordMode.OFF && !uiState.permissionStatus.hasMicrophonePermission) {
                                onRequestMicPermission()
                            }
                        },
                        onSelectAudioSource = viewModel::setRecordAudioSource,
                        onToggleAutoSpeakerRec = viewModel::setAutoSpeakerRec,
                        onShowKernelSuInfo = onShowKernelSuInfo,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onRequestMicPermission = onRequestMicPermission,
                        onTestMicRecording = {
                            if (!uiState.permissionStatus.hasMicrophonePermission) {
                                onRequestMicPermission()
                            } else {
                                viewModel.runMicTest()
                            }
                        },
                        onRefresh = viewModel::refreshRecordingsAndVoicemails,
                        onPlayOrStopRecording = viewModel::playOrStopRecording,
                        onShareRecording = onShareRecording,
                        onDeleteRecording = viewModel::deleteRecording,
                        onSaveVoicemailGreeting = viewModel::saveVoicemailGreeting,
                        onToggleRecordGreeting = {
                            if (!uiState.permissionStatus.hasMicrophonePermission) {
                                onRequestMicPermission()
                            } else {
                                viewModel.toggleRecordVoicemailGreeting()
                            }
                        },
                        onToggleRecordVoicemailMemo = {
                            if (!uiState.permissionStatus.hasMicrophonePermission) {
                                onRequestMicPermission()
                            } else {
                                viewModel.toggleRecordVoicemailMemo()
                            }
                        },
                        onPlayOrStopVoicemail = viewModel::playOrStopVoicemail,
                        onMarkVoicemailRead = viewModel::markVoicemailRead,
                        onDeleteVoicemail = viewModel::deleteVoicemail
                    )
                }

                composable(DialerRoute.SETUP.route) {
                    GameModeAndPermissionsTab(
                        settings = settings,
                        permissionStatus = uiState.permissionStatus,
                        installedApps = uiState.installedApps,
                        recordings = uiState.recordings,
                        playingRecordingId = uiState.playingRecordingId,
                        isPreviewActive = callState?.isSimulated == true,
                        currentUserEmail = uiState.currentUser?.email,
                        flaggedCallerCount = uiState.flaggedCallerCount,
                        onOpenAccountScreen = viewModel::openAuthScreen,
                        onToggleGameMode = viewModel::toggleGameMode,
                        onToggleAlwaysBanner = viewModel::toggleAlwaysBanner,
                        onToggleAutoDetect = viewModel::toggleAutoDetect,
                        onToggleAutoSpeaker = viewModel::toggleAutoSpeaker,
                        onSelectThemeStyle = viewModel::selectTheme,
                        onSelectAutoRecordMode = { mode ->
                            viewModel.setAutoRecordMode(mode)
                            if (mode != AutoRecordMode.OFF && !uiState.permissionStatus.hasMicrophonePermission) {
                                onRequestMicPermission()
                            }
                        },
                        onSelectCallScreeningMode = viewModel::setCallScreeningMode,
                        onRequestCallScreeningRole = onRequestCallScreeningRole,
                        onRunBackgroundSyncNow = viewModel::runBackgroundSyncNow,
                        onPlayOrStopRecording = viewModel::playOrStopRecording,
                        onDeleteRecording = viewModel::deleteRecording,
                        onToggleGamePackage = viewModel::toggleGamePackage,
                        onPreviewBanner = onPreviewBanner,
                        onPreviewFullScreen = onPreviewFullScreen,
                        onRequestDefaultDialer = onRequestDefaultDialer,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onRequestRuntimePermissions = onRequestRuntimePermissions,
                        onRequestMicPermission = onRequestMicPermission,
                        onRequestUsageStats = onRequestUsageStats,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onRequestFullScreenIntent = onRequestFullScreenIntent,
                        onOpenOemBackgroundSettings = onOpenOemBackgroundSettings,
                        onOpenAppInfo = onOpenAppInfo
                    )
                }
            }

            // Floating Glass Bottom Navigation Dock + Dialpad FAB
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
                        DialerRoute.entries.forEach { dest ->
                            DockItem(
                                icon = dest.icon,
                                label = dest.label,
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest) }
                            )
                        }
                    }
                }

                if (currentRoute == DialerRoute.CALLS.route && !uiState.isKeypadOpen) {
                    LiquidGlassActionButton(
                        onClick = { viewModel.setKeypadOpen(true) },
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
