package com.prayertimes.wear.complications

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import androidx.wear.watchface.complications.data.ColorRamp
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingTimelineComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.TimelineEntry
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.ui.MainActivity
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Drives the outer WFF progress ring using RANGED_VALUE.
 * Switches color ramp to amber when inside the active reminder countdown window!
 */
class NextPrayerProgressComplicationService : SuspendingTimelineComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        if (type != ComplicationType.RANGED_VALUE) return null
        return RangedValueComplicationData.Builder(
            value = 72f,
            min = 0f,
            max = 100f,
            contentDescription = PlainComplicationText.Builder("Prayer progress").build()
        )
            .setColorRamp(ColorRamp(intArrayOf(COLOR_EMERALD, COLOR_EMERALD_BRIGHT), interpolated = true))
            .build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationDataTimeline {
        val app = application as WearApp
        val settings = app.settingsStore.getSettings()
        val zoneId = app.prayerRepository.resolveZoneId(settings)
        val dismissedToken = app.settingsStore.getDismissedPrayerToken()
        val now = Instant.now()
        val todayDate = LocalDate.now(zoneId)
        val today = app.prayerRepository.resolveDayOfflineFirst(todayDate, settings)
        val tomorrow = app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings)
        val tapIntent = PendingIntent.getActivity(
            this,
            102,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snap = PrayerTimelineEngine.computeSnapshot(now, today, tomorrow, zoneId, settings, dismissedToken)
        val defaultPct = if (snap.phase == TimelinePhase.REMINDER_ACTIVE) {
            snap.reminderProgressRemaining * 100f
        } else {
            snap.progressElapsed * 100f
        }
        val defaultData = buildRanged(defaultPct, snap.phase, snap.nextLabel, tapIntent)

        // Emit timeline entries at 1-minute resolution for smooth ring updates inside active windows
        val entries = mutableListOf<TimelineEntry>()
        val segments = PrayerTimelineEngine.buildTimelineSegments(today, tomorrow, zoneId, settings, dismissedToken)
            .filter { it.end.isAfter(now) }

        for (seg in segments) {
            val stepSec = if (seg.phase == TimelinePhase.REMINDER_ACTIVE) 60L else 300L
            var cursor = if (seg.start.isBefore(now)) now else seg.start
            val segDuration = Duration.between(seg.intervalStart, seg.targetInstant).seconds.coerceAtLeast(1)

            while (cursor.isBefore(seg.end) && entries.size < 96) {
                val sliceEnd = cursor.plusSeconds(stepSec).let { if (it.isAfter(seg.end)) seg.end else it }
                val value = when (seg.phase) {
                    TimelinePhase.PRAYER_NOW -> 100f
                    TimelinePhase.REMINDER_ACTIVE -> {
                        val rem = Duration.between(cursor, seg.targetInstant).seconds.coerceIn(0, segDuration)
                        (rem.toFloat() / segDuration.toFloat()) * 100f
                    }
                    TimelinePhase.NORMAL -> {
                        val el = Duration.between(seg.intervalStart, cursor).seconds.coerceIn(0, segDuration)
                        (el.toFloat() / segDuration.toFloat()) * 100f
                    }
                }
                entries.add(
                    TimelineEntry(
                        validity = TimeInterval(cursor, sliceEnd),
                        complicationData = buildRanged(value, seg.phase, seg.targetLabel, tapIntent)
                    )
                )
                cursor = sliceEnd
            }
        }

        return ComplicationDataTimeline(
            defaultComplicationData = defaultData,
            timelineEntries = entries
        )
    }

    private fun buildRanged(
        percent: Float,
        phase: TimelinePhase,
        label: String,
        @Suppress("UNUSED_PARAMETER") tapIntent: PendingIntent
    ): RangedValueComplicationData {
        val builder = RangedValueComplicationData.Builder(
            value = percent.coerceIn(0f, 100f),
            min = 0f,
            max = 100f,
            contentDescription = PlainComplicationText.Builder("$label progress").build()
        )
            .setTitle(PlainComplicationText.Builder(label.take(8)).build())

        // Leave colorRamp unset in NORMAL mode so WFF uses the user's theme accent;
        // set an amber colorRamp during REMINDER_ACTIVE / PRAYER_NOW to highlight the ring.
        if (phase == TimelinePhase.REMINDER_ACTIVE || phase == TimelinePhase.PRAYER_NOW) {
            builder.setColorRamp(ColorRamp(intArrayOf(COLOR_AMBER, COLOR_AMBER_BRIGHT), interpolated = true))
        }
        return builder.build()
    }

    companion object {
        private val COLOR_EMERALD = Color.parseColor("#10B981")
        private val COLOR_EMERALD_BRIGHT = Color.parseColor("#34D399")
        private val COLOR_AMBER = Color.parseColor("#F59E0B")
        private val COLOR_AMBER_BRIGHT = Color.parseColor("#FBBF24")
    }
}
