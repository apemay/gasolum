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

class SloveniaPriceParserTest {
    @Test
    fun `parses station prices and next page`() {
        val payload = """
            {"count":25,"next":"https://goriva.si/api/v1/search/?page=2","results":[{
              "pk":2046,"name":"PETROL LJUBLJANA","address":"TRŽAŠKA 130",
              "lat":46.12909,"lng":14.99704,"zip_code":"1000",
              "open_hours":"00:00-23:59",
              "prices":{"95":1.532,"dizel":1.678,"100":1.844,"hvo":1.7,"cng":null}
            }]}
        """.trimIndent().toByteArray()
        var progress = 0
        val page = SloveniaPriceParser.parsePage(payload, Instant.parse("2026-12-16T10:00:00Z")) { processed, _ ->
            progress = processed
        }
        assertEquals("https://goriva.si/api/v1/search/?page=2", page.next)
        val station = page.stations.single()
        assertEquals(Country.SI, station.id.country)
        assertEquals("Petrol", station.brand)
        assertEquals(FuelType.GASOLINE_100, station.prices.first { it.price.value == 1844 }.fuel)
        assertEquals(FuelType.DIESEL_RENEWABLE, station.prices.first { it.price.value == 1700 }.fuel)
        assertEquals(1532, station.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
    }
}
