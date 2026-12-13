/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.PrimaryKey

@Entity(tableName = "osm_places")
data class OsmPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val city: String?,
    val kind: String,
    val latitude: Double,
    val longitude: Double,
)

/**
 * Search index. Room does not support FTS5, so FTS4 is used with
 * `unicode61` and `remove_diacritics=2` so that "alcala" finds "Alcalá".
 */
@Fts4(
    contentEntity = OsmPlaceEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
    tokenizerArgs = ["remove_diacritics=2"],
)
@Entity(tableName = "osm_places_fts")
data class OsmPlaceFts(
    val name: String,
    val city: String?,
)

@Entity(tableName = "offline_regions")
data class OfflineRegionEntity(
    @PrimaryKey val regionId: String,
    val name: String,
    @ColumnInfo(name = "installed_at") val installedAt: Long,
    @ColumnInfo(name = "place_count") val placeCount: Int,
    val bytes: Long,
)
