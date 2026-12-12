package com.gamedialer.app.ui

import android.graphics.Bitmap
import android.provider.CallLog
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Info
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamedialer.app.data.local.VoicemailEntity
import com.gamedialer.app.gamemode.AppThemeStyle
import com.gamedialer.app.gamemode.AutoRecordMode
import com.gamedialer.app.gamemode.GameModeSettings
import com.gamedialer.app.gamemode.InstalledAppInfo
import com.gamedialer.app.gamemode.RecordAudioSource
import com.gamedialer.app.protection.CallScreeningMode
import com.gamedialer.app.protection.ScamRiskLevel
import com.gamedialer.app.telecom.CallRecorderManager
import com.gamedialer.app.telecom.ContactPhotoHelper
import com.gamedialer.app.telecom.RecordedCallFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class RecentCallItem(
    val name: String?,
    val number: String,
    val type: Int,
    val dateMillis: Long,
    val durationSec: Long = 0L,
    val photoUri: String? = null,
    val contactId: Long = 0L,
    val callerCategory: String? = null,
    val callerRegion: String? = null,
    val spamScore: Int = 0,
    val riskLevel: ScamRiskLevel = ScamRiskLevel.SAFE,
    val isBlocked: Boolean = false
)

private data class GroupedRecentCall(
    val primary: RecentCallItem,
    val items: List<RecentCallItem>
) {
    val count: Int get() = items.size
}

private fun callLogGroupKey(number: String): String {
    val digits = number.filter(Char::isDigit)
    return when {
        digits.length >= 10 -> digits.takeLast(10)
        digits.isNotBlank() -> digits
        else -> number.trim().lowercase()
    }
}

private fun formatShortDuration(sec: Long): String {
    if (sec <= 0L) return ""
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return when {
        h > 0L -> "${h}h ${m}m"
        m > 0L -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

private fun formatCallTimestamp(dateMillis: Long): String {
    if (dateMillis <= 0L) return ""
    return if (DateUtils.isToday(dateMillis)) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(dateMillis))
    } else {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(dateMillis))
    }
}

data class ContactItem(
    val name: String,
    val number: String,
    val photoUri: String? = null,
    val contactId: Long = 0L
)

data class PermissionStatus(
    val isDefaultDialer: Boolean,
    val hasOverlayPermission: Boolean,
    val hasPhonePermissions: Boolean,
    val hasContactsPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val hasBluetoothPermission: Boolean,
    val hasMicrophonePermission: Boolean,
    val hasCaptureAudioOutput: Boolean,
    val hasAccessibilityHelper: Boolean,
    val hasUsageStats: Boolean,
    val hasFullScreenIntent: Boolean = true,
    val hasCallScreeningRole: Boolean = false
)

private data class DialKey(val digit: String, val letters: String)

private val DIAL_ROWS = listOf(
    listOf(DialKey("1", ""), DialKey("2", "ABC"), DialKey("3", "DEF")),
    listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
    listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
    listOf(DialKey("*", ""), DialKey("0", "+"), DialKey("#", ""))
)

private fun t9ForChar(c: Char): Char? = when (c.uppercaseChar()) {
    'A', 'B', 'C' -> '2'
    'D', 'E', 'F' -> '3'
    'G', 'H', 'I' -> '4'
    'J', 'K', 'L' -> '5'
    'M', 'N', 'O' -> '6'
    'P', 'Q', 'R', 'S' -> '7'
    'T', 'U', 'V' -> '8'
    'W', 'X', 'Y', 'Z' -> '9'
    in '0'..'9' -> c
    else -> null
}

private fun matchesT9(name: String, number: String, query: String): Boolean {
    if (query.isBlank()) return false
    val cleanDigits = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    if (cleanDigits.contains(query)) return true
    val nameDigits = buildString {
        name.forEach { ch -> t9ForChar(ch)?.let { append(it) } }
    }
    return nameDigits.contains(query)
}

private fun avatarColorFor(seed: String): Color {
    val idx = abs(seed.hashCode()) % OneColors.AvatarPalette.size
    return OneColors.AvatarPalette[idx]
}

private fun initialsFor(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "?"
    }
}

