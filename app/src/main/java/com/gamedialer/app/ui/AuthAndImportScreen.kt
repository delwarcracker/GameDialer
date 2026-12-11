package com.gamedialer.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.gamedialer.app.gamemode.AppUpdateCheckResult
import com.gamedialer.app.gamemode.AppUpdateChecker
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseUser

@Composable
fun AuthAndImportScreen(
    currentUser: FirebaseUser?,
    isLoading: Boolean,
    errorMessage: String?,
    statusMessage: String?,
    googleSyncedCount: Int,
    onEmailSignIn: (String, String) -> Unit,
    onEmailSignUp: (String, String, String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncGoogleAccount: () -> Unit,
    onImportContactsFile: () -> Unit,
    onSkipOrClose: () -> Unit
) {
    var isSignUpMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Firebase Account",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Optional Sign-In, Sign-Up & Google Contacts",
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                }
                LiquidGlassPill(
                    modifier = Modifier.clickable { onSkipOrClose() },
                    tintColor = Color(0xFF232329),
                    tintAlpha = 0.92f,
                    borderAlpha = 0.28f
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (currentUser != null) "Done" else "Skip",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Skip",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (currentUser != null) {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(OneColors.Green.copy(alpha = 0.22f))
                                .border(1.5.dp, OneColors.Green.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = OneColors.Green,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "Signed-In User",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = currentUser.email ?: currentUser.uid,
                            style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LiquidGlassActionButton(
                            onClick = onSignOut,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            containerBrush = Brush.verticalGradient(
                                listOf(Color(0xFF3A1D22), Color(0xFF261216))
                            )
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Logout,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Sign Out",
                                    color = Color(0xFFFCA5A5),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            } else {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF141418))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val tabs = listOf(false to "Sign In", true to "Sign Up")
                            tabs.forEach { (signUpFlag, label) ->
                                val selected = isSignUpMode == signUpFlag
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) OneColors.Green else Color.Transparent)
                                        .clickable { isSignUpMode = signUpFlag }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        if (isSignUpMode) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Name", color = OneColors.TextSecondary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Person, null, tint = OneColors.TextSecondary)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = authFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address", color = OneColors.TextSecondary) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Email, null, tint = OneColors.TextSecondary)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = authFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password", color = OneColors.TextSecondary) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lock, null, tint = OneColors.TextSecondary)
                            },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = OneColors.TextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = authFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        LiquidGlassActionButton(
                            onClick = {
                                if (isSignUpMode) {
                                    onEmailSignUp(fullName, email, password)
                                } else {
                                    onEmailSignIn(email, password)
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.Center)
                                )
                            } else {
                                Text(
                                    text = if (isSignUpMode) "Create Account (Sign Up)" else "Sign In with Email",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.12f))
                            Text(
                                text = "  OR  ",
                                style = MaterialTheme.typography.labelSmall.copy(color = OneColors.TextSecondary)
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.12f))
                        }

                        LiquidGlassActionButton(
                            onClick = onGoogleSignIn,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF7DD3FC),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Continue with Google (Firebase)",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    tintAlpha = 0.25f
                ) {
                    Text(
                        text = errorMessage,
                        color = Color(0xFFFCA5A5),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    tintAlpha = 0.25f
                ) {
                    Text(
                        text = statusMessage,
                        color = Color(0xFF86EFAC),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Direct Google Contacts Import Card
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Import Google Contacts",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "$googleSyncedCount Google-synced contacts currently on device",
                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                            )
                        }
                    }

                    LiquidGlassActionButton(
                        onClick = onSyncGoogleAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        containerBrush = Brush.verticalGradient(
                            listOf(Color(0xFF0EA5E9), Color(0xFF0369A1))
                        )
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sync Device Google Account",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    LiquidGlassActionButton(
                        onClick = onImportContactsFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = Color(0xFF7DD3FC),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Import Google .vcf / .csv File",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            LiquidGlassActionButton(
                onClick = onSkipOrClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = OneColors.Green,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (currentUser != null) "Continue to GameDialer" else "Skip for now — Use Dialer directly",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectUpdateDownloadControls(
    updateResult: AppUpdateCheckResult?,
    currentVersionCode: Int,
    currentVersionName: String,
    onResultUpdated: (AppUpdateCheckResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var downloadStatus by remember { mutableStateOf<String?>(null) }

    fun startDirectDownload(isApk: Boolean) {
        if (isDownloading) return
        scope.launch {
            isDownloading = true
            downloadProgress = 0
            downloadStatus = "Preparing download..."

            val resolved = updateResult?.takeIf { !it.apkUrl.isNullOrBlank() || !it.kernelsuZipUrl.isNullOrBlank() }
                ?: AppUpdateChecker.checkForUpdate(
                    context = context,
                    currentVersionCode = currentVersionCode,
                    currentVersionName = currentVersionName
                ).also { onResultUpdated(it) }

            val targetUrl = if (isApk) resolved.apkUrl else resolved.kernelsuZipUrl
            if (targetUrl.isNullOrBlank()) {
                downloadStatus = "Download URL unavailable. Check internet connection."
                isDownloading = false
                return@launch
            }

            val ver = resolved.latestVersionName ?: currentVersionName
            val fileName = if (isApk) {
                "GameDialer-v$ver-release.apk"
            } else {
                "GameDialer-v$ver-KernelSU.zip"
            }
            val mime = if (isApk) "application/vnd.android.package-archive" else "application/zip"

            downloadStatus = "Downloading $fileName..."
            val result = AppUpdateChecker.downloadToDownloadsFolder(
                context = context,
                urlString = targetUrl,
                fileName = fileName,
                mimeType = mime,
                onProgress = { pct -> downloadProgress = pct }
            )

            result.onSuccess { savedUri ->
                downloadStatus = "Saved in Download/$fileName"
                Toast.makeText(context, "Saved to Download/$fileName", Toast.LENGTH_LONG).show()
                if (isApk) {
                    AppUpdateChecker.launchApkInstaller(context, savedUri)
                }
            }.onFailure { err ->
                downloadStatus = "Download failed: ${err.localizedMessage ?: "Network error"}"
            }
            isDownloading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isDownloading) {
            LinearProgressIndicator(
                progress = { (downloadProgress.coerceIn(0, 100)) / 100f },
                color = OneColors.Green,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
        downloadStatus?.let { status ->
            Text(
                text = if (isDownloading && downloadProgress > 0) "$status ($downloadProgress%)" else status,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (status.startsWith("Saved")) Color(0xFF86EFAC) else Color(0xFF7DD3FC)
                )
            )
        }

        Text(
            text = "Non-Root: Install APK  •  Root (KernelSU/Magisk): Flash .zip",
            style = MaterialTheme.typography.labelSmall.copy(color = OneColors.TextSecondary)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassActionButton(
                onClick = { startDirectDownload(isApk = true) },
                enabled = !isDownloading,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(12.dp),
                containerBrush = Brush.verticalGradient(
                    listOf(OneColors.Green, OneColors.GreenDark)
                )
            ) {
                Text(
                    text = if (updateResult?.isUpdateAvailable == true) "Update APK" else "APK (Non-Root)",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            LiquidGlassActionButton(
                onClick = { startDirectDownload(isApk = false) },
                enabled = !isDownloading,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Root (.zip)",
                    color = Color(0xFF7DD3FC),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    updateResult: AppUpdateCheckResult,
    currentVersionCode: Int,
    currentVersionName: String,
    onDismiss: () -> Unit
) {
    var latestResult by remember { mutableStateOf<AppUpdateCheckResult?>(updateResult) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF17171C),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Text(
                text = "Update Available (v${updateResult.latestVersionName ?: "New"})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current: v$currentVersionName (Build $currentVersionCode)",
                    style = MaterialTheme.typography.labelMedium.copy(color = OneColors.TextSecondary)
                )
                if (!updateResult.notes.isNullOrBlank()) {
                    Text(
                        text = updateResult.notes,
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.White)
                    )
                }
                Text(
                    text = "Downloads save straight to your phone's Download folder. Use APK for Non-Root devices, or Root (.zip) for KernelSU/Magisk.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF86EFAC))
                )
                DirectUpdateDownloadControls(
                    updateResult = latestResult,
                    currentVersionCode = currentVersionCode,
                    currentVersionName = currentVersionName,
                    onResultUpdated = { latestResult = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Later", color = OneColors.TextSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun AboutCreatorDialog(
    versionName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (actualVersionCode, actualVersionName) = remember {
        AppUpdateChecker.getCurrentVersionInfo(context)
    }
    val displayVersionName = actualVersionName.ifBlank { versionName }

    var checkingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<AppUpdateCheckResult?>(null) }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF17171C),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Text(
                text = "About GameDialer",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Version: v$displayVersionName (Build $actualVersionCode)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = OneColors.Green,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Creator: Delwar Hussain",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    )
                    Text(
                        text = "GitHub: @${AppUpdateChecker.GITHUB_USERNAME} (Tap to open)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFF7DD3FC),
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.clickable { openUrl(AppUpdateChecker.GITHUB_REPO_URL) }
                    )
                }

                Text(
                    text = "Game Mode auto-detection, Floating Call Banner, KernelSU 2-way VOICE_CALL recording, Proximity screen-off, Firebase Sign-In & Google Contacts import.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = OneColors.TextSecondary,
                        textAlign = TextAlign.Start
                    )
                )

                LiquidGlassActionButton(
                    onClick = {
                        scope.launch {
                            checkingUpdate = true
                            updateResult = AppUpdateChecker.checkForUpdate(
                                context = context,
                                currentVersionCode = actualVersionCode,
                                currentVersionName = displayVersionName
                            )
                            checkingUpdate = false
                        }
                    },
                    enabled = !checkingUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (checkingUpdate) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.Center)
                        )
                    } else {
                        Text(
                            text = "Check for Update",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                updateResult?.let { res ->
                    Text(
                        text = res.message,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = when {
                                res.isUpdateAvailable -> Color(0xFF86EFAC)
                                !res.isConfigured -> Color(0xFFFDE68A)
                                else -> Color(0xFF7DD3FC)
                            }
                        )
                    )
                }

                DirectUpdateDownloadControls(
                    updateResult = updateResult,
                    currentVersionCode = actualVersionCode,
                    currentVersionName = displayVersionName,
                    onResultUpdated = { updateResult = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = OneColors.Green, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun GoogleAccountSyncDialog(
    accounts: List<String>,
    onSyncAccount: (String) -> Unit,
    onOpenSyncSettings: () -> Unit,
    onImportFile: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF17171C),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Text("Sync Google Contacts", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (accounts.isEmpty()) {
                    Text(
                        text = "No Google accounts visible to the app yet. You can open Android Sync Settings or import a .vcf / .csv export from Google Contacts.",
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                } else {
                    Text(
                        text = "Tap a Google account to sync its contacts into GameDialer:",
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                    accounts.forEach { email ->
                        LiquidGlassActionButton(
                            onClick = { onSyncAccount(email) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            containerBrush = Brush.verticalGradient(
                                listOf(OneColors.Green, OneColors.GreenDark)
                            )
                        ) {
                            Text(
                                text = email,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }

                LiquidGlassActionButton(
                    onClick = onImportFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Import Google .vcf / .csv File",
                        color = Color(0xFF7DD3FC),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                LiquidGlassActionButton(
                    onClick = onOpenSyncSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Open Device Sync Settings",
                        color = OneColors.TextSecondary,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = OneColors.Green, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = OneColors.Green,
    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
    cursorColor = OneColors.Green
)
