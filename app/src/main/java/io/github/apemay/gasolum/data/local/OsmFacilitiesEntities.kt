/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "osm_station_facilities")
data class OsmStationFacilitiesEntity(
    @PrimaryKey @ColumnInfo(name = "station_key") val stationKey: String,
    val matched: Boolean = false,
    val toilets: Boolean = false,
    val shop: Boolean = false,
    @ColumnInfo(name = "car_wash") val carWash: Boolean = false,
    @ColumnInfo(name = "compressed_air") val compressedAir: Boolean = false,
    @ColumnInfo(name = "drinking_water") val drinkingWater: Boolean = false,
    val motorhome: Boolean = false,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "osm_id") val osmId: String? = null,
    @ColumnInfo(name = "distance_metres") val distanceMetres: Int? = null,
)
