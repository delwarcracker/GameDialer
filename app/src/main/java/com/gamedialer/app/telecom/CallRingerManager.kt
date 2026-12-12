package com.gamedialer.app.telecom

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Plays incoming call ringtone and/or vibration strictly according to the device's
 * current ringer mode (Normal, Vibrate, Silent) and Do Not Disturb state, and
 * immediately silences both sound and vibration when the user presses Volume/Power.
 */
class CallRingerManager(private val context: Context) {

    companion object {
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val INITIAL_STICKY_IGNORE_MS = 400L
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var activeRingtone: Ringtone? = null
    private var isRinging = false
    private var silencedByUser = false
    private var ringStartElapsedMs = 0L
    private var receiverRegistered = false

    private val ringerControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (!isRinging || silencedByUser) return
            // Ignore sticky broadcasts emitted immediately when registering the receiver.
            if (SystemClock.elapsedRealtime() - ringStartElapsedMs < INITIAL_STICKY_IGNORE_MS) {
                return
            }
            when (intent.action) {
                AudioManager.RINGER_MODE_CHANGED_ACTION,
                ACTION_VOLUME_CHANGED,
                Intent.ACTION_SCREEN_OFF -> {
                    silenceByUser()
                }
            }
        }
    }

    fun startRinging() {
        silencedByUser = false
        ringStartElapsedMs = SystemClock.elapsedRealtime()
        if (!isRinging) {
            isRinging = true
            registerReceiverIfNeeded()
        }
        applyCurrentRingerMode()
    }

    fun silenceByUser() {
        if (!isRinging) return
        silencedByUser = true
        stopAudioAndVibration()
    }

    fun stopRinging() {
        isRinging = false
        silencedByUser = false
        unregisterReceiverIfNeeded()
        stopAudioAndVibration()
    }

    private fun applyCurrentRingerMode() {
        stopAudioAndVibration()
        if (!isRinging || silencedByUser) return

        try {
            val filter = notificationManager.currentInterruptionFilter
            if (filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
            ) {
                return
            }

            when (audioManager.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> {
                    // Silent mode: neither ringtone nor vibration
                }
                AudioManager.RINGER_MODE_VIBRATE -> {
                    startVibration()
                }
                AudioManager.RINGER_MODE_NORMAL -> {
                    startRingtoneSound()
                    if (shouldVibrateWhenRinging()) {
                        startVibration()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun shouldVibrateWhenRinging(): Boolean {
        return try {
            Settings.System.getInt(context.contentResolver, "vibrate_when_ringing", 1) == 1
        } catch (_: Exception) {
            true
        }
    }

    private fun startRingtoneSound() {
        try {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE
            ) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: return

            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            activeRingtone = ringtone
        } catch (_: Exception) {
        }
    }

    private fun startVibration() {
        try {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            val pattern = longArrayOf(0L, 700L, 900L)
            val effect = VibrationEffect.createWaveform(pattern, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_RINGTONE)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopAudioAndVibration() {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        }
        activeRingtone = null

        try {
            getVibrator()?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction(ACTION_VOLUME_CHANGED)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            ContextCompat.registerReceiver(
                context,
                ringerControlReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        try {
            context.unregisterReceiver(ringerControlReceiver)
        } catch (_: Exception) {
        }
        receiverRegistered = false
    }
}
