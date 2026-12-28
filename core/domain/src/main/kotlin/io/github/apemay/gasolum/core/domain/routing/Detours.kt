/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.Station
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos

/** Detour calculation settings. */
data class DetourConfig(
    /** Maximum margin around the base route, in metres. */
    val maxRadiusMetres: Int = 5_000,
    /** Maximum accepted detour, in minutes; Int.MAX_VALUE means no limit. */
    val maxDetourMinutes: Int = 5,
    /** Candidates taken to the real calculation; 0 means all. */
    val maxCandidates: Int = 15,
    /** First batch computed with priority (one per segment plus cheapest). */
    val priorityCandidates: Int = 15,
    /** Length of the route segments used to spread the candidates. */
    val segmentLengthMetres: Int = 50_000,
    /** BRouter characteristics applied to the base route and every detour. */
    val routingPreferences: RoutingPreferences = RoutingPreferences(),
)

/** UI-facing lifecycle of a single station detour. */
enum class DetourLoadState { UNKNOWN, CALCULATING, READY, FAILED }

enum class DetourFailure { UNREACHABLE, OVER_LIMIT }

/** Result of computing one station's detour. */
sealed interface DetourComputation {
    data class Ready(val result: DetourResult) : DetourComputation
    data object Unreachable : DetourComputation
    data class OverLimit(val detour: DetourResult) : DetourComputation
}

/** Result of preparing a route: base route + candidate stations. */
data class PreparedDetours(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val base: RouteResult,
    val candidates: List<Station>,
    val fuel: FuelType,
    val config: DetourConfig,
    internal val cache: MutableMap<String, DetourComputation> = ConcurrentHashMap(),
)

/** Detour result for a fuel station relative to the base route. */
data class DetourResult(
    val station: Station,
    val detourDistanceMetres: Int,
    val detourTimeSeconds: Int,
    val totalTimeSeconds: Int,
    val priceMillesimal: Int?,
    /** The full origin → station → destination route, used for map previews. */
    val routeGeometry: List<GeoPoint> = emptyList(),
)

/**
 * Finds fuel stations along the route with the real driving detour:
 *
 * 1. base route origin→destination;
 * 2. geometric funnel by distance to the polyline and corridor radius;
 * 3. candidate selection spread over 50 km segments, then by price;
 * 4. origin→station→destination routes, emitted one by one so the UI can update.
 *
 * The session cache keeps the raw times per station for the same endpoints, so
 * changing fuel, radius or the maximum detour does not recalculate them.
 */
