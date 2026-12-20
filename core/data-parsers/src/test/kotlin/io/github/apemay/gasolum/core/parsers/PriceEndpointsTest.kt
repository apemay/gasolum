/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PriceEndpointsTest {

    @Test
    fun `uses the default URL when there is no override`() {
        assertTrue(PriceEndpoints.spain("28").endsWith("/FiltroProvincia/28"))
        assertEquals("https://donnees.roulez-eco.fr/opendata/instantane", PriceEndpoints.france())
        assertTrue(PriceEndpoints.portugal(1, 20000).contains("qtdPorPagina=20000&pagina=1"))
    }

    @Test
    fun `a blank override is ignored`() {
        assertEquals(PriceEndpoints.FRANCE_DEFAULT, PriceEndpoints.france("   "))
        assertEquals(PriceEndpoints.SPAIN_DEFAULT.replace("{provinceId}", "28"), PriceEndpoints.spain("28", null))
    }

    @Test
    fun `the override may contain placeholders or be a full URL`() {
        val custom = "https://mi.espejo.example/api/{provinceId}.json"
        assertEquals("https://mi.espejo.example/api/28.json", PriceEndpoints.spain("28", custom))

        val full = "https://mi.espejo.example/espana.json"
        assertEquals(full, PriceEndpoints.spain("28", full))

        assertEquals(
            "https://pt.example/api?p=2&n=100",
            PriceEndpoints.portugal(2, 100, "https://pt.example/api?p={page}&n={pageSize}"),
        )
    }

    @Test
    fun `builds the product-filtered history URL`() {
        assertEquals(
            "https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/" +
                "PreciosCarburantes/EstacionesTerrestresHist/FiltroProvinciaProducto/19-12-2026/03/1",
            PriceEndpoints.spainHistoryProduct("19-12-2026", "03", 1),
        )
    }

    @Test
    fun `rejects http and non-numeric province ids`() {
        assertThrows(IllegalArgumentException::class.java) {
            PriceEndpoints.spain("28", "http://inseguro.example/api")
        }
        assertThrows(IllegalArgumentException::class.java) {
            PriceEndpoints.spain("28; drop", null)
        }
    }
}
