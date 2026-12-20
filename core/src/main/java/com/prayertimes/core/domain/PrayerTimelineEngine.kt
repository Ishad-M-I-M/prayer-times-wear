package com.prayertimes.core.domain

import com.prayertimes.core.model.AppSettings
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.PrayerReminderRule
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TimelinePhase {
    NORMAL,
    REMINDER_ACTIVE,
    PRAYER_NOW
}

enum class AlarmKind {
    PRE_REMINDER,
    AT_PRAYER_TIME
}

data class PrayerSnapshot(
    val now: Instant,
    val previousPrayer: PrayerName,
    val previousInstant: Instant,
    val nextPrayer: PrayerName,
    val nextLabel: String,
    val nextInstant: Instant,
    val nextPrayerDate: LocalDate,
    val nextRule: PrayerReminderRule,
    val timeUntilNext: Duration,
    val progressElapsed: Float,
    val reminderProgressRemaining: Float,
    val reminderMarkerFraction: Float?,
    val phase: TimelinePhase,
    val rolledToTomorrow: Boolean,
    val nextReminderPrayerLabel: String?,
    val nextReminderInstant: Instant?,
    val token: String
)

data class TimelineSegment(
    val start: Instant,
    val end: Instant,
    val previousPrayer: PrayerName,
    val targetPrayer: PrayerName,
    val targetLabel: String,
    val targetInstant: Instant,
    val targetDate: LocalDate,
    val phase: TimelinePhase,
    val intervalStart: Instant,
    val reminderOffsetMinutes: Int,
    val token: String
)

data class ScheduledPrayerAlarm(
    val triggerAt: Instant,
    val prayer: PrayerName,
    val prayerLabel: String,
    val prayerInstant: Instant,
    val prayerDate: LocalDate,
    val kind: AlarmKind,
    val minutesBefore: Int,
    val token: String
)

object PrayerTimelineEngine {
    private val orderedPrayers = PrayerName.entries

    fun prayerToken(date: LocalDate, prayer: PrayerName): String = "${date}_${prayer.name}"

