package com.gamedialer.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CallHistoryEntity::class,
        CallerIdEntity::class,
        VoicemailEntity::class,
        RecordingMetadataEntity::class,
        SyncTaskLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GameDialerDatabase : RoomDatabase() {
    abstract fun callHistoryDao(): CallHistoryDao
    abstract fun callerIdDao(): CallerIdDao
    abstract fun voicemailDao(): VoicemailDao
    abstract fun recordingMetadataDao(): RecordingMetadataDao
    abstract fun syncTaskLogDao(): SyncTaskLogDao

    companion object {
        @Volatile
        private var INSTANCE: GameDialerDatabase? = null

        fun getInstance(context: Context): GameDialerDatabase {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                INSTANCE ?: Room.databaseBuilder(
                    appCtx,
                    GameDialerDatabase::class.java,
                    "gamedialer_db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                runCatching {
                                    getInstance(appCtx).callerIdDao().upsertAll(seedEntries())
                                }
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private fun seedEntries(): List<CallerIdEntity> = listOf(
            CallerIdEntity("1930", "1930", "Cybercrime Helpline", "Verified Public Service", "India Official Shortcode", 0, 0, false, false, true),
            CallerIdEntity("112", "112", "Emergency Helpline", "Verified Public Service", "India Official Shortcode", 0, 0, false, false, true),
            CallerIdEntity("100", "100", "Police Helpline", "Verified Public Service", "India Official Shortcode", 0, 0, false, false, true),
            CallerIdEntity("108", "108", "Ambulance Helpline", "Verified Public Service", "India Official Shortcode", 0, 0, false, false, true),
            CallerIdEntity("1091", "1091", "Women Helpline", "Verified Public Service", "India Official Shortcode", 0, 0, false, false, true),
            CallerIdEntity("139", "139", "Indian Railways Helpline", "Verified Utility", "India Official Shortcode", 0, 0, false, false, true),
            CallerIdEntity("198", "198", "Telecom Complaint Helpline", "Verified Utility", "India Official Shortcode", 0, 0, false, false, true)
        )
    }
}
