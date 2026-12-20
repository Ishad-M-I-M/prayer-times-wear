package com.prayertimes.core

import com.prayertimes.core.data.acju.SriLankaZoneResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SriLankaZoneResolverTest {
    @Test
    fun detectsSriLankaBounds() {
        assertTrue(SriLankaZoneResolver.isInSriLanka(6.9271, 79.8612)) // Colombo
        assertTrue(SriLankaZoneResolver.isInSriLanka(9.6615, 80.0255)) // Jaffna
        assertFalse(SriLankaZoneResolver.isInSriLanka(51.5072, -0.1276)) // London
    }

    @Test
    fun resolvesZoneByCoordinatesAndAcjuExceptions() {
        assertEquals("01", SriLankaZoneResolver.resolveZone(6.9271, 79.8612).id)
        assertEquals("07", SriLankaZoneResolver.resolveZone(7.2906, 80.6337).id)
        assertEquals("08", SriLankaZoneResolver.resolveZone(7.7170, 81.7000).id)
        assertEquals("12", SriLankaZoneResolver.resolveZone(6.0329, 80.2168).id)
        // Special ACJU locality rules
        assertEquals("02", SriLankaZoneResolver.resolveZone(9.2, 80.8, "Nallur").id)
        assertEquals("10", SriLankaZoneResolver.resolveZone(7.6, 81.1, "Dehiaththakandiya").id)
        assertEquals("10", SriLankaZoneResolver.resolveZone(7.5, 81.2, "Padiyatalawa").id)
    }
}
