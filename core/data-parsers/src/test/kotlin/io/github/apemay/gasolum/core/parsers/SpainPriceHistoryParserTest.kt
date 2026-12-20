/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.PriceMillesimal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SpainPriceHistoryParserTest {

    @Test
    fun `parses the product price and skips empty bars`() {
        val body = """
            {
              "ListaEESSPrecio": [
                { "IDEESS": "999999", "PrecioProducto": "1,299" },
                { "IDEESS": "15493", "PrecioProducto": "" },
                { "IDEESS": "22500", "PrecioProducto": "0,000" }
              ]
            }
        """.trimIndent()

        val prices = SpainPriceHistoryParser.parse(body)

        assertEquals(mapOf("999999" to PriceMillesimal(1299)), prices)
    }

    @Test
    fun `returns an empty map for malformed or missing payload`() {
        assertEquals(emptyMap<String, PriceMillesimal>(), SpainPriceHistoryParser.parse("not json"))
        assertEquals(emptyMap<String, PriceMillesimal>(), SpainPriceHistoryParser.parse("{}"))
    }
}
