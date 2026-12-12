package com.gamedialer.app.telecom

import android.Manifest
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.gamedialer.app.gamemode.AutoRecordMode
import com.gamedialer.app.gamemode.GameModePrefs

class GameDialerInCallService : InCallService(), CallController {

    private val callsList = mutableListOf<Call>()
    private lateinit var bannerManager: FloatingCallBannerManager
    private lateinit var ringerManager: CallRingerManager
    private lateinit var recorderManager: CallRecorderManager
    private var currentBannerOnlyMode = true
    private var availableEndpoints: List<CallEndpoint> = emptyList()
    private var pendingAutoSpeaker = false
    private var autoRecordCheckedForCall = false
    private var isExternalAudioRoute = false
    private var proximityWakeLock: PowerManager.WakeLock? = null
    private val connectTimes = mutableMapOf<Call, Long>()
    private val contactPhotoCache = mutableMapOf<String, Bitmap?>()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            runCatching {
                if (state == Call.STATE_ACTIVE && !connectTimes.containsKey(call)) {
                    connectTimes[call] = System.currentTimeMillis()
                }
                if (!hasRingingCall()) {
                    ringerManager.stopRinging()
                }
                if (state == Call.STATE_ACTIVE && pendingAutoSpeaker) {
                    pendingAutoSpeaker = false
                    setSpeakerEnabled(true)
                }
                if (state == Call.STATE_ACTIVE && !autoRecordCheckedForCall) {
                    autoRecordCheckedForCall = true
                    maybeStartAutoRecording(call)
                }
                pushState()
            }
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            runCatching { pushState() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        GameModePrefs.init(this)
        bannerManager = FloatingCallBannerManager(this)
        ringerManager = CallRingerManager(this)
        recorderManager = CallRecorderManager(this)
        CallStateStore.controller = this

        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                proximityWakeLock = pm.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    "GameDialer::ProximityScreenOff"
                ).apply {
                    setReferenceCounted(false)
                }
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        try {
            if (!callsList.contains(call)) {
                callsList.add(call)
                call.registerCallback(callCallback)
            }

            if (callsList.size == 1) {
                currentBannerOnlyMode = runCatching {
                    GameModePrefs.shouldUseBannerOnly(this)
                }.getOrDefault(GameModePrefs.settings.value.isGameModeEnabled)
                val settings = GameModePrefs.settings.value
                if (currentBannerOnlyMode && settings.autoSpeakerOnAnswer) {
                    pendingAutoSpeaker = true
                }
            }

            val uiState = pushState() ?: return
            if (hasRingingCall() && callsList.size == 1) {
                runCatching { ringerManager.startRinging() }
            } else if (!hasRingingCall()) {
                runCatching { ringerManager.stopRinging() }
            }

            // Do not call startForeground() on incoming/ringing calls: Telecom keeps
            // InCallService bound, and avoiding unnecessary FGS on non-rooted Android 14/15
            // prevents RemoteServiceException / Background FGS crashes on Funtouch OS / OEMs.
            updateProximitySensorLock()

            if (currentBannerOnlyMode) {
                bannerManager.showOrUpdate(uiState)
            } else {
                launchFullScreenCallUi()
            }
        } catch (_: Throwable) {
            CallStateStore.callState.value?.let {
                CallNotificationHelper.updateNotification(this, it)
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        runCatching { call.unregisterCallback(callCallback) }
        callsList.remove(call)
        connectTimes.remove(call)

        if (!hasRingingCall()) {
            runCatching { ringerManager.stopRinging() }
        }

        if (callsList.isEmpty()) {
            pendingAutoSpeaker = false
            autoRecordCheckedForCall = false
            isExternalAudioRoute = false
            releaseProximitySensorLock()
            runCatching { recorderManager.stopRecording() }
            bannerManager.dismiss()
            CallStateStore.update(null)
            CallNotificationHelper.cancelNotification(this)
            contactPhotoCache.clear()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        } else {
            pushState()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val speakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER
                isExternalAudioRoute = audioState.route == CallAudioState.ROUTE_BLUETOOTH ||
                    audioState.route == CallAudioState.ROUTE_WIRED_HEADSET
                CallStateStore.updateAudio(audioState.isMuted, speakerOn)
                updateProximitySensorLock()
                refreshOutputs()
            }
        }
    }

    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        runCatching {
            val speakerOn = callEndpoint.endpointType == CallEndpoint.TYPE_SPEAKER
            isExternalAudioRoute = callEndpoint.endpointType == CallEndpoint.TYPE_BLUETOOTH ||
                callEndpoint.endpointType == CallEndpoint.TYPE_WIRED_HEADSET
            val muted = CallStateStore.callState.value?.isMuted ?: false
            CallStateStore.updateAudio(muted, speakerOn)
            updateProximitySensorLock()
            refreshOutputs()
        }
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        this.availableEndpoints = availableEndpoints
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        runCatching {
            val speakerOn = CallStateStore.callState.value?.isSpeakerOn ?: false
            CallStateStore.updateAudio(isMuted, speakerOn)
            refreshOutputs()
        }
    }

    override fun onSilenceRinger() {
        super.onSilenceRinger()
        silenceRinger()
    }

    override fun silenceRinger() {
        runCatching { ringerManager.silenceByUser() }
    }

    override fun answerCall() {
        ringerManager.stopRinging()
        val ringing = callsList.firstOrNull { stateOf(it) == Call.STATE_RINGING } ?: primaryCall() ?: return
        ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    override fun rejectOrDisconnect() {
        ringerManager.stopRinging()
        val call = primaryCall() ?: return
        if (stateOf(call) == Call.STATE_RINGING) {
            call.reject(false, null)
        } else {
            call.disconnect()
        }
    }

    override fun rejectWithMessage(message: String) {
        ringerManager.stopRinging()
        val ringing = callsList.firstOrNull { stateOf(it) == Call.STATE_RINGING } ?: return
        ringing.reject(true, message)
    }

    override fun answerWaitingCall() {
        ringerManager.stopRinging()
        val waiting = callsList.firstOrNull { stateOf(it) == Call.STATE_RINGING } ?: return
        val currentActive = callsList.firstOrNull { stateOf(it) == Call.STATE_ACTIVE }
        currentActive?.hold()
        waiting.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    override fun declineWaitingCall() {
        ringerManager.stopRinging()
        val waiting = callsList.firstOrNull { stateOf(it) == Call.STATE_RINGING } ?: return
        waiting.reject(false, null)
    }

    override fun toggleHold() {
        val call = primaryCall() ?: return
        when (stateOf(call)) {
            Call.STATE_ACTIVE -> call.hold()
            Call.STATE_HOLDING -> call.unhold()
        }
    }

    override fun swapCalls() {
        val held = callsList.firstOrNull { stateOf(it) == Call.STATE_HOLDING } ?: return
        val active = callsList.firstOrNull { stateOf(it) == Call.STATE_ACTIVE }
        active?.hold()
        held.unhold()
    }

    override fun mergeCalls() {
        val primary = primaryCall() ?: return
        val other = callsList.firstOrNull { it != primary } ?: return
        primary.conference(other)
    }

    override fun playDtmf(digit: Char) {
        primaryCall()?.playDtmfTone(digit)
    }

    override fun stopDtmf() {
        primaryCall()?.stopDtmfTone()
    }

    override fun placeAnotherCall(number: String) {
        val cleaned = number.trim()
        if (cleaned.isBlank()) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val active = callsList.firstOrNull { stateOf(it) == Call.STATE_ACTIVE }
        active?.hold()
        val tm = getSystemService(TelecomManager::class.java)
        tm?.placeCall(Uri.fromParts("tel", cleaned, null), Bundle())
    }

    override fun toggleMute() {
        val currentMuted = CallStateStore.callState.value?.isMuted ?: false
        val nextMuted = !currentMuted
        setMuted(nextMuted)
        val speakerOn = CallStateStore.callState.value?.isSpeakerOn ?: false
        CallStateStore.updateAudio(nextMuted, speakerOn)
        refreshOutputs()
    }

    override fun toggleSpeaker() {
        val currentlyOn = CallStateStore.callState.value?.isSpeakerOn ?: false
        setSpeakerEnabled(!currentlyOn)
    }

    override fun showBanner() {
        val latest = CallStateStore.callState.value ?: return
        bannerManager.showOrUpdate(latest)
    }

    override fun toggleRecording() {
        runCatching {
            if (recorderManager.isRecording) {
                val savedUri = recorderManager.stopRecording()
                CallStateStore.updateRecording(false)
                if (savedUri != null) {
                    Toast.makeText(this, "Recording saved in Recordings tab", Toast.LENGTH_SHORT).show()
                }
            } else {
                val isRootPriv = CallRecorderManager.hasCaptureAudioOutput(this)
                if (isRootPriv) {
                    CallStateStore.callState.value?.let { startCallForeground(it, includeMicrophone = true) }
                }
                val call = primaryCall()
                val (num, name) = call?.let { displayTitleFor(it) } ?: ("" to null)
                val label = name?.takeIf { n -> n.isNotBlank() } ?: num.ifBlank { "Call" }
                val ts = call?.let { connectTimes[it] } ?: System.currentTimeMillis()
                val started = recorderManager.startRecording(label, num, ts)
                CallStateStore.updateRecording(started)
                if (started) {
                    val srcLabel = recorderManager.lastActiveSourceLabel ?: "Mic"
                    Toast.makeText(this, "Recording: $srcLabel", Toast.LENGTH_SHORT).show()
                    if (GameModePrefs.settings.value.autoSpeakerWhenRecording && !isRootPriv) {
                        setSpeakerEnabled(true)
                    }
                } else {
                    Toast.makeText(
                        this,
                        recorderManager.lastError ?: "Could not start recording",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            refreshOutputs()
        }
    }

    private fun startCallForeground(uiState: CallUiState, includeMicrophone: Boolean = false) {
        val notification = runCatching {
            CallNotificationHelper.buildCallNotification(this, uiState)
        }.getOrElse {
            CallNotificationHelper.buildFallbackNotification(this, uiState)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val hasMic = includeMicrophone && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val primaryType = if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            }
            val started = runCatching {
                startForeground(CallNotificationHelper.NOTIFICATION_ID, notification, primaryType)
            }.isSuccess
            if (!started && hasMic) {
                val retried = runCatching {
                    startForeground(
                        CallNotificationHelper.NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                    )
                }.isSuccess
                if (retried) return
            }
            if (!started) {
                val fallbackStarted = runCatching {
                    startForeground(
                        CallNotificationHelper.NOTIFICATION_ID,
                        CallNotificationHelper.buildFallbackNotification(this, uiState),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                    )
                }.isSuccess
                if (!fallbackStarted) {
                    CallNotificationHelper.updateNotification(this, uiState)
                }
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                startForeground(
                    CallNotificationHelper.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                )
            }.onFailure {
                CallNotificationHelper.updateNotification(this, uiState)
            }
        } else {
            runCatching {
                startForeground(CallNotificationHelper.NOTIFICATION_ID, notification)
            }.onFailure {
                CallNotificationHelper.updateNotification(this, uiState)
            }
        }
    }

    private fun maybeStartAutoRecording(call: Call) {
        runCatching {
            val mode = GameModePrefs.settings.value.autoRecordMode
            if (mode == AutoRecordMode.OFF) return
            val (number, contactName) = displayTitleFor(call)
            val isUnknown = lookupContactName(number) == null
            val shouldRecord = when (mode) {
                AutoRecordMode.ALL_CALLS -> true
                AutoRecordMode.UNKNOWN_NUMBERS -> isUnknown
                AutoRecordMode.OFF -> false
            }
            if (shouldRecord) {
                val isRootPriv = CallRecorderManager.hasCaptureAudioOutput(this)
                // Only elevate with startForeground(PHONE_CALL | MICROPHONE) on rooted priv-app;
                // non-rooted Android 14/15 OEMs (e.g. iQOO/Vivo Funtouch OS) can throw
                // RemoteServiceException / FGS crash when InCallService promotes itself.
                if (isRootPriv) {
                    CallStateStore.callState.value?.let {
                        startCallForeground(it, includeMicrophone = true)
                    }
                }
                val label = contactName?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Call" }
                val ts = connectTimes[call] ?: System.currentTimeMillis()
                val started = recorderManager.startRecording(label, number, ts)
                CallStateStore.updateRecording(started)
                if (started &&
                    GameModePrefs.settings.value.autoSpeakerWhenRecording &&
                    !isRootPriv
                ) {
                    setSpeakerEnabled(true)
                }
            }
        }
    }

    private fun launchFullScreenCallUi() {
        val intent = Intent(this, InCallActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }
        val launched = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val opts = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                val pi = PendingIntent.getActivity(
                    this,
                    200,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                pi.send(this, 0, null, null, null, null, opts.toBundle())
            } else {
                startActivity(intent)
            }
        }.isSuccess
        if (!launched) {
            runCatching { startActivity(intent) }
        }
    }

    private fun setSpeakerEnabled(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val targetType = if (enabled) CallEndpoint.TYPE_SPEAKER else CallEndpoint.TYPE_EARPIECE
            val target = availableEndpoints.firstOrNull { it.endpointType == targetType }
                ?: availableEndpoints.firstOrNull { !enabled && it.endpointType != CallEndpoint.TYPE_SPEAKER }
            if (target != null) {
                requestCallEndpointChange(target, mainExecutor) {}
            }
        } else {
            @Suppress("DEPRECATION")
            setAudioRoute(if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE)
        }
        val muted = CallStateStore.callState.value?.isMuted ?: false
        CallStateStore.updateAudio(muted, enabled)
        updateProximitySensorLock()
        refreshOutputs()
    }

    private fun updateProximitySensorLock() {
        val wakeLock = proximityWakeLock ?: return
        val speakerOn = CallStateStore.callState.value?.isSpeakerOn ?: false
        val hasInEarCall = callsList.any {
            val st = stateOf(it)
            st == Call.STATE_ACTIVE ||
                st == Call.STATE_DIALING ||
                st == Call.STATE_CONNECTING ||
                st == Call.STATE_HOLDING
        }
        val shouldAcquire = hasInEarCall && !speakerOn && !isExternalAudioRoute
        if (shouldAcquire) {
            if (!wakeLock.isHeld) {
                try {
                    wakeLock.acquire()
                } catch (_: Exception) {
                }
            }
        } else {
            releaseProximitySensorLock()
        }
    }

    private fun releaseProximitySensorLock() {
        val wakeLock = proximityWakeLock ?: return
        if (wakeLock.isHeld) {
            try {
                wakeLock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            } catch (_: Exception) {
            }
        }
    }

    private fun refreshOutputs() {
        val latest = CallStateStore.callState.value ?: return
        if (currentBannerOnlyMode) {
            bannerManager.showOrUpdate(latest)
        }
        CallNotificationHelper.updateNotification(this, latest)
    }

    private fun primaryCall(): Call? {
        return callsList.firstOrNull { stateOf(it) == Call.STATE_ACTIVE }
            ?: callsList.firstOrNull { stateOf(it) == Call.STATE_DIALING || stateOf(it) == Call.STATE_CONNECTING }
            ?: callsList.firstOrNull { stateOf(it) == Call.STATE_RINGING }
            ?: callsList.firstOrNull()
    }

    private fun hasRingingCall(): Boolean = callsList.any { stateOf(it) == Call.STATE_RINGING }

    private fun stateOf(call: Call): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }

    private fun displayTitleFor(call: Call): Pair<String, String?> {
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val (savedContact, _) = lookupContactInfo(number)
        val callerName = savedContact?.takeIf { it.isNotBlank() }
            ?: call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
        return number to callerName
    }

    private fun pushState(): CallUiState? {
        val primary = primaryCall() ?: return null
        val number = primary.details?.handle?.schemeSpecificPart.orEmpty()
        val (savedContact, photoUri) = lookupContactInfo(number)
        val callerName = savedContact?.takeIf { it.isNotBlank() }
            ?: primary.details?.callerDisplayName?.takeIf { it.isNotBlank() }
        val callState = stateOf(primary)
        val prev = CallStateStore.callState.value
        val callerPhoto = if (prev != null && prev.number == number && prev.callerPhoto != null) {
            prev.callerPhoto
        } else {
            loadContactPhoto(number, photoUri)
        }

        val connectTime = when {
            primary.details?.connectTimeMillis != null && primary.details.connectTimeMillis > 0L ->
                primary.details.connectTimeMillis
            connectTimes[primary] != null -> connectTimes[primary]!!
            callState == Call.STATE_ACTIVE && prev != null && prev.connectTimeMillis > 0L ->
                prev.connectTimeMillis
            callState == Call.STATE_ACTIVE -> System.currentTimeMillis()
            else -> 0L
        }

        val otherCalls = callsList.filter { it != primary }
        val waitingCall = otherCalls.firstOrNull { stateOf(it) == Call.STATE_RINGING }
        val secondaryCall = otherCalls.firstOrNull { it != waitingCall } ?: waitingCall

        val secondaryTitle = secondaryCall?.let {
            val (sNum, sName) = displayTitleFor(it)
            sName?.takeIf { n -> n.isNotBlank() } ?: sNum.ifBlank { "Other call" }
        }
        val secondaryState = secondaryCall?.let { stateOf(it) }
        val waitingTitle = waitingCall?.let {
            val (wNum, wName) = displayTitleFor(it)
            wName?.takeIf { n -> n.isNotBlank() } ?: wNum.ifBlank { "Incoming call" }
        }

        val canHold = (primary.details?.callCapabilities ?: 0) and Call.Details.CAPABILITY_HOLD != 0 ||
            callState == Call.STATE_HOLDING || callState == Call.STATE_ACTIVE
        val canMerge = otherCalls.isNotEmpty() &&
            ((primary.details?.callCapabilities ?: 0) and Call.Details.CAPABILITY_MERGE_CONFERENCE != 0 ||
                otherCalls.any { (it.details?.callCapabilities ?: 0) and Call.Details.CAPABILITY_MERGE_CONFERENCE != 0 })

        val uiState = CallUiState(
            number = number,
            callerName = callerName,
            state = callState,
            isMuted = prev?.isMuted ?: false,
            isSpeakerOn = prev?.isSpeakerOn ?: false,
            isRecording = recorderManager.isRecording,
            connectTimeMillis = connectTime,
            isBannerMode = currentBannerOnlyMode,
            isSimulated = false,
            secondaryTitle = secondaryTitle,
            secondaryState = secondaryState,
            hasMultipleCalls = callsList.size > 1,
            canHold = canHold,
            canMerge = canMerge,
            waitingCallTitle = waitingTitle,
            callerPhoto = callerPhoto
        )

        CallStateStore.update(uiState)
        if (currentBannerOnlyMode) {
            bannerManager.showOrUpdate(uiState)
        }
        CallNotificationHelper.updateNotification(this, uiState)
        updateProximitySensorLock()
        return uiState
    }

    private fun lookupContactName(number: String): String? = lookupContactInfo(number).first

    private fun lookupContactInfo(number: String): Pair<String?, String?> {
        if (number.isBlank()) return null to null
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null to null
        }
        val directMatch = try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.takeIf { it.isNotBlank() }
                    val photo = cursor.getString(1)?.takeIf { it.isNotBlank() }
                        ?: cursor.getString(2)?.takeIf { it.isNotBlank() }
                    if (name != null || photo != null) name to photo else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
        if (directMatch != null && directMatch.first != null) return directMatch

        val targetDigits = number.filter(Char::isDigit)
        if (targetDigits.length < 7) return directMatch ?: (null to null)
        val targetTail = if (targetDigits.length >= 10) targetDigits.takeLast(10) else targetDigits

        return try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                if (nameIdx < 0 || numIdx < 0) return@use null to null
                while (cursor.moveToNext()) {
                    val cNum = cursor.getString(numIdx).orEmpty().filter(Char::isDigit)
                    if (cNum.isBlank()) continue
                    val cTail = if (cNum.length >= 10) cNum.takeLast(10) else cNum
                    if (cNum == targetDigits || cTail == targetTail) {
                        val cName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotBlank() }
                        val cPhoto = (if (photoIdx >= 0) cursor.getString(photoIdx) else null)
                            ?.takeIf { it.isNotBlank() }
                            ?: (if (thumbIdx >= 0) cursor.getString(thumbIdx) else null)
                                ?.takeIf { it.isNotBlank() }
                        if (cName != null) return@use cName to cPhoto
                    }
                }
                directMatch ?: (null to null)
            } ?: (directMatch ?: (null to null))
        } catch (_: Exception) {
            directMatch ?: (null to null)
        }
    }

    private fun loadContactPhoto(number: String, photoUriStr: String?): Bitmap? {
        if (number.isBlank() || photoUriStr.isNullOrBlank()) return null
        if (contactPhotoCache.containsKey(number)) {
            return contactPhotoCache[number]
        }
        val decoded = runCatching {
            val uri = Uri.parse(photoUriStr)
            contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                val maxDim = 256
                if (raw.width > maxDim || raw.height > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
                    val w = (raw.width * scale).toInt().coerceAtLeast(1)
                    val h = (raw.height * scale).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(raw, w, h, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else {
                    raw
                }
            }
        }.getOrNull()
        contactPhotoCache[number] = decoded
        return decoded
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseProximitySensorLock()
        ringerManager.stopRinging()
        recorderManager.stopRecording()
        bannerManager.dismiss()
        CallNotificationHelper.cancelNotification(this)
        if (CallStateStore.controller === this) {
            CallStateStore.controller = null
        }
    }
}
