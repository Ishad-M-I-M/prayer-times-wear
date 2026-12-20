package com.prayertimes.wear.complications

import android.content.ComponentName
import android.content.Context
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.prayertimes.wear.tile.PrayerTileService

object ComplicationUpdater {
    fun requestAll(context: Context) {
        val app = context.applicationContext
        listOf(
            NextPrayerComplicationService::class.java,
            NextPrayerProgressComplicationService::class.java,
            ReminderCountdownComplicationService::class.java
        ).forEach { clazz ->
            runCatching {
                ComplicationDataSourceUpdateRequester.create(app, ComponentName(app, clazz))
                    .requestUpdateAll()
            }
        }
        runCatching {
            TileService.getUpdater(app).requestUpdate(PrayerTileService::class.java)
        }
    }
}
