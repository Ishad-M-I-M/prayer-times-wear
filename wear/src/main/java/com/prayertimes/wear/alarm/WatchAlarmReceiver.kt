package com.prayertimes.wear.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.prayertimes.core.domain.AlarmKind
import com.prayertimes.core.model.WatchHapticPattern
import com.prayertimes.wear.R
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.complications.ComplicationUpdater
import com.prayertimes.wear.ui.ReminderAlertActivity
import kotlinx.coroutines.launch

class WatchAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra(WatchAlarmScheduler.EXTRA_LABEL) ?: "Prayer"
        val kind = intent.getStringExtra(WatchAlarmScheduler.EXTRA_KIND)?.let {
            runCatching { AlarmKind.valueOf(it) }.getOrNull()
        } ?: AlarmKind.PRE_REMINDER
        val minsBefore = intent.getIntExtra(WatchAlarmScheduler.EXTRA_MINUTES_BEFORE, 0)
        val prayerTimeMs = intent.getLongExtra(WatchAlarmScheduler.EXTRA_PRAYER_TIME_MS, System.currentTimeMillis())
        val token = intent.getStringExtra(WatchAlarmScheduler.EXTRA_TOKEN).orEmpty()

        val pendingResult = goAsync()
        val app = context.applicationContext as WearApp
        app.appScope.launch {
            try {
                val settings = app.settingsStore.getSettings()
                vibrate(context, settings.hapticPattern, kind)
                postNotification(context, label, kind, minsBefore, prayerTimeMs, token)
                ComplicationUpdater.requestAll(context)
                WatchAlarmScheduler.rescheduleNext(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun vibrate(context: Context, pattern: WatchHapticPattern, kind: AlarmKind) {
        val vm = context.getSystemService(VibratorManager::class.java) ?: return
        val vibrator = vm.defaultVibrator
        val timings = when {
            kind == AlarmKind.AT_PRAYER_TIME -> longArrayOf(0, 350, 150, 350, 150, 500)
            pattern == WatchHapticPattern.GENTLE -> longArrayOf(0, 160)
            pattern == WatchHapticPattern.STRONG -> longArrayOf(0, 350, 120, 350, 120, 350)
            else -> longArrayOf(0, 200, 120, 240)
        }
        runCatching {
            vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
        }
    }

    private fun postNotification(
        context: Context,
        label: String,
        kind: AlarmKind,
        minsBefore: Int,
        prayerTimeMs: Long,
        token: String
    ) {
        val title = if (kind == AlarmKind.AT_PRAYER_TIME || minsBefore <= 0) {
            "$label time now"
        } else {
            "$label in ${minsBefore}m"
        }

        val fullScreenIntent = Intent(context, ReminderAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WatchAlarmScheduler.EXTRA_LABEL, label)
            putExtra(WatchAlarmScheduler.EXTRA_MINUTES_BEFORE, minsBefore)
            putExtra(WatchAlarmScheduler.EXTRA_PRAYER_TIME_MS, prayerTimeMs)
            putExtra(WatchAlarmScheduler.EXTRA_TOKEN, token)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            7001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePi = PendingIntent.getBroadcast(
            context,
            7002,
            Intent(context, WatchReminderActionReceiver::class.java).apply {
                action = WatchReminderActionReceiver.ACTION_SNOOZE
                putExtra(WatchAlarmScheduler.EXTRA_LABEL, label)
                putExtra(WatchAlarmScheduler.EXTRA_PRAYER_TIME_MS, prayerTimeMs)
                putExtra(WatchAlarmScheduler.EXTRA_TOKEN, token)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissPi = PendingIntent.getBroadcast(
            context,
            7003,
            Intent(context, WatchReminderActionReceiver::class.java).apply {
                action = WatchReminderActionReceiver.ACTION_DISMISS
                putExtra(WatchAlarmScheduler.EXTRA_TOKEN, token)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, WearApp.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(title)
            .setContentText("Prayer reminder")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, "Snooze 5m", snoozePi)
            .addAction(0, "Dismiss", dismissPi)
            .build()

        context.getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, notif)
    }

    companion object {
        const val NOTIF_ID = 9001
    }
}
