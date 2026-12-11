package com.gamedialer.app.telecom

import android.content.Context
import android.content.Intent
import android.telecom.Call
import android.widget.Toast

/**
 * Lets the user preview both the Floating Top Banner (Game Mode ON)
 * and the Full-Screen Call UI with Add Call / Record / Hold / Swap / Keypad (Game Mode OFF).
 */
class BannerPreviewController(private val context: Context) : CallController {

    private val appContext = context.applicationContext
    private val bannerManager = FloatingCallBannerManager(appContext)
    private val recorderManager = CallRecorderManager(appContext)
    private var simState: CallUiState? = null
    private var isFullScreenPreview = false

    fun startPreview(fullScreen: Boolean = false) {
        isFullScreenPreview = fullScreen
        CallStateStore.controller = this
        val initial = CallUiState(
            number = "+91 98765 43210",
            callerName = "Demo Incoming Call",
            state = Call.STATE_RINGING,
            isMuted = false,
            isSpeakerOn = false,
            isRecording = false,
            connectTimeMillis = 0L,
            isBannerMode = !fullScreen,
            isSimulated = true
        )
        simState = initial
        CallStateStore.update(initial)
        CallNotificationHelper.updateNotification(appContext, initial)
        if (fullScreen) {
            val intent = Intent(appContext, InCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            appContext.startActivity(intent)
        } else {
            bannerManager.showOrUpdate(initial)
        }
    }

    override fun answerCall() {
        val current = simState ?: return
        val next = current.copy(
            state = Call.STATE_ACTIVE,
            connectTimeMillis = System.currentTimeMillis()
        )
        pushUpdated(next)
    }

    override fun rejectOrDisconnect() {
        if (recorderManager.isRecording) {
            val saved = recorderManager.stopRecording()
            if (saved != null) {
                Toast.makeText(appContext, "Recording saved in Recordings tab", Toast.LENGTH_SHORT).show()
            }
        }
        simState = null
        bannerManager.dismiss()
        CallNotificationHelper.cancelNotification(appContext)
        CallStateStore.update(null)
        if (CallStateStore.controller === this) {
            CallStateStore.controller = null
        }
    }

    override fun toggleMute() {
        val current = simState ?: return
        pushUpdated(current.copy(isMuted = !current.isMuted))
    }

    override fun toggleSpeaker() {
        val current = simState ?: return
        pushUpdated(current.copy(isSpeakerOn = !current.isSpeakerOn))
    }

    override fun showBanner() {
        val current = simState ?: return
        bannerManager.showOrUpdate(current)
    }

    override fun toggleRecording() {
        val current = simState ?: return
        if (recorderManager.isRecording) {
            val saved = recorderManager.stopRecording()
            pushUpdated(current.copy(isRecording = false))
            if (saved != null) {
                Toast.makeText(appContext, "Recording saved in Recordings tab", Toast.LENGTH_SHORT).show()
            }
        } else {
            val label = current.callerName ?: current.number
            val started = recorderManager.startRecording(
                callerLabel = label,
                phoneNumber = current.number,
                callTimestampMillis = System.currentTimeMillis()
            )
            pushUpdated(current.copy(isRecording = started))
            if (!started) {
                Toast.makeText(
                    appContext,
                    recorderManager.lastError ?: "Could not start recording",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun toggleHold() {
        val current = simState ?: return
        val nextState = if (current.state == Call.STATE_HOLDING) Call.STATE_ACTIVE else Call.STATE_HOLDING
        pushUpdated(current.copy(state = nextState))
    }

    override fun placeAnotherCall(number: String) {
        val current = simState ?: return
        pushUpdated(
            current.copy(
                number = number,
                callerName = number,
                state = Call.STATE_ACTIVE,
                connectTimeMillis = System.currentTimeMillis(),
                hasMultipleCalls = true,
                secondaryTitle = current.callerName ?: current.number,
                secondaryState = Call.STATE_HOLDING,
                canMerge = true
            )
        )
    }

    override fun swapCalls() {
        val current = simState ?: return
        val prevSec = current.secondaryTitle ?: return
        val prevPrimary = current.callerName ?: current.number
        pushUpdated(
            current.copy(
                callerName = prevSec,
                secondaryTitle = prevPrimary
            )
        )
    }

    private fun pushUpdated(next: CallUiState) {
        simState = next
        CallStateStore.update(next)
        CallNotificationHelper.updateNotification(appContext, next)
        if (!isFullScreenPreview) {
            bannerManager.showOrUpdate(next)
        }
    }
}
