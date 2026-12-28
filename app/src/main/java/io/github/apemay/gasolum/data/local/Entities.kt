/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stations", primaryKeys = ["station_key"])
data class StationEntity(
    @ColumnInfo(name = "station_key") val stationKey: String,
    val country: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    val brand: String,
    val name: String?,
    val address: String,
    val city: String,
    val province: String?,
    @ColumnInfo(name = "postal_code") val postalCode: String?,
    @ColumnInfo(name = "region_id") val regionId: String?,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "is_24h") val is24h: Boolean,
    @ColumnInfo(name = "opening_hours") val openingHours: String?,
)

@Entity(tableName = "prices", primaryKeys = ["station_key", "fuel"])
data class PriceEntity(
    @ColumnInfo(name = "station_key") val stationKey: String,
    val fuel: String,
    @ColumnInfo(name = "price_millesimal") val priceMillesimal: Int,
    val unit: String,
    @ColumnInfo(name = "official_updated_at") val officialUpdatedAt: Long?,
)

@Entity(tableName = "source_snapshots")
data class SourceSnapshotEntity(
    @PrimaryKey val country: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "official_updated_at") val officialUpdatedAt: Long?,
    val etag: String?,
    @ColumnInfo(name = "last_modified") val lastModified: String?,
    @ColumnInfo(name = "station_count") val stationCount: Int,
    @ColumnInfo(name = "verified_at") val verifiedAt: Long? = null,
    @ColumnInfo(name = "last_attempt_at") val lastAttemptAt: Long? = null,
    @ColumnInfo(name = "last_attempt_result") val lastAttemptResult: String? = null,
    @ColumnInfo(name = "last_attempt_message") val lastAttemptMessage: String? = null,
    val origin: String? = null,
)


/** Aggregated municipality built from the stations already stored. */
data class PlaceAggregate(
    val name: String,
    val province: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val stationCount: Int,
)
