package com.gamedialer.app.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamedialer.app.data.local.VoicemailEntity
import com.gamedialer.app.protection.CallScreeningMode
import com.gamedialer.app.protection.ScamRiskLevel

@Composable
fun ProtectionRiskBadge(
    riskLevel: ScamRiskLevel,
    spamScore: Int,
    category: String?,
    isBlocked: Boolean
) {
    if (riskLevel == ScamRiskLevel.SAFE && !isBlocked && (category.isNullOrBlank() || category == "Saved Contact")) {
        return
    }
    val (bg, stroke, fg, label) = when {
        isBlocked -> listOf(
            OneColors.Red.copy(alpha = 0.20f),
            OneColors.Red.copy(alpha = 0.55f),
            Color(0xFFFCA5A5),
            "BLOCKED"
        )
        riskLevel == ScamRiskLevel.HIGH_RISK_SCAM || riskLevel == ScamRiskLevel.SCAM_WARNING -> listOf(
            OneColors.Red.copy(alpha = 0.18f),
            OneColors.Red.copy(alpha = 0.50f),
            Color(0xFFFCA5A5),
            "${riskLevel.badgeText} $spamScore%"
        )
        riskLevel == ScamRiskLevel.SUSPECTED_SPAM -> listOf(
            Color(0xFFF59E0B).copy(alpha = 0.18f),
            Color(0xFFF59E0B).copy(alpha = 0.50f),
            Color(0xFFFDE68A),
            "SPAM $spamScore%"
        )
        !category.isNullOrBlank() -> listOf(
            Color(0xFF38BDF8).copy(alpha = 0.14f),
            Color(0xFF38BDF8).copy(alpha = 0.40f),
            Color(0xFF7DD3FC),
            category.take(18)
        )
        else -> return
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg as Color)
            .border(0.8.dp, stroke as Color, RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = label as String,
            style = MaterialTheme.typography.labelSmall.copy(
                color = fg as Color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
fun CallScreeningProtectionCard(
    screeningMode: CallScreeningMode,
    hasCallScreeningRole: Boolean,
    flaggedCount: Int,
    onSelectScreeningMode: (CallScreeningMode) -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onRunBackgroundSyncNow: () -> Unit
) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8).copy(alpha = 0.16f))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = Color(0xFF7DD3FC),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Call Screening & Scam Protection",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Caller ID, Spam scoring & auto-blocking ($flaggedCount flagged)",
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            CallScreeningMode.entries.forEach { mode ->
                val selected = screeningMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) OneColors.Green.copy(alpha = 0.18f)
                            else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            1.dp,
                            if (selected) OneColors.Green.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectScreeningMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
                        contentDescription = null,
                        tint = if (selected) OneColors.Green else OneColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = OneColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassActionButton(
                    onClick = onRequestCallScreeningRole,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    containerBrush = if (hasCallScreeningRole) {
                        Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                OneColors.ButtonFillTop.copy(alpha = 0.95f),
                                OneColors.ButtonFillBottom.copy(alpha = 0.95f)
                            )
                        )
                    }
                ) {
                    Text(
                        text = if (hasCallScreeningRole) "Screening Active" else "Enable Screening Role",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                LiquidGlassActionButton(
                    onClick = onRunBackgroundSyncNow,
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync DB",
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Sync DB",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color(0xFF7DD3FC),
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VoicemailManagementSection(
    voicemails: List<VoicemailEntity>,
    greetingText: String,
    hasMicPermission: Boolean,
    isRecordingGreeting: Boolean,
    isRecordingMemo: Boolean,
    playingVoicemailId: String?,
    onSaveGreetingText: (String) -> Unit,
    onToggleRecordGreeting: () -> Unit,
    onToggleRecordMemo: () -> Unit,
    onPlayOrStopVoicemail: (VoicemailEntity) -> Unit,
    onMarkVoicemailRead: (VoicemailEntity) -> Unit,
    onDeleteVoicemail: (VoicemailEntity) -> Unit
) {
    var draftGreeting by remember(greetingText) { mutableStateOf(greetingText) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Voicemail,
                        contentDescription = null,
                        tint = OneColors.Green,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Voicemail & Custom Greeting",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftGreeting,
                    onValueChange = { draftGreeting = it },
                    label = { Text("Auto-decline / missed voicemail text greeting") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OneColors.Green,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = OneColors.Green,
                        unfocusedLabelColor = OneColors.TextSecondary
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassActionButton(
                        onClick = { onSaveGreetingText(draftGreeting) },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
                    ) {
                        Text(
                            text = "Save Greeting",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    LiquidGlassActionButton(
                        onClick = onToggleRecordGreeting,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        containerBrush = if (isRecordingGreeting) {
                            Brush.verticalGradient(listOf(OneColors.Red, Color(0xFFB91C1C)))
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    OneColors.ButtonFillTop.copy(alpha = 0.95f),
                                    OneColors.ButtonFillBottom.copy(alpha = 0.95f)
                                )
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isRecordingGreeting) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isRecordingGreeting) "Stop Greeting" else "Record Greeting",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassActionButton(
                    onClick = onToggleRecordMemo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    containerBrush = if (isRecordingMemo) {
                        Brush.verticalGradient(listOf(OneColors.Red, Color(0xFFB91C1C)))
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                OneColors.ButtonFillTop.copy(alpha = 0.95f),
                                OneColors.ButtonFillBottom.copy(alpha = 0.95f)
                            )
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isRecordingMemo) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = if (isRecordingMemo) Color.White else OneColors.Red,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isRecordingMemo -> "Stop & Save Voice Note"
                                !hasMicPermission -> "Allow Mic to Record Voice Note / Voicemail"
                                else -> "New Voice Note / Voicemail Entry"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (voicemails.isEmpty()) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Voicemail,
                        contentDescription = null,
                        tint = Color(0xFF7DD3FC),
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Voicemail Inbox Empty",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Carrier visual voicemails, missed-call voicemail notes, and saved voice memos appear here.",
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                }
            }
        } else {
            voicemails.forEach { vm ->
                val isPlaying = playingVoicemailId == vm.id
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!vm.audioUri.isNullOrBlank()) {
                            LiquidGlassActionButton(
                                onClick = { onPlayOrStopVoicemail(vm) },
                                modifier = Modifier.size(42.dp),
                                shape = CircleShape,
                                containerBrush = Brush.verticalGradient(
                                    if (isPlaying) listOf(OneColors.Red, Color(0xFFB91C1C))
                                    else listOf(OneColors.Green, OneColors.GreenDark)
                                )
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Stop" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.Center)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = vm.callerName?.takeIf { it.isNotBlank() } ?: vm.phoneNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = Color.White,
                                        fontWeight = if (vm.isRead) FontWeight.SemiBold else FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!vm.isRead) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(OneColors.Green)
                                    )
                                }
                            }
                            if (!vm.transcriptionNote.isNullOrBlank()) {
                                Text(
                                    text = vm.transcriptionNote,
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFCBD5E1)),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val durSec = (vm.durationMs / 1000L).toInt()
                            val durStr = if (durSec > 0) "${durSec}s • " else ""
                            Text(
                                text = "$durStr${DateUtils.getRelativeTimeSpanString(vm.timestampMillis)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = OneColors.TextSecondary)
                            )
                        }
                        if (!vm.isRead) {
                            Icon(
                                imageVector = Icons.Rounded.MarkEmailRead,
                                contentDescription = "Mark read",
                                tint = Color(0xFF7DD3FC),
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .size(20.dp)
                                    .clickable { onMarkVoicemailRead(vm) }
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFFF87171),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(20.dp)
                                .clickable { onDeleteVoicemail(vm) }
                        )
                    }
                }
            }
        }
    }
}
