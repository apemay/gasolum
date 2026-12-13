/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.time.Instant

class FrancePriceParserTest {

    private fun xmlBytes() = requireNotNull(javaClass.getResourceAsStream("/fixtures/fr_instantane.xml")).readBytes()

    @Test
    fun `parses ISO-8859-1 XML`() {
        val fetchedAt = Instant.parse("2026-12-12T15:30:00Z")
        val parsed = FrancePriceParser.parseXml(xmlBytes().inputStream(), fetchedAt)

        assertEquals(2, parsed.stations.size)
        val first = parsed.stations.first()
        assertEquals("34150003", first.id.sourceId)
        assertEquals("GIGNAC", first.city)
        assertEquals("Route de Pézenas", first.address)
        assertEquals(43.651, first.location.latitude, 1e-6)
        assertEquals(3.547, first.location.longitude, 1e-6)
        assertTrue(first.is24h)
        assertEquals(PriceMillesimal(1863), first.priceOf(FuelType.DIESEL_A)?.price)
        assertEquals(PriceMillesimal(949), first.priceOf(FuelType.GASOLINE_95_E85)?.price)
        assertFalse(parsed.stations[1].is24h)
    }

    @Test
    fun `each price carries its official date and freshness uses the latest`() {
        val fetchedAt = Instant.parse("2026-12-12T15:30:00Z")
        val parsed = FrancePriceParser.parseXml(xmlBytes().inputStream(), fetchedAt)
        val diesel = parsed.stations.first().priceOf(FuelType.DIESEL_A)
        assertEquals(Instant.parse("2026-12-12T07:30:00Z"), diesel?.officialUpdatedAt)
        assertEquals(Instant.parse("2026-12-12T08:15:00Z"), parsed.freshness.officialUpdatedAt)
    }

    @Test
    fun `unzips the archive and delegates to the XML parser`() {
        val zipped = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("PrixCarburants_instantane.xml"))
                zip.write(xmlBytes())
                zip.closeEntry()
            }
        }.toByteArray()

        val parsed = FrancePriceParser.parseZip(zipped, Instant.parse("2026-12-12T15:30:00Z"))
        assertEquals(2, parsed.stations.size)
    }
}
