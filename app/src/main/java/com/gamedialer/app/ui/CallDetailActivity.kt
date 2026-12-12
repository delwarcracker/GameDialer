package com.gamedialer.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gamedialer.app.protection.CallerIdRepository
import com.gamedialer.app.protection.CallerProtectionInsight
import com.gamedialer.app.protection.ScamRiskLevel
import com.gamedialer.app.telecom.CallRecorderManager
import com.gamedialer.app.telecom.ContactPhotoHelper
import com.gamedialer.app.telecom.RecordedCallFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class CallLogHistoryEntry(
    val id: Long,
    val type: Int,
    val dateMillis: Long,
    val durationSec: Long
)

class CallDetailActivity : ComponentActivity() {

    private var mediaPlayer: MediaPlayer? = null

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.gamedialer.app.gamemode.GameModePrefs.init(this)
        OneColors.applyTheme(com.gamedialer.app.gamemode.GameModePrefs.settings.value.themeStyle)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val callerName = intent.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }
        val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
        val callType = intent.getIntExtra(EXTRA_TYPE, CallLog.Calls.INCOMING_TYPE)
        val dateMillis = intent.getLongExtra(EXTRA_DATE_MILLIS, 0L)
        val durationSec = intent.getLongExtra(EXTRA_DURATION_SEC, 0L)
        val photoUriExtra = intent.getStringExtra(EXTRA_PHOTO_URI)?.takeIf { it.isNotBlank() }
        val contactIdExtra = intent.getLongExtra(EXTRA_CONTACT_ID, 0L)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                val callerIdRepo = remember { CallerIdRepository(this@CallDetailActivity) }
                var callerPhoto by remember { mutableStateOf<Bitmap?>(null) }
                var callHistory by remember { mutableStateOf<List<CallLogHistoryEntry>>(emptyList()) }
                var protectionInsight by remember { mutableStateOf<CallerProtectionInsight?>(null) }
                var customLabelDraft by remember { mutableStateOf(callerName.orEmpty()) }
                var matchedRecordings by remember {
                    mutableStateOf(
                        CallRecorderManager.findRecordingsForCall(
                            this@CallDetailActivity,
                            number,
                            callerName,
                            dateMillis,
                            durationSec
                        )
                    )
                }

                suspend fun refreshProtection() {
                    val isSaved = !callerName.isNullOrBlank()
                    val ins = callerIdRepo.inspectNumber(number, isSaved, callerName)
                    protectionInsight = ins
                    if (customLabelDraft.isBlank() && !ins.callerLabel.isNullOrBlank()) {
                        customLabelDraft = ins.callerLabel
                    }
                }

                LaunchedEffect(number, photoUriExtra, contactIdExtra) {
                    val loadedPhoto = withContext(Dispatchers.IO) {
                        ContactPhotoHelper.loadBitmap(
                            context = this@CallDetailActivity,
                            photoUriStr = photoUriExtra,
                            contactId = contactIdExtra,
                            number = number,
                            maxDim = 256
                        )
                    }
                    if (loadedPhoto != null) {
                        callerPhoto = loadedPhoto
                    }
                    val loadedHistory = withContext(Dispatchers.IO) {
                        loadCallHistoryForNumber(number)
                    }
                    callHistory = loadedHistory
                    refreshProtection()
                }
                var activeRecId by remember { mutableStateOf<String?>(null) }
                var isPlaying by remember { mutableStateOf(false) }
                var currentPosMs by remember { mutableIntStateOf(0) }
                var totalDurationMs by remember { mutableIntStateOf(0) }

                LaunchedEffect(activeRecId, isPlaying) {
                    while (activeRecId != null && isPlaying) {
                        val mp = mediaPlayer
                        if (mp != null && mp.isPlaying) {
                            currentPosMs = mp.currentPosition
                            totalDurationMs = mp.duration.coerceAtLeast(1)
                        }
                        delay(200L)
                    }
                }

                val togglePlay: (RecordedCallFile) -> Unit = { rec ->
                    if (activeRecId == rec.id) {
                        val mp = mediaPlayer
                        if (mp != null) {
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                mp.start()
                                isPlaying = true
                            }
                        }
                    } else {
                        mediaPlayer?.release()
                        mediaPlayer = MediaPlayer().apply {
                            try {
                                setDataSource(this@CallDetailActivity, rec.contentUri)
                                prepare()
                                totalDurationMs = duration.coerceAtLeast(1)
                                currentPosMs = 0
                                start()
                                activeRecId = rec.id
                                isPlaying = true
                                setOnCompletionListener {
                                    isPlaying = false
                                    currentPosMs = 0
                                }
                            } catch (_: Exception) {
                                Toast.makeText(
                                    this@CallDetailActivity,
                                    "Could not play recording",
                                    Toast.LENGTH_SHORT
                                ).show()
                                release()
                                mediaPlayer = null
                                activeRecId = null
                                isPlaying = false
                            }
                        }
                    }
                }

                val displayTitle = callerName ?: number.ifBlank { "Unknown" }
                val initials = displayTitle.trim().split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifEmpty { "?" }
                val avatarBg = OneColors.AvatarPalette[abs(displayTitle.hashCode()) % OneColors.AvatarPalette.size]

                LiquidGlassBackdrop {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        // Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassActionButton(
                                onClick = { finish() },
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.Center)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Call Information",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Caller Hero Card
                            item {
                                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(82.dp)
                                                .clip(CircleShape)
                                                .background(avatarBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val bmp = callerPhoto
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = displayTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Text(
                                                    text = initials,
                                                    style = MaterialTheme.typography.headlineSmall.copy(
                                                        color = Color(0xFF0A0A0C),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (callerName != null && number.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = number,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = OneColors.TextSecondary
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(18.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            DetailQuickAction(
                                                icon = Icons.Rounded.Call,
                                                label = "Call",
                                                tint = OneColors.Green
                                            ) {
                                                if (number.isNotBlank() &&
                                                    ContextCompat.checkSelfPermission(
                                                        this@CallDetailActivity,
                                                        Manifest.permission.CALL_PHONE
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    val tm = getSystemService(TelecomManager::class.java)
                                                    tm?.placeCall(Uri.fromParts("tel", number, null), Bundle())
                                                } else {
                                                    Toast.makeText(
                                                        this@CallDetailActivity,
                                                        "Grant Phone permission to call",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                            DetailQuickAction(
                                                icon = Icons.Rounded.Sms,
                                                label = "Message",
                                                tint = Color(0xFF38BDF8)
                                            ) {
                                                if (number.isNotBlank()) {
                                                    startActivity(
                                                        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
                                                    )
                                                }
                                            }
                                            DetailQuickAction(
                                                icon = Icons.Rounded.ContentCopy,
                                                label = "Copy",
                                                tint = Color.White
                                            ) {
                                                if (number.isNotBlank()) {
                                                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("Phone", number))
                                                    Toast.makeText(
                                                        this@CallDetailActivity,
                                                        "Number copied",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Call Details Metadata Card
                            item {
                                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Text(
                                            text = "Details",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))

                                        val (typeLabel, typeIcon, typeColor) = when (callType) {
                                            CallLog.Calls.OUTGOING_TYPE -> Triple(
                                                "Outgoing call",
                                                Icons.AutoMirrored.Rounded.CallMade,
                                                Color(0xFF38BDF8)
                                            )
                                            CallLog.Calls.MISSED_TYPE -> Triple(
                                                "Missed call",
                                                Icons.AutoMirrored.Rounded.CallMissed,
                                                OneColors.Red
                                            )
                                            else -> Triple(
                                                "Incoming call",
                                                Icons.AutoMirrored.Rounded.CallReceived,
                                                OneColors.Green
                                            )
                                        }

                                        DetailInfoRow(icon = typeIcon, tint = typeColor, label = "Type", value = typeLabel)
                                        if (dateMillis > 0L) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                color = Color.White.copy(alpha = 0.08f)
                                            )
                                            val formattedDate = SimpleDateFormat(
                                                "EEE, dd MMM yyyy • hh:mm a",
                                                Locale.getDefault()
                                            ).format(Date(dateMillis))
                                            DetailInfoRow(
                                                icon = Icons.Rounded.Schedule,
                                                tint = Color(0xFF7DD3FC),
                                                label = "Time",
                                                value = formattedDate
                                            )
                                        }
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            color = Color.White.copy(alpha = 0.08f)
                                        )
                                        val durText = when {
                                            durationSec <= 0L -> if (callType == CallLog.Calls.MISSED_TYPE) "Not answered" else "0s"
                                            durationSec < 60L -> "${durationSec}s"
                                            else -> "${durationSec / 60L}m ${durationSec % 60L}s"
                                        }
                                        DetailInfoRow(
                                            icon = Icons.Rounded.Timer,
                                            tint = Color(0xFFA7F3D0),
                                            label = "Duration",
                                            value = durText
                                        )
                                        if (callHistory.size > 1) {
                                            val totalSec = callHistory.sumOf { it.durationSec.coerceAtLeast(0L) }
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                color = Color.White.copy(alpha = 0.08f)
                                            )
                                            DetailInfoRow(
                                                icon = Icons.Rounded.History,
                                                tint = Color(0xFFC4B5FD),
                                                label = "Total Calls & Talk Time",
                                                value = "${callHistory.size} calls • ${formatDurationText(totalSec, false)}"
                                            )
                                        }
                                    }
                                }
                            }

                            // Caller ID, Spam Score & Scam Protection Card
                            protectionInsight?.let { ins ->
                                item {
                                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = if (ins.riskLevel == ScamRiskLevel.HIGH_RISK_SCAM || ins.riskLevel == ScamRiskLevel.SCAM_WARNING) {
                                                        Icons.Rounded.WarningAmber
                                                    } else {
                                                        Icons.Rounded.Shield
                                                    },
                                                    contentDescription = null,
                                                    tint = when (ins.riskLevel) {
                                                        ScamRiskLevel.HIGH_RISK_SCAM, ScamRiskLevel.SCAM_WARNING -> OneColors.Red
                                                        ScamRiskLevel.SUSPECTED_SPAM -> Color(0xFFFBBF24)
                                                        else -> OneColors.Green
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Caller ID & Scam Protection",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                ProtectionRiskBadge(
                                                    riskLevel = ins.riskLevel,
                                                    spamScore = ins.spamScore,
                                                    category = ins.category,
                                                    isBlocked = ins.isBlocked
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Spam Score: ${ins.spamScore}% • ${ins.regionOrCarrier ?: "Unknown Region"}",
                                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                                            )
                                            if (!ins.warningText.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = ins.warningText,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = Color(0xFFFCA5A5),
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                            }
                                            if (ins.reasons.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = ins.reasons.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFCBD5E1))
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = customLabelDraft,
                                                    onValueChange = { customLabelDraft = it },
                                                    label = { Text("Caller ID Label") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = OneColors.Green,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White,
                                                        focusedLabelColor = OneColors.Green,
                                                        unfocusedLabelColor = OneColors.TextSecondary
                                                    )
                                                )
                                                LiquidGlassActionButton(
                                                    onClick = {
                                                        scope.launch {
                                                            callerIdRepo.saveCustomCallerId(number, customLabelDraft)
                                                            refreshProtection()
                                                            Toast.makeText(this@CallDetailActivity, "Caller ID saved", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier.height(46.dp),
                                                    shape = RoundedCornerShape(12.dp),
                                                    containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
                                                ) {
                                                    Text(
                                                        text = "Save",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        modifier = Modifier
                                                            .padding(horizontal = 14.dp)
                                                            .align(Alignment.Center)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                LiquidGlassActionButton(
                                                    onClick = {
                                                        scope.launch {
                                                            callerIdRepo.setBlocked(number, !ins.isBlocked)
                                                            refreshProtection()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp),
                                                    shape = RoundedCornerShape(12.dp),
                                                    containerBrush = if (ins.isBlocked) {
                                                        Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
                                                    } else {
                                                        Brush.verticalGradient(listOf(OneColors.Red, Color(0xFFB91C1C)))
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (ins.isBlocked) "Unblock" else "Block",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.align(Alignment.Center)
                                                    )
                                                }
                                                LiquidGlassActionButton(
                                                    onClick = {
                                                        scope.launch {
                                                            callerIdRepo.reportAsSpam(number, isScam = true, blockAlso = false)
                                                            refreshProtection()
                                                            Toast.makeText(this@CallDetailActivity, "Reported as Scam", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text(
                                                        text = "Report Scam",
                                                        color = Color(0xFFFCA5A5),
                                                        fontWeight = FontWeight.SemiBold,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.align(Alignment.Center)
                                                    )
                                                }
                                                LiquidGlassActionButton(
                                                    onClick = {
                                                        scope.launch {
                                                            callerIdRepo.markSafe(number)
                                                            refreshProtection()
                                                            Toast.makeText(this@CallDetailActivity, "Marked Safe", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text(
                                                        text = "Mark Safe",
                                                        color = Color(0xFF86EFAC),
                                                        fontWeight = FontWeight.SemiBold,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.align(Alignment.Center)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Full Call History Section for this number
                            item {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = Color(0xFF7DD3FC),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Call History (${callHistory.size})",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            if (callHistory.isEmpty()) {
                                item {
                                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                                        Text(
                                            text = "No call history entries found for this number.",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = OneColors.TextSecondary
                                            ),
                                            modifier = Modifier.padding(18.dp)
                                        )
                                    }
                                }
                            } else {
                                item {
                                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                            callHistory.forEachIndexed { idx, entry ->
                                                val (entryLabel, entryIcon, entryColor) = when (entry.type) {
                                                    CallLog.Calls.OUTGOING_TYPE -> Triple(
                                                        "Outgoing call",
                                                        Icons.AutoMirrored.Rounded.CallMade,
                                                        Color(0xFF38BDF8)
                                                    )
                                                    CallLog.Calls.MISSED_TYPE -> Triple(
                                                        "Missed call",
                                                        Icons.AutoMirrored.Rounded.CallMissed,
                                                        OneColors.Red
                                                    )
                                                    CallLog.Calls.REJECTED_TYPE -> Triple(
                                                        "Rejected call",
                                                        Icons.AutoMirrored.Rounded.CallMissed,
                                                        Color(0xFFF59E0B)
                                                    )
                                                    else -> Triple(
                                                        "Incoming call",
                                                        Icons.AutoMirrored.Rounded.CallReceived,
                                                        OneColors.Green
                                                    )
                                                }
                                                val entryDateStr = SimpleDateFormat(
                                                    "EEE, dd MMM yyyy • hh:mm a",
                                                    Locale.getDefault()
                                                ).format(Date(entry.dateMillis))
                                                val entryDurStr = formatDurationText(
                                                    entry.durationSec,
                                                    entry.type == CallLog.Calls.MISSED_TYPE || entry.type == CallLog.Calls.REJECTED_TYPE
                                                )

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = entryIcon,
                                                        contentDescription = entryLabel,
                                                        tint = entryColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = entryLabel,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                color = if (entry.type == CallLog.Calls.MISSED_TYPE) OneColors.Red else Color.White,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        )
                                                        Text(
                                                            text = entryDateStr,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                color = OneColors.TextSecondary
                                                            )
                                                        )
                                                    }
                                                    LiquidGlassPill(
                                                        tintColor = entryColor,
                                                        tintAlpha = 0.16f,
                                                        borderAlpha = 0.35f
                                                    ) {
                                                        Text(
                                                            text = entryDurStr,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = Color.White,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        )
                                                    }
                                                }
                                                if (idx < callHistory.lastIndex) {
                                                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Call Recordings & Player Section
                            item {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FiberManualRecord,
                                        contentDescription = null,
                                        tint = OneColors.Red,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Call Recordings (${matchedRecordings.size})",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            if (matchedRecordings.isEmpty()) {
                                item {
                                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                                        Text(
                                            text = "No recording found for this call.",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = OneColors.TextSecondary
                                            ),
                                            modifier = Modifier.padding(18.dp)
                                        )
                                    }
                                }
                            } else {
                                items(matchedRecordings, key = { it.id }) { rec ->
                                    val isThisActive = activeRecId == rec.id
                                    val recPlaying = isThisActive && isPlaying
                                    val durMs = if (isThisActive && totalDurationMs > 0) totalDurationMs else rec.durationMs.toInt().coerceAtLeast(1000)
                                    val posMs = if (isThisActive) currentPosMs else 0

                                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                LiquidGlassActionButton(
                                                    onClick = { togglePlay(rec) },
                                                    modifier = Modifier.size(48.dp),
                                                    shape = CircleShape,
                                                    containerBrush = Brush.verticalGradient(
                                                        if (recPlaying) listOf(OneColors.Red, Color(0xFFB91C1C))
                                                        else listOf(OneColors.Green, OneColors.GreenDark)
                                                    )
                                                ) {
                                                    Icon(
                                                        imageVector = if (recPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (recPlaying) "Pause" else "Play",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .align(Alignment.Center)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = rec.displayName,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            color = Color.White,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val dateStr = SimpleDateFormat(
                                                        "dd MMM, hh:mm a",
                                                        Locale.getDefault()
                                                    ).format(Date(rec.timestampMillis))
                                                    Text(
                                                        text = "$dateStr • ${(rec.sizeBytes / 1024L).coerceAtLeast(1L)} KB",
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            color = OneColors.TextSecondary
                                                        )
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.Share,
                                                    contentDescription = "Share",
                                                    tint = Color(0xFF7DD3FC),
                                                    modifier = Modifier
                                                        .padding(horizontal = 8.dp)
                                                        .size(20.dp)
                                                        .clickable {
                                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "audio/mp4"
                                                                putExtra(Intent.EXTRA_STREAM, rec.contentUri)
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            }
                                                            startActivity(
                                                                Intent.createChooser(shareIntent, "Share Recording")
                                                            )
                                                        }
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = "Delete",
                                                    tint = OneColors.Red,
                                                    modifier = Modifier
                                                        .padding(start = 4.dp)
                                                        .size(20.dp)
                                                        .clickable {
                                                            if (isThisActive) {
                                                                mediaPlayer?.release()
                                                                mediaPlayer = null
                                                                activeRecId = null
                                                                isPlaying = false
                                                            }
                                                            CallRecorderManager.deleteRecording(this@CallDetailActivity, rec)
                                                            matchedRecordings = CallRecorderManager.findRecordingsForCall(
                                                                this@CallDetailActivity,
                                                                number,
                                                                callerName,
                                                                dateMillis,
                                                                durationSec
                                                            )
                                                        }
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            Slider(
                                                value = posMs.toFloat().coerceIn(0f, durMs.toFloat()),
                                                onValueChange = { newVal ->
                                                    if (isThisActive) {
                                                        currentPosMs = newVal.toInt()
                                                        mediaPlayer?.seekTo(newVal.toInt())
                                                    }
                                                },
                                                valueRange = 0f..durMs.toFloat(),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = OneColors.Green,
                                                    activeTrackColor = OneColors.Green,
                                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                                )
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = formatMs(posMs),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = OneColors.TextSecondary
                                                    )
                                                )
                                                Text(
                                                    text = formatMs(durMs),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = OneColors.TextSecondary
                                                    )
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
        }
    }

    private fun loadCallHistoryForNumber(number: String): List<CallLogHistoryEntry> {
        if (number.isBlank()) return emptyList()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val targetTail = ContactPhotoHelper.normalizeTail(number)
        val out = mutableListOf<CallLogHistoryEntry>()
        return try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls._ID,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION
                ),
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                while (cursor.moveToNext() && out.size < 200) {
                    val rowNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (rowNum.isBlank()) continue
                    val rowTail = ContactPhotoHelper.normalizeTail(rowNum)
                    val matched = if (targetTail.isNotBlank() && rowTail.isNotBlank()) {
                        rowTail == targetTail
                    } else {
                        rowNum.equals(number, ignoreCase = true)
                    }
                    if (matched) {
                        out.add(
                            CallLogHistoryEntry(
                                id = if (idIdx >= 0) cursor.getLong(idIdx) else out.size.toLong(),
                                type = if (typeIdx >= 0) cursor.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE,
                                dateMillis = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                                durationSec = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                            )
                        )
                    }
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun formatDurationText(durationSec: Long, isMissedOrRejected: Boolean): String {
        return when {
            durationSec <= 0L -> if (isMissedOrRejected) "Not answered" else "0s"
            durationSec < 60L -> "${durationSec}s"
            durationSec < 3600L -> "${durationSec / 60L}m ${durationSec % 60L}s"
            else -> "${durationSec / 3600L}h ${(durationSec % 3600L) / 60L}m"
        }
    }

    private fun formatMs(ms: Int): String {
        val sec = (ms / 1000).coerceAtLeast(0)
        return String.format("%02d:%02d", sec / 60, sec % 60)
    }

    companion object {
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_NUMBER = "extra_number"
        const val EXTRA_TYPE = "extra_type"
        const val EXTRA_DATE_MILLIS = "extra_date_millis"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_PHOTO_URI = "extra_photo_uri"
        const val EXTRA_CONTACT_ID = "extra_contact_id"
    }
}

@androidx.compose.runtime.Composable
private fun DetailQuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LiquidGlassActionButton(
            onClick = onClick,
            modifier = Modifier.size(52.dp),
            shape = CircleShape
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.Center)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
        )
    }
}

@androidx.compose.runtime.Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = OneColors.TextSecondary)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}
