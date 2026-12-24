package com.prayertimes.mobile.sync

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.PrayerReminderRule
import com.prayertimes.core.sync.WearSyncContract
import com.prayertimes.mobile.MobileApp
import com.prayertimes.mobile.alarm.PhoneAlarmScheduler
import com.prayertimes.mobile.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.launch

class PhoneWearListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        val app = application as MobileApp
        when (messageEvent.path) {
            WearSyncContract.PATH_REQUEST_SYNC -> {
                app.appScope.launch {
                    app.wearSyncManager.pushScheduleToWatch()
                }
            }
            WearSyncContract.PATH_TOGGLE_REMINDER -> {
                val payload = messageEvent.data.toString(Charsets.UTF_8)
                val parts = payload.split(":")
                if (parts.size == 2) {
                    val prayer = runCatching { PrayerName.valueOf(parts[0]) }.getOrNull() ?: return
                    val enabled = parts[1].toBooleanStrictOrNull() ?: return
                    app.appScope.launch {
                        app.settingsStore.updateSettings { s ->
                            val cur = s.reminderRules[prayer] ?: PrayerReminderRule(enabled = false, preReminderMinutes = 15)
                            val offset = if (enabled && cur.preReminderMinutes == 0) 15 else cur.preReminderMinutes
                            val map = s.reminderRules.toMutableMap()
                            map[prayer] = cur.copy(enabled = enabled, preReminderMinutes = offset)
                            s.copy(reminderRules = map)
                        }
                        PhoneAlarmScheduler.rescheduleNext(app)
                        PrayerTimesWidgetProvider.updateAll(app)
                        app.wearSyncManager.pushScheduleToWatch()
                    }
                }
            }
        }
    }
}
