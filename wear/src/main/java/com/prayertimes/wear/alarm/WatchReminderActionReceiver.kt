package com.prayertimes.wear.alarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.complications.ComplicationUpdater
import kotlinx.coroutines.launch

class WatchReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(WatchAlarmReceiver.NOTIF_ID)

        val token = intent.getStringExtra(WatchAlarmScheduler.EXTRA_TOKEN).orEmpty()
        val label = intent.getStringExtra(WatchAlarmScheduler.EXTRA_LABEL) ?: "Prayer"
        val prayerTimeMs = intent.getLongExtra(WatchAlarmScheduler.EXTRA_PRAYER_TIME_MS, System.currentTimeMillis())

        val pending = goAsync()
        val app = context.applicationContext as WearApp
        app.appScope.launch {
            try {
                when (intent.action) {
                    ACTION_SNOOZE -> {
                        WatchAlarmScheduler.scheduleSnooze(context, label, prayerTimeMs, token, 5)
                    }
                    ACTION_DISMISS -> {
                        if (token.isNotEmpty()) {
                            app.settingsStore.setDismissedPrayerToken(token)
                        }
                        ComplicationUpdater.requestAll(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "com.prayertimes.wear.ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.prayertimes.wear.ACTION_DISMISS"
    }
}
