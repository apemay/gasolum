/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.repository

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceReferenceSource
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.data.local.StationDao
import io.github.apemay.gasolum.data.local.stationKey
import io.github.apemay.gasolum.data.local.toDomain
import io.github.apemay.gasolum.data.local.toEntity
import io.github.apemay.gasolum.data.local.toPriceEntities

class StationRepositoryImpl(
    private val dao: StationDao,
) : StationRepository {

    override suspend fun upsertAll(stations: List<Station>) {
        if (stations.isEmpty()) return
        dao.upsertAll(
            stations = stations.map { it.toEntity() },
            prices = stations.flatMap { it.toPriceEntities() },
        )
    }

    override suspend fun replaceCountry(country: Country, stations: List<Station>) {
        dao.replaceCountry(
            country = country.isoCode,
            stations = stations.map { it.toEntity() },
            prices = stations.flatMap { it.toPriceEntities() },
        )
    }

    override suspend fun nearby(center: GeoPoint, radiusMetres: Int, fuel: FuelType?): List<Station> {
        val box = GeoMath.boundingBox(center, radiusMetres.toDouble())
        val entities = dao.withinBoundingBox(
            minLat = box.minLatitude,
            maxLat = box.maxLatitude,
            minLon = box.minLongitude,
            maxLon = box.maxLongitude,
        )
        if (entities.isEmpty()) return emptyList()

        val keys = entities.map { it.stationKey }
        val prices = dao.pricesFor(keys).groupBy { it.stationKey }
        return entities
            .map { it.toDomain(prices[it.stationKey].orEmpty()) }
            .filter { station -> fuel == null || station.prices.any { it.fuel == fuel } }
            .filter { GeoMath.distanceMetres(center, it.location) <= radiusMetres }
            .sortedBy { GeoMath.distanceMetres(center, it.location) }
    }

    override suspend fun byIds(ids: List<StationId>): List<Station> {
        if (ids.isEmpty()) return emptyList()
        val keys = ids.map { "${it.country.isoCode}:${it.sourceId}" }
        val prices = dao.pricesFor(keys).groupBy { it.stationKey }
        return dao.byKeys(keys).map { it.toDomain(prices[it.stationKey].orEmpty()) }
    }

    override suspend fun deleteByCountry(country: Country) {
        dao.deletePricesFor(country.isoCode)
        dao.deleteStationsFor(country.isoCode)
    }

    override suspend fun regionsFor(country: Country): List<String> = dao.regionsFor(country.isoCode)

    override suspend fun regionsNear(center: GeoPoint, radiusMetres: Int, country: Country): List<String> {
        val box = GeoMath.boundingBox(center, radiusMetres.toDouble())
        return dao.regionsWithin(
            country = country.isoCode,
            minLat = box.minLatitude,
            maxLat = box.maxLatitude,
            minLon = box.minLongitude,
            maxLon = box.maxLongitude,
        )
    }

    override suspend fun deleteAll() = dao.deleteAllData()

    override suspend fun allFor(countries: Set<Country>): List<Station> {
        if (countries.isEmpty()) return emptyList()
        val entities = dao.forCountries(countries.map { it.isoCode })
        if (entities.isEmpty()) return emptyList()
        val prices = dao.pricesForCountries(countries.map { it.isoCode }).groupBy { it.stationKey }
        return entities.map { it.toDomain(prices[it.stationKey].orEmpty()) }
    }

    override suspend fun priceTiers(country: Country, fuel: FuelType): PriceTiers? =
        tiersFrom(dao.pricesForFuel(country.isoCode, fuel.id))

    override suspend fun priceTiers(countries: Set<Country>, fuel: FuelType): PriceTiers? {
        if (countries.isEmpty()) return null
        return tiersFrom(dao.pricesForFuelCountries(countries.map { it.isoCode }, fuel.id))
    }

    private fun tiersFrom(rawPrices: List<Int>): PriceTiers? =
        PriceTiers.fromPrices(rawPrices)

    override suspend fun referencePrice(
        station: Station,
        fuel: FuelType,
        source: PriceReferenceSource,
        minStations: Int,
    ): Int? {
        val prices = when (source) {
            is PriceReferenceSource.Radius -> nearby(station.location, source.radiusMetres, fuel)
                .filter { it.id.country == station.id.country && it.id != station.id }
                .mapNotNull { it.priceOf(fuel)?.price?.value }

            is PriceReferenceSource.Route -> byIds(source.stationIds)
                .filter { it.id.country == station.id.country && it.id != station.id }
                .mapNotNull { it.priceOf(fuel)?.price?.value }

            PriceReferenceSource.Country -> dao.pricesForFuelExcludingStation(
                country = station.id.country.isoCode,
                fuel = fuel.id,
                stationKey = station.stationKey(),
            )
        }
        return medianPrice(prices, minStations)
    }

    private fun medianPrice(prices: List<Int>, minStations: Int): Int? {
        val sorted = prices.sorted()
        if (sorted.size < minStations.coerceAtLeast(1)) return null
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[middle - 1] + sorted[middle]) / 2
        } else {
            sorted[middle]
        }
    }
}
