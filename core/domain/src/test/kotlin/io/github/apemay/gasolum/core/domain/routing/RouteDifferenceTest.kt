// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.GeoPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RouteDifferenceTest {

    private val base = listOf(
        GeoPoint(40.0, -3.00),
        GeoPoint(40.0, -3.01),
        GeoPoint(40.0, -3.02),
        GeoPoint(40.0, -3.03),
        GeoPoint(40.0, -3.04),
    )

    @Test
    fun `splits the base and detour around their shared start and end`() {
        val detour = listOf(
            base[0],
            base[1],
            GeoPoint(40.01, -3.015),
            GeoPoint(40.01, -3.025),
            base[3],
            base[4],
        )

        val difference = routeDifference(base, detour)

        assertFalse(difference.fallback)
        assertEquals(listOf(base[1], base[2], base[3]), difference.baseOnly)
        assertEquals(listOf(detour[1], detour[2], detour[3], detour[4]), difference.detourOnly)
        assertEquals(listOf(base[0], base[1]), difference.basePrefix)
        assertEquals(listOf(base[3], base[4]), difference.baseSuffix)
    }

    @Test
    fun `identical routes have no extra segments`() {
        val difference = routeDifference(base, base)

        assertFalse(difference.fallback)
        assertTrue(difference.baseOnly.isEmpty())
        assertTrue(difference.detourOnly.isEmpty())
    }

    @Test
    fun `falls back when the routes never rejoin`() {
        val detour = listOf(
            base[0],
            base[1],
            GeoPoint(40.02, -3.04),
            GeoPoint(40.03, -3.05),
        )

        val difference = routeDifference(base, detour)

        assertTrue(difference.fallback)
        assertTrue(difference.baseOnly.isEmpty())
        assertTrue(difference.basePrefix.isEmpty())
        assertTrue(difference.baseSuffix.isEmpty())
        assertEquals(detour, difference.detourOnly)
    }
}
