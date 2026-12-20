package com.prayertimes.wear.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.prayertimes.core.domain.AlarmKind
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.wear.WearApp
import java.time.Instant
import java.time.LocalDate

object WatchAlarmScheduler {
    const val EXTRA_LABEL = "extra_label"
    const val EXTRA_KIND = "extra_kind"
    const val EXTRA_MINUTES_BEFORE = "extra_minutes_before"
    const val EXTRA_PRAYER_TIME_MS = "extra_prayer_time_ms"
    const val EXTRA_TOKEN = "extra_token"
    private const val REQUEST_CODE = 5001

    suspend fun rescheduleNext(context: Context) {
        val app = context.applicationContext as WearApp
        val settings = app.settingsStore.getSettings()
        if (settings.routing == com.prayertimes.core.model.AlertRouting.PHONE_ONLY) {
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

        val intent = Intent(context, WatchAlarmReceiver::class.java).apply {
            putExtra(EXTRA_LABEL, next.prayerLabel)
            putExtra(EXTRA_KIND, next.kind.name)
            putExtra(EXTRA_MINUTES_BEFORE, next.minutesBefore)
            putExtra(EXTRA_PRAYER_TIME_MS, next.prayerInstant.toEpochMilli())
            putExtra(EXTRA_TOKEN, next.token)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExact(alarmManager, next.triggerAt.toEpochMilli(), pi)
    }

    fun scheduleSnooze(context: Context, label: String, prayerTimeMs: Long, token: String, minutes: Int = 5) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerMs = System.currentTimeMillis() + minutes * 60_000L
        val intent = Intent(context, WatchAlarmReceiver::class.java).apply {
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_KIND, AlarmKind.PRE_REMINDER.name)
            putExtra(EXTRA_MINUTES_BEFORE, ((prayerTimeMs - triggerMs) / 60_000L).toInt().coerceAtLeast(0))
            putExtra(EXTRA_PRAYER_TIME_MS, prayerTimeMs)
            putExtra(EXTRA_TOKEN, token)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExact(alarmManager, triggerMs, pi)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WatchAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    private fun scheduleExact(alarmManager: AlarmManager, triggerAtMs: Long, pi: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }
}
