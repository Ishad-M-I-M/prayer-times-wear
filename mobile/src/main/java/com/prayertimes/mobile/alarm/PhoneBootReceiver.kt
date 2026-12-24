package com.prayertimes.mobile.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.prayertimes.mobile.MobileApp
import com.prayertimes.mobile.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.launch

class PhoneBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as MobileApp
        app.appScope.launch {
            try {
                PhoneAlarmScheduler.rescheduleNext(context)
                PrayerTimesWidgetProvider.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
