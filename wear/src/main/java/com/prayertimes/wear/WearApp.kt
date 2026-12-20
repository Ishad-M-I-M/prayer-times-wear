package com.prayertimes.wear

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.prayertimes.core.data.ScheduleCacheStore
import com.prayertimes.core.data.SettingsStore
import com.prayertimes.core.data.acju.AcjuDatasetRepository
import com.prayertimes.core.domain.PrayerTimeRepository
import com.prayertimes.wear.alarm.WatchAlarmScheduler
import com.prayertimes.wear.complications.ComplicationUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WearApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var settingsStore: SettingsStore
        private set
    lateinit var cacheStore: ScheduleCacheStore
        private set
    lateinit var acjuRepository: AcjuDatasetRepository
        private set
    lateinit var prayerRepository: PrayerTimeRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        cacheStore = ScheduleCacheStore(this)
        acjuRepository = AcjuDatasetRepository(this)
        prayerRepository = PrayerTimeRepository(acjuRepository, cacheStore)

        createNotificationChannel()
        appScope.launch {
            WatchAlarmScheduler.rescheduleNext(this@WearApp)
            ComplicationUpdater.requestAll(this@WearApp)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pre-prayer countdown and exact prayer-time reminders"
            enableVibration(true)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    companion object {
        const val REMINDER_CHANNEL_ID = "prayer_reminders_wear"
    }
}
