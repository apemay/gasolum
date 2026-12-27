/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class SpainPriceParserTest {

    private fun payload() = requireNotNull(javaClass.getResourceAsStream("/fixtures/es_provincia.json")).readBytes()

    @Test
    fun `parses stations and their prices`() {
        val fetchedAt = Instant.parse("2026-12-12T15:30:00Z")
        val parsed = SpainPriceParser.parse(payload(), fetchedAt)

        assertEquals(2, parsed.stations.size)

        val first = parsed.stations.first()
        assertEquals(Country.ES, first.id.country)
        assertEquals("15493", first.id.sourceId)
        assertEquals("PLENERGY", first.brand)
        assertEquals("AJALVIR", first.city)
        assertEquals("MADRID", first.province)
        assertEquals(40.528778, first.location.latitude, 1e-6)
        assertEquals(-3.481639, first.location.longitude, 1e-6)
        assertTrue(first.is24h)
        assertEquals(PriceMillesimal(1599), first.priceOf(FuelType.DIESEL_A)?.price)
        assertEquals(PriceMillesimal(1369), first.priceOf(FuelType.GASOLINE_95_E5)?.price)
        assertNull(first.priceOf(FuelType.LPG))
    }

    @Test
    fun `parses LPG and AdBlue from the second station`() {
        val parsed = SpainPriceParser.parse(payload(), Instant.parse("2026-12-12T15:30:00Z"))
        val second = parsed.stations[1]
        assertEquals(PriceMillesimal(899), second.priceOf(FuelType.LPG)?.price)
        assertEquals(PriceMillesimal(899), second.priceOf(FuelType.ADBLUE)?.price)
        assertEquals(false, second.is24h)
    }

    @Test
    fun `Spain keeps the dump date separately from the download date`() {
        val fetchedAt = Instant.parse("2026-12-12T15:30:00Z")
        val parsed = SpainPriceParser.parse(payload(), fetchedAt)
        assertEquals(fetchedAt, parsed.freshness.fetchedAt)
        assertEquals(Instant.parse("2026-12-12T15:26:48Z"), parsed.freshness.officialUpdatedAt)
    }
}
