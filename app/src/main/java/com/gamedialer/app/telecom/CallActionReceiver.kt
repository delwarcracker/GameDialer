package com.gamedialer.app.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val controller = CallStateStore.controller ?: return
        when (intent.action) {
            CallNotificationHelper.ACTION_ANSWER -> controller.answerCall()
            CallNotificationHelper.ACTION_DECLINE -> controller.rejectOrDisconnect()
            CallNotificationHelper.ACTION_TOGGLE_MUTE -> controller.toggleMute()
            CallNotificationHelper.ACTION_TOGGLE_SPEAKER -> controller.toggleSpeaker()
            CallNotificationHelper.ACTION_SHOW_BANNER -> controller.showBanner()
        }
    }
}
