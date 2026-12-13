/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.GeoPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NavigationLinksTest {

    private val station = GeoPoint(40.528778, -3.481639)

    @Test
    fun `builds a geo URI with an encoded label`() {
        val uri = NavigationLinks.stationUri(station, "Plenergy Ajalvir")
        assertTrue(uri.startsWith("geo:40.528778,-3.481639?q=40.528778,-3.481639("))
        assertTrue(uri.contains("Plenergy%20Ajalvir"))
        assertTrue(uri.endsWith("&z=17"))
    }

    @Test
    fun `the label with accents and parentheses is escaped`() {
        val uri = NavigationLinks.stationUri(station, "Estación (Ajalvir) & Cía")
        assertTrue(uri.contains("%28Ajalvir%29"))
        assertTrue(uri.contains("%26"))
        assertTrue(uri.contains("Estaci%C3%B3n"))
    }

    @Test
    fun `the Google Maps route includes origin, destination and waypoint`() {
        val origin = GeoPoint(40.4168, -3.7038)
        val destination = GeoPoint(40.6294, -3.1618)
        val uri = NavigationLinks.googleMapsRoute(origin, station, destination)
        assertTrue(uri.startsWith("https://www.google.com/maps/dir/?api=1"))
        assertTrue(uri.contains("&waypoints=40.528778,-3.481639"))
        assertTrue(uri.contains("&travelmode=driving"))
    }

    @Test
    fun `the OsmAnd route includes start, via and end`() {
        val uri = NavigationLinks.osmAndRoute(
            GeoPoint(40.4168, -3.7038),
            station,
            GeoPoint(40.6294, -3.1618),
        )
        assertTrue(uri.startsWith("osmand://route?start=40.416800,-3.703800"))
        assertTrue(uri.contains("&via=40.528778,-3.481639"))
        assertTrue(uri.endsWith("&profile=car"))
    }

    @Test
    fun `the OSM link uses six decimals`() {
        assertEquals(
            "https://www.openstreetmap.org/?mlat=40.528778&mlon=-3.481639#map=17/40.528778/-3.481639",
            NavigationLinks.openStreetMapPlace(station),
        )
    }
}
