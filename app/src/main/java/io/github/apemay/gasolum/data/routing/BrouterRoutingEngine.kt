/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.content.Context
import android.util.Log
import btools.router.OsmNodeNamed
import btools.router.RoutingContext
import btools.mapaccess.NodesCache
import btools.router.RoutingEngine
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.routing.RouteRequest
import io.github.apemay.gasolum.core.domain.routing.RouteResult
import io.github.apemay.gasolum.core.domain.routing.RoutingEngine as DomainRoutingEngine
import io.github.apemay.gasolum.core.domain.routing.RoutingError
import io.github.apemay.gasolum.core.domain.routing.RoutingOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline routing engine based on embedded BRouter. It serializes calls
 * because BRouter shares internal segment caches between instances.
 */
class BrouterRoutingEngine(
    private val context: Context,
    private val segments: SegmentManager,
    private val profile: String = DEFAULT_PROFILE,
) : DomainRoutingEngine {

    private val mutex = Mutex()
    private var nodesCache: NodesCache? = null

    private val profilesDir: File
        get() = File(context.filesDir, "profiles").apply { mkdirs() }

    private suspend fun ensureProfiles() = withContext(Dispatchers.IO) {
        listOf("$profile.brf", "lookups.dat").forEach { name ->
            val target = File(profilesDir, name)
            if (!target.exists()) {
                context.assets.open("profiles/$name").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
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
            mutex.withLock {
                runCatching {
                    val waypoints = buildList {
                        add(node(request.origin, "origin"))
                        request.via?.let { add(node(it, "station")) }
                        add(node(request.destination, "destination"))
                    }
                    val rc = RoutingContext().apply {
                        localFunction = File(profilesDir, "$profile.brf").absolutePath
                        rawTrackPath = null
                        keyValues = HashMap()
                    }
                    val engine = RoutingEngine(null, null, segments.segmentsDir, waypoints, rc)
                    engine.quite = true
                    engine.setInitialNodesCache(nodesCache)
                    engine.setKeepNodesCache(true)
                    engine.doRun(0)
                    nodesCache = engine.takeRetainedNodesCache() ?: nodesCache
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
                    Log.e("Brouter", "route failed", error)
                    RoutingOutcome.Error(RoutingError.Failure(error.message ?: "Routing error"))
                }
            }
        }
    }

    private fun node(point: GeoPoint, name: String): OsmNodeNamed = OsmNodeNamed().apply {
        ilon = ((point.longitude + 180.0) * 1_000_000.0 + 0.5).toInt()
        ilat = ((point.latitude + 90.0) * 1_000_000.0 + 0.5).toInt()
        this.name = name
    }

    companion object {
        const val DEFAULT_PROFILE = "car-fast"
    }
}
