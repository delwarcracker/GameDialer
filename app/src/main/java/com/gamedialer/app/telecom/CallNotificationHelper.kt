package com.gamedialer.app.telecom

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.telecom.Call
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.gamedialer.app.R

object CallNotificationHelper {
    private val LEGACY_CHANNELS = listOf(
        "game_dialer_call_channel",
        "game_dialer_rec_fg_channel",
        "game_dialer_call_shade_v2",
        "game_dialer_call_fs_v2",
        "game_dialer_call_banner_v3"
    )

    const val CALL_HEADSUP_CHANNEL_ID = "game_dialer_call_headsup_v4"
    const val CALL_ONGOING_CHANNEL_ID = "game_dialer_call_ongoing_v4"
    const val NOTIFICATION_ID = 1001

    const val ACTION_ANSWER = "com.gamedialer.app.ACTION_ANSWER"
    const val ACTION_DECLINE = "com.gamedialer.app.ACTION_DECLINE"
    const val ACTION_TOGGLE_MUTE = "com.gamedialer.app.ACTION_TOGGLE_MUTE"
    const val ACTION_TOGGLE_SPEAKER = "com.gamedialer.app.ACTION_TOGGLE_SPEAKER"
    const val ACTION_SHOW_BANNER = "com.gamedialer.app.ACTION_SHOW_BANNER"

