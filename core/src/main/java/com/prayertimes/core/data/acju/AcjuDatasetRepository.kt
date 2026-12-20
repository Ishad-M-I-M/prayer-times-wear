package com.prayertimes.core.data.acju

import android.content.Context
import com.prayertimes.core.model.AcjuElevationBand
import com.prayertimes.core.model.AsrMadhab
import com.prayertimes.core.model.PrayerDay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.time.LocalDate
import java.util.Locale

@Serializable
data class AcjuDataset(
    val version: Int,
    val sourceUrl: String,
    val generatedAt: String,
    /** zoneId ("01".."13") -> "MM-dd" -> [fajr, sunrise, dhuhr, asrShafi, asrHanafi, maghrib, isha] */
    val zones: Map<String, Map<String, List<Int>>>
)

class AcjuDatasetRepository(
    private val loader: () -> InputStream
) {
    constructor(context: Context) : this({
        context.applicationContext.assets.open(ASSET_NAME)
    })

    @Volatile
    private var cachedDataset: AcjuDataset? = null

    fun dataset(): AcjuDataset {
        cachedDataset?.let { return it }
        return synchronized(this) {
            cachedDataset ?: loader().use { stream ->
                val raw = stream.bufferedReader(Charsets.UTF_8).readText()
                json.decodeFromString<AcjuDataset>(raw)
            }.also { cachedDataset = it }
        }
    }

    fun getPrayerDay(
        zoneId: String,
        date: LocalDate,
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        elevationBand: AcjuElevationBand = AcjuElevationBand.GROUND
    ): PrayerDay {
        val normZone = zoneId.padStart(2, '0')
        val zoneMap = dataset().zones[normZone]
            ?: dataset().zones["01"]
            ?: error("ACJU dataset is missing zone $normZone and fallback zone 01")

        val key = String.format(Locale.US, "%02d-%02d", date.monthValue, date.dayOfMonth)
        val row = zoneMap[key]
            ?: (if (date.monthValue == 2 && date.dayOfMonth == 29) zoneMap["02-28"] else null)
            ?: error("ACJU dataset is missing date $key for zone $normZone")

        require(row.size == 7) { "Invalid ACJU row size ${row.size} for zone $normZone $key" }

        val asr = if (madhab == AsrMadhab.HANAFI) row[4] else row[3]
        return PrayerDay(
            dateIso = date.toString(),
            fajr = row[0],
            sunrise = row[1],
            dhuhr = row[2],
            asr = asr,
            maghrib = row[5],
            isha = row[6],
            sourceLabel = "ACJU Z$normZone"
        ).shifted(
            fajrShift = elevationBand.fajrSunriseShift,
            sunriseShift = elevationBand.fajrSunriseShift,
            maghribShift = elevationBand.maghribIshaShift,
            ishaShift = elevationBand.maghribIshaShift
        )
    }

    companion object {
        const val ASSET_NAME = "acju_srilanka.json"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
