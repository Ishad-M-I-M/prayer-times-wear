package com.prayertimes.mobile.widget

import com.prayertimes.core.domain.PrayerSnapshot
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.model.AppSettings
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.TimeFormatUtils
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WidgetPrayerItem(
    val prayer: PrayerName,
    val label: String,
    val compactTime: String,
    val isNext: Boolean
)

data class PrayerWidgetState(
    val statusLine: String,
    val nextPrayerLine: String,
    val dateLine: String,
    val isAlert: Boolean,
    val isPrayerNow: Boolean,
    val nextInstant: Instant,
    val items: List<WidgetPrayerItem>,
    val nextRefreshAt: Instant
)

object PrayerWidgetModel {
    val FARD_PRAYERS = listOf(
        PrayerName.FAJR,
        PrayerName.DHUHR,
        PrayerName.ASR,
        PrayerName.MAGHRIB,
        PrayerName.ISHA
    )

    fun buildState(
        now: Instant,
        today: PrayerDay,
        tomorrow: PrayerDay,
        zoneId: ZoneId,
        settings: AppSettings
    ): PrayerWidgetState {
        val snap = PrayerTimelineEngine.computeSnapshot(now, today, tomorrow, zoneId, settings)
        val displayDay = if (snap.rolledToTomorrow) tomorrow else today
        val displayDate = displayDay.localDate()

        val phaseLabel = when (snap.phase) {
            TimelinePhase.PRAYER_NOW -> "PRAYER TIME NOW"
            TimelinePhase.REMINDER_ACTIVE -> "REMINDER ACTIVE"
            TimelinePhase.NORMAL -> "NEXT PRAYER"
        }
        val statusLine = if (settings.locationName.isNotBlank()) {
            "$phaseLabel · ${settings.locationName}"
        } else {
            phaseLabel
        }
        val nextPrayerLine = "${snap.nextLabel} · ${
            TimeFormatUtils.formatMinutes(displayDay.minutesFor(snap.nextPrayer), settings.use24HourFormat)
        }"
        val formattedDate = displayDate.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        val dateLine = if (snap.rolledToTomorrow) "Tomorrow · $formattedDate" else formattedDate

        val items = FARD_PRAYERS.map { prayer ->
            WidgetPrayerItem(
                prayer = prayer,
                label = prayer.labelForDate(displayDate, settings.fridayJumahMode),
                compactTime = formatCompactTime(displayDay.minutesFor(prayer), settings.use24HourFormat),
                isNext = snap.nextPrayer == prayer
            )
        }

        return PrayerWidgetState(
            statusLine = statusLine,
            nextPrayerLine = nextPrayerLine,
            dateLine = dateLine,
            isAlert = snap.phase != TimelinePhase.NORMAL,
            isPrayerNow = snap.phase == TimelinePhase.PRAYER_NOW,
            nextInstant = snap.nextInstant,
            items = items,
            nextRefreshAt = computeNextRefreshInstant(now, snap, zoneId, settings)
        )
    }

    fun formatCompactTime(totalMinutes: Int, use24h: Boolean): String {
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        val h24 = wrapped / 60
        val m = wrapped % 60
        return if (use24h) {
            String.format(Locale.US, "%02d:%02d", h24, m)
        } else {
            val suffix = if (h24 >= 12) "p" else "a"
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            String.format(Locale.US, "%d:%02d%s", h12, m, suffix)
        }
    }

    fun computeNextRefreshInstant(
        now: Instant,
        snap: PrayerSnapshot,
        zoneId: ZoneId,
        settings: AppSettings
    ): Instant {
        val minRefresh = now.plusSeconds(5)
        if (snap.phase == TimelinePhase.PRAYER_NOW) {
            val endOfNow = snap.nextInstant.plusSeconds(60)
            return if (endOfNow.isAfter(minRefresh)) endOfNow else minRefresh
        }

        val candidates = buildList {
            add(snap.nextInstant)
            if (snap.phase == TimelinePhase.NORMAL &&
                snap.nextRule.enabled &&
                snap.nextRule.preReminderMinutes > 0 &&
                settings.showCountdownOnWatchFace
            ) {
                add(snap.nextInstant.minus(Duration.ofMinutes(snap.nextRule.preReminderMinutes.toLong())))
            }
            add(now.atZone(zoneId).toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant())
        }

        val earliest = candidates.filter { it.isAfter(now) }.minOrNull() ?: snap.nextInstant
        return if (earliest.isAfter(minRefresh)) earliest else minRefresh
    }
}
