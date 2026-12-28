/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import kotlinx.serialization.Serializable

/** Route computed by the local engine. */
data class RouteResult(
    val distanceMetres: Int,
    val timeSeconds: Int,
    val geometry: List<GeoPoint>,
)

/** Route characteristics the user wants to avoid, where possible. */
@Serializable
data class RoutingPreferences(
    val avoidTolls: Boolean = false,
    val avoidMotorways: Boolean = false,
    val avoidTrunk: Boolean = false,
    val avoidUnpaved: Boolean = false,
    val avoidFerries: Boolean = false,
) {
    val hasAny: Boolean
        get() = avoidTolls || avoidMotorways || avoidTrunk || avoidUnpaved || avoidFerries
}

/** Route request with an optional waypoint (the fuel station). */
data class RouteRequest(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val via: GeoPoint? = null,
    val preferences: RoutingPreferences = RoutingPreferences(),
)

/** Routing error the UI can explain (e.g. the area's map is missing). */
sealed interface RoutingError {
    data object NoMapData : RoutingError
    data object NoRouteFound : RoutingError
    data class Failure(val message: String) : RoutingError
}

sealed interface RoutingOutcome {
    data class Success(val route: RouteResult) : RoutingOutcome
    data class Error(val error: RoutingError) : RoutingOutcome
}

/** Geometry left after removing the common start and end of two routes. */
data class RouteDifference(
    val baseOnly: List<GeoPoint>,
    val detourOnly: List<GeoPoint>,
    /** True when the shared portions cannot be identified reliably. */
    val fallback: Boolean,
    /** Base-route prefix before the skipped section when a split was found. */
    val basePrefix: List<GeoPoint> = emptyList(),
    /** Base-route suffix after the skipped section when a split was found. */
    val baseSuffix: List<GeoPoint> = emptyList(),
)

/**
 * Splits a base route and a route via a station into the part only the base
 * uses and the new part. Matching is done from both ends so normal road
 * geometry, which is shared until the detour leaves the route and after it
 * rejoins, stays on the original line.
 */
fun routeDifference(
    base: List<GeoPoint>,
    detour: List<GeoPoint>,
    toleranceMetres: Double = 15.0,
): RouteDifference {
    if (base.size < 2 || detour.size < 2) {
        return RouteDifference(emptyList(), detour, fallback = true)
    }
    val minSize = minOf(base.size, detour.size)
    var prefix = 0
    while (
        prefix < minSize &&
        GeoMath.distanceMetres(base[prefix], detour[prefix]) <= toleranceMetres
    ) {
        prefix++
    }
    if (base.size == detour.size && prefix == base.size) {
        return RouteDifference(emptyList(), emptyList(), fallback = false)
    }
    var suffix = 0
    val maxSuffix = minSize - prefix
    while (suffix < maxSuffix) {
        val basePoint = base[base.lastIndex - suffix]
        val detourPoint = detour[detour.lastIndex - suffix]
        if (GeoMath.distanceMetres(basePoint, detourPoint) > toleranceMetres) break
        suffix++
    }
    if (prefix == 0 || suffix == 0) {
        return RouteDifference(emptyList(), detour, fallback = true)
    }
    val baseStart = prefix - 1
    val detourStart = prefix - 1
    val baseEnd = base.size - suffix
    val detourEnd = detour.size - suffix
    if (baseEnd <= baseStart || detourEnd <= detourStart) {
        return RouteDifference(emptyList(), detour, fallback = true)
    }
    return RouteDifference(
        baseOnly = base.subList(baseStart, baseEnd + 1),
        detourOnly = detour.subList(detourStart, detourEnd + 1),
        fallback = false,
        basePrefix = base.subList(0, baseStart + 1),
        baseSuffix = base.subList(baseEnd, base.size),
    )
}

/** Offline routing engine (BRouter embedded in the app). */
interface RoutingEngine {
    suspend fun route(request: RouteRequest): RoutingOutcome

    /** Are there downloaded segments covering the point? */
    suspend fun hasMapData(point: GeoPoint): Boolean

    /** Independent route searches the engine can run at the same time. */
    val maxParallelRoutes: Int get() = 2
}
