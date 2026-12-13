/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.GeoPoint
import java.net.URLEncoder

/**
 * URIs for the handoff to external navigation apps. They are built here (pure
 * Kotlin) so they can be tested without Android; launching the Intent is up to `:app`.
 */
object NavigationLinks {

    /** `geo:` with a label; compatible with Organic Maps, OsmAnd, Google Maps, Waze… */
    fun stationUri(station: GeoPoint, label: String, zoom: Int = 17): String {
        val text = encode(label)
        val lat = format(station.latitude)
        val lon = format(station.longitude)
        return "geo:$lat,$lon?q=$lat,$lon($text)&z=$zoom"
    }

    /** Route with a waypoint in Google Maps. */
    fun googleMapsRoute(origin: GeoPoint, via: GeoPoint, destination: GeoPoint, travelMode: String = "driving"): String {
        val originText = "${format(origin.latitude)},${format(origin.longitude)}"
        val viaText = "${format(via.latitude)},${format(via.longitude)}"
        val destinationText = "${format(destination.latitude)},${format(destination.longitude)}"
        return "https://www.google.com/maps/dir/?api=1" +
            "&origin=$originText" +
            "&destination=$destinationText" +
            "&waypoints=$viaText" +
            "&travelmode=$travelMode"
    }

    /** Route with a waypoint in OsmAnd. */
    fun osmAndRoute(origin: GeoPoint, via: GeoPoint, destination: GeoPoint): String =
        "osmand://route?start=${format(origin.latitude)},${format(origin.longitude)}" +
            "&via=${format(via.latitude)},${format(via.longitude)}" +
            "&end=${format(destination.latitude)},${format(destination.longitude)}&profile=car"

    /** OSM web link, the last resort if no app is installed. */
    fun openStreetMapPlace(place: GeoPoint, zoom: Int = 17): String =
        "https://www.openstreetmap.org/?mlat=${format(place.latitude)}&mlon=${format(place.longitude)}#map=$zoom/" +
            "${format(place.latitude)}/${format(place.longitude)}"

    private fun format(value: Double): String = "%.6f".format(java.util.Locale.ROOT, value)

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
