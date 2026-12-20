/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class ItalyPriceParserTest {
    private val prices = """
        Estrazione del 2026-12-15
        idImpianto|descCarburante|prezzo|isSelf|dtComu
        123|Benzina|2.249|0|15/12/2026 08:00:00
        123|Benzina|1.899|1|15/12/2026 08:00:01
        123|Gasolio|1.799|1|15/12/2026 08:00:00
        123|HVO|1.999|1|15/12/2026 08:00:00
    """.trimIndent().toByteArray()

    private val stations = """
        Estrazione del 2026-12-15
        idImpianto|Gestore|Bandiera|Tipo Impianto|Nome Impianto|Indirizzo|Comune|Provincia|Latitudine|Longitudine
        123|Test S.R.L.|TestBrand|Stradale|Test Station|Via Roma 1|Roma|RM|41.9028|12.4964
    """.trimIndent().toByteArray()

    @Test
    fun `joins registry and prices and keeps the cheapest self-service price`() {
        val parsed = ItalyPriceParser.parse(prices, stations, Instant.parse("2026-12-15T10:00:00Z"))
        assertEquals(1, parsed.stations.size)
        val station = parsed.stations.single()
        assertEquals(Country.IT, station.id.country)
        assertEquals("TestBrand", station.brand)
        assertEquals(FuelType.GASOLINE_95_E5, station.prices.first { it.fuel == FuelType.GASOLINE_95_E5 }.fuel)
        assertEquals(1899, station.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertNotNull(station.priceOf(FuelType.DIESEL_RENEWABLE))
        assertEquals(Country.IT, station.id.country)
    }
}
