/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.PriceUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class PortugalPriceParserTest {

    private fun payload() = requireNotNull(javaClass.getResourceAsStream("/fixtures/pt_postos.json")).readBytes()

    @Test
    fun `groups rows by station`() {
        val fetchedAt = Instant.parse("2026-12-12T15:30:00Z")
        val parsed = PortugalPriceParser.parse(payload(), fetchedAt)

        assertEquals(2, parsed.stations.size)
        val first = parsed.stations.first()
        assertEquals("69403", first.id.sourceId)
        assertEquals("Viseu", first.province)
        assertEquals(2, first.prices.size)
        assertEquals(PriceMillesimal(1599), first.priceOf(FuelType.GASOLINE_95_E5)?.price)
        assertEquals(PriceMillesimal(1459), first.priceOf(FuelType.DIESEL_A)?.price)
        assertEquals(PriceUnit.LITRE, first.priceOf(FuelType.DIESEL_A)?.unit)
    }

    @Test
    fun `reads the per-station official date`() {
        val parsed = PortugalPriceParser.parse(payload(), Instant.parse("2026-12-12T15:30:00Z"))
        assertEquals(Instant.parse("2026-12-12T09:05:00Z"), parsed.stations.first().priceOf(FuelType.DIESEL_A)?.officialUpdatedAt)
    }

    @Test
    fun `a response with status false does not crash`() {
        val parsed = PortugalPriceParser.parse("""{"status":false,"resultado":[]}""".toByteArray(), Instant.parse("2026-12-12T15:30:00Z"))
        assertEquals(0, parsed.stations.size)
    }
}
