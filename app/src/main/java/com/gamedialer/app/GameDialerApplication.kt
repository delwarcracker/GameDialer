package com.gamedialer.app

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.gamedialer.app.data.local.GameDialerDatabase
import com.gamedialer.app.gamemode.GameModePrefs
import com.gamedialer.app.ui.OneColors
import com.gamedialer.app.work.WorkScheduler

class GameDialerApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        GameModePrefs.init(this)
        OneColors.applyTheme(GameModePrefs.settings.value.themeStyle)
        GameDialerDatabase.getInstance(this)
        WorkScheduler.schedulePeriodicMaintenance(this)
    }
}
