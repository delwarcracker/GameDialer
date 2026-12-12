package com.gamedialer.app.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import com.gamedialer.app.data.local.GameDialerDatabase
import com.gamedialer.app.data.local.SyncTaskLogEntity
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.protection.CallScreeningMode
import com.gamedialer.app.protection.CallerIdRepository
import com.gamedialer.app.protection.ScamRiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Automated Call Screening service evaluating incoming callers before ringing
 * using the Room Caller ID database, Spam Scoring Engine, and Scam Warning rules.
 */
class GameDialerCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            callDetails.callDirection != Call.Details.DIRECTION_INCOMING
        ) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        serviceScope.launch {
            GameModePrefs.init(this@GameDialerCallScreeningService)
            val mode = GameModePrefs.settings.value.callScreeningMode
            val contactInfo = ContactPhotoHelper.lookupContactDetails(this@GameDialerCallScreeningService, rawNumber)
            val isSaved = !contactInfo.name.isNullOrBlank()
            val repo = CallerIdRepository(this@GameDialerCallScreeningService)
            val insight = repo.inspectNumber(
                rawNumber = rawNumber,
                isSavedContact = isSaved,
                savedContactName = contactInfo.name
            )

            val responseBuilder = CallResponse.Builder()
            val verdict: String

            when {
                insight.isBlocked -> {
                    responseBuilder
                        .setDisallowCall(true)
                        .setRejectCall(true)
                        .setSkipCallLog(false)
                        .setSkipNotification(true)
                    verdict = "Blocked (${insight.spamScore}%)"
                }
                mode == CallScreeningMode.OFF -> {
                    verdict = "Allowed (Screening OFF)"
                }
                insight.riskLevel == ScamRiskLevel.HIGH_RISK_SCAM -> {
                    responseBuilder
                        .setDisallowCall(true)
                        .setRejectCall(true)
                        .setSkipCallLog(false)
                        .setSkipNotification(true)
                    verdict = "Auto-Blocked High-Risk Scam (${insight.spamScore}%)"
                }
                mode == CallScreeningMode.SILENCE_SUSPECTED_SPAM &&
                    (insight.riskLevel == ScamRiskLevel.SCAM_WARNING || insight.riskLevel == ScamRiskLevel.SUSPECTED_SPAM) -> {
                    responseBuilder.setSilenceCall(true)
                    verdict = "Silenced Spam/Scam Warning (${insight.spamScore}%)"
                }
                mode == CallScreeningMode.SCREEN_UNKNOWN &&
                    !isSaved &&
                    insight.riskLevel != ScamRiskLevel.SAFE -> {
                    responseBuilder.setSilenceCall(true)
                    verdict = "Screened & Silenced Unknown Caller"
                }
                else -> {
                    verdict = "Allowed (${insight.riskLevel.badgeText} ${insight.spamScore}%)"
                }
            }

            runCatching {
                GameDialerDatabase.getInstance(this@GameDialerCallScreeningService)
                    .syncTaskLogDao()
                    .insert(
                        SyncTaskLogEntity(
                            taskName = "CallScreening",
                            status = verdict,
                            summary = "${rawNumber.ifBlank { "Private" }} -> ${insight.callerLabel ?: insight.regionOrCarrier ?: "Unknown"}"
                        )
                    )
            }

            respondToCall(callDetails, responseBuilder.build())
        }
    }
}
