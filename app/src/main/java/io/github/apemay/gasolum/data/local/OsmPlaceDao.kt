/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface OsmPlaceDao {

    @Query("SELECT COUNT(*) FROM osm_places")
    suspend fun placeCount(): Int

    @Query("DELETE FROM osm_places")
    suspend fun clearPlaces()

    @Insert
    suspend fun insertPlaces(places: List<OsmPlaceEntity>)

    @Transaction
    suspend fun replacePlaces(places: List<OsmPlaceEntity>) {
        clearPlaces()
        places.chunked(5_000).forEach { insertPlaces(it) }
    }

    @Query(
        "SELECT p.* FROM osm_places p JOIN osm_places_fts f ON p.id = f.rowid " +
            "WHERE osm_places_fts MATCH :query ORDER BY length(p.name) LIMIT :limit",
    )
    suspend fun search(query: String, limit: Int): List<OsmPlaceEntity>

    @Query("SELECT * FROM offline_regions")
    suspend fun installedRegions(): List<OfflineRegionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRegion(region: OfflineRegionEntity)

    @Query("DELETE FROM offline_regions WHERE regionId = :regionId")
    suspend fun deleteRegion(regionId: String)

    @Transaction
    suspend fun clearAll() {
        clearPlaces()
        installedRegions().forEach { deleteRegion(it.regionId) }
    }
}