    @Volatile
    private var channelsEnsured = false

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!channelsEnsured) {
            channelsEnsured = true
            LEGACY_CHANNELS.forEach { oldId ->
                runCatching {
                    if (nm.getNotificationChannel(oldId) != null) {
                        nm.deleteNotificationChannel(oldId)
                    }
                }
            }
        }
        if (nm.getNotificationChannel(CALL_HEADSUP_CHANNEL_ID) == null) {
            val headsupChannel = NotificationChannel(
                CALL_HEADSUP_CHANNEL_ID,
                "Incoming Call Banner",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Displays incoming call banner & lock-screen call screen"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(headsupChannel)
        }
        if (nm.getNotificationChannel(CALL_ONGOING_CHANNEL_ID) == null) {
            val ongoingChannel = NotificationChannel(
                CALL_ONGOING_CHANNEL_ID,
                "Ongoing Call Banner",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shows the call banner inside the notification panel"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ongoingChannel)
        }
    }

    fun buildCallNotification(context: Context, state: CallUiState): Notification {
        ensureChannels(context)
        val displayTitle = state.callerName?.takeIf { it.isNotBlank() }
            ?: state.number.ifBlank { "Unknown Caller" }
        val status = CallStateStore.statusText(state.state)
        val recPart = if (state.isRecording) " • REC" else ""

        val isRingingRealCall = state.state == Call.STATE_RINGING && !state.isSimulated
        val needsHeadsUpBanner = isRingingRealCall && (
            !state.isBannerMode || !canDrawOverlaysSafe(context)
        )
        val channelId = if (needsHeadsUpBanner) CALL_HEADSUP_CHANNEL_ID else CALL_ONGOING_CHANNEL_ID

        val fullScreenCallIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }
        val inCallActivityPendingIntent = PendingIntent.getActivity(
            context,
            100,
            fullScreenCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentIntent = if (state.isBannerMode) {
            actionPendingIntent(context, ACTION_SHOW_BANNER, 5)
        } else {
            inCallActivityPendingIntent
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_call_answer)
            .setContentTitle(displayTitle)
            .setContentText("$status$recPart")
            .setOngoing(true)
            .setOnlyAlertOnce(!isRingingRealCall)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(if (needsHeadsUpBanner) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)

        // Never attach fullScreenIntent when Game Mode (banner-only) is active.
        if (isRingingRealCall && !state.isBannerMode) {
            builder.setFullScreenIntent(inCallActivityPendingIntent, true)
        }

        val attachedCustomViews = runCatching {
            val compactViews = createBannerRemoteViews(
                context = context,
                layoutId = R.layout.notification_call_banner_compact,
                state = state,
                displayTitle = displayTitle,
                status = status,
                isBig = false
            )
            val bigViews = createBannerRemoteViews(
                context = context,
                layoutId = R.layout.notification_call_banner_big,
                state = state,
                displayTitle = displayTitle,
                status = status,
                isBig = true
            )
            builder.setCustomContentView(compactViews)
            builder.setCustomBigContentView(bigViews)
        }.isSuccess

        if (!attachedCustomViews) {
            addStandardActions(context, builder, state)
        }

        return builder.build()
    }

    fun buildFallbackNotification(context: Context, state: CallUiState): Notification {
        ensureChannels(context)
        val displayTitle = state.callerName?.takeIf { it.isNotBlank() }
            ?: state.number.ifBlank { "Unknown Caller" }
        val status = CallStateStore.statusText(state.state)
        val openCallIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val inCallPendingIntent = PendingIntent.getActivity(
            context,
            101,
            openCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channelId = if (state.state == Call.STATE_RINGING && !state.isSimulated) {
            CALL_HEADSUP_CHANNEL_ID
        } else {
            CALL_ONGOING_CHANNEL_ID
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_call_answer)
            .setContentTitle(displayTitle)
            .setContentText(status)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(if (state.isBannerMode) actionPendingIntent(context, ACTION_SHOW_BANNER, 5) else inCallPendingIntent)
        if (state.state == Call.STATE_RINGING && !state.isBannerMode && !state.isSimulated) {
            builder.setFullScreenIntent(inCallPendingIntent, true)
        }
        addStandardActions(context, builder, state)
        return builder.build()
    }

    private fun addStandardActions(
        context: Context,
        builder: NotificationCompat.Builder,
        state: CallUiState
    ) {
        if (state.state == Call.STATE_RINGING) {
            builder.addAction(
                R.drawable.ic_call_answer,
                "Answer",
                actionPendingIntent(context, ACTION_ANSWER, 1)
            )
            builder.addAction(
                R.drawable.ic_call_end,
                "Decline",
                actionPendingIntent(context, ACTION_DECLINE, 4)
            )
        } else {
            builder.addAction(
                if (state.isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic_on,
                if (state.isMuted) "Unmute" else "Mute",
                actionPendingIntent(context, ACTION_TOGGLE_MUTE, 2)
            )
            builder.addAction(
                R.drawable.ic_speaker,
                if (state.isSpeakerOn) "Speaker ON" else "Speaker",
                actionPendingIntent(context, ACTION_TOGGLE_SPEAKER, 3)
            )
            builder.addAction(
                R.drawable.ic_call_end,
                "End",
                actionPendingIntent(context, ACTION_DECLINE, 4)
            )
        }
    }

    private fun createBannerRemoteViews(
        context: Context,
        layoutId: Int,
        state: CallUiState,
        displayTitle: String,
        status: String,
        isBig: Boolean
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, layoutId)
        rv.setTextViewText(R.id.notif_caller_title, displayTitle)

        if (isBig) {
            val badgeLabel = when {
                state.isSimulated -> "PREVIEW"
                state.isBannerMode -> "GAME MODE"
                else -> "ON CALL"
            }
            rv.setTextViewText(R.id.notif_badge, badgeLabel)
        }

        val dotDrawable = when (state.state) {
            Call.STATE_RINGING -> R.drawable.bg_notif_dot_amber
            Call.STATE_ACTIVE -> R.drawable.bg_notif_dot_green
            else -> R.drawable.bg_notif_dot_blue
        }
        rv.setImageViewResource(R.id.notif_status_dot, dotDrawable)

        val showTimer = state.state == Call.STATE_ACTIVE && state.connectTimeMillis > 0L
        val subText = buildString {
            append(status)
            if (showTimer) {
                append(" •")
            } else if (state.callerName != null && state.number.isNotBlank()) {
                append(" • ")
                append(state.number)
            }
            if (state.isRecording) {
                append(" • REC")
            }
        }
        rv.setTextViewText(R.id.notif_sub_status, subText)

        if (showTimer) {
            val elapsedMs = (System.currentTimeMillis() - state.connectTimeMillis).coerceAtLeast(0L)
            val chronoBase = SystemClock.elapsedRealtime() - elapsedMs
            rv.setViewVisibility(R.id.notif_chronometer, View.VISIBLE)
            rv.setChronometer(R.id.notif_chronometer, chronoBase, null, true)
        } else {
            rv.setViewVisibility(R.id.notif_chronometer, View.GONE)
            rv.setChronometer(R.id.notif_chronometer, SystemClock.elapsedRealtime(), null, false)
        }

        val isRinging = state.state == Call.STATE_RINGING
        rv.setViewVisibility(R.id.notif_btn_answer, if (isRinging) View.VISIBLE else View.GONE)

        // Use typed RemoteViews image resource methods only (no reflection setInt calls
        // which can trigger BadForegroundServiceNotificationException on strict OEMs).
        rv.setImageViewResource(
            R.id.notif_btn_mute,
            if (state.isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic_on
        )
        rv.setImageViewResource(
            R.id.notif_btn_speaker,
            if (state.isSpeakerOn) R.drawable.ic_speaker_active else R.drawable.ic_speaker
        )

        rv.setOnClickPendingIntent(R.id.notif_btn_mute, actionPendingIntent(context, ACTION_TOGGLE_MUTE, 2))
        rv.setOnClickPendingIntent(R.id.notif_btn_speaker, actionPendingIntent(context, ACTION_TOGGLE_SPEAKER, 3))
        rv.setOnClickPendingIntent(R.id.notif_btn_answer, actionPendingIntent(context, ACTION_ANSWER, 1))
        rv.setOnClickPendingIntent(R.id.notif_btn_end, actionPendingIntent(context, ACTION_DECLINE, 4))

        return rv
    }

    fun updateNotification(context: Context, state: CallUiState) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            nm.notify(NOTIFICATION_ID, buildCallNotification(context, state))
        } catch (_: Throwable) {
            runCatching {
                nm.notify(NOTIFICATION_ID, buildFallbackNotification(context, state))
            }
        }
    }

    fun cancelNotification(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.cancel(NOTIFICATION_ID)
        } catch (_: Throwable) {
        }
    }

    private fun canDrawOverlaysSafe(context: Context): Boolean = runCatching {
        Settings.canDrawOverlays(context)
    }.getOrDefault(false)

    private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
