package com.gamedialer.app.telecom

import android.graphics.Bitmap
import android.telecom.Call
import com.gamedialer.app.protection.ScamRiskLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CallUiState(
    val number: String,
    val callerName: String?,
    val state: Int,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isRecording: Boolean = false,
    val connectTimeMillis: Long = 0L,
    val isBannerMode: Boolean = true,
    val isSimulated: Boolean = false,
    val secondaryTitle: String? = null,
    val secondaryState: Int? = null,
    val hasMultipleCalls: Boolean = false,
    val canHold: Boolean = true,
    val canMerge: Boolean = false,
    val waitingCallTitle: String? = null,
    val callerPhoto: Bitmap? = null,
    val callerCategory: String? = null,
    val callerRegion: String? = null,
    val spamScore: Int = 0,
    val riskLevel: ScamRiskLevel = ScamRiskLevel.SAFE,
    val scamWarning: String? = null
)

object CallStateStore {
    private val _callState = MutableStateFlow<CallUiState?>(null)
    val callState: StateFlow<CallUiState?> = _callState.asStateFlow()

    var controller: CallController? = null

    fun update(state: CallUiState?) {
        _callState.value = state
    }

    fun updateAudio(isMuted: Boolean, isSpeakerOn: Boolean) {
        val current = _callState.value ?: return
        _callState.value = current.copy(isMuted = isMuted, isSpeakerOn = isSpeakerOn)
    }

    fun updateRecording(isRecording: Boolean) {
        val current = _callState.value ?: return
        _callState.value = current.copy(isRecording = isRecording)
    }

    fun statusText(state: Int): String = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
        Call.STATE_ACTIVE -> "Connected"
        Call.STATE_HOLDING -> "On Hold"
        Call.STATE_DISCONNECTING -> "Ending..."
        Call.STATE_DISCONNECTED -> "Ended"
        else -> "Call"
    }
}

interface CallController {
    fun answerCall()
    fun rejectOrDisconnect()
    fun silenceRinger() {}
    fun toggleMute()
    fun toggleSpeaker()
    fun showBanner() {}
    fun toggleRecording() {}
    fun toggleHold() {}
    fun swapCalls() {}
    fun mergeCalls() {}
    fun answerWaitingCall() {}
    fun declineWaitingCall() {}
    fun rejectWithMessage(message: String) { rejectOrDisconnect() }
    fun playDtmf(digit: Char) {}
    fun stopDtmf() {}
    fun placeAnotherCall(number: String) {}
}
