/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeoMathTest {

    @Test
    fun `Madrid to Toledo distance is about 67 km`() {
        val madrid = GeoPoint(40.4168, -3.7038)
        val toledo = GeoPoint(39.8628, -4.0273)
        val km = GeoMath.distanceMetres(madrid, toledo) / 1000
        assertTrue(km in 66.0..70.0, "distancia=$km")
    }

    @Test
    fun `the distance from a point to itself is zero`() {
        val point = GeoPoint(40.0, -3.0)
        assertEquals(0.0, GeoMath.distanceMetres(point, point), 1e-9)
    }

    @Test
    fun `the box contains the circle`() {
        val center = GeoPoint(40.4, -3.7)
        val box = GeoMath.boundingBox(center, 10_000.0)
        assertTrue(box.minLatitude < center.latitude && box.maxLatitude > center.latitude)
        assertTrue(box.minLongitude < center.longitude && box.maxLongitude > center.longitude)
        // 10 km ≈ 0,09° de latitud
        assertTrue(center.latitude - box.minLatitude in 0.08..0.10)
    }

    @Test
    fun `the box stays within the planet`() {
        val box = GeoMath.boundingBox(GeoPoint(89.9, 179.9), 500_000.0)
        assertTrue(box.maxLatitude <= 90.0 && box.minLatitude >= -90.0)
        assertTrue(box.maxLongitude <= 180.0 && box.minLongitude >= -180.0)
    }
}
