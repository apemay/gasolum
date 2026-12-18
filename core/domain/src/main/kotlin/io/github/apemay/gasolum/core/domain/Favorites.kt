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
    val customName: String? = null,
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
    val customName: String? = null,
)

fun favoriteLocationId(point: GeoPoint): String {
    val lat = Math.round(point.latitude * 100_000.0) / 100_000.0
    val lon = Math.round(point.longitude * 100_000.0) / 100_000.0
    return "$lat,$lon"
}

fun favoriteRouteId(origin: GeoPoint, destination: GeoPoint): String =
    "${favoriteLocationId(origin)}>${favoriteLocationId(destination)}"

/** Shows a custom favorite name, keeping the official name in parentheses. */
fun favoriteDisplayName(customName: String?, officialName: String): String {
    val custom = customName?.trim().orEmpty()
    return if (custom.isEmpty() || custom == officialName) officialName else "$custom ($officialName)"
}

/**
 * Display label for a saved location. Locations use their custom name alone:
 * unlike stations, a saved coordinate or place name is not shown in
 * parentheses when the user has given it a name.
 */
fun favoriteLocationDisplayName(customName: String?, officialName: String): String {
    val custom = customName?.trim().orEmpty()
    return custom.ifEmpty { officialName }
}
