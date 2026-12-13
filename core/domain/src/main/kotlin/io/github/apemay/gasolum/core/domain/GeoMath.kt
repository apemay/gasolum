/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Geographic box for query prefilters (Room has no spatial indexes). */
data class BoundingBox(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double,
)

/** Geographic calculations shared by the repository and the route use case. */
object GeoMath {

    const val EARTH_RADIUS_METRES = 6_371_000.0
    private const val METRES_PER_DEGREE_LATITUDE = 111_320.0

    /** Great-circle (haversine) distance in metres. */
    fun distanceMetres(from: GeoPoint, to: GeoPoint): Double {
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(from.latitude)) * cos(Math.toRadians(to.latitude)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_METRES * asin(sqrt(a))
    }

    /** Box enclosing the circle of the given radius. */
    fun boundingBox(center: GeoPoint, radiusMetres: Double): BoundingBox {
        val latDelta = radiusMetres / METRES_PER_DEGREE_LATITUDE
        val cosLat = cos(Math.toRadians(center.latitude)).coerceAtLeast(0.01)
        val lonDelta = radiusMetres / (METRES_PER_DEGREE_LATITUDE * cosLat)
        return BoundingBox(
            minLatitude = (center.latitude - latDelta).coerceAtLeast(-90.0),
            maxLatitude = (center.latitude + latDelta).coerceAtMost(90.0),
            minLongitude = (center.longitude - lonDelta).coerceAtLeast(-180.0),
            maxLongitude = (center.longitude + lonDelta).coerceAtMost(180.0),
        )
    }
}
