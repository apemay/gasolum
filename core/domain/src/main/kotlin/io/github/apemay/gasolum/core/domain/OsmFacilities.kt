/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

/**
 * Facility tags read from OpenStreetMap for a station. Only positive tags are
 * stored; absence of a tag never means the facility is absent.
 */
data class OsmStationFacilities(
    val stationKey: String,
    val matched: Boolean = false,
    val toilets: Boolean = false,
    val shop: Boolean = false,
    val carWash: Boolean = false,
    val compressedAir: Boolean = false,
    val drinkingWater: Boolean = false,
    val motorhome: Boolean = false,
    val fetchedAt: Long = 0L,
    val osmId: String? = null,
    val distanceMetres: Int? = null,
) {
    val hasFeatures: Boolean
        get() = toilets || shop || carWash || compressedAir || drinkingWater || motorhome
}
