package com.prayertimes.wear.complications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingTimelineComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.TimelineEntry
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.domain.TimelineSegment
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.wear.R
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.ui.MainActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Provides zero-wakeup live countdowns via ComplicationDataTimeline +
 * TimeDifferenceComplicationText so Wear OS ticks the countdown natively.
 */
class NextPrayerComplicationService : SuspendingTimelineComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val target = Instant.now().plusSeconds(12 * 60)
        return buildData(
            context = this,
            type = type,
            title = "ASR · 3:37 PM",
            countdownText = countdownText(target, isReminder = true),
            tapIntent = null
        )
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
        val tapIntent = openAppPendingIntent(this)

        val defaultSnapshot = PrayerTimelineEngine.computeSnapshot(
            now = now,
            today = today,
            tomorrow = tomorrow,
            zoneId = zoneId,
            settings = settings,
            dismissedToken = dismissedToken
        )
        val defaultData = buildSegmentData(
            context = this,
            type = request.complicationType,
            label = defaultSnapshot.nextLabel,
            targetInstant = defaultSnapshot.nextInstant,
            zoneId = zoneId,
            use24h = settings.use24HourFormat,
            phase = defaultSnapshot.phase,
            tapIntent = tapIntent
        ) ?: return ComplicationDataTimeline(
            defaultComplicationData = buildData(
                this,
                request.complicationType,
                "Prayer",
                PlainComplicationText.Builder("--").build(),
                tapIntent
            )!!,
            timelineEntries = emptyList()
        )

        val segments = PrayerTimelineEngine.buildTimelineSegments(today, tomorrow, zoneId, settings, dismissedToken)
            .filter { it.end.isAfter(now) }

        val entries = segments.mapNotNull { seg ->
            val data = buildSegmentData(
                context = this,
                type = request.complicationType,
                label = seg.targetLabel,
                targetInstant = seg.targetInstant,
                zoneId = zoneId,
                use24h = settings.use24HourFormat,
                phase = seg.phase,
                tapIntent = tapIntent
            ) ?: return@mapNotNull null
            TimelineEntry(
                validity = TimeInterval(seg.start, seg.end),
                complicationData = data
            )
        }

        return ComplicationDataTimeline(
            defaultComplicationData = defaultData,
            timelineEntries = entries
        )
    }

    private fun buildSegmentData(
        context: Context,
        type: ComplicationType,
        label: String,
        targetInstant: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        phase: TimelinePhase,
        tapIntent: PendingIntent
    ): ComplicationData? {
        val zdt = ZonedDateTime.ofInstant(targetInstant, zoneId)
        val timeStr = TimeFormatUtils.formatMinutes(zdt.hour * 60 + zdt.minute, use24h)
        val title = when (phase) {
            TimelinePhase.PRAYER_NOW -> "${label.uppercase()} TIME"
            TimelinePhase.REMINDER_ACTIVE -> "⏰ ${label.uppercase()} · $timeStr"
            TimelinePhase.NORMAL -> "${label.uppercase()} · $timeStr"
        }
        val text = when (phase) {
            TimelinePhase.PRAYER_NOW -> PlainComplicationText.Builder("Now").build()
            TimelinePhase.REMINDER_ACTIVE -> countdownText(targetInstant, isReminder = true)
            TimelinePhase.NORMAL -> countdownText(targetInstant, isReminder = false)
        }
        return buildData(context, type, title, text, tapIntent)
    }

    private fun buildData(
        context: Context,
        type: ComplicationType,
        title: String,
        countdownText: androidx.wear.watchface.complications.data.ComplicationText,
        tapIntent: PendingIntent?
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder("Next prayer countdown").build()
        val icon = MonochromaticImage.Builder(Icon.createWithResource(context, R.drawable.ic_prayer)).build()
        return when (type) {
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(countdownText, desc)
                .setTitle(PlainComplicationText.Builder(title).build())
                .setMonochromaticImage(icon)
                .setTapAction(tapIntent)
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(countdownText, desc)
                .setTitle(PlainComplicationText.Builder(title.take(10)).build())
                .setMonochromaticImage(icon)
                .setTapAction(tapIntent)
                .build()
            else -> null
        }
    }

    private fun countdownText(targetInstant: Instant, isReminder: Boolean) =
        TimeDifferenceComplicationText.Builder(
            style = if (isReminder) TimeDifferenceStyle.SHORT_SINGLE_UNIT else TimeDifferenceStyle.SHORT_DUAL_UNIT,
            countDownTimeReference = CountDownTimeReference(targetInstant)
        )
            .setDisplayAsNow(true)
            .build()

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
