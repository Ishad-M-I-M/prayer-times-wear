package com.prayertimes.core

import com.prayertimes.core.domain.AlarmKind
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.model.AppSettings
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.PrayerName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PrayerTimelineEngineTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = PrayerDay("2026-12-20", 300, 382, 735, 937, 1087, 1161) // Sunday
    private val tomorrow = PrayerDay("2026-12-21", 301, 383, 736, 938, 1088, 1162)
    private val settings = AppSettings()

    private fun at(date: LocalDate, hour: Int, minute: Int) =
        ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute, 0, 0, zone).toInstant()

    @Test
    fun transitionsNormalToReminderToPrayerNowToTomorrowFajr() {
        val d = LocalDate.of(2026, 12, 20)

        val normal = PrayerTimelineEngine.computeSnapshot(at(d, 14, 13), today, tomorrow, zone, settings)
        assertEquals(PrayerName.ASR, normal.nextPrayer)
        assertEquals(TimelinePhase.NORMAL, normal.phase)
        assertEquals(84, normal.timeUntilNext.toMinutes().toInt())

        val reminder = PrayerTimelineEngine.computeSnapshot(at(d, 15, 25), today, tomorrow, zone, settings)
        assertEquals(PrayerName.ASR, reminder.nextPrayer)
        assertEquals(TimelinePhase.REMINDER_ACTIVE, reminder.phase)
        assertEquals(12, reminder.timeUntilNext.toMinutes().toInt())
        assertTrue(reminder.reminderProgressRemaining in 0.75f..0.85f)

        val dismissed = PrayerTimelineEngine.computeSnapshot(
            at(d, 15, 25), today, tomorrow, zone, settings, dismissedToken = reminder.token
        )
        assertEquals(TimelinePhase.NORMAL, dismissed.phase)

        val now = PrayerTimelineEngine.computeSnapshot(at(d, 15, 37), today, tomorrow, zone, settings)
        assertEquals(TimelinePhase.PRAYER_NOW, now.phase)
        assertEquals(PrayerName.ASR, now.nextPrayer)

        val afterIsha = PrayerTimelineEngine.computeSnapshot(at(d, 22, 15), today, tomorrow, zone, settings)
        assertEquals(PrayerName.FAJR, afterIsha.nextPrayer)
        assertTrue(afterIsha.rolledToTomorrow)
        assertEquals(TimelinePhase.NORMAL, afterIsha.phase)
    }

    @Test
    fun fridayUsesJumahLabelAndExtendedPreReminder() {
        val fri = LocalDate.of(2026, 12, 18) // Friday
        val friDay = today.copy(dateIso = fri.toString())
        val satDay = tomorrow.copy(dateIso = fri.plusDays(1).toString())

        val snap = PrayerTimelineEngine.computeSnapshot(at(fri, 11, 50), friDay, satDay, zone, settings)
        assertEquals("Jumu'ah", snap.nextLabel)
        assertEquals(TimelinePhase.REMINDER_ACTIVE, snap.phase) // 25m before <= 30m Jumu'ah rule
        assertEquals(30, snap.nextRule.preReminderMinutes)

        val alarms = PrayerTimelineEngine.computeUpcomingAlarms(at(fri, 11, 0), friDay, satDay, zone, settings)
        val first = alarms.first()
        assertEquals(AlarmKind.PRE_REMINDER, first.kind)
        assertEquals("Jumu'ah", first.prayerLabel)
        assertEquals(30, first.minutesBefore)
    }
}
