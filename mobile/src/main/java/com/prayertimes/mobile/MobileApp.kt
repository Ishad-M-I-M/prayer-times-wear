package com.prayertimes.mobile

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.prayertimes.core.data.ScheduleCacheStore
import com.prayertimes.core.data.SettingsStore
import com.prayertimes.core.data.acju.AcjuDatasetRepository
import com.prayertimes.core.data.remote.CustomEndpointClient
import com.prayertimes.core.domain.PrayerTimeRepository
import com.prayertimes.mobile.alarm.PhoneAlarmScheduler
import com.prayertimes.mobile.sync.PhoneWearSyncManager
import com.prayertimes.mobile.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MobileApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var settingsStore: SettingsStore
        private set
    lateinit var cacheStore: ScheduleCacheStore
        private set
    lateinit var acjuRepository: AcjuDatasetRepository
        private set
    lateinit var prayerRepository: PrayerTimeRepository
        private set
    lateinit var customEndpointClient: CustomEndpointClient
        private set
    lateinit var wearSyncManager: PhoneWearSyncManager
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        cacheStore = ScheduleCacheStore(this)
        acjuRepository = AcjuDatasetRepository(this)
        customEndpointClient = CustomEndpointClient()
        prayerRepository = PrayerTimeRepository(acjuRepository, cacheStore, customEndpointClient = customEndpointClient)
        wearSyncManager = PhoneWearSyncManager(this, settingsStore, prayerRepository)

        createNotificationChannel()
        appScope.launch {
            PhoneAlarmScheduler.rescheduleNext(this@MobileApp)
            PrayerTimesWidgetProvider.updateAll(this@MobileApp)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pre-prayer countdown and exact prayer-time reminders"
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    companion object {
        const val REMINDER_CHANNEL_ID = "prayer_reminders_mobile"
    }
}
