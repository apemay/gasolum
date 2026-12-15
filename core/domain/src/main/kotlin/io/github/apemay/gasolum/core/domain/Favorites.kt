/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import kotlinx.serialization.Serializable

/** A saved place, independent of a station or a route. */
@Serializable
data class FavoriteLocation(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

/** A saved origin → destination pair. */
@Serializable
data class FavoriteRoute(
    val id: String,
    val originName: String,
    val originLatitude: Double,
    val originLongitude: Double,
    val destinationName: String,
    val destinationLatitude: Double,
    val destinationLongitude: Double,
)

fun favoriteLocationId(point: GeoPoint): String {
    val lat = Math.round(point.latitude * 100_000.0) / 100_000.0
    val lon = Math.round(point.longitude * 100_000.0) / 100_000.0
    return "$lat,$lon"
}

fun favoriteRouteId(origin: GeoPoint, destination: GeoPoint): String =
    "${favoriteLocationId(origin)}>${favoriteLocationId(destination)}"
