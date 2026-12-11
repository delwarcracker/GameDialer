package com.gamedialer.app.telecom

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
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
        "game_dialer_call_fs_v2"
    )

    const val CALL_BANNER_CHANNEL_ID = "game_dialer_call_banner_v3"
    const val NOTIFICATION_ID = 1001

    const val ACTION_ANSWER = "com.gamedialer.app.ACTION_ANSWER"
    const val ACTION_DECLINE = "com.gamedialer.app.ACTION_DECLINE"
    const val ACTION_TOGGLE_MUTE = "com.gamedialer.app.ACTION_TOGGLE_MUTE"
    const val ACTION_TOGGLE_SPEAKER = "com.gamedialer.app.ACTION_TOGGLE_SPEAKER"
    const val ACTION_SHOW_BANNER = "com.gamedialer.app.ACTION_SHOW_BANNER"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        LEGACY_CHANNELS.forEach { oldId ->
            if (nm.getNotificationChannel(oldId) != null) {
                nm.deleteNotificationChannel(oldId)
            }
        }
        if (nm.getNotificationChannel(CALL_BANNER_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CALL_BANNER_CHANNEL_ID,
                "Call Banner",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shows the floating-style call banner inside the notification panel"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun buildCallNotification(context: Context, state: CallUiState): Notification {
        ensureChannels(context)
        val displayTitle = state.callerName?.takeIf { it.isNotBlank() }
            ?: state.number.ifBlank { "Unknown Caller" }
        val status = CallStateStore.statusText(state.state)
        val recPart = if (state.isRecording) " • REC" else ""

        val contentIntent = if (state.isBannerMode) {
            actionPendingIntent(context, ACTION_SHOW_BANNER, 5)
        } else {
            val openCallIntent = Intent(context, InCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            PendingIntent.getActivity(
                context,
                100,
                openCallIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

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

        return NotificationCompat.Builder(context, CALL_BANNER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_call_answer)
            .setContentTitle(displayTitle)
            .setContentText("$status$recPart")
            .setCustomContentView(compactViews)
            .setCustomBigContentView(bigViews)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)
            .build()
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

        rv.setImageViewResource(
            R.id.notif_btn_mute,
            if (state.isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic_on
        )
        rv.setInt(
            R.id.notif_btn_mute,
            "setBackgroundResource",
            if (state.isMuted) R.drawable.bg_notif_circle_amber else R.drawable.bg_notif_circle_glass
        )
        rv.setInt(
            R.id.notif_btn_speaker,
            "setBackgroundResource",
            if (state.isSpeakerOn) R.drawable.bg_notif_circle_blue else R.drawable.bg_notif_circle_glass
        )

        rv.setOnClickPendingIntent(R.id.notif_btn_mute, actionPendingIntent(context, ACTION_TOGGLE_MUTE, 2))
        rv.setOnClickPendingIntent(R.id.notif_btn_speaker, actionPendingIntent(context, ACTION_TOGGLE_SPEAKER, 3))
        rv.setOnClickPendingIntent(R.id.notif_btn_answer, actionPendingIntent(context, ACTION_ANSWER, 1))
        rv.setOnClickPendingIntent(R.id.notif_btn_end, actionPendingIntent(context, ACTION_DECLINE, 4))

        return rv
    }

    fun updateNotification(context: Context, state: CallUiState) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildCallNotification(context, state))
        } catch (_: Exception) {
        }
    }

    fun cancelNotification(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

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
