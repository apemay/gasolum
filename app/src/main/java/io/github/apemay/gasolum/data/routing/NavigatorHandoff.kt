/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.routing.NavigationLinks
import androidx.core.net.toUri

/**
 * Sends a station or a route with a stop to an external navigator.
 * No SDKs are relied on: only Intents and standard URIs.
 */
class NavigatorHandoff(private val context: Context) {

    /** Opens the station in whichever navigator the user has installed. */
    fun openStation(location: GeoPoint, label: String): Boolean =
        launch(NavigationLinks.stationUri(location, label), "net.osmand", "app.organicmaps")

    /**
     * Route origin → station → destination. It tries OsmAnd (supports waypoints),
     * then Google Maps and, if there is none, opens OSM in the browser.
     */
    fun openRouteWithStop(origin: GeoPoint, via: GeoPoint, destination: GeoPoint): Boolean {
        val candidates = listOf(
            Intent(Intent.ACTION_VIEW, NavigationLinks.osmAndRoute(origin, via, destination).toUri())
                .setPackage("net.osmand"),
            Intent(Intent.ACTION_VIEW, NavigationLinks.googleMapsRoute(origin, via, destination).toUri())
                .setPackage("com.google.android.apps.maps"),
            Intent(Intent.ACTION_VIEW, NavigationLinks.googleMapsRoute(origin, via, destination).toUri()),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return launch(NavigationLinks.openStreetMapPlace(via))
    }

    private fun launch(uri: String, vararg packages: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, uri.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val candidates = if (packages.isEmpty()) {
            listOf(intent)
        } else {
            packages.map { intent.setPackage(it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) } + intent
        }
        for (candidate in candidates) {
            if (runCatching { context.startActivity(candidate) }.isSuccess) return true
        }
        return false
    }
}
