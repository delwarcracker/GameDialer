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
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Plays incoming call ringtone and/or vibration strictly according to the device's
 * current ringer mode (Normal, Vibrate, Silent) and Do Not Disturb state.
 */
class CallRingerManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var activeRingtone: Ringtone? = null
    private var isRinging = false
    private var receiverRegistered = false

    private val ringerModeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (isRinging && intent.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                applyCurrentRingerMode()
            }
        }
    }

    fun startRinging() {
        if (!isRinging) {
            isRinging = true
            registerReceiverIfNeeded()
        }
        applyCurrentRingerMode()
    }

    fun stopRinging() {
        isRinging = false
        unregisterReceiverIfNeeded()
        stopAudioAndVibration()
    }

    private fun applyCurrentRingerMode() {
        stopAudioAndVibration()
        if (!isRinging) return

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
            ContextCompat.registerReceiver(
                context,
                ringerModeReceiver,
                IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION),
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        try {
            context.unregisterReceiver(ringerModeReceiver)
        } catch (_: Exception) {
        }
        receiverRegistered = false
    }
}
