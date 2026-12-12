package com.gamedialer.app.telecom

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.protection.ScamRiskLevel
import com.gamedialer.app.voicemail.VoicemailRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.gamedialer.app.ui.LiquidGlassActionButton
import com.gamedialer.app.ui.LiquidGlassCard
import com.gamedialer.app.ui.LiquidGlassPill
import com.gamedialer.app.ui.OneColors
import kotlinx.coroutines.delay

/**
 * Full-screen OneDialer-inspired Call UI shown ONLY when Game Mode is OFF
 * (and no protected game is active). Supports Add Call, Record, Hold, Swap,
 * Merge, DTMF Keypad, Mute, Loudspeaker, and Quick SMS Reply.
 */
class InCallActivity : ComponentActivity() {

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val currentState = CallStateStore.callState.value?.state
        if (currentState == Call.STATE_RINGING) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        CallStateStore.controller?.silenceRinger()
                    }
                    return true
                }
                KeyEvent.KEYCODE_POWER -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        CallStateStore.controller?.silenceRinger()
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        com.gamedialer.app.gamemode.GameModePrefs.init(this)
        OneColors.applyTheme(com.gamedialer.app.gamemode.GameModePrefs.settings.value.themeStyle)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val state by CallStateStore.callState.collectAsState()
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                var showDtmfSheet by remember { mutableStateOf(false) }
                var showAddCallSheet by remember { mutableStateOf(false) }
                var showSmsSheet by remember { mutableStateOf(false) }
                var dtmfDigits by remember { mutableStateOf("") }
                var addCallDigits by remember { mutableStateOf("") }

                val micPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        CallStateStore.controller?.toggleRecording()
                    } else {
                        Toast.makeText(this, "Microphone permission needed to record calls", Toast.LENGTH_SHORT).show()
                    }
                }

                LaunchedEffect(state) {
                    if (state == null) {
                        delay(250L)
                        if (CallStateStore.callState.value == null) {
                            finish()
                        }
                    } else {
                        while (true) {
                            now = System.currentTimeMillis()
                            delay(1000L)
                        }
                    }
                }

                val call = state ?: return@MaterialTheme
                val isHolding = call.state == Call.STATE_HOLDING
                val elapsed = if (call.state == Call.STATE_ACTIVE && call.connectTimeMillis > 0L) {
                    val s = ((now - call.connectTimeMillis) / 1000L).coerceAtLeast(0L)
                    String.format("%02d:%02d", s / 60L, s % 60L)
                } else {
                    CallStateStore.statusText(call.state)
                }

                val isRinging = call.state == Call.STATE_RINGING

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF04060A))
                        .drawBehind {
                            val w = size.width
                            val h = size.height
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        (if (isRinging) Color(0xFF00D65B) else Color(0xFF22C55E)).copy(alpha = 0.24f),
                                        Color(0xFF0F2922).copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.5f, h * 0.22f),
                                    radius = w * 0.9f
                                ),
                                radius = w * 0.9f,
                                center = Offset(w * 0.5f, h * 0.22f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF38BDF8).copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.85f, h * 0.72f),
                                    radius = w * 0.7f
                                ),
                                radius = w * 0.7f,
                                center = Offset(w * 0.85f, h * 0.72f)
                            )
                        }
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top: Call waiting / held call card + Caller header
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (call.waitingCallTitle != null) {
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 14.dp),
                                    cornerRadius = 22.dp,
                                    tintAlpha = 0.94f
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = call.waitingCallTitle,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Incoming call waiting",
                                                style = MaterialTheme.typography.bodySmall.copy(color = OneColors.Green)
                                            )
                                        }
                                        LiquidGlassActionButton(
                                            onClick = { CallStateStore.controller?.declineWaitingCall() },
                                            modifier = Modifier.size(44.dp),
                                            shape = CircleShape,
                                            containerBrush = Brush.verticalGradient(
                                                listOf(OneColors.Red, Color(0xFFB91C1C))
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CallEnd,
                                                contentDescription = "Decline waiting",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .align(Alignment.Center)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        LiquidGlassActionButton(
                                            onClick = { CallStateStore.controller?.answerWaitingCall() },
                                            modifier = Modifier.size(44.dp),
                                            shape = CircleShape,
                                            containerBrush = Brush.verticalGradient(
                                                listOf(OneColors.Green, OneColors.GreenDark)
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = "Answer waiting",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .align(Alignment.Center)
                                            )
                                        }
                                    }
                                }
                            } else if (call.hasMultipleCalls && call.secondaryTitle != null) {
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 14.dp),
                                    cornerRadius = 20.dp,
                                    tintAlpha = 0.90f
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = call.secondaryTitle,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "On Hold",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color(0xFFFCD34D)
                                                )
                                            )
                                        }
                                        LiquidGlassActionButton(
                                            onClick = { CallStateStore.controller?.swapCalls() },
                                            modifier = Modifier.height(36.dp),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp)
                                                    .align(Alignment.Center),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapCalls,
                                                    contentDescription = "Swap",
                                                    tint = Color(0xFF7DD3FC),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Swap",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        if (call.canMerge) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            LiquidGlassActionButton(
                                                onClick = { CallStateStore.controller?.mergeCalls() },
                                                modifier = Modifier.height(36.dp),
                                                shape = RoundedCornerShape(50),
                                                containerBrush = Brush.verticalGradient(
                                                    listOf(OneColors.Green, OneColors.GreenDark)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp)
                                                        .align(Alignment.Center),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.CallMerge,
                                                        contentDescription = "Merge",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Merge",
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            val primaryDisplay = call.callerName?.takeIf { it.isNotBlank() }
                                ?: call.number.ifBlank { "Unknown Caller" }
                            val initials = primaryDisplay
                                .split(" ")
                                .filter { it.isNotBlank() }
                                .take(2)
                                .joinToString("") { it.first().uppercaseChar().toString() }
                                .ifEmpty { "?" }

                            if (isRinging) {
                                Spacer(modifier = Modifier.height(26.dp))
                                Box(
                                    modifier = Modifier
                                        .size(94.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    OneColors.Green.copy(alpha = 0.28f),
                                                    Color(0xFF1F2937).copy(alpha = 0.70f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.6.dp,
                                            brush = Brush.linearGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.65f),
                                                    Color.White.copy(alpha = 0.14f)
                                                )
                                            ),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (call.callerPhoto != null) {
                                        Image(
                                            bitmap = call.callerPhoto.asImageBitmap(),
                                            contentDescription = primaryDisplay,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = initials,
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(22.dp))
                                Text(
                                    text = primaryDisplay,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 32.sp
                                    ),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (call.callerName != null && call.number.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = call.number,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White.copy(alpha = 0.78f),
                                            letterSpacing = 0.5.sp
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                val isWarning = call.riskLevel == ScamRiskLevel.HIGH_RISK_SCAM ||
                                    call.riskLevel == ScamRiskLevel.SCAM_WARNING ||
                                    call.riskLevel == ScamRiskLevel.SUSPECTED_SPAM
                                LiquidGlassPill(
                                    tintColor = when (call.riskLevel) {
                                        ScamRiskLevel.HIGH_RISK_SCAM, ScamRiskLevel.SCAM_WARNING -> OneColors.Red
                                        ScamRiskLevel.SUSPECTED_SPAM -> Color(0xFFF59E0B)
                                        else -> OneColors.Green
                                    },
                                    tintAlpha = if (isWarning) 0.28f else 0.20f,
                                    borderAlpha = 0.55f
                                ) {
                                    Text(
                                        text = when {
                                            !call.scamWarning.isNullOrBlank() -> call.scamWarning
                                            !call.callerCategory.isNullOrBlank() && call.callerCategory != "Saved Contact" ->
                                                "Incoming • ${call.callerCategory}"
                                            !call.callerRegion.isNullOrBlank() -> "Incoming • ${call.callerRegion}"
                                            else -> "Incoming call"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = when (call.riskLevel) {
                                                ScamRiskLevel.HIGH_RISK_SCAM, ScamRiskLevel.SCAM_WARNING -> Color(0xFFFCA5A5)
                                                ScamRiskLevel.SUSPECTED_SPAM -> Color(0xFFFDE68A)
                                                else -> Color(0xFFA7F3D0)
                                            },
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = primaryDisplay,
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 30.sp
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (call.callerName != null && call.number.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = call.number,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    color = Color.White.copy(alpha = 0.76f)
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = elapsed,
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    color = if (isHolding) Color(0xFFFCD34D) else Color.White,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                            if (call.isRecording) {
                                                Spacer(modifier = Modifier.width(10.dp))
                                                LiquidGlassPill(
                                                    tintColor = OneColors.Red,
                                                    tintAlpha = 0.28f,
                                                    borderAlpha = 0.65f
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(OneColors.Red)
                                                        )
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text(
                                                            text = "REC",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = Color(0xFFFECACA),
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(74.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .border(
                                                width = 1.4.dp,
                                                brush = Brush.linearGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.60f),
                                                        Color.White.copy(alpha = 0.15f)
                                                    )
                                                ),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (call.callerPhoto != null) {
                                            Image(
                                                bitmap = call.callerPhoto.asImageBitmap(),
                                                contentDescription = primaryDisplay,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom controls: Sharp & Larger buttons
                        if (isRinging) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        LiquidGlassActionButton(
                                            onClick = { CallStateStore.controller?.rejectOrDisconnect() },
                                            modifier = Modifier.size(86.dp),
                                            shape = CircleShape,
                                            containerBrush = Brush.verticalGradient(
                                                listOf(Color(0xFFF43F5E), Color(0xFFDC2626))
                                            ),
                                            borderBrush = Brush.linearGradient(
                                                listOf(
                                                    Color(0xFFFECDD3).copy(alpha = 0.75f),
                                                    Color.White.copy(alpha = 0.15f)
                                                )
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CallEnd,
                                                contentDescription = "Decline",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .align(Alignment.Center)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Decline",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = Color.White.copy(alpha = 0.85f),
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        LiquidGlassActionButton(
                                            onClick = { CallStateStore.controller?.answerCall() },
                                            modifier = Modifier.size(86.dp),
                                            shape = CircleShape,
                                            containerBrush = Brush.verticalGradient(
                                                listOf(Color(0xFF00E667), OneColors.GreenDark)
                                            ),
                                            borderBrush = Brush.linearGradient(
                                                listOf(
                                                    Color(0xFFA7F3D0).copy(alpha = 0.85f),
                                                    Color.White.copy(alpha = 0.20f)
                                                )
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = "Answer",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .align(Alignment.Center)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Answer",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = Color.White.copy(alpha = 0.85f),
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(22.dp))

                                LiquidGlassActionButton(
                                    onClick = { showSmsSheet = true },
                                    modifier = Modifier.height(46.dp),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(horizontal = 22.dp)
                                            .align(Alignment.Center),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sms,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "SMS reply",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Row 1: Mute | Keypad | Speaker
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    CallControlCircle(
                                        icon = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        label = if (call.isMuted) "Unmute" else "Mute",
                                        active = call.isMuted,
                                        activeColor = Color(0xFFF59E0B),
                                        onClick = { CallStateStore.controller?.toggleMute() }
                                    )
                                    CallControlCircle(
                                        icon = Icons.Rounded.Dialpad,
                                        label = "Keypad",
                                        active = showDtmfSheet,
                                        activeColor = OneColors.Green,
                                        onClick = { showDtmfSheet = true }
                                    )
                                    CallControlCircle(
                                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                        label = "Speaker",
                                        active = call.isSpeakerOn,
                                        activeColor = Color(0xFF0EA5E9),
                                        onClick = { CallStateStore.controller?.toggleSpeaker() }
                                    )
                                }

                                Spacer(modifier = Modifier.height(22.dp))

                                // Row 2: Add call | Record | Hold
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    CallControlCircle(
                                        icon = Icons.Rounded.AddIcCall,
                                        label = "Add call",
                                        active = false,
                                        activeColor = OneColors.Green,
                                        onClick = {
                                            addCallDigits = ""
                                            showAddCallSheet = true
                                        }
                                    )
                                    CallControlCircle(
                                        icon = if (call.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                        label = if (call.isRecording) "Stop Rec" else "Record",
                                        active = call.isRecording,
                                        activeColor = OneColors.Red,
                                        onClick = {
                                            if (call.isSimulated ||
                                                ContextCompat.checkSelfPermission(this@InCallActivity, Manifest.permission.RECORD_AUDIO)
                                                == PackageManager.PERMISSION_GRANTED
                                            ) {
                                                CallStateStore.controller?.toggleRecording()
                                            } else {
                                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    )
                                    CallControlCircle(
                                        icon = if (isHolding) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        label = if (isHolding) "Resume" else "Hold",
                                        active = isHolding,
                                        activeColor = Color(0xFFF59E0B),
                                        onClick = { CallStateStore.controller?.toggleHold() }
                                    )
                                }

                                Spacer(modifier = Modifier.height(28.dp))

                                // Wide sharp Red End Pill
                                LiquidGlassActionButton(
                                    onClick = { CallStateStore.controller?.rejectOrDisconnect() },
                                    modifier = Modifier
                                        .width(196.dp)
                                        .height(68.dp),
                                    shape = RoundedCornerShape(50),
                                    containerBrush = Brush.verticalGradient(
                                        listOf(Color(0xFFF43F5E), Color(0xFFDC2626))
                                    ),
                                    borderBrush = Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFECDD3).copy(alpha = 0.70f),
                                            Color.White.copy(alpha = 0.14f)
                                        )
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CallEnd,
                                        contentDescription = "End Call",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                            }
                        }
                    }

                    // In-Call DTMF Keypad Sheet
                    if (showDtmfSheet) {
                        InCallKeypadOverlay(
                            title = "Keypad",
                            digits = dtmfDigits,
                            primaryActionLabel = null,
                            onDigit = { ch ->
                                dtmfDigits += ch
                                CallStateStore.controller?.playDtmf(ch)
                                CallStateStore.controller?.stopDtmf()
                            },
                            onBackspace = {
                                if (dtmfDigits.isNotEmpty()) dtmfDigits = dtmfDigits.dropLast(1)
                            },
                            onPrimaryAction = {},
                            onClose = { showDtmfSheet = false }
                        )
                    }

                    // Add Another Call Sheet
                    if (showAddCallSheet) {
                        InCallKeypadOverlay(
                            title = "Add another call",
                            digits = addCallDigits,
                            primaryActionLabel = "Call",
                            onDigit = { ch -> addCallDigits += ch },
                            onBackspace = {
                                if (addCallDigits.isNotEmpty()) addCallDigits = addCallDigits.dropLast(1)
                            },
                            onPrimaryAction = {
                                if (addCallDigits.isNotBlank()) {
                                    CallStateStore.controller?.placeAnotherCall(addCallDigits)
                                    showAddCallSheet = false
                                }
                            },
                            onClose = { showAddCallSheet = false }
                        )
                    }

                    // Quick SMS Reply Sheet
                    if (showSmsSheet) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable { showSmsSheet = false },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 28.dp,
                                tintAlpha = 0.99f
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Text(
                                        text = "Quick SMS / Voicemail Decline",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    val vmGreeting = GameModePrefs.settings.value.voicemailGreetingText
                                    listOf(
                                        "Voicemail Greeting: $vmGreeting" to true,
                                        "Can't talk right now. What's up?" to false,
                                        "I'll call you right back." to false,
                                        "Busy right now, call me later." to false
                                    ).forEach { (displayText, isVoicemail) ->
                                        val payload = if (isVoicemail) vmGreeting else displayText
                                        LiquidGlassCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 5.dp)
                                                .clickable {
                                                    if (isVoicemail) {
                                                        CoroutineScope(Dispatchers.IO).launch {
                                                            VoicemailRepository(this@InCallActivity).saveMissedCallNote(
                                                                callerName = call.callerName,
                                                                phoneNumber = call.number,
                                                                note = "Sent voicemail greeting: $vmGreeting",
                                                                greetingUsed = vmGreeting
                                                            )
                                                        }
                                                    }
                                                    CallStateStore.controller?.rejectWithMessage(payload)
                                                    showSmsSheet = false
                                                },
                                            cornerRadius = 16.dp,
                                            tintAlpha = 0.88f
                                        ) {
                                            Text(
                                                text = displayText,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = if (isVoicemail) Color(0xFF86EFAC) else Color.White
                                                ),
                                                modifier = Modifier.padding(14.dp)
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

@Composable
private fun CallControlCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(96.dp)
    ) {
        LiquidGlassActionButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(76.dp),
            shape = CircleShape,
            containerBrush = Brush.verticalGradient(
                if (active) {
                    listOf(activeColor.copy(alpha = 0.95f), activeColor.copy(alpha = 0.74f))
                } else {
                    listOf(
                        Color(0xFF2B2B32).copy(alpha = if (enabled) 0.92f else 0.38f),
                        Color(0xFF18181D).copy(alpha = if (enabled) 0.92f else 0.38f)
                    )
                }
            ),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (active) 0.70f else 0.42f),
                    Color.White.copy(alpha = 0.09f),
                    Color.White.copy(alpha = 0.22f)
                )
            )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
                modifier = Modifier
                    .size(30.dp)
                    .align(Alignment.Center)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                color = Color.White.copy(alpha = if (enabled) 0.92f else 0.38f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun InCallKeypadOverlay(
    title: String,
    digits: String,
    primaryActionLabel: String?,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onPrimaryAction: () -> Unit,
    onClose: () -> Unit
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable { onClose() },
        contentAlignment = Alignment.BottomCenter
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {},
            cornerRadius = 30.dp,
            tintAlpha = 0.99f
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    LiquidGlassActionButton(
                        onClick = onClose,
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.Center)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = digits.ifEmpty { "Enter number" },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = if (digits.isEmpty()) OneColors.TextSecondary else Color.White,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { ch ->
                                LiquidGlassActionButton(
                                    onClick = { onDigit(ch) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = ch.toString(),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (primaryActionLabel != null) {
                            LiquidGlassActionButton(
                                onClick = onPrimaryAction,
                                enabled = digits.isNotBlank(),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(54.dp),
                                shape = RoundedCornerShape(50),
                                containerBrush = Brush.verticalGradient(
                                    listOf(OneColors.Green, OneColors.GreenDark)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = primaryActionLabel,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = primaryActionLabel,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1.4f))
                        }

                        LiquidGlassActionButton(
                            onClick = onBackspace,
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
