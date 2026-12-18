/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.osm

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OsmPbfExtractorTest {
    private val extractor = OsmPbfExtractor()

    @Test
    fun `builds an address from street and house number`() {
        val place = extractor.addressFrom(
            mapOf("addr:street" to "Calle Mayor", "addr:housenumber" to "12", "addr:city" to "Valencia"),
            39.47,
            -0.37,
        )

        assertEquals("Calle Mayor 12", place?.name)
        assertEquals("Valencia", place?.city)
        assertEquals(PlaceKind.ADDRESS, place?.kind)
    }

    @Test
    fun `uses addr place fallback and ignores incomplete addresses`() {
        val place = extractor.addressFrom(
            mapOf("addr:place" to "Cuenca", "addr:housenumber" to "4", "addr:village" to "Valencia"),
            39.47,
            -0.37,
        )

        assertEquals("Cuenca 4", place?.name)
        assertEquals("Valencia", place?.city)
        assertNull(extractor.addressFrom(mapOf("addr:street" to "Calle Mayor"), 39.47, -0.37))
    }
}
