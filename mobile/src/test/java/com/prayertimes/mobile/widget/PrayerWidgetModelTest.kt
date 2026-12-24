package com.prayertimes.mobile.widget

import com.prayertimes.core.model.AppSettings
import com.prayertimes.core.model.PrayerDay
import com.prayertimes.core.model.PrayerName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class PrayerWidgetModelTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = PrayerDay("2026-12-20", 300, 382, 735, 937, 1087, 1161) // Sun: 5:00a, 6:22a, 12:15p, 3:37p, 6:07p, 7:21p
    private val tomorrow = PrayerDay("2026-12-21", 301, 383, 736, 938, 1088, 1162)
    private val settings = AppSettings(locationName = "Colombo")

    private fun at(date: LocalDate, hour: Int, minute: Int) =
        ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute, 0, 0, zone).toInstant()

    @Test
    fun formatCompactTimeHandles12And24HourBoundaries() {
        assertEquals("12:00a", PrayerWidgetModel.formatCompactTime(0, use24h = false))
        assertEquals("4:54a", PrayerWidgetModel.formatCompactTime(294, use24h = false))
        assertEquals("12:00p", PrayerWidgetModel.formatCompactTime(720, use24h = false))
        assertEquals("3:31p", PrayerWidgetModel.formatCompactTime(931, use24h = false))
        assertEquals("11:59p", PrayerWidgetModel.formatCompactTime(1439, use24h = false))

        assertEquals("00:00", PrayerWidgetModel.formatCompactTime(0, use24h = true))
        assertEquals("04:54", PrayerWidgetModel.formatCompactTime(294, use24h = true))
        assertEquals("12:00", PrayerWidgetModel.formatCompactTime(720, use24h = true))
        assertEquals("15:31", PrayerWidgetModel.formatCompactTime(931, use24h = true))
        assertEquals("23:59", PrayerWidgetModel.formatCompactTime(1439, use24h = true))
    }

    @Test
    fun normalStateHighlightsNextFardAndSchedulesReminderRefresh() {
        val d = LocalDate.of(2026, 12, 20)
        val state = PrayerWidgetModel.buildState(at(d, 14, 13), today, tomorrow, zone, settings)

        assertEquals("NEXT PRAYER · Colombo", state.statusLine)
        assertEquals("Asr · 3:37 PM", state.nextPrayerLine)
        assertFalse(state.isAlert)
        assertFalse(state.isPrayerNow)
        assertEquals(5, state.items.size)
        assertEquals(listOf(PrayerName.ASR), state.items.filter { it.isNext }.map { it.prayer })
        assertEquals(at(d, 15, 22), state.nextRefreshAt)
    }

    @Test
    fun reminderActiveAndPrayerNowStatesSetAlertAndRefreshTimes() {
        val d = LocalDate.of(2026, 12, 20)

        val reminder = PrayerWidgetModel.buildState(at(d, 15, 25), today, tomorrow, zone, settings)
        assertEquals("REMINDER ACTIVE · Colombo", reminder.statusLine)
        assertTrue(reminder.isAlert)
        assertFalse(reminder.isPrayerNow)
        assertEquals(at(d, 15, 37), reminder.nextRefreshAt)

        val prayerNow = PrayerWidgetModel.buildState(at(d, 15, 37), today, tomorrow, zone, settings)
        assertEquals("PRAYER TIME NOW · Colombo", prayerNow.statusLine)
        assertTrue(prayerNow.isAlert)
        assertTrue(prayerNow.isPrayerNow)
        assertEquals(at(d, 15, 38), prayerNow.nextRefreshAt)
    }

    @Test
    fun sunriseWindowHighlightsNoFardSlot() {
        val d = LocalDate.of(2026, 12, 20)
        val state = PrayerWidgetModel.buildState(at(d, 5, 30), today, tomorrow, zone, settings)

        assertEquals("Sunrise · 6:22 AM", state.nextPrayerLine)
        assertTrue(state.items.none { it.isNext })
        assertEquals(at(d, 6, 22), state.nextRefreshAt)
    }

    @Test
    fun fridayUsesJumahLabelInStrip() {
        val fri = LocalDate.of(2026, 12, 18)
        val friDay = today.copy(dateIso = fri.toString())
        val satDay = tomorrow.copy(dateIso = fri.plusDays(1).toString())

        val state = PrayerWidgetModel.buildState(at(fri, 11, 50), friDay, satDay, zone, settings)
        val dhuhrSlot = state.items.first { it.prayer == PrayerName.DHUHR }
        assertEquals("Jumu'ah", dhuhrSlot.label)
        assertTrue(dhuhrSlot.isNext)
        assertTrue(state.isAlert)
        assertEquals("Jumu'ah · 12:15 PM", state.nextPrayerLine)
    }

    @Test
    fun afterIshaRollsToTomorrowAndRefreshesAtMidnight() {
        val d = LocalDate.of(2026, 12, 20)
        val tomorrowDate = d.plusDays(1)
        val state = PrayerWidgetModel.buildState(at(d, 22, 15), today, tomorrow, zone, settings)

        val expectedDate = "Tomorrow · ${
            tomorrowDate.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        }"
        assertEquals(expectedDate, state.dateLine)
        assertEquals("Fajr · 5:01 AM", state.nextPrayerLine)
        assertEquals("5:01a", state.items.first { it.prayer == PrayerName.FAJR }.compactTime)
        assertEquals(listOf(PrayerName.FAJR), state.items.filter { it.isNext }.map { it.prayer })
        assertEquals(tomorrowDate.atStartOfDay(zone).toInstant(), state.nextRefreshAt)
    }
}
