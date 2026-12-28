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
interface StationDao {

    @Query(
        "SELECT * FROM stations WHERE latitude BETWEEN :minLat AND :maxLat " +
            "AND longitude BETWEEN :minLon AND :maxLon",
    )
    suspend fun withinBoundingBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double): List<StationEntity>

    @Query("SELECT * FROM prices WHERE station_key IN (:stationKeys)")
    suspend fun pricesFor(stationKeys: List<String>): List<PriceEntity>

    @Query("SELECT DISTINCT region_id FROM stations WHERE country = :country AND region_id IS NOT NULL")
    suspend fun regionsFor(country: String): List<String>

    @Query(
        "SELECT DISTINCT region_id FROM stations WHERE country = :country AND region_id IS NOT NULL " +
            "AND latitude BETWEEN :minLat AND :maxLat AND longitude BETWEEN :minLon AND :maxLon",
    )
    suspend fun regionsWithin(
        country: String,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
    ): List<String>

    @Query(
        """
        SELECT city AS name, province, country, AVG(latitude) AS latitude, AVG(longitude) AS longitude,
               COUNT(*) AS stationCount
        FROM stations
        WHERE city LIKE :like OR (province IS NOT NULL AND province LIKE :like) OR address LIKE :like
        GROUP BY city, province, country
        ORDER BY stationCount DESC
        LIMIT :limit
        """,
    )
    suspend fun searchPlaceAggregates(like: String, limit: Int): List<PlaceAggregate>

    @Query(
        """
        SELECT city AS name, province, country, AVG(latitude) AS latitude, AVG(longitude) AS longitude,
               COUNT(*) AS stationCount
        FROM stations
        WHERE (city LIKE :like OR (province IS NOT NULL AND province LIKE :like) OR address LIKE :like)
          AND country IN (:countries)
        GROUP BY city, province, country
        ORDER BY stationCount DESC
        LIMIT :limit
        """,
    )
    suspend fun searchPlaceAggregates(
        like: String,
        limit: Int,
        countries: List<String>,
    ): List<PlaceAggregate>

    @Query(
        """
        SELECT p.price_millesimal FROM prices p JOIN stations s ON s.station_key = p.station_key
        WHERE s.country = :country AND p.fuel = :fuel
        ORDER BY p.price_millesimal
        """,
    )
    suspend fun pricesForFuel(country: String, fuel: String): List<Int>

    @Query(
        """
        SELECT p.price_millesimal FROM prices p JOIN stations s ON s.station_key = p.station_key
        WHERE s.country IN (:countries) AND p.fuel = :fuel
        ORDER BY p.price_millesimal
        """,
    )
    suspend fun pricesForFuelCountries(countries: List<String>, fuel: String): List<Int>

    @Query(
        """
        SELECT p.price_millesimal FROM prices p JOIN stations s ON s.station_key = p.station_key
        WHERE s.country = :country AND p.fuel = :fuel AND p.station_key != :stationKey
        ORDER BY p.price_millesimal
        """,
    )
    suspend fun pricesForFuelExcludingStation(
        country: String,
        fuel: String,
        stationKey: String,
    ): List<Int>

    @Query("SELECT * FROM stations WHERE country IN (:countries)")
    suspend fun forCountries(countries: List<String>): List<StationEntity>

    @Query("SELECT * FROM stations WHERE station_key IN (:keys)")
    suspend fun byKeys(keys: List<String>): List<StationEntity>

    @Query("SELECT COUNT(*) FROM stations WHERE country = :country")
    suspend fun countFor(country: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStations(stations: List<StationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrices(prices: List<PriceEntity>)

    @Transaction
    suspend fun upsertAll(stations: List<StationEntity>, prices: List<PriceEntity>) {
        insertStations(stations)
        insertPrices(prices)
    }

    @Query(
        "SELECT p.* FROM prices p JOIN stations s ON s.station_key = p.station_key " +
            "WHERE s.country IN (:countries)",
    )
    suspend fun pricesForCountries(countries: List<String>): List<PriceEntity>

    @Query("DELETE FROM prices WHERE station_key IN (SELECT station_key FROM stations WHERE country = :country)")
    suspend fun deletePricesFor(country: String)

    @Query("DELETE FROM stations WHERE country = :country")
    suspend fun deleteStationsFor(country: String)

    @Transaction
    suspend fun replaceCountry(country: String, stations: List<StationEntity>, prices: List<PriceEntity>) {
        deletePricesFor(country)
        deleteStationsFor(country)
        insertStations(stations)
        insertPrices(prices)
    }

    @Query("SELECT * FROM source_snapshots WHERE country = :country")
    suspend fun snapshot(country: String): SourceSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnapshot(snapshot: SourceSnapshotEntity)

    @Query("DELETE FROM prices")
    suspend fun deleteAllPrices()

    @Query("DELETE FROM stations")
    suspend fun deleteAllStations()

    @Query("DELETE FROM source_snapshots")
    suspend fun deleteAllSnapshots()

    @Transaction
    suspend fun deleteAllData() {
        deleteAllPrices()
        deleteAllStations()
        deleteAllSnapshots()
    }
}
