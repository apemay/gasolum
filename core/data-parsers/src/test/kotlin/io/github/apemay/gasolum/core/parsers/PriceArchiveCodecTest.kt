/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class PriceArchiveCodecTest {

    @Test
    fun `round trips a snapshot and converts stations`() {
        val snapshot = PriceArchiveSnapshot(
            country = "ES",
            generatedAt = "2026-12-20T10:00:00Z",
            source = "MITECO (Spain)",
            licence = "CC BY 4.0",
            stations = listOf(
                PriceArchiveStation(
                    id = "station-1",
                    brand = "TEST BRAND",
                    address = "Test Address 1",
                    city = "Test City",
                    latitude = 1.0,
                    longitude = 2.0,
                    prices = mapOf("gasoline_95_e5" to 1299, "nope" to 999),
                ),
            ),
        )

        val decoded = PriceArchiveCodec.decodeSnapshot(PriceArchiveCodec.encodeSnapshot(snapshot))
        val stations = PriceArchiveCodec.toStations(decoded)

        assertEquals("ES", decoded.country)
        assertEquals(1, stations.size)
        val station = stations.single()
        assertEquals(Country.ES, station.id.country)
        assertEquals("station-1", station.id.sourceId)
        assertEquals("TEST BRAND", station.brand)
        assertEquals(1299, station.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
    }

    @Test
    fun `round trips history and manifest`() {
        val history = PriceArchiveHistory(
            country = "FR",
            fuel = "diesel_a",
            generatedAt = "2026-12-20T10:00:00Z",
            days = listOf("2026-12-19", "2026-12-20"),
            stations = mapOf("123" to mapOf("2026-12-19" to 1450, "2026-12-20" to 1449)),
        )
        val decoded = PriceArchiveCodec.decodeHistory(PriceArchiveCodec.encodeHistory(history))
        assertNotNull(decoded)
        assertEquals(2, decoded.days.size)
        assertEquals(1450, decoded.stations.getValue("123").getValue("2026-12-19"))

        val manifest = PriceArchiveManifest(
            generatedAt = "2026-12-20T10:00:00Z",
            countries = mapOf(
                "FR" to PriceArchiveCountry(
                    source = "Roulez-Éco (France)",
                    licence = "Licence Ouverte 2.0",
                    latest = "countries/fr/latest.json.gz",
                    latestSha256 = "abc",
                    generatedAt = "2026-12-20T10:00:00Z",
                    stationCount = 10,
                    history = mapOf("diesel_a" to "countries/fr/history/diesel_a.json.gz"),
                ),
            ),
        )
        val roundTrip = PriceArchiveCodec.decodeManifest(PriceArchiveCodec.encodeManifest(manifest))
        assertEquals("fr", roundTrip.countries.getValue("FR").latest.substringBefore("/latest").substringAfterLast("/"))
    }
}
