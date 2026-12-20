package com.prayertimes.wear.complications

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ColorRamp
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.wear.R
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.ui.MainActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Dedicated reminder countdown complication usable on Prayer Arc AND any 3rd-party Wear OS watch face.
 */
class ReminderCountdownComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder("3:22").build(),
                contentDescription = PlainComplicationText.Builder("Next prayer reminder").build()
            )
                .setTitle(PlainComplicationText.Builder("Alert").build())
                .setMonochromaticImage(MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_alarm)).build())
                .build()
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = 12f,
                min = 0f,
                max = 15f,
                contentDescription = PlainComplicationText.Builder("Reminder countdown").build()
            )
                .setTitle(PlainComplicationText.Builder("ASR").build())
                .setText(PlainComplicationText.Builder("12m").build())
                .build()
            else -> null
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val app = application as WearApp
        val settings = app.settingsStore.getSettings()
        val zoneId = app.prayerRepository.resolveZoneId(settings)
        val dismissedToken = app.settingsStore.getDismissedPrayerToken()
        val now = Instant.now()
        val todayDate = LocalDate.now(zoneId)
        val today = app.prayerRepository.resolveDayOfflineFirst(todayDate, settings)
        val tomorrow = app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings)
        val snap = PrayerTimelineEngine.computeSnapshot(now, today, tomorrow, zoneId, settings, dismissedToken)

        val tapIntent = PendingIntent.getActivity(
            this,
            103,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val icon = MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_alarm)).build()
        val desc = PlainComplicationText.Builder("Prayer reminder").build()

        return when (request.complicationType) {
            ComplicationType.SHORT_TEXT -> {
                if (snap.phase == TimelinePhase.REMINDER_ACTIVE) {
                    val countdown = TimeDifferenceComplicationText.Builder(
                        style = TimeDifferenceStyle.SHORT_SINGLE_UNIT,
                        countDownTimeReference = CountDownTimeReference(snap.nextInstant)
                    ).setDisplayAsNow(true).build()
                    ShortTextComplicationData.Builder(countdown, desc)
                        .setTitle(PlainComplicationText.Builder(snap.nextPrayer.shortName).build())
                        .setMonochromaticImage(icon)
                        .setTapAction(tapIntent)
                        .build()
                } else {
                    val remInst = snap.nextReminderInstant
                    val valueText = if (remInst != null) {
                        val zdt = ZonedDateTime.ofInstant(remInst, zoneId)
                        TimeFormatUtils.formatMinutes(zdt.hour * 60 + zdt.minute, settings.use24HourFormat)
                            .removeSuffix(" AM").removeSuffix(" PM")
                    } else {
                        "Off"
                    }
                    ShortTextComplicationData.Builder(PlainComplicationText.Builder(valueText).build(), desc)
                        .setTitle(PlainComplicationText.Builder("Alert").build())
                        .setMonochromaticImage(icon)
                        .setTapAction(tapIntent)
                        .build()
                }
            }
            ComplicationType.RANGED_VALUE -> {
                val maxMins = snap.nextRule.preReminderMinutes.coerceAtLeast(1).toFloat()
                val valMins = if (snap.phase == TimelinePhase.REMINDER_ACTIVE) {
                    snap.timeUntilNext.toMinutes().toFloat().coerceIn(0f, maxMins)
                } else {
                    0f
                }
                RangedValueComplicationData.Builder(valMins, 0f, maxMins, desc)
                    .setTitle(PlainComplicationText.Builder(snap.nextPrayer.shortName).build())
                    .setText(PlainComplicationText.Builder(if (snap.phase == TimelinePhase.REMINDER_ACTIVE) "${valMins.toInt()}m" else "Off").build())
                    .setColorRamp(ColorRamp(intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#FBBF24")), true))
                    .setTapAction(tapIntent)
                    .build()
            }
            else -> null
        }
    }
}
