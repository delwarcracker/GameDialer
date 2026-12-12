package com.gamedialer.app.telecom

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.provider.Settings
import android.telecom.Call
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.gamedialer.app.R
import java.util.concurrent.ConcurrentHashMap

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
    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()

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
        val baseStatus = CallStateStore.statusText(state.state)
        val status = if (!state.scamWarning.isNullOrBlank()) {
            "$baseStatus • ${state.scamWarning}"
        } else {
            baseStatus
        }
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

        // When Game Mode is OFF and an incoming call is ringing, use Android's official CallStyle
        // notification so Vivo Funtouch OS / ColorOS / Android 14-15 reliably triggers fullScreenIntent
        // and never drops the notification.
        if (isRingingRealCall && !state.isBannerMode) {
            return buildCallStyleIncomingNotification(
                context = context,
                channelId = channelId,
                displayTitle = displayTitle,
                number = state.number,
                callerPhoto = state.callerPhoto,
                fullScreenIntent = inCallActivityPendingIntent
            )
        }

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

    private fun buildCallStyleIncomingNotification(
        context: Context,
        channelId: String,
        displayTitle: String,
        number: String,
        callerPhoto: Bitmap?,
        fullScreenIntent: PendingIntent
    ): Notification {
        val circularPhoto = callerPhoto?.let { toCircularBitmap(it) }
        val callerBuilder = Person.Builder()
            .setName(displayTitle)
            .setImportant(true)
        if (circularPhoto != null) {
            callerBuilder.setIcon(IconCompat.createWithBitmap(circularPhoto))
        }
        val caller = callerBuilder.build()
        val answerIntent = actionPendingIntent(context, ACTION_ANSWER, 1)
        val declineIntent = actionPendingIntent(context, ACTION_DECLINE, 4)

        return runCatching {
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_call_answer)
                .setContentTitle(displayTitle)
                .setContentText(if (number.isNotBlank() && number != displayTitle) "Incoming call • $number" else "Incoming call")
                .setStyle(NotificationCompat.CallStyle.forIncomingCall(caller, declineIntent, answerIntent))
                .addPerson(caller)
                .setOngoing(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentIntent(fullScreenIntent)
                .setFullScreenIntent(fullScreenIntent, true)
            if (circularPhoto != null) {
                builder.setLargeIcon(circularPhoto)
            }
            builder.build()
        }.getOrElse {
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_call_answer)
                .setContentTitle(displayTitle)
                .setContentText("Incoming call")
                .setOngoing(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentIntent(fullScreenIntent)
                .setFullScreenIntent(fullScreenIntent, true)
                .apply {
                    if (circularPhoto != null) setLargeIcon(circularPhoto)
                }
                .addAction(R.drawable.ic_call_answer, "Answer", answerIntent)
                .addAction(R.drawable.ic_call_end, "Decline", declineIntent)
                .build()
        }
    }

    private fun toCircularBitmap(src: Bitmap): Bitmap {
        val size = minOf(src.width, src.height).coerceAtLeast(1)
        val left = (src.width - size) / 2
        val top = (src.height - size) / 2
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(left, top, left + size, top + size)
        val dst = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawOval(dst, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, rect, dst, paint)
        return out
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
        if (state.state == Call.STATE_RINGING && !state.isBannerMode && !state.isSimulated) {
            return buildCallStyleIncomingNotification(
                context = context,
                channelId = channelId,
                displayTitle = displayTitle,
                number = state.number,
                callerPhoto = state.callerPhoto,
                fullScreenIntent = inCallPendingIntent
            )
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
        setSafeImage(context, rv, R.id.notif_status_dot, dotDrawable, 16)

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

        // Rasterize every VectorDrawable/Shape to a Bitmap so strict OEM SystemUIs
        // (Funtouch OS, ColorOS, Android 14/15) never throw inflation errors.
        setSafeImage(
            context,
            rv,
            R.id.notif_btn_mute,
            if (state.isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic_on,
            48
        )
        setSafeImage(
            context,
            rv,
            R.id.notif_btn_speaker,
            if (state.isSpeakerOn) R.drawable.ic_speaker_active else R.drawable.ic_speaker,
            48
        )
        setSafeImage(context, rv, R.id.notif_btn_answer, R.drawable.ic_call_answer, 48)
        setSafeImage(context, rv, R.id.notif_btn_end, R.drawable.ic_call_end, 48)

        rv.setOnClickPendingIntent(R.id.notif_btn_mute, actionPendingIntent(context, ACTION_TOGGLE_MUTE, 2))
        rv.setOnClickPendingIntent(R.id.notif_btn_speaker, actionPendingIntent(context, ACTION_TOGGLE_SPEAKER, 3))
        rv.setOnClickPendingIntent(R.id.notif_btn_answer, actionPendingIntent(context, ACTION_ANSWER, 1))
        rv.setOnClickPendingIntent(R.id.notif_btn_end, actionPendingIntent(context, ACTION_DECLINE, 4))

        return rv
    }

    private fun setSafeImage(
        context: Context,
        rv: RemoteViews,
        viewId: Int,
        @DrawableRes resId: Int,
        sizeDp: Int
    ) {
        val bmp = drawableToBitmap(context, resId, sizeDp)
        if (bmp != null) {
            rv.setImageViewBitmap(viewId, bmp)
        } else {
            rv.setImageViewResource(viewId, resId)
        }
    }

    private fun drawableToBitmap(context: Context, @DrawableRes resId: Int, sizeDp: Int): Bitmap? {
        val px = ((sizeDp * context.resources.displayMetrics.density).toInt()).coerceIn(16, 128)
        val key = "$resId@$px"
        bitmapCache[key]?.let { return it }
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, resId) ?: return null
            val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmapCache[key] = bitmap
            bitmap
        }.getOrNull()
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
