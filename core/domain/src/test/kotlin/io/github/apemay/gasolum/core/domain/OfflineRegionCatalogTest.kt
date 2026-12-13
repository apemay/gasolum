/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OfflineRegionCatalogTest {

    @Test
    fun `all regions have a unique id and https URL`() {
        val ids = OfflineRegionCatalog.regions.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(OfflineRegionCatalog.regions.all { it.pbfUrl.startsWith("https://download.geofabrik.de/") })
    }

    @Test
    fun `all three countries are present`() {
        val countries = OfflineRegionCatalog.regions.map { it.country }.toSet()
        assertEquals(setOf(Country.ES, Country.FR, Country.PT), countries)
    }

    @Test
    fun `can be looked up by id`() {
        val madrid = OfflineRegionCatalog.byId("es-madrid")
        assertEquals("Madrid", madrid?.name)
        assertTrue(madrid?.pbfUrl?.endsWith("/spain/madrid-latest.osm.pbf") == true)
    }
}
