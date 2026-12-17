/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface OsmFacilitiesDao {
    @Query("SELECT * FROM osm_station_facilities WHERE station_key = :stationKey")
    suspend fun get(stationKey: String): OsmStationFacilitiesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: OsmStationFacilitiesEntity)

    @Query("DELETE FROM osm_station_facilities WHERE fetched_at < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM osm_station_facilities")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM osm_station_facilities")
    suspend fun count(): Int
}
