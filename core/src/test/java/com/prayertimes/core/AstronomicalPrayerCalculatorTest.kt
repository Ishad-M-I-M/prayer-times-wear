package com.prayertimes.core

import com.prayertimes.core.data.offline.AstronomicalPrayerCalculator
import com.prayertimes.core.model.AsrMadhab
import com.prayertimes.core.model.CalcMethod
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class AstronomicalPrayerCalculatorTest {
    @Test
    fun calculatesSensibleColomboAndLondonPrayerTimes() {
        val colombo = AstronomicalPrayerCalculator.calculateDay(
            date = LocalDate.of(2026, 1, 1),
            latitude = 6.9271,
            longitude = 79.8612,
            zoneId = ZoneId.of("Asia/Colombo"),
            method = CalcMethod.MWL,
            madhab = AsrMadhab.SHAFI
        )
        assertTrue(colombo.fajr < colombo.sunrise)
        assertTrue(colombo.sunrise < colombo.dhuhr)
        assertTrue(colombo.dhuhr < colombo.asr)
        assertTrue(colombo.asr < colombo.maghrib)
        assertTrue(colombo.maghrib < colombo.isha)
        // Roughly close to Colombo Jan 1 solar noon (~12:15 PM = 735m)
        assertTrue("Expected dhuhr near 735, got ${colombo.dhuhr}", abs(colombo.dhuhr - 735) <= 15)

        val london = AstronomicalPrayerCalculator.calculateDay(
            date = LocalDate.of(2026, 1, 1),
            latitude = 51.5072,
            longitude = -0.1276,
            zoneId = ZoneId.of("Europe/London"),
            method = CalcMethod.MWL,
            madhab = AsrMadhab.HANAFI
        )
        assertTrue(london.fajr < london.sunrise)
        assertTrue(london.sunrise < london.dhuhr)
        assertTrue(london.dhuhr < london.asr)
        assertTrue(london.asr < london.maghrib)
        assertTrue(london.maghrib < london.isha)
    }
}