@Composable
fun CallsAndKeypadTab(
    number: String,
    isKeypadOpen: Boolean,
    onKeypadOpenChange: (Boolean) -> Unit,
    recents: List<RecentCallItem>,
    contacts: List<ContactItem>,
    recordings: List<RecordedCallFile>,
    permissionStatus: PermissionStatus,
    isGameModeEnabled: Boolean,
    onToggleGameMode: () -> Unit,
    onAppendDigit: (String) -> Unit,
    onSetNumber: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearNumber: () -> Unit,
    onPlaceCall: (String) -> Unit,
    onOpenCallDetail: (RecentCallItem) -> Unit,
    onOpenContactDetail: (ContactItem) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSetupTab: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var filterIndex by remember { mutableIntStateOf(0) } // 0 = All, 1 = Missed
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val groupedRecents = remember(recents, filterIndex, searchQuery) {
        val grouped = LinkedHashMap<String, MutableList<RecentCallItem>>()
        for (item in recents) {
            val passFilter = filterIndex == 0 || item.type == CallLog.Calls.MISSED_TYPE
            val passSearch = searchQuery.isBlank() ||
                item.number.contains(searchQuery, ignoreCase = true) ||
                (item.name?.contains(searchQuery, ignoreCase = true) == true)
            if (passFilter && passSearch) {
                val key = callLogGroupKey(item.number)
                grouped.getOrPut(key) { mutableListOf() }.add(item)
            }
        }
        grouped.values.map { list ->
            GroupedRecentCall(primary = list.first(), items = list)
        }
    }

    val t9Matches = remember(number, contacts, recents) {
        if (number.isBlank()) {
            emptyList()
        } else {
            val fromContacts = contacts
                .filter { matchesT9(it.name, it.number, number) }
                .map { ContactItem(it.name, it.number, it.photoUri, it.contactId) }
            val seenNumbers = fromContacts.map { it.number.filter(Char::isDigit) }.toHashSet()
            val fromRecents = recents
                .filter { matchesT9(it.name.orEmpty(), it.number, number) }
                .filter { seenNumbers.add(it.number.filter(Char::isDigit)) }
                .map { ContactItem(it.name ?: it.number, it.number, it.photoUri, it.contactId) }
            (fromContacts + fromRecents).take(25)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // OneDialer-style top controls bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Game Mode pill on left
                LiquidGlassPill(
                    modifier = Modifier.clickable { onToggleGameMode() },
                    tintColor = if (isGameModeEnabled) OneColors.Green else Color(0xFF1E1E22),
                    tintAlpha = if (isGameModeEnabled) 0.22f else 0.90f,
                    borderAlpha = if (isGameModeEnabled) 0.45f else 0.22f
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = if (isGameModeEnabled) OneColors.Green else OneColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isGameModeEnabled) "Game Mode ON" else "Game Mode OFF",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isGameModeEnabled) Color(0xFFA7F3D0) else Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                // Segmented [All | Missed] pill
                LiquidGlassPill(
                    tintColor = Color(0xFF19191D),
                    tintAlpha = 0.94f,
                    borderAlpha = 0.22f
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        listOf("All", "Missed").forEachIndexed { idx, label ->
                            val selected = filterIndex == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) Color(0xFF34343A) else Color.Transparent)
                                    .clickable { filterIndex = idx }
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (selected) Color.White else OneColors.TextSecondary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                )
                            }
                        }
                    }
                }

                // Search circle button
                LiquidGlassActionButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.Center)
                    )
                }
            }

            if (searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search calls...", color = OneColors.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = OneColors.Green,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Setup reminder pill if Default Dialer or Overlay missing
            if (!permissionStatus.isDefaultDialer || !permissionStatus.hasOverlayPermission) {
                LiquidGlassPill(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .fillMaxWidth()
                        .clickable { onOpenSetupTab() },
                    tintColor = Color(0xFFF59E0B),
                    tintAlpha = 0.18f,
                    borderAlpha = 0.45f
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tap to complete Dialer & Banner permissions",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFFEF3C7),
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            // Top Header: always keep Calls cleanly at top (typed number lives above keypad)
            Text(
                text = "Calls",
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            // Main list: T9 matches when typing, else recent calls
            if (number.isNotEmpty() && isKeypadOpen) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 455.dp)
                ) {
                    if (t9Matches.isEmpty()) {
                        item {
                            Text(
                                text = "Tap green button to call $number",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = OneColors.TextSecondary
                                ),
                                modifier = Modifier.padding(vertical = 16.dp, horizontal = 4.dp)
                            )
                        }
                    } else {
                        items(t9Matches) { match ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlaceCall(match.number) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(
                                    name = match.name,
                                    photoUri = match.photoUri,
                                    contactId = match.contactId,
                                    number = match.number
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = match.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val idx = match.number.indexOf(number)
                                    val highlighted = if (idx >= 0) {
                                        buildAnnotatedString {
                                            append(match.number.substring(0, idx))
                                            withStyle(SpanStyle(color = OneColors.Blue, fontWeight = FontWeight.Bold)) {
                                                append(match.number.substring(idx, idx + number.length))
                                            }
                                            append(match.number.substring(idx + number.length))
                                        }
                                    } else {
                                        buildAnnotatedString { append(match.number) }
                                    }
                                    Text(
                                        text = highlighted,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = OneColors.TextSecondary
                                        )
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { onOpenContactDetail(match) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Call Info",
                                        tint = Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                        }
                    }
                }
            } else if (!permissionStatus.hasPhonePermissions) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Phone & Call Log Permission",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Allow Phone & Call Log access to show your recent calls and dial directly.",
                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            LiquidGlassActionButton(
                                onClick = onRequestPermissions,
                                containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark)),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Text(
                                    text = "Allow",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (isKeypadOpen) 390.dp else 96.dp
                    )
                ) {
                    if (groupedRecents.isEmpty()) {
                        item {
                            Text(
                                text = "No calls yet",
                                style = MaterialTheme.typography.bodyMedium.copy(color = OneColors.TextSecondary),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(groupedRecents, key = { callLogGroupKey(it.primary.number) + "_" + it.primary.dateMillis }) { group ->
                            val item = group.primary
                            val isMissed = item.type == CallLog.Calls.MISSED_TYPE
                            val displayName = item.name?.takeIf { it.isNotBlank() } ?: item.number
                            val matchedRecordingItem = group.items.firstOrNull { call ->
                                recordings.any { rec ->
                                    CallRecorderManager.matchesCall(
                                        rec,
                                        call.number,
                                        call.name,
                                        call.dateMillis,
                                        call.durationSec
                                    )
                                }
                            }
                            val hasRecording = matchedRecordingItem != null
                            val detailTarget = matchedRecordingItem ?: item
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlaceCall(item.number) }
                                    .padding(vertical = 11.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.name != null || !item.photoUri.isNullOrBlank() || item.contactId > 0L) {
                                    AvatarCircle(
                                        name = item.name ?: item.number,
                                        photoUri = item.photoUri,
                                        contactId = item.contactId,
                                        number = item.number
                                    )
                                } else {
                                    AvatarCircle(
                                        name = "",
                                        photoUri = null,
                                        contactId = 0L,
                                        number = item.number,
                                        showPersonIconFallback = true
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = if (isMissed) OneColors.Red else Color.White,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (group.count > 1) {
                                            Text(
                                                text = " (${group.count})",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    color = if (isMissed) OneColors.Red else Color(0xFF9CA3AF),
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        ProtectionRiskBadge(
                                            riskLevel = item.riskLevel,
                                            spamScore = item.spamScore,
                                            category = item.callerCategory,
                                            isBlocked = item.isBlocked
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val dirIcon = when (item.type) {
                                            CallLog.Calls.MISSED_TYPE -> Icons.AutoMirrored.Rounded.CallMissed
                                            CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Rounded.CallMade
                                            else -> Icons.AutoMirrored.Rounded.CallReceived
                                        }
                                        Icon(
                                            imageVector = dirIcon,
                                            contentDescription = null,
                                            tint = if (isMissed) OneColors.Red else OneColors.TextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        val baseSub = when {
                                            item.name != null -> item.number
                                            !item.callerRegion.isNullOrBlank() -> item.callerRegion
                                            else -> when (item.type) {
                                                CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                                                CallLog.Calls.MISSED_TYPE -> "Missed"
                                                else -> "Incoming"
                                            }
                                        }
                                        val durPart = formatShortDuration(item.durationSec)
                                        val subLine = if (durPart.isNotEmpty()) "$baseSub • $durPart" else baseSub
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = OneColors.TextSecondary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(start = 6.dp)
                                ) {
                                    Text(
                                        text = formatCallTimestamp(item.dateMillis),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = Color(0xFFCBD5E1),
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = DateUtils.getRelativeTimeSpanString(
                                            item.dateMillis,
                                            System.currentTimeMillis(),
                                            DateUtils.MINUTE_IN_MILLIS,
                                            DateUtils.FORMAT_ABBREV_RELATIVE
                                        ).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(color = OneColors.TextSecondary),
                                        maxLines = 1
                                    )
                                }
                                if (hasRecording) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(OneColors.Red.copy(alpha = 0.22f))
                                            .clickable { onOpenCallDetail(detailTarget) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = "Has recording",
                                            tint = OneColors.Red,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { onOpenCallDetail(detailTarget) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Call Info",
                                        tint = if (hasRecording) Color.White else OneColors.TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                        }
                    }
                }
            }
        }

        // Collapsible OneDialer Frosted Glass Keypad Sheet (blocks all touch-through)
        AnimatedVisibility(
            visible = isKeypadOpen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val touchBlocker = remember { MutableInteractionSource() }
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .clickable(interactionSource = touchBlocker, indication = null) {},
                cornerRadius = 30.dp,
                tintAlpha = 0.99f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 78.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Drag/collapse handle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    if (dragAmount > 18f) {
                                        onKeypadOpenChange(false)
                                    }
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onKeypadOpenChange(false) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.34f))
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    // Dedicated Number Display & Copy/Paste Box directly above Number Pad
                    val clipboard = LocalClipboardManager.current
                    val ctx = LocalContext.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.34f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassActionButton(
                            onClick = {
                                val raw = clipboard.getText()?.text.orEmpty()
                                val cleaned = raw.filter {
                                    it.isDigit() || it == '+' || it == '*' || it == '#' || it == ',' || it == ';'
                                }
                                if (cleaned.isNotBlank()) {
                                    onSetNumber(number + cleaned)
                                    Toast.makeText(ctx, "Pasted", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(ctx, "No phone number in clipboard", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste number",
                                tint = Color(0xFF7DD3FC),
                                modifier = Modifier
                                    .size(16.dp)
                                    .align(Alignment.Center)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        @Suppress("DEPRECATION")
                        CompositionLocalProvider(LocalTextInputService provides null) {
                            BasicTextField(
                                value = number,
                                onValueChange = { incoming ->
                                    onSetNumber(
                                        incoming.filter {
                                            it.isDigit() || it == '+' || it == '*' || it == '#' || it == ',' || it == ';'
                                        }
                                    )
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(OneColors.Green),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (number.isEmpty()) {
                                            Text(
                                                text = "Enter or paste number",
                                                color = OneColors.TextSecondary.copy(alpha = 0.72f),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (number.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            LiquidGlassActionButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(number))
                                    Toast.makeText(ctx, "Number copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy number",
                                    tint = OneColors.Green,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .align(Alignment.Center)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            LiquidGlassActionButton(
                                onClick = onClearNumber,
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear number",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .align(Alignment.Center)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        DIAL_ROWS.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                row.forEach { key ->
                                    LiquidGlassActionButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onAppendDigit(key.digit)
                                        },
                                        onLongClick = if (key.digit == "0") {
                                            {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onAppendDigit("+")
                                            }
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(56.dp),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = key.digit,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 23.sp
                                                )
                                            )
                                            if (key.letters.isNotEmpty()) {
                                                Text(
                                                    text = key.letters,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = OneColors.TextSecondary,
                                                        fontSize = 9.5.sp,
                                                        letterSpacing = 1.sp
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom action row: Collapse Dialpad | Green Call Button | Backspace
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassActionButton(
                                onClick = { onKeypadOpenChange(false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dialpad,
                                    contentDescription = "Hide Keypad",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.Center)
                                )
                            }

                            LiquidGlassActionButton(
                                onClick = {
                                    if (number.isNotBlank()) {
                                        onPlaceCall(number)
                                    } else if (recents.isNotEmpty()) {
                                        onAppendDigit(recents.first().number)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(54.dp),
                                shape = RoundedCornerShape(50),
                                containerBrush = Brush.verticalGradient(
                                    listOf(OneColors.Green, OneColors.GreenDark)
                                ),
                                borderBrush = Brush.linearGradient(
                                    listOf(
                                        Color(0xFFA7F3D0).copy(alpha = 0.7f),
                                        Color.White.copy(alpha = 0.2f)
                                    )
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Call",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(25.dp)
                                        .align(Alignment.Center)
                                )
                            }

                            LiquidGlassActionButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBackspace()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClearNumber()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Backspace",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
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

private sealed interface ContactRow {
    val key: String

    data class Header(val letter: Char, override val key: String) : ContactRow
    data class Entry(val contact: ContactItem, override val key: String) : ContactRow
}

@Composable
fun ContactsTab(
    contacts: List<ContactItem>,
    hasContactsPermission: Boolean,
    signedInEmail: String?,
    onRequestPermissions: () -> Unit,
    onOpenAuthOrImport: () -> Unit,
    onCallNumber: (String) -> Unit
) {
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val filtered = remember(contacts, searchQuery) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.number.contains(searchQuery, ignoreCase = true)
        }
    }

    val (rows, letters, letterToRowIndex) = remember(filtered) {
        val rowList = ArrayList<ContactRow>(filtered.size + 32)
        val letterList = ArrayList<Char>(32)
        val indexMap = HashMap<Char, Int>(32)
        var lastLetter: Char? = null
        filtered.forEachIndexed { idx, contact ->
            val first = contact.name.firstOrNull()?.uppercaseChar()
            val letter = if (first != null && first in 'A'..'Z') first else '#'
            if (letter != lastLetter) {
                lastLetter = letter
                if (!indexMap.containsKey(letter)) {
                    indexMap[letter] = rowList.size
                    letterList.add(letter)
                }
                rowList.add(ContactRow.Header(letter, "hdr_${letter}_${rowList.size}"))
            }
            rowList.add(ContactRow.Entry(contact, "c_${idx}_${contact.number}"))
        }
        Triple(rowList, letterList, indexMap)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Contacts",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "${filtered.size} contacts",
                    style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPill(
                    modifier = Modifier.clickable { onOpenAuthOrImport() },
                    tintColor = if (!signedInEmail.isNullOrBlank()) OneColors.Green else Color(0xFF23232A),
                    tintAlpha = if (!signedInEmail.isNullOrBlank()) 0.24f else 0.90f,
                    borderAlpha = 0.28f
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Google Contacts & Account",
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (!signedInEmail.isNullOrBlank()) "Account" else "Import / Sign In",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                LiquidGlassActionButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search Contacts",
                        tint = Color.White,
                        modifier = Modifier
                            .size(19.dp)
                            .align(Alignment.Center)
                    )
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search contacts...", color = OneColors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = OneColors.Green,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (!hasContactsPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Contacts Permission",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Allow Contacts access to search, browse A–Z, and show caller names.",
                            style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LiquidGlassActionButton(
                            onClick = onRequestPermissions,
                            containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark)),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text(
                                text = "Allow Contacts",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 34.dp, bottom = 92.dp)
                ) {
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is ContactRow.Header -> {
                                Text(
                                    text = row.letter.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = OneColors.TextSecondary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                )
                            }
                            is ContactRow.Entry -> {
                                val contact = row.contact
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onCallNumber(contact.number) }
                                        .padding(vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarCircle(
                                        name = contact.name,
                                        photoUri = contact.photoUri,
                                        contactId = contact.contactId,
                                        number = contact.number
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.name,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.number,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = OneColors.TextSecondary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            }
                        }
                    }
                }

                // A-Z index bar matching OneDialer contacts screenshot
                if (letters.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp, bottom = 72.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        letters.forEach { ch ->
                            Text(
                                text = ch.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = OneColors.TextSecondary,
                                    fontSize = 10.sp
                                ),
                                modifier = Modifier
                                    .clickable {
                                        val idx = letterToRowIndex[ch]
                                        if (idx != null) {
                                            scope.launch { listState.scrollToItem(idx) }
                                        }
                                    }
                                    .padding(vertical = 1.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecordingsTab(
    settings: GameModeSettings,
    hasMicPermission: Boolean,
    hasCaptureAudioOutput: Boolean,
    hasAccessibilityHelper: Boolean,
    isTestingMic: Boolean,
    recordings: List<RecordedCallFile>,
    playingRecordingId: String?,
    voicemails: List<VoicemailEntity> = emptyList(),
    isRecordingGreeting: Boolean = false,
    isRecordingMemo: Boolean = false,
    playingVoicemailId: String? = null,
    onSelectAutoRecordMode: (AutoRecordMode) -> Unit,
    onSelectAudioSource: (RecordAudioSource) -> Unit,
    onToggleAutoSpeakerRec: (Boolean) -> Unit,
    onShowKernelSuInfo: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onTestMicRecording: () -> Unit,
    onRefresh: () -> Unit,
    onPlayOrStopRecording: (RecordedCallFile) -> Unit,
    onShareRecording: (RecordedCallFile) -> Unit,
    onDeleteRecording: (RecordedCallFile) -> Unit,
    onSaveVoicemailGreeting: (String) -> Unit = {},
    onToggleRecordGreeting: () -> Unit = {},
    onToggleRecordVoicemailMemo: () -> Unit = {},
    onPlayOrStopVoicemail: (VoicemailEntity) -> Unit = {},
    onMarkVoicemailRead: (VoicemailEntity) -> Unit = {},
    onDeleteVoicemail: (VoicemailEntity) -> Unit = {}
) {
    var subTabIndex by remember { mutableIntStateOf(0) }
    val unreadVoicemails = remember(voicemails) { voicemails.count { !it.isRead } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 94.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (subTabIndex == 0) "Recordings" else "Voicemail",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (subTabIndex == 0) {
                            "Saved in Files → Recordings / GameDialer"
                        } else {
                            "Caller voicemail inbox, custom greeting & voice notes"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                }
                LiquidGlassActionButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.Center)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Call Recordings (${recordings.size})",
                    if (unreadVoicemails > 0) "Voicemail ($unreadVoicemails new)" else "Voicemail (${voicemails.size})"
                ).forEachIndexed { idx, label ->
                    val selected = subTabIndex == idx
                    LiquidGlassActionButton(
                        onClick = { subTabIndex = idx },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(14.dp),
                        containerBrush = if (selected) {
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
                            text = label,
                            color = Color.White,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }

        if (subTabIndex == 1) {
            item {
                VoicemailManagementSection(
                    voicemails = voicemails,
                    greetingText = settings.voicemailGreetingText,
                    hasMicPermission = hasMicPermission,
                    isRecordingGreeting = isRecordingGreeting,
                    isRecordingMemo = isRecordingMemo,
                    playingVoicemailId = playingVoicemailId,
                    onSaveGreetingText = onSaveVoicemailGreeting,
                    onToggleRecordGreeting = onToggleRecordGreeting,
                    onToggleRecordMemo = onToggleRecordVoicemailMemo,
                    onPlayOrStopVoicemail = onPlayOrStopVoicemail,
                    onMarkVoicemailRead = onMarkVoicemailRead,
                    onDeleteVoicemail = onDeleteVoicemail
                )
            }
            return@LazyColumn
        }

        // Auto-record setting card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Auto Call Recording",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (settings.autoRecordMode) {
                            AutoRecordMode.OFF -> "Off — tap Record inside Full-Screen call UI"
                            AutoRecordMode.ALL_CALLS -> "Recording all connected calls automatically"
                            AutoRecordMode.UNKNOWN_NUMBERS -> "Recording unsaved / unknown numbers automatically"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoRecordMode.entries.forEach { mode ->
                            val selected = settings.autoRecordMode == mode
                            LiquidGlassActionButton(
                                onClick = { onSelectAutoRecordMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                shape = RoundedCornerShape(14.dp),
                                containerBrush = Brush.verticalGradient(
                                    if (selected) listOf(OneColors.Green, OneColors.GreenDark)
                                    else listOf(Color(0xFF28282E), Color(0xFF19191D))
                                )
                            ) {
                                Text(
                                    text = if (mode == AutoRecordMode.UNKNOWN_NUMBERS) "Unknown" else mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.align(Alignment.Center),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (!hasMicPermission) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LiquidGlassActionButton(
                            onClick = onRequestMicPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(14.dp),
                            containerBrush = Brush.verticalGradient(
                                listOf(Color(0xFFF59E0B), Color(0xFFD97706))
                            )
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Allow Microphone for Recording",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(12.dp))

                    PermissionRow(
                        title = "Root Only (KernelSU / Magisk .zip)",
                        subtitle = if (hasCaptureAudioOutput) {
                            "Granted — direct internal 2-way recording active like Google Dialer"
                        } else {
                            "Rooted devices only: flash Download/GameDialer-v3.0-KernelSU.zip"
                        },
                        granted = hasCaptureAudioOutput,
                        actionLabel = "Path",
                        onAction = onShowKernelSuInfo
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(12.dp))

                    PermissionRow(
                        title = "Call Recorder Helper (Non-Root Fallback)",
                        subtitle = if (hasCaptureAudioOutput) {
                            "Optional — not needed while KernelSU Priv-App is active"
                        } else if (hasAccessibilityHelper) {
                            "Active — prevents Android from muting mic recording"
                        } else {
                            "Only needed if not using KernelSU module"
                        },
                        granted = hasAccessibilityHelper || hasCaptureAudioOutput,
                        actionLabel = "Enable",
                        onAction = onOpenAccessibilitySettings
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Audio Source",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecordAudioSource.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { src ->
                                    val selected = settings.recordAudioSource == src
                                    LiquidGlassActionButton(
                                        onClick = { onSelectAudioSource(src) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        containerBrush = Brush.verticalGradient(
                                            if (selected) listOf(OneColors.Green, OneColors.GreenDark)
                                            else listOf(Color(0xFF28282E), Color(0xFF19191D))
                                        )
                                    ) {
                                        Text(
                                            text = src.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            modifier = Modifier.align(Alignment.Center),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    ToggleRow(
                        title = "Auto Loudspeaker on Record",
                        subtitle = "Helps capture the other person's voice on Android 10–16",
                        checked = settings.autoSpeakerWhenRecording,
                        onCheckedChange = onToggleAutoSpeakerRec
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassActionButton(
                        onClick = onTestMicRecording,
                        enabled = !isTestingMic,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isTestingMic) "Recording 3s test sample..." else "Test Mic Recording (3s)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color(0xFF7DD3FC),
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }

        if (recordings.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = OneColors.Red.copy(alpha = 0.75f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No recordings yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Enable 'All Calls' or 'Unknown' above, or tap 'Record' during a call (even in Test Full-Screen). Recordings appear right here.",
                            style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(recordings, key = { it.id }) { rec ->
                val isPlaying = playingRecordingId == rec.id
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassActionButton(
                            onClick = { onPlayOrStopRecording(rec) },
                            modifier = Modifier.size(44.dp),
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
                                    .size(22.dp)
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
                            val durSec = (rec.durationMs / 1000L).toInt()
                            val durText = if (durSec > 0) String.format("%02d:%02d • ", durSec / 60, durSec % 60) else ""
                            Text(
                                text = "$durText${(rec.sizeBytes / 1024L).coerceAtLeast(1L)} KB • ${
                                    DateUtils.getRelativeTimeSpanString(rec.timestampMillis)
                                }",
                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(20.dp)
                                .clickable { onShareRecording(rec) }
                        )
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFFF87171),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(20.dp)
                                .clickable { onDeleteRecording(rec) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GameModeAndPermissionsTab(
    settings: GameModeSettings,
    permissionStatus: PermissionStatus,
    installedApps: List<InstalledAppInfo>,
    recordings: List<RecordedCallFile>,
    playingRecordingId: String?,
    isPreviewActive: Boolean,
    currentUserEmail: String?,
    flaggedCallerCount: Int = 0,
    onOpenAccountScreen: () -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleAlwaysBanner: (Boolean) -> Unit,
    onToggleAutoDetect: (Boolean) -> Unit,
    onToggleAutoSpeaker: (Boolean) -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onSelectAutoRecordMode: (AutoRecordMode) -> Unit,
    onSelectCallScreeningMode: (CallScreeningMode) -> Unit = {},
    onRequestCallScreeningRole: () -> Unit = {},
    onRunBackgroundSyncNow: () -> Unit = {},
    onPlayOrStopRecording: (RecordedCallFile) -> Unit,
    onDeleteRecording: (RecordedCallFile) -> Unit,
    onToggleGamePackage: (String) -> Unit,
    onPreviewBanner: () -> Unit,
    onPreviewFullScreen: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestUsageStats: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestFullScreenIntent: () -> Unit,
    onOpenOemBackgroundSettings: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    var showAboutDialog by remember { mutableStateOf(false) }

    if (showAboutDialog) {
        AboutCreatorDialog(
            versionName = "3.0",
            onDismiss = { showAboutDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 94.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Game Mode & Setup",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                LiquidGlassPill(
                    modifier = Modifier.clickable { showAboutDialog = true },
                    tintColor = Color(0xFF23232A),
                    tintAlpha = 0.92f,
                    borderAlpha = 0.30f
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About",
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }

        // Optional Firebase Account & Google Contacts Import Card
        item {
            CallScreeningProtectionCard(
                screeningMode = settings.callScreeningMode,
                hasCallScreeningRole = permissionStatus.hasCallScreeningRole,
                flaggedCount = flaggedCallerCount,
                onSelectScreeningMode = onSelectCallScreeningMode,
                onRequestCallScreeningRole = onRequestCallScreeningRole,
                onRunBackgroundSyncNow = onRunBackgroundSyncNow
            )
        }

        // Optional Firebase Account & Google Contacts Import Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAccountScreen() }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38BDF8).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = Color(0xFF7DD3FC)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!currentUserEmail.isNullOrBlank()) "Signed In (Firebase)" else "Sign In / Sign Up (Optional)",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = currentUserEmail ?: "Import Google Contacts or connect account anytime",
                            style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassActionButton(
                        onClick = onOpenAccountScreen,
                        shape = RoundedCornerShape(50),
                        containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
                    ) {
                        Text(
                            text = if (!currentUserEmail.isNullOrBlank()) "Manage" else "Open",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Theme Picker Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(OneColors.Green.copy(alpha = 0.18f))
                                .border(1.dp, OneColors.Green.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = OneColors.Green,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "App Theme",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Current: ${settings.themeStyle.label}",
                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppThemeStyle.entries.forEach { theme ->
                            val selected = settings.themeStyle == theme
                            val swatch = when (theme) {
                                AppThemeStyle.OBSIDIAN -> Color(0xFF00D65B)
                                AppThemeStyle.EMERALD -> Color(0xFF10B981)
                                AppThemeStyle.OCEAN -> Color(0xFF0EA5E9)
                                AppThemeStyle.VIOLET -> Color(0xFFA855F7)
                                AppThemeStyle.CRIMSON -> Color(0xFFF43F5E)
                            }
                            LiquidGlassActionButton(
                                onClick = { onSelectThemeStyle(theme) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(12.dp),
                                containerBrush = Brush.verticalGradient(
                                    if (selected) listOf(swatch, swatch.copy(alpha = 0.72f))
                                    else listOf(OneColors.ButtonFillTop, OneColors.ButtonFillBottom)
                                )
                            ) {
                                Text(
                                    text = theme.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Game Mode Hero Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(OneColors.Green.copy(alpha = 0.18f))
                                .border(1.dp, OneColors.Green.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = OneColors.Green
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Game Mode",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = if (settings.isGameModeEnabled) {
                                    "ON → Calls appear as Top Banner only"
                                } else {
                                    "OFF → Full-screen calls with Add Call & Hold"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                            )
                        }
                        Switch(
                            checked = settings.isGameModeEnabled,
                            onCheckedChange = onToggleGameMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = OneColors.Green
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassActionButton(
                            onClick = onPreviewBanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(16.dp),
                            containerBrush = Brush.verticalGradient(
                                listOf(OneColors.Green, OneColors.GreenDark)
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPreviewActive) "Banner Active" else "Test Banner",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        LiquidGlassActionButton(
                            onClick = onPreviewFullScreen,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Test Full-Screen",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Call Recording Settings & Saved Recordings Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(OneColors.Red.copy(alpha = 0.18f))
                                .border(1.dp, OneColors.Red.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = null,
                                tint = OneColors.Red,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Call Recording",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = when (settings.autoRecordMode) {
                                    AutoRecordMode.OFF -> "Manual only (Tap Record in call screen)"
                                    AutoRecordMode.ALL_CALLS -> "Auto-recording all connected calls"
                                    AutoRecordMode.UNKNOWN_NUMBERS -> "Auto-recording unsaved/unknown numbers"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoRecordMode.entries.forEach { mode ->
                            val selected = settings.autoRecordMode == mode
                            LiquidGlassActionButton(
                                onClick = { onSelectAutoRecordMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                shape = RoundedCornerShape(14.dp),
                                containerBrush = Brush.verticalGradient(
                                    if (selected) {
                                        listOf(OneColors.Green, OneColors.GreenDark)
                                    } else {
                                        listOf(Color(0xFF28282E), Color(0xFF19191D))
                                    }
                                )
                            ) {
                                Text(
                                    text = if (mode == AutoRecordMode.UNKNOWN_NUMBERS) "Unknown" else mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.align(Alignment.Center),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (recordings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Saved Recordings (${recordings.size})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        recordings.take(8).forEach { rec ->
                            val isPlaying = playingRecordingId == rec.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LiquidGlassActionButton(
                                    onClick = { onPlayOrStopRecording(rec) },
                                    modifier = Modifier.size(36.dp),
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
                                            .size(18.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(rec.sizeBytes / 1024L).coerceAtLeast(1L)} KB • ${
                                            DateUtils.getRelativeTimeSpanString(rec.timestampMillis)
                                        }",
                                        style = MaterialTheme.typography.labelSmall.copy(color = OneColors.TextSecondary)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete",
                                    tint = OneColors.TextSecondary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onDeleteRecording(rec) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // OneDialer-style Permissions Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Everything stays on your phone. No ads, no accounts.",
                        style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    PermissionRow(
                        title = "Default phone app",
                        subtitle = "Required to answer, place and manage calls",
                        granted = permissionStatus.isDefaultDialer,
                        actionLabel = "Set",
                        onAction = onRequestDefaultDialer
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Automated call screening",
                        subtitle = "Screens spam/scam callers before ringing",
                        granted = permissionStatus.hasCallScreeningRole,
                        actionLabel = "Enable",
                        onAction = onRequestCallScreeningRole
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Display over other apps",
                        subtitle = "Shows Mute & Loudspeaker banner above games",
                        granted = permissionStatus.hasOverlayPermission,
                        actionLabel = "Set",
                        onAction = onRequestOverlayPermission
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Phone & call log",
                        subtitle = "Place calls and show recent call history",
                        granted = permissionStatus.hasPhonePermissions,
                        actionLabel = "Allow",
                        onAction = onRequestRuntimePermissions
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Contacts",
                        subtitle = "Names, search and T9 keypad matching",
                        granted = permissionStatus.hasContactsPermission,
                        actionLabel = "Allow",
                        onAction = onRequestRuntimePermissions
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Notifications & Bluetooth",
                        subtitle = "Ongoing call alerts and headset audio routing",
                        granted = permissionStatus.hasNotificationPermission && permissionStatus.hasBluetoothPermission,
                        actionLabel = "Allow",
                        onAction = onRequestRuntimePermissions
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Microphone (Call recording)",
                        subtitle = "Only used when call recording is enabled",
                        granted = permissionStatus.hasMicrophonePermission,
                        actionLabel = "Allow",
                        onAction = onRequestMicPermission
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Full-screen incoming calls",
                        subtitle = "Required on Android 14/15 so incoming calls wake the screen",
                        granted = permissionStatus.hasFullScreenIntent,
                        actionLabel = "Allow",
                        onAction = onRequestFullScreenIntent
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    PermissionRow(
                        title = "Root Only (KernelSU / Magisk .zip)",
                        subtitle = if (permissionStatus.hasCaptureAudioOutput) {
                            "CAPTURE_AUDIO_OUTPUT granted — internal 2-way recording active"
                        } else {
                            "Rooted devices only: flash Download/GameDialer-v3.0-KernelSU.zip"
                        },
                        granted = permissionStatus.hasCaptureAudioOutput,
                        actionLabel = "App Info",
                        onAction = onOpenAppInfo
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    LiquidGlassActionButton(
                        onClick = onOpenOemBackgroundSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = Color(0xFF7DD3FC),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Vivo/iQOO/OEM Call Fix (Autostart & Background Pop-up)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color(0xFFE0F2FE),
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!permissionStatus.isDefaultDialer || !permissionStatus.hasOverlayPermission) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassActionButton(
                            onClick = onOpenAppInfo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Restricted Settings? Open App Info (⋮ → Allow)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color(0xFFFEF3C7),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Behavior Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    ToggleRow(
                        title = "Always Banner Mode",
                        subtitle = "Override full-screen & keep banner even when Game Mode is OFF",
                        checked = settings.alwaysBannerMode,
                        onCheckedChange = onToggleAlwaysBanner
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    ToggleRow(
                        title = "Auto Loudspeaker on Answer",
                        subtitle = "Enable loudspeaker automatically in Game Mode",
                        checked = settings.autoSpeakerOnAnswer,
                        onCheckedChange = onToggleAutoSpeaker
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = 0.08f))
                    ToggleRow(
                        title = "Auto-Detect Games",
                        subtitle = "Auto-enables Game Mode when a game opens & turns it OFF when closed",
                        checked = settings.autoDetectGames,
                        onCheckedChange = onToggleAutoDetect
                    )
                    if (settings.autoDetectGames && !permissionStatus.hasUsageStats) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassActionButton(
                            onClick = onRequestUsageStats,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Enable Usage Access (Auto-Detect)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = OneColors.Green,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                    if (settings.autoDetectGames && !permissionStatus.hasAccessibilityHelper) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LiquidGlassActionButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Enable Real-Time Game Monitor (Accessibility)",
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

        // Protected Games List
        item {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = OneColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Protected Games & Apps",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        items(installedApps.take(40), key = { it.packageName }) { app ->
            val checked = settings.selectedGamePackages.contains(app.packageName)
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleGamePackage(app.packageName) },
                cornerRadius = 18.dp,
                tintAlpha = if (checked) 0.95f else 0.78f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (app.isCategoryGame) {
                            Text(
                                text = "Detected Game",
                                style = MaterialTheme.typography.labelSmall.copy(color = OneColors.Green)
                            )
                        }
                    }
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleGamePackage(app.packageName) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = OneColors.Green,
                            uncheckedColor = OneColors.TextSecondary
                        )
                    )
                }
            }
        }

        // About Footer Card in Setup
        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAboutDialog = true },
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "About",
                        tint = Color(0xFF7DD3FC),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "About GameDialer v3.0",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Creator: Delwar Hussain • GitHub: @delwarcracker",
                            style = MaterialTheme.typography.bodySmall.copy(color = OneColors.Green)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarCircle(
    name: String,
    photoUri: String? = null,
    contactId: Long = 0L,
    number: String = "",
    showPersonIconFallback: Boolean = false
) {
    val context = LocalContext.current
    val initialCached = remember(photoUri, contactId, number) {
        val key = when {
            !photoUri.isNullOrBlank() -> "uri:$photoUri@128"
            contactId > 0L -> "cid:$contactId@128"
            number.isNotBlank() -> "num:${ContactPhotoHelper.normalizeTail(number).ifBlank { number }}@128"
            else -> ""
        }
        ContactPhotoHelper.getCachedPhoto(key)
    }
    var photo by remember(photoUri, contactId, number) { mutableStateOf<Bitmap?>(initialCached) }

    LaunchedEffect(photoUri, contactId, number) {
        if (photo == null && (!photoUri.isNullOrBlank() || contactId > 0L || number.isNotBlank())) {
            photo = withContext(Dispatchers.IO) {
                ContactPhotoHelper.loadBitmap(
                    context = context,
                    photoUriStr = photoUri,
                    contactId = contactId,
                    number = number,
                    maxDim = 128
                )
            }
        }
    }

    val bg = if (showPersonIconFallback && photo == null) Color(0xFF27272C) else avatarColorFor(name.ifBlank { number })
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        val bmp = photo
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = name.ifBlank { number },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (showPersonIconFallback) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = Color(0xFF9CA3AF),
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = initialsFor(name),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color(0xFF0A0A0C),
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Granted",
                tint = OneColors.Green
            )
        } else {
            LiquidGlassActionButton(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                containerBrush = Brush.verticalGradient(listOf(OneColors.Green, OneColors.GreenDark))
            ) {
                Text(
                    text = actionLabel,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.TextSecondary)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = OneColors.Green
            )
        )
    }
}
