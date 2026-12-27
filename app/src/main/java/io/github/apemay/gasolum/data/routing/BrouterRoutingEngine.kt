/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.content.Context
import android.util.Log
import btools.router.OsmNodeNamed
import btools.router.ProfileCache
import btools.router.RoutingContext
import btools.mapaccess.NodesCache
import btools.router.RoutingEngine
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.routing.RouteRequest
import io.github.apemay.gasolum.core.domain.routing.RouteResult
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.core.domain.routing.RoutingEngine as DomainRoutingEngine
import io.github.apemay.gasolum.core.domain.routing.RoutingError
import io.github.apemay.gasolum.core.domain.routing.RoutingOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline routing engine based on embedded BRouter.
 *
 * BRouter keeps reusable segment caches in [NodesCache] and reuses parsed
 * profiles through its static profile cache. Those objects are not safely
 * shared by concurrent routes, so this class keeps a small pool of independent
 * workers. Every worker owns its cache; profile cache slots are sized to match.
 */
class BrouterRoutingEngine(
    private val context: Context,
    private val segments: SegmentManager,
    private val profile: String = DEFAULT_PROFILE,
) : DomainRoutingEngine {

    private class Worker {
        var nodesCache: NodesCache? = null
    }

    private val profilesMutex = Mutex()
    @Volatile
    private var profilesPrepared = false
    private val workerCount = minOf(MAX_WORKERS, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
    private val workers = Channel<Worker>(capacity = workerCount)

    init {
        ProfileCache.setSize(workerCount)
        repeat(workerCount) { workers.trySend(Worker()) }
    }

    private val profilesDir: File
        get() = File(context.filesDir, "profiles").apply { mkdirs() }

    private suspend fun ensureProfiles() = withContext(Dispatchers.IO) {
        if (profilesPrepared) return@withContext
        profilesMutex.withLock {
            if (profilesPrepared) return@withLock
            listOf("$profile.brf", "lookups.dat").forEach { name ->
                val target = File(profilesDir, name)
                val source = context.assets.open("profiles/$name").use { it.readBytes() }
                if (!target.exists() || !target.readBytes().contentEquals(source)) {
                    target.writeBytes(source)
                }
            }
            profilesPrepared = true
        }
    }

    override suspend fun hasMapData(point: GeoPoint): Boolean =
        segments.isInstalled(segments.tileName(point))

    override suspend fun route(request: RouteRequest): RoutingOutcome {
        ensureProfiles()
        val tiles = segments.tilesFor(request.origin, request.destination)
        if (!tiles.all(segments::isInstalled)) {
            return RoutingOutcome.Error(RoutingError.NoMapData)
        }
        return withContext(Dispatchers.IO) {
            val worker = workers.receive()
            try {
                runCatching {
                    val waypoints = buildList {
                        add(node(request.origin, "origin"))
                        request.via?.let { add(node(it, "station")) }
                        add(node(request.destination, "destination"))
                    }
                    val rc = RoutingContext().apply {
                        localFunction = File(profilesDir, "$profile.brf").absolutePath
                        rawTrackPath = null
                        keyValues = HashMap<String, String>().apply {
                            putAll(request.preferences.brouterKeyValues())
                        }
                    }
                    val engine = RoutingEngine(null, null, segments.segmentsDir, waypoints, rc)
                    // BRouter's default route profile does two passes. Plain
                    // A* (pass 1 = 1, second pass disabled) produces the same
                    // result for these profiles and avoids the extra search.
                    // The profile parser overrides these values in the
                    // RoutingEngine constructor, so set them afterwards.
                    rc.pass1coefficient = 1.0
                    rc.pass2coefficient = -1.0
                    engine.quite = true
                    engine.setInitialNodesCache(worker.nodesCache)
                    engine.setKeepNodesCache(true)
                    engine.doRun(0)
                    worker.nodesCache = engine.takeRetainedNodesCache() ?: worker.nodesCache
                    val track = engine.getFoundTrack()
                    if (engine.errorMessage != null || track == null) {
                        Log.e("Brouter", "no route: ${engine.errorMessage}")
                        RoutingOutcome.Error(RoutingError.NoRouteFound)
                    } else {
                        RoutingOutcome.Success(
                            RouteResult(
                                distanceMetres = track.distance,
                                timeSeconds = track.getTotalSeconds(),
                                geometry = track.nodes.map { element ->
                                    GeoPoint(
                                        element.getILat() / 1_000_000.0 - 90.0,
                                        element.getILon() / 1_000_000.0 - 180.0,
                                    )
                                },
                            ),
                        )
                    }
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    Log.e("Brouter", "route failed", error)
                    RoutingOutcome.Error(RoutingError.Failure(error.message ?: "Routing error"))
                }
            } finally {
                workers.trySend(worker)
            }
        }
    }

    private fun RoutingPreferences.brouterKeyValues(): Map<String, String> = buildMap {
        if (avoidTolls) put("avoid_toll", "1")
        if (avoidMotorways) put("avoid_motorways", "1")
        if (avoidTrunk) put("avoid_trunk", "1")
        if (avoidUnpaved) put("avoid_unpaved", "1")
        if (avoidFerries) put("avoid_ferries", "1")
    }

    private fun node(point: GeoPoint, name: String): OsmNodeNamed = OsmNodeNamed().apply {
        ilon = ((point.longitude + 180.0) * 1_000_000.0 + 0.5).toInt()
        ilat = ((point.latitude + 90.0) * 1_000_000.0 + 0.5).toInt()
        this.name = name
    }

    companion object {
        const val DEFAULT_PROFILE = "car-fast"
        private const val MAX_WORKERS = 2
    }
}
