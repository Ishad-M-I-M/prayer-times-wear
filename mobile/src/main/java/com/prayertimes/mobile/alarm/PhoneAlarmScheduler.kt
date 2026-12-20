package com.prayertimes.mobile.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.model.AlertRouting
import com.prayertimes.mobile.MobileApp
import java.time.Instant
import java.time.LocalDate

object PhoneAlarmScheduler {
    const val EXTRA_LABEL = "extra_label"
    const val EXTRA_MINUTES_BEFORE = "extra_minutes_before"
    private const val REQUEST_CODE = 6001

    suspend fun rescheduleNext(context: Context) {
        val app = context.applicationContext as MobileApp
        val settings = app.settingsStore.getSettings()

        if (settings.routing == AlertRouting.WATCH_ONLY) {
            cancel(context)
            return
        }
        if (settings.routing == AlertRouting.WATCH_FIRST && app.wearSyncManager.isWatchConnected()) {
            cancel(context)
            return
        }

        val zoneId = app.prayerRepository.resolveZoneId(settings)
        val now = Instant.now()
        val todayDate = LocalDate.now(zoneId)
        val today = app.prayerRepository.resolveDayOfflineFirst(todayDate, settings)
        val tomorrow = app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings)
        val next = PrayerTimelineEngine.computeUpcomingAlarms(now, today, tomorrow, zoneId, settings).firstOrNull()

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        if (next == null) {
            cancel(context)
            return
        }

        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, PhoneAlarmReceiver::class.java).apply {
                putExtra(EXTRA_LABEL, next.prayerLabel)
                putExtra(EXTRA_MINUTES_BEFORE, next.minutesBefore)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt.toEpochMilli(), pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt.toEpochMilli(), pi)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, PhoneAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }
}
