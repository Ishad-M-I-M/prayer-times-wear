package com.prayertimes.wear.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.complications.ComplicationUpdater
import kotlinx.coroutines.launch

class WatchBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as WearApp
        app.appScope.launch {
            try {
                WatchAlarmScheduler.rescheduleNext(context)
                ComplicationUpdater.requestAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
