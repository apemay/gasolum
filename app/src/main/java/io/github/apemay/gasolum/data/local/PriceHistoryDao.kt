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
interface PriceHistoryDao {
    @Query(
        "SELECT * FROM price_history " +
            "WHERE station_key = :stationKey AND fuel = :fuel AND day >= :fromDay " +
            "ORDER BY day ASC",
    )
    suspend fun points(stationKey: String, fuel: String, fromDay: Long): List<PriceHistoryEntity>

    @Query(
        "SELECT day FROM history_fetches " +
            "WHERE province_id = :provinceId AND fuel = :fuel AND day >= :fromDay",
    )
    suspend fun fetchedDays(provinceId: String, fuel: String, fromDay: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoints(points: List<PriceHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFetch(fetch: HistoryFetchEntity)

    @Query("DELETE FROM price_history")
    suspend fun clearPoints()

    @Query("DELETE FROM history_fetches")
    suspend fun clearFetches()
}
