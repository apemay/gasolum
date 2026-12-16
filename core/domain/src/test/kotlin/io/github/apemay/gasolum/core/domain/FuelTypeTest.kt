@file:OptIn(kotlin.time.ExperimentalTime::class)

/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FuelTypeTest {

    @Test
    fun `the canonical id can be recovered`() {
        assertEquals(FuelType.DIESEL_A, FuelType.fromId("diesel_a"))
        assertEquals(FuelType.LPG, FuelType.fromId("lpg"))
    }

    @Test
    fun `automotive fuels exclude non-road and agricultural fuels`() {
        assertTrue(FuelType.DIESEL_A in FuelType.automotive)
        assertTrue(FuelType.GASOLINE_95_E5 in FuelType.automotive)
        assertTrue(FuelType.CNG_M3 in FuelType.automotive)
        assertTrue(FuelType.BIOGAS_CNG in FuelType.automotive)
        assertFalse(FuelType.ADBLUE in FuelType.automotive)
        assertFalse(FuelType.DIESEL_B in FuelType.automotive)
        assertNull(FuelType.fromId("fuel_oil"))
    }

    @Test
    fun `freshness uses the official date when present`() {
        val fetched = Instant.parse("2026-12-12T10:00:00Z")
        val official = Instant.parse("2026-12-12T09:30:00Z")
        val freshness = DataFreshness(fetchedAt = fetched, officialUpdatedAt = official)
        assertEquals(official, freshness.effectiveTimestamp())
        assertEquals(3600L, freshness.ageSeconds(Instant.parse("2026-12-12T10:30:00Z")))
    }

    @Test
    fun `freshness falls back to the download date when the source has none`() {
        val fetched = Instant.parse("2026-12-12T10:00:00Z")
        val freshness = DataFreshness(fetchedAt = fetched)
        assertEquals(fetched, freshness.effectiveTimestamp())
    }
}
