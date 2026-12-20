/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.osm

/** Type of place indexed for offline search. */
enum class PlaceKind { STREET, ADDRESS, CITY, TOWN, VILLAGE, HAMLET, SUBURB, LOCALITY, ISLAND, OTHER }

/** Result of extracting the `.osm.pbf`. */
data class OsmPlace(
    val name: String,
    val city: String?,
    val kind: PlaceKind,
    val latitude: Double,
    val longitude: Double,
)

/** Extraction progress, for the UI and the workers. */
data class ExtractionProgress(
    val phase: Int,
    val phases: Int = 3,
    val processedWays: Long = 0,
    val placesFound: Int = 0,
    /** Bytes already read in the current pass, 0..1. */
    val fraction: Float = 0f,
)
