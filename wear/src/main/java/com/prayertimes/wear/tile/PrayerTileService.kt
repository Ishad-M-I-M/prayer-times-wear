package com.prayertimes.wear.tile

import android.content.Context
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.ui.MainActivity
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class PrayerTileService : TileService() {

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        return CallbackToFutureAdapter.getFuture { completer ->
            val app = application as WearApp
            app.appScope.launch {
                try {
                    val tile = buildTile(this@PrayerTileService, app)
                    completer.set(tile)
                } catch (t: Throwable) {
                    completer.setException(t)
                }
            }
            "PrayerTileService.onTileRequest"
        }
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> {
        return CallbackToFutureAdapter.getFuture { completer ->
            completer.set(
                ResourceBuilders.Resources.Builder()
                    .setVersion(RESOURCES_VERSION)
                    .build()
            )
            "PrayerTileService.onTileResourcesRequest"
        }
    }

    private suspend fun buildTile(context: Context, app: WearApp): TileBuilders.Tile {
        val settings = app.settingsStore.getSettings()
        val zoneId = app.prayerRepository.resolveZoneId(settings)
        val dismissed = app.settingsStore.getDismissedPrayerToken()
        val now = Instant.now()
        val todayDate = LocalDate.now(zoneId)
        val today = app.prayerRepository.resolveDayOfflineFirst(todayDate, settings)
        val tomorrow = app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings)
        val snap = PrayerTimelineEngine.computeSnapshot(now, today, tomorrow, zoneId, settings, dismissed)

        val accentColor = if (snap.phase == TimelinePhase.REMINDER_ACTIVE || snap.phase == TimelinePhase.PRAYER_NOW) {
            0xFFF59E0B.toInt()
        } else {
            0xFF10B981.toInt()
        }
        val openAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setClassName(MainActivity::class.java.name)
                    .setPackageName(context.packageName)
                    .build()
            )
            .build()

        val rootColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)

        // Header chip
        val countdownStr = TimeFormatUtils.formatDuration(snap.timeUntilNext)
        rootColumn.addContent(
            textElement(
                "${snap.nextLabel} · $countdownStr",
                sizeSp = 15f,
                color = accentColor,
                bold = true
            )
        )
        rootColumn.addContent(spacer(6f))

        // 3 rows x 2 columns compact prayer grid
        val pairs = listOf(
            PrayerName.FAJR to PrayerName.SUNRISE,
            PrayerName.DHUHR to PrayerName.ASR,
            PrayerName.MAGHRIB to PrayerName.ISHA
        )
        for ((left, right) in pairs) {
            val row = LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.expand())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            row.addContent(
                prayerCell(
                    label = left.labelForDate(todayDate, settings.fridayJumahMode).take(7),
                    time = TimeFormatUtils.formatMinutes(today.minutesFor(left), settings.use24HourFormat)
                        .removeSuffix(" AM").removeSuffix(" PM"),
                    isNext = snap.nextPrayer == left && !snap.rolledToTomorrow,
                    accentColor = accentColor
                )
            )
            row.addContent(horizontalSpacer(4f))
            row.addContent(
                prayerCell(
                    label = right.labelForDate(todayDate, settings.fridayJumahMode).take(7),
                    time = TimeFormatUtils.formatMinutes(today.minutesFor(right), settings.use24HourFormat)
                        .removeSuffix(" AM").removeSuffix(" PM"),
                    isNext = snap.nextPrayer == right && !snap.rolledToTomorrow,
                    accentColor = accentColor
                )
            )
            rootColumn.addContent(row.build())
            rootColumn.addContent(spacer(4f))
        }

        rootColumn.addContent(spacer(4f))
        rootColumn.addContent(
            CompactChip.Builder(
                context,
                "Open",
                ModifiersBuilders.Clickable.Builder()
                    .setId("open_app")
                    .setOnClick(openAction)
                    .build(),
                TileBuilders.Tile.Builder().build().let {
                    androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters.Builder().build()
                }
            )
                .setChipColors(ChipColors(ColorBuilders.argb(accentColor), ColorBuilders.argb(0xFF062018.toInt())))
                .build()
        )

        val rootBox = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(14f))
                            .setEnd(DimensionBuilders.dp(14f))
                            .setTop(DimensionBuilders.dp(18f))
                            .setBottom(DimensionBuilders.dp(10f))
                            .build()
                    )
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(0xFF000000.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(rootColumn.build())
            .build()

        val timeline = TimelineBuilders.Timeline.Builder()
            .addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(rootBox).build())
                    .build()
            )
            .build()

        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(60_000L * 5)
            .setTileTimeline(timeline)
            .build()
    }

    private fun prayerCell(label: String, time: String, isNext: Boolean, accentColor: Int): LayoutElementBuilders.LayoutElement {
        val bg = if (isNext) 0xFF1F332B.toInt() else 0xFF181A1B.toInt()
        val textColor = if (isNext) accentColor else 0xFFE5E7EB.toInt()
        return LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.weight(1f))
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(bg))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(10f)).build())
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setAll(DimensionBuilders.dp(6f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Row.Builder()
                    .setWidth(DimensionBuilders.expand())
                    .addContent(textElement(label, 11f, textColor, isNext))
                    .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.weight(1f)).build())
                    .addContent(textElement(time, 11f, 0xFFFFFFFF.toInt(), true))
                    .build()
            )
            .build()
    }

    private fun textElement(text: String, sizeSp: Float, color: Int, bold: Boolean): LayoutElementBuilders.Text {
        return LayoutElementBuilders.Text.Builder()
            .setText(text)
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder()
                    .setSize(DimensionBuilders.sp(sizeSp))
                    .setColor(ColorBuilders.argb(color))
                    .setWeight(
                        if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD
                        else LayoutElementBuilders.FONT_WEIGHT_NORMAL
                    )
                    .build()
            )
            .build()
    }

    private fun spacer(dp: Float) = LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(dp)).build()
    private fun horizontalSpacer(dp: Float) = LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(dp)).build()

    companion object {
        private const val RESOURCES_VERSION = "1"
    }
}
