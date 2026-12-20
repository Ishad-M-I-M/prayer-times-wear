package com.prayertimes.core

import com.prayertimes.core.data.remote.CustomEndpointClient
import com.prayertimes.core.data.remote.FlexibleTimeParser
import com.prayertimes.core.model.CustomEndpointConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CustomEndpointParserTest {
    @Test
    fun parses12hAnd24hAndTimezoneSuffixedTimes() {
        assertEquals(300, FlexibleTimeParser.parseToMinutes("05:00"))
        assertEquals(300, FlexibleTimeParser.parseToMinutes("5:00 AM"))
        assertEquals(300, FlexibleTimeParser.parseToMinutes("05:00 (+0530)"))
        assertEquals(15 * 60 + 37, FlexibleTimeParser.parseToMinutes("3:37 PM"))
        assertEquals(0, FlexibleTimeParser.parseToMinutes("12:00 AM"))
        assertEquals(720, FlexibleTimeParser.parseToMinutes("12:00 PM"))
    }

    @Test
    fun extractsNestedJsonFieldsAndResolvesTemplate() {
        val client = CustomEndpointClient()
        val url = client.resolveUrl(
            "https://example.org/times?lat={lat}&lng={lng}&date={date}&z={zone}",
            LocalDate.of(2026, 12, 20), 6.9271, 79.8612, "01", 3
        )
        assertEquals("https://example.org/times?lat=6.9271&lng=79.8612&date=2026-12-20&z=01", url)

        val sampleJson = """
            {
              "data": {
                "timings": {
                  "Fajr": "05:05 (+0530)",
                  "Sunrise": "06:25",
                  "Dhuhr": "12:18 PM",
                  "Asr": "3:40 PM",
                  "Maghrib": "18:10",
                  "Isha": "19:25"
                }
              }
            }
        """.trimIndent()
        val parsed = client.parsePrayerDayFromJson(sampleJson, LocalDate.of(2026, 12, 20), CustomEndpointConfig())
        assertTrue(parsed.isSuccess)
        val day = parsed.getOrThrow()
        assertEquals(305, day.fajr)
        assertEquals(385, day.sunrise)
        assertEquals(738, day.dhuhr)
        assertEquals(940, day.asr)
        assertEquals(1090, day.maghrib)
        assertEquals(1165, day.isha)
    }
}
