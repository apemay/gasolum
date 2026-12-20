/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One station/fuel/day point, stored in the separate price-history cache. */
@Entity(
    tableName = "price_history",
    primaryKeys = ["station_key", "fuel", "day"],
)
data class PriceHistoryEntity(
    @ColumnInfo(name = "station_key") val stationKey: String,
    val fuel: String,
    /** LocalDate.toEpochDay(). */
    val day: Long,
    @ColumnInfo(name = "price_millesimal") val priceMillesimal: Int,
)

/** Marks a province/fuel/day as downloaded, including days with no stations sold. */
@Entity(
    tableName = "history_fetches",
    primaryKeys = ["province_id", "fuel", "day"],
)
data class HistoryFetchEntity(
    @ColumnInfo(name = "province_id") val provinceId: String,
    val fuel: String,
    val day: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)
