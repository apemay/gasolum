/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class CroatiaPriceParserTest {
    @Test
    fun `swaps the swapped coordinates and maps fuel kinds`() {
        val payload = """
            {"postajas":[{"id":1425,"naziv":"SLANO","adresa":"Banići 40","mjesto":"Banići",
              "obveznik_id":5,"lat":"17.850944","long":"42.798694",
              "cjenici":[{"gorivo_id":829,"cijena":1.64},{"gorivo_id":780,"cijena":2.1}]}],
             "gorivos":[{"id":829,"vrsta_goriva_id":8},{"id":780,"vrsta_goriva_id":2}],
             "obvezniks":[{"id":5,"naziv":"Tifon d.o.o."}]}
        """.trimIndent().toByteArray()
        var progress = 0
        val parsed = CroatiaPriceParser.parse(payload, Instant.parse("2026-12-16T10:00:00Z")) { processed, _ ->
            progress = processed
        }
        val station = parsed.stations.single()
        assertEquals(Country.HR, station.id.country)
        assertEquals(42.798694, station.location.latitude)
        assertEquals(17.850944, station.location.longitude)
        assertEquals("Tifon", station.brand)
        assertEquals(FuelType.DIESEL_A, station.priceOf(FuelType.DIESEL_A)?.fuel)
        assertEquals(FuelType.GASOLINE_95_E5, station.priceOf(FuelType.GASOLINE_95_E5)?.fuel)
        assertEquals(1, progress)
    }
}