class CalculateDetoursUseCase(
    private val routing: RoutingEngine,
    /** Independent route searches the backing engine can run at the same time. */
    val parallelism: Int = routing.maxParallelRoutes,
) {
    private data class Candidate(
        val station: Station,
        val distanceMetres: Double,
        val alongMetres: Double,
    )

    private data class RawDetour(
        val station: Station,
        val detourDistanceMetres: Int,
        val detourTimeSeconds: Int,
        val totalTimeSeconds: Int,
        val routeGeometry: List<GeoPoint>,
    )

    private var cacheKey: String? = null
    private var cachedBase: RouteResult? = null
    private val cachedDetours = mutableMapOf<String, RawDetour>()

    suspend fun calculate(
        origin: GeoPoint,
        destination: GeoPoint,
        stations: List<Station>,
        fuel: FuelType,
        config: DetourConfig = DetourConfig(),
        onBaseRoute: (RouteResult) -> Unit = {},
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        onCandidates: (List<Station>) -> Unit = {},
        onCandidate: (DetourResult) -> Unit = {},
    ): DetourOutcome {
        val key = keyOf(origin, destination, config.routingPreferences)
        if (key != cacheKey) {
            cacheKey = key
            cachedBase = null
            cachedDetours.clear()
        }

        val base = cachedBase ?: when (
            val outcome = routing.route(
                RouteRequest(origin, destination, preferences = config.routingPreferences),
            )
        ) {
            is RoutingOutcome.Success -> outcome.route.also { cachedBase = it }
            is RoutingOutcome.Error -> return DetourOutcome.Failure(outcome.error)
        }
        onBaseRoute(base)

        val candidates = selectCandidates(base.geometry, stations, fuel, config)
        onCandidates(candidates)
        onProgress(0, candidates.size)
        val results = mutableListOf<DetourResult>()

        candidates.forEachIndexed { index, candidate ->
            currentCoroutineContext().ensureActive()
            val stationKey = "${candidate.id.country.isoCode}:${candidate.id.sourceId}"
            val raw = cachedDetours[stationKey] ?: run {
                val outcome = routing.route(
                    RouteRequest(
                        origin,
                        destination,
                        candidate.location,
                        config.routingPreferences,
                    ),
                )
                val route = (outcome as? RoutingOutcome.Success)?.route
                if (route == null) {
                    null
                } else {
                    val detourSeconds = (route.timeSeconds - base.timeSeconds).coerceAtLeast(0)
                    RawDetour(
                        station = candidate,
                        detourDistanceMetres = (route.distanceMetres - base.distanceMetres).coerceAtLeast(0),
                        detourTimeSeconds = detourSeconds,
                        totalTimeSeconds = route.timeSeconds,
                        routeGeometry = route.geometry,
                    ).also { cachedDetours[stationKey] = it }
                }
            }
            if (raw != null && raw.detourTimeSeconds <= maxDetourSeconds(config)) {
                val result = raw.toResult(fuel)
                results += result
                onCandidate(result)
            }
            onProgress(index + 1, candidates.size)
        }

        val sorted = results.sortedWith(resultComparator())
        return DetourOutcome.Success(sorted, base)
    }

    /**
     * Calculates only the base route and selects candidates. Individual
     * detours are then requested with [detourFor], so the UI never waits for
     * every station before showing the route.
     */
    suspend fun prepare(
        origin: GeoPoint,
        destination: GeoPoint,
        stations: List<Station>,
        fuel: FuelType,
        config: DetourConfig = DetourConfig(),
        onBaseRoute: (RouteResult) -> Unit = {},
        onCandidates: (List<Station>) -> Unit = {},
    ): PreparedDetours? {
        val base = when (
            val outcome = routing.route(
                RouteRequest(origin, destination, preferences = config.routingPreferences),
            )
        ) {
            is RoutingOutcome.Success -> outcome.route
            is RoutingOutcome.Error -> return null
        }
        onBaseRoute(base)
        val candidates = selectCandidates(base.geometry, stations, fuel, config)
        onCandidates(candidates)
        return PreparedDetours(origin, destination, base, candidates, fuel, config)
    }

    /**
     * Rebuilds a prepared route from a persisted snapshot. The route and the
     * already computed detours are reused unchanged; missing stations are
     * calculated through [detourFor] as usual.
     */
    fun restorePrepared(
        origin: GeoPoint,
        destination: GeoPoint,
        base: RouteResult,
        candidates: List<Station>,
        fuel: FuelType,
        config: DetourConfig,
        cached: Map<String, DetourComputation>,
    ): PreparedDetours = PreparedDetours(
        origin = origin,
        destination = destination,
        base = base,
        candidates = candidates,
        fuel = fuel,
        config = config,
    ).also { prepared -> prepared.cache.putAll(cached) }

    /** Computes (and caches) one station's real detour. Null means no usable route. */
    suspend fun detourFor(prepared: PreparedDetours, station: Station): DetourComputation {
        val key = "${station.id.country.isoCode}:${station.id.sourceId}"
        prepared.cache[key]?.let { return it }
        val outcome = routing.route(
            RouteRequest(
                prepared.origin,
                prepared.destination,
                station.location,
                prepared.config.routingPreferences,
            ),
        )
        val route = (outcome as? RoutingOutcome.Success)?.route
        if (route == null) {
            prepared.cache[key] = DetourComputation.Unreachable
            return DetourComputation.Unreachable
        }
        val detourSeconds = (route.timeSeconds - prepared.base.timeSeconds).coerceAtLeast(0)
        val raw = RawDetour(
            station = station,
            detourDistanceMetres = (route.distanceMetres - prepared.base.distanceMetres).coerceAtLeast(0),
            detourTimeSeconds = detourSeconds,
            totalTimeSeconds = route.timeSeconds,
            routeGeometry = route.geometry,
        )
        val detour = raw.toResult(prepared.fuel)
        val result = if (raw.detourTimeSeconds <= maxDetourSeconds(prepared.config)) {
            DetourComputation.Ready(detour)
        } else {
            DetourComputation.OverLimit(detour)
        }
        prepared.cache[key] = result
        return result
    }

    /** Funnel plus segment/price selection, already in calculation order. */
    internal fun selectCandidates(
        geometry: List<GeoPoint>,
        stations: List<Station>,
        fuel: FuelType,
        config: DetourConfig,
    ): List<Station> {
        if (geometry.size < 2) return emptyList()
        // A BRouter track can contain thousands of points; scanning every
        // station against every segment is the main CPU cost of detour search.
        val scanGeometry = scanGeometry(geometry)
        val box = routeBox(scanGeometry) ?: return emptyList()
        val cumulative = cumulativeDistances(scanGeometry)
        val candidates = stations.asSequence()
            .filter { station -> station.priceOf(fuel) != null }
            .filter { station -> box.contains(station.location) }
            .mapNotNull { station ->
                val nearest = nearestOnRoute(station.location, scanGeometry, cumulative)
                    ?: return@mapNotNull null
                if (nearest.first > config.maxRadiusMetres) return@mapNotNull null
                Candidate(station, nearest.first, nearest.second)
            }
            .toList()

        if (candidates.isEmpty()) return emptyList()
        val segmentLength = config.segmentLengthMetres.coerceAtLeast(1)
        val perSegment = candidates.groupBy { (it.alongMetres / segmentLength).toInt() }
        val representatives = perSegment.values.mapNotNull { group ->
            group.minByOrNull { it.station.priceOf(fuel)?.price?.value ?: Int.MAX_VALUE }
        }
        val representativeIds = representatives.mapTo(mutableSetOf()) { it.station.id }
        val cheapestRest = candidates
            .filterNot { it.station.id in representativeIds }
            .sortedBy { it.station.priceOf(fuel)?.price?.value ?: Int.MAX_VALUE }

        val ordered = (representatives.sortedBy {
            it.station.priceOf(fuel)?.price?.value ?: Int.MAX_VALUE
        } + cheapestRest).map { it.station }

        return if (config.maxCandidates > 0) ordered.take(config.maxCandidates) else ordered
    }

    private fun RawDetour.toResult(fuel: FuelType) = DetourResult(
        station = station,
        detourDistanceMetres = detourDistanceMetres,
        detourTimeSeconds = detourTimeSeconds,
        totalTimeSeconds = totalTimeSeconds,
        priceMillesimal = station.priceOf(fuel)?.price?.value,
        routeGeometry = routeGeometry,
    )

    private fun maxDetourSeconds(config: DetourConfig): Int =
        if (config.maxDetourMinutes >= Int.MAX_VALUE / 60) Int.MAX_VALUE else config.maxDetourMinutes * 60

    private fun resultComparator(): Comparator<DetourResult> =
        compareBy({ it.priceMillesimal ?: Int.MAX_VALUE }, { it.detourTimeSeconds })

    /** Keeps first/last and evenly samples long tracks for the geometric funnel. */
    private fun scanGeometry(geometry: List<GeoPoint>): List<GeoPoint> {
        if (geometry.size <= MAX_SCAN_POINTS) return geometry
        val step = ((geometry.size - 1) / (MAX_SCAN_POINTS - 1.0)).toInt().coerceAtLeast(1)
        return buildList {
            add(geometry.first())
            var index = step
            while (index < geometry.lastIndex) {
                add(geometry[index])
                index += step
            }
            add(geometry.last())
        }
    }

    private fun cumulativeDistances(geometry: List<GeoPoint>): DoubleArray {
        val cumulative = DoubleArray(geometry.size)
        for (index in 1 until geometry.size) {
            cumulative[index] = cumulative[index - 1] +
                GeoMath.distanceMetres(geometry[index - 1], geometry[index])
        }
        return cumulative
    }

    /** Returns (perpendicular distance, distance along the route) for a point. */
    private fun nearestOnRoute(
        point: GeoPoint,
        geometry: List<GeoPoint>,
        cumulative: DoubleArray,
    ): Pair<Double, Double>? {
        var bestDistance = Double.MAX_VALUE
        var bestAlong = 0.0
        for (index in 0 until geometry.size - 1) {
            val start = geometry[index]
            val end = geometry[index + 1]
            val latRad = Math.toRadians(point.latitude)
            val scale = cos(latRad) * GeoMath.EARTH_RADIUS_METRES * Math.PI / 180.0
            val latScale = GeoMath.EARTH_RADIUS_METRES * Math.PI / 180.0
            val ax = start.longitude * scale
            val ay = start.latitude * latScale
            val bx = end.longitude * scale
            val by = end.latitude * latScale
            val px = point.longitude * scale
            val py = point.latitude * latScale
            val dx = bx - ax
            val dy = by - ay
            val lengthSquared = dx * dx + dy * dy
            val t = if (lengthSquared == 0.0) {
                0.0
            } else {
                (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0.0, 1.0)
            }
            val x = ax + t * dx
            val y = ay + t * dy
            val distance = Math.hypot((px - x).toDouble(), (py - y).toDouble())
            if (distance < bestDistance) {
                bestDistance = distance
                val segmentLength = cumulative[index + 1] - cumulative[index]
                bestAlong = cumulative[index] + t * segmentLength
            }
        }
        return if (bestDistance == Double.MAX_VALUE) null else bestDistance to bestAlong
    }

    private companion object {
        const val MAX_SCAN_POINTS = 600
    }

    private fun keyOf(
        origin: GeoPoint,
        destination: GeoPoint,
        preferences: RoutingPreferences,
    ): String = buildString {
        append(origin.latitude).append(',').append(origin.longitude).append('|')
        append(destination.latitude).append(',').append(destination.longitude).append('|')
        append(preferences.avoidTolls).append(',')
        append(preferences.avoidMotorways).append(',')
        append(preferences.avoidTrunk).append(',')
        append(preferences.avoidUnpaved).append(',')
        append(preferences.avoidFerries)
    }

    private class Box(
        val minLat: Double,
        val maxLat: Double,
        val minLon: Double,
        val maxLon: Double,
    ) {
        fun contains(point: GeoPoint): Boolean =
            point.latitude in minLat..maxLat && point.longitude in minLon..maxLon
    }

    private fun routeBox(geometry: List<GeoPoint>): Box? {
        if (geometry.isEmpty()) return null
        val lats = geometry.map { it.latitude }
        val lons = geometry.map { it.longitude }
        val padLat = 0.05
        val padLon = 0.05
        return Box(
            minLat = lats.min() - padLat,
            maxLat = lats.max() + padLat,
            minLon = lons.min() - padLon,
            maxLon = lons.max() + padLon,
        )
    }

    /** Point-to-polyline distance in a local projection (used by tests). */
    internal fun distanceToPolyline(point: GeoPoint, geometry: List<GeoPoint>): Double {
        if (geometry.size < 2) return Double.MAX_VALUE
        return nearestOnRoute(point, geometry, cumulativeDistances(geometry))?.first ?: Double.MAX_VALUE
    }

    fun clearCache() {
        cacheKey = null
        cachedBase = null
        cachedDetours.clear()
    }
}

sealed interface DetourOutcome {
    data class Success(
        val results: List<DetourResult>,
        val base: RouteResult,
    ) : DetourOutcome

    data class Failure(val error: RoutingError) : DetourOutcome
}
