/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.GeoPoint

/** Route computed by the local engine. */
data class RouteResult(
    val distanceMetres: Int,
    val timeSeconds: Int,
    val geometry: List<GeoPoint>,
)

/** Route request with an optional waypoint (the fuel station). */
data class RouteRequest(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val via: GeoPoint? = null,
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

/** Offline routing engine (BRouter embedded in the app). */
interface RoutingEngine {
    suspend fun route(request: RouteRequest): RoutingOutcome

    /** Are there downloaded segments covering the point? */
    suspend fun hasMapData(point: GeoPoint): Boolean
}
