package com.prayertimes.core

import com.prayertimes.core.data.acju.AcjuDatasetRepository
import com.prayertimes.core.model.AcjuElevationBand
import com.prayertimes.core.model.AsrMadhab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class AcjuDatasetTest {
    private fun loadRepo(): AcjuDatasetRepository {
        val candidates = listOf(
            File("src/main/assets/acju_srilanka.json"),
            File("core/src/main/assets/acju_srilanka.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not find acju_srilanka.json in ${candidates.map { it.absolutePath }}")
        return AcjuDatasetRepository { file.inputStream() }
    }

    @Test
    fun allThirteenZonesHave366MonotonicDays() {
        val ds = loadRepo().dataset()
        assertEquals(13, ds.zones.size)
        for (z in 1..13) {
            val zid = z.toString().padStart(2, '0')
            val days = ds.zones[zid] ?: error("Missing zone $zid")
            assertEquals("Zone $zid should have 366 days", 366, days.size)
            for ((dateKey, row) in days) {
                assertEquals("Zone $zid $dateKey should have 7 columns", 7, row.size)
                for (i in 0 until 6) {
                    assertTrue(
                        "Zone $zid $dateKey non-monotonic at col $i: $row",
                        row[i] < row[i + 1]
                    )
                }
            }
        }
    }

    @Test
    fun colomboJan1MatchesOfficialAcjuPdfAndSupportsMadhabAndElevation() {
        val repo = loadRepo()
        val jan1 = LocalDate.of(2026, 1, 1)

        val shafiGround = repo.getPrayerDay("01", jan1, AsrMadhab.SHAFI, AcjuElevationBand.GROUND)
        assertEquals(5 * 60 + 0, shafiGround.fajr)     // 5:00 AM
        assertEquals(6 * 60 + 22, shafiGround.sunrise) // 6:22 AM
        assertEquals(12 * 60 + 15, shafiGround.dhuhr)  // 12:15 PM
        assertEquals(15 * 60 + 37, shafiGround.asr)    // 3:37 PM
        assertEquals(18 * 60 + 7, shafiGround.maghrib) // 6:07 PM
        assertEquals(19 * 60 + 21, shafiGround.isha)   // 7:21 PM

        val hanafi = repo.getPrayerDay("01", jan1, AsrMadhab.HANAFI, AcjuElevationBand.GROUND)
        assertEquals(16 * 60 + 29, hanafi.asr)         // 4:29 PM

        val midRise = repo.getPrayerDay("01", jan1, AsrMadhab.SHAFI, AcjuElevationBand.MID_RISE)
        assertEquals(shafiGround.fajr - 2, midRise.fajr)
        assertEquals(shafiGround.sunrise - 2, midRise.sunrise)
        assertEquals(shafiGround.maghrib + 2, midRise.maghrib)
        assertEquals(shafiGround.isha + 2, midRise.isha)
    }

    @Test
    fun leapDayFeb29IsAvailableForAllZones() {
        val repo = loadRepo()
        val feb29 = LocalDate.of(2024, 2, 29)
        for (z in 1..13) {
            val day = repo.getPrayerDay(z.toString().padStart(2, '0'), feb29)
            assertTrue(day.fajr < day.maghrib)
        }
    }
}
