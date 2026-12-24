package com.prayertimes.mobile.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.prayertimes.mobile.MobileApp
import com.prayertimes.mobile.R
import com.prayertimes.mobile.ui.MainActivity
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

class PrayerTimesWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val pending = goAsync()
            val app = context.applicationContext as MobileApp
            app.appScope.launch {
                try {
                    updateAll(app)
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val app = context.applicationContext as MobileApp
        app.appScope.launch {
            try {
                updateWidgets(app, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pending = goAsync()
        val app = context.applicationContext as MobileApp
        app.appScope.launch {
            try {
                updateWidgets(app, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        cancelScheduledRefresh(context)
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.prayertimes.mobile.widget.ACTION_REFRESH_WIDGET"
        private const val REQUEST_CODE_REFRESH = 6201
        private const val REQUEST_CODE_OPEN_APP = 6202

        private val SLOT_VIEW_IDS = listOf(
            Triple(R.id.widget_slot_fajr, R.id.widget_label_fajr, R.id.widget_time_fajr),
            Triple(R.id.widget_slot_dhuhr, R.id.widget_label_dhuhr, R.id.widget_time_dhuhr),
            Triple(R.id.widget_slot_asr, R.id.widget_label_asr, R.id.widget_time_asr),
            Triple(R.id.widget_slot_maghrib, R.id.widget_label_maghrib, R.id.widget_time_maghrib),
            Triple(R.id.widget_slot_isha, R.id.widget_label_isha, R.id.widget_time_isha)
        )

        suspend fun updateAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, PrayerTimesWidgetProvider::class.java))
            if (ids.isEmpty()) {
                cancelScheduledRefresh(appContext)
                return
            }
            updateWidgets(appContext, manager, ids)
        }

        private suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return

            val app = context.applicationContext as MobileApp
            val settings = app.settingsStore.getSettings()
            val zoneId = app.prayerRepository.resolveZoneId(settings)
            val now = Instant.now()
            val elapsedNow = SystemClock.elapsedRealtime()
            val todayDate = now.atZone(zoneId).toLocalDate()
            val today = app.prayerRepository.resolveDayOfflineFirst(todayDate, settings)
            val tomorrow = app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings)
            val state = PrayerWidgetModel.buildState(now, today, tomorrow, zoneId, settings)

            val accentColor = ContextCompat.getColor(
                context,
                if (state.isAlert) R.color.widget_alert else R.color.widget_accent
            )
            val textPrimary = ContextCompat.getColor(context, R.color.widget_text_primary)
            val textSecondary = ContextCompat.getColor(context, R.color.widget_text_secondary)
            val activeSlotBg = if (state.isAlert) R.drawable.widget_slot_alert else R.drawable.widget_slot_active

            val openAppPi = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_prayer_times).apply {
                setOnClickPendingIntent(R.id.widget_root, openAppPi)
                setTextViewText(R.id.widget_status, state.statusLine)
                setTextColor(R.id.widget_status, accentColor)
                setTextViewText(R.id.widget_next_prayer, state.nextPrayerLine)
                setTextViewText(R.id.widget_date, state.dateLine)

                if (state.isPrayerNow) {
                    setViewVisibility(R.id.widget_countdown, View.GONE)
                    setChronometer(R.id.widget_countdown, elapsedNow, null, false)
                    setViewVisibility(R.id.widget_countdown_now, View.VISIBLE)
                    setTextViewText(R.id.widget_countdown_now, "Now")
                    setTextColor(R.id.widget_countdown_now, accentColor)
                } else {
                    val remainingMs = Duration.between(now, state.nextInstant).toMillis().coerceAtLeast(0L)
                    setViewVisibility(R.id.widget_countdown_now, View.GONE)
                    setViewVisibility(R.id.widget_countdown, View.VISIBLE)
                    setTextColor(R.id.widget_countdown, accentColor)
                    setChronometerCountDown(R.id.widget_countdown, true)
                    setChronometer(R.id.widget_countdown, elapsedNow + remainingMs, null, true)
                }

                state.items.zip(SLOT_VIEW_IDS).forEach { (item, ids) ->
                    val (containerId, labelId, timeId) = ids
                    setTextViewText(labelId, item.label)
                    setTextViewText(timeId, item.compactTime)
                    if (item.isNext) {
                        setInt(containerId, "setBackgroundResource", activeSlotBg)
                        setTextColor(labelId, accentColor)
                        setTextColor(timeId, accentColor)
                    } else {
                        setInt(containerId, "setBackgroundResource", 0)
                        setTextColor(labelId, textSecondary)
                        setTextColor(timeId, textPrimary)
                    }
                }
            }

            appWidgetIds.forEach { appWidgetId ->
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }

            scheduleRefresh(context, state.nextRefreshAt)
        }

        private fun scheduleRefresh(context: Context, triggerAt: Instant) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pi = refreshPendingIntent(context)
            val triggerMs = triggerAt.toEpochMilli()
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        }

        private fun cancelScheduledRefresh(context: Context) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.cancel(refreshPendingIntent(context))
        }

        private fun refreshPendingIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_REFRESH,
                Intent(context, PrayerTimesWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_WIDGET
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
