package com.prayertimes.mobile.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.prayertimes.mobile.MobileApp
import com.prayertimes.mobile.R
import com.prayertimes.mobile.ui.MainActivity
import com.prayertimes.mobile.widget.PrayerTimesWidgetProvider
import kotlinx.coroutines.launch

class PhoneAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra(PhoneAlarmScheduler.EXTRA_LABEL) ?: "Prayer"
        val minsBefore = intent.getIntExtra(PhoneAlarmScheduler.EXTRA_MINUTES_BEFORE, 0)
        val title = if (minsBefore > 0) "$label in ${minsBefore}m" else "$label time now"

        val openPi = PendingIntent.getActivity(
            context,
            6100,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, MobileApp.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_prayer)
            .setContentTitle(title)
            .setContentText("Prayer reminder")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()

        context.getSystemService(NotificationManager::class.java)?.notify(6101, notif)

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