    fun computeSnapshot(
        now: Instant,
        today: PrayerDay,
        tomorrow: PrayerDay,
        zoneId: ZoneId,
        settings: AppSettings,
        dismissedToken: String? = null
    ): PrayerSnapshot {
        val yesterday = today.copy(dateIso = today.localDate().minusDays(1).toString())
        val todayDate = today.localDate()
        val tomorrowDate = tomorrow.localDate()

        val events = buildList {
            add(Triple(yesterday.localDate(), PrayerName.ISHA, yesterday.instantFor(PrayerName.ISHA, zoneId)))
            orderedPrayers.forEach { p -> add(Triple(todayDate, p, today.instantFor(p, zoneId))) }
            orderedPrayers.forEach { p -> add(Triple(tomorrowDate, p, tomorrow.instantFor(p, zoneId))) }
        }

        // Exact "now" window covers [prayerInstant, prayerInstant + 60s)
        val nowEvent = events.firstOrNull { (_, _, inst) ->
            !now.isBefore(inst) && now.isBefore(inst.plusSeconds(60))
        }

        val targetIdx = if (nowEvent != null) {
            events.indexOf(nowEvent)
        } else {
            events.indexOfFirst { it.third.isAfter(now) }.coerceAtLeast(1)
        }

        val (targetDate, targetPrayer, targetInstant) = events[targetIdx]
        val (_, prevPrayer, prevInstant) = events[(targetIdx - 1).coerceAtLeast(0)]
        val rolledToTomorrow = targetDate.isAfter(todayDate)
        val targetLabel = targetPrayer.labelForDate(targetDate, settings.fridayJumahMode)
        val targetRule = settings.effectiveRule(targetPrayer, targetDate)
        val token = prayerToken(targetDate, targetPrayer)

        val remaining = Duration.between(now, targetInstant).let { if (it.isNegative) Duration.ZERO else it }
        val totalWindowSeconds = Duration.between(prevInstant, targetInstant).seconds.coerceAtLeast(1)
        val elapsedSeconds = Duration.between(prevInstant, now).seconds.coerceIn(0, totalWindowSeconds)
        val progressElapsed = (elapsedSeconds.toFloat() / totalWindowSeconds.toFloat()).coerceIn(0f, 1f)

        val reminderDuration = Duration.ofMinutes(targetRule.preReminderMinutes.toLong())
        val reminderStart = targetInstant.minus(reminderDuration)
        val isDismissed = dismissedToken == token

        val phase = when {
            nowEvent != null -> TimelinePhase.PRAYER_NOW
            targetRule.enabled &&
                targetRule.preReminderMinutes > 0 &&
                settings.showCountdownOnWatchFace &&
                !isDismissed &&
                !now.isBefore(reminderStart) &&
                now.isBefore(targetInstant) -> TimelinePhase.REMINDER_ACTIVE
            else -> TimelinePhase.NORMAL
        }

        val reminderProgressRemaining = if (phase == TimelinePhase.REMINDER_ACTIVE && reminderDuration.seconds > 0) {
            (remaining.seconds.toFloat() / reminderDuration.seconds.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val reminderMarkerFraction = if (targetRule.enabled && targetRule.preReminderMinutes > 0) {
            val offsetSec = reminderDuration.seconds.toFloat()
            (1f - offsetSec / totalWindowSeconds.toFloat()).coerceIn(0f, 0.98f)
        } else {
            null
        }

        // Next upcoming pre-reminder instant
        var nextRemLabel: String? = null
        var nextRemInstant: Instant? = null
        for (i in targetIdx until events.size) {
            val (d, p, inst) = events[i]
            val r = settings.effectiveRule(p, d)
            if (r.enabled && r.preReminderMinutes > 0) {
                val trig = inst.minus(Duration.ofMinutes(r.preReminderMinutes.toLong()))
                if (!trig.isBefore(now) || (phase == TimelinePhase.REMINDER_ACTIVE && i == targetIdx)) {
                    nextRemLabel = p.labelForDate(d, settings.fridayJumahMode)
                    nextRemInstant = if (phase == TimelinePhase.REMINDER_ACTIVE && i == targetIdx) inst else trig
                    break
                }
            }
        }

        return PrayerSnapshot(
            now = now,
            previousPrayer = prevPrayer,
            previousInstant = prevInstant,
            nextPrayer = targetPrayer,
            nextLabel = targetLabel,
            nextInstant = targetInstant,
            nextPrayerDate = targetDate,
            nextRule = targetRule,
            timeUntilNext = remaining,
            progressElapsed = progressElapsed,
            reminderProgressRemaining = reminderProgressRemaining,
            reminderMarkerFraction = reminderMarkerFraction,
            phase = phase,
            rolledToTomorrow = rolledToTomorrow,
            nextReminderPrayerLabel = nextRemLabel,
            nextReminderInstant = nextRemInstant,
            token = token
        )
    }

    /**
     * Builds zero-wakeup complication timeline segments covering [today 00:00 .. tomorrow Fajr + 60s].
     */
    fun buildTimelineSegments(
        today: PrayerDay,
        tomorrow: PrayerDay,
        zoneId: ZoneId,
        settings: AppSettings,
        dismissedToken: String? = null
    ): List<TimelineSegment> {
        val yesterday = today.copy(dateIso = today.localDate().minusDays(1).toString())
        val todayDate = today.localDate()
        val tomorrowDate = tomorrow.localDate()

        val events = buildList {
            add(Triple(yesterday.localDate(), PrayerName.ISHA, yesterday.instantFor(PrayerName.ISHA, zoneId)))
            orderedPrayers.forEach { p -> add(Triple(todayDate, p, today.instantFor(p, zoneId))) }
            add(Triple(tomorrowDate, PrayerName.FAJR, tomorrow.instantFor(PrayerName.FAJR, zoneId)))
        }

        val segments = mutableListOf<TimelineSegment>()
        for (i in 1 until events.size) {
            val (_, prevPrayer, prevInstant) = events[i - 1]
            val (targetDate, targetPrayer, targetInstant) = events[i]
            val intervalStart = if (i == 1) prevInstant else prevInstant.plusSeconds(60)
            if (!targetInstant.isAfter(intervalStart)) continue

            val label = targetPrayer.labelForDate(targetDate, settings.fridayJumahMode)
            val rule = settings.effectiveRule(targetPrayer, targetDate)
            val token = prayerToken(targetDate, targetPrayer)
            val showRem = rule.enabled &&
                rule.preReminderMinutes > 0 &&
                settings.showCountdownOnWatchFace &&
                dismissedToken != token

            if (showRem) {
                val remStart = targetInstant.minus(Duration.ofMinutes(rule.preReminderMinutes.toLong()))
                if (remStart.isAfter(intervalStart)) {
                    segments.add(
                        TimelineSegment(
                            start = intervalStart,
                            end = remStart,
                            previousPrayer = prevPrayer,
                            targetPrayer = targetPrayer,
                            targetLabel = label,
                            targetInstant = targetInstant,
                            targetDate = targetDate,
                            phase = TimelinePhase.NORMAL,
                            intervalStart = intervalStart,
                            reminderOffsetMinutes = rule.preReminderMinutes,
                            token = token
                        )
                    )
                    segments.add(
                        TimelineSegment(
                            start = remStart,
                            end = targetInstant,
                            previousPrayer = prevPrayer,
                            targetPrayer = targetPrayer,
                            targetLabel = label,
                            targetInstant = targetInstant,
                            targetDate = targetDate,
                            phase = TimelinePhase.REMINDER_ACTIVE,
                            intervalStart = remStart,
                            reminderOffsetMinutes = rule.preReminderMinutes,
                            token = token
                        )
                    )
                } else {
                    segments.add(
                        TimelineSegment(
                            start = intervalStart,
                            end = targetInstant,
                            previousPrayer = prevPrayer,
                            targetPrayer = targetPrayer,
                            targetLabel = label,
                            targetInstant = targetInstant,
                            targetDate = targetDate,
                            phase = TimelinePhase.REMINDER_ACTIVE,
                            intervalStart = intervalStart,
                            reminderOffsetMinutes = rule.preReminderMinutes,
                            token = token
                        )
                    )
                }
            } else {
                segments.add(
                    TimelineSegment(
                        start = intervalStart,
                        end = targetInstant,
                        previousPrayer = prevPrayer,
                        targetPrayer = targetPrayer,
                        targetLabel = label,
                        targetInstant = targetInstant,
                        targetDate = targetDate,
                        phase = TimelinePhase.NORMAL,
                        intervalStart = intervalStart,
                        reminderOffsetMinutes = 0,
                        token = token
                    )
                )
            }

            // 60-second "Prayer Now" segment
            segments.add(
                TimelineSegment(
                    start = targetInstant,
                    end = targetInstant.plusSeconds(60),
                    previousPrayer = prevPrayer,
                    targetPrayer = targetPrayer,
                    targetLabel = label,
                    targetInstant = targetInstant,
                    targetDate = targetDate,
                    phase = TimelinePhase.PRAYER_NOW,
                    intervalStart = targetInstant,
                    reminderOffsetMinutes = 0,
                    token = token
                )
            )
        }
        return segments
    }

    fun computeUpcomingAlarms(
        now: Instant,
        today: PrayerDay,
        tomorrow: PrayerDay,
        zoneId: ZoneId,
        settings: AppSettings
    ): List<ScheduledPrayerAlarm> {
        val alarms = mutableListOf<ScheduledPrayerAlarm>()
        for (day in listOf(today, tomorrow)) {
            val date = day.localDate()
            for (prayer in orderedPrayers) {
                val rule = settings.effectiveRule(prayer, date)
                if (!rule.enabled) continue
                val prayerInstant = day.instantFor(prayer, zoneId)
                val label = prayer.labelForDate(date, settings.fridayJumahMode)
                val token = prayerToken(date, prayer)

                if (rule.preReminderMinutes > 0) {
                    val trigger = prayerInstant.minus(Duration.ofMinutes(rule.preReminderMinutes.toLong()))
                    if (trigger.isAfter(now)) {
                        alarms.add(
                            ScheduledPrayerAlarm(
                                triggerAt = trigger,
                                prayer = prayer,
                                prayerLabel = label,
                                prayerInstant = prayerInstant,
                                prayerDate = date,
                                kind = AlarmKind.PRE_REMINDER,
                                minutesBefore = rule.preReminderMinutes,
                                token = token
                            )
                        )
                    }
                }

                if (rule.alertAtPrayerTime && prayerInstant.isAfter(now)) {
                    alarms.add(
                        ScheduledPrayerAlarm(
                            triggerAt = prayerInstant,
                            prayer = prayer,
                            prayerLabel = label,
                            prayerInstant = prayerInstant,
                            prayerDate = date,
                            kind = AlarmKind.AT_PRAYER_TIME,
                            minutesBefore = 0,
                            token = token
                        )
                    )
                }
            }
        }
        return alarms.sortedBy { it.triggerAt }
    }
}
