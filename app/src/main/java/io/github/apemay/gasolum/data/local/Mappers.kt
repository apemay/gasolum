/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import kotlin.time.Instant

internal fun Station.stationKey(): String = "${id.country.isoCode}:${id.sourceId}"

internal fun Station.toEntity(): StationEntity = StationEntity(
    stationKey = stationKey(),
    country = id.country.isoCode,
    sourceId = id.sourceId,
    brand = brand,
    name = name,
    address = address,
    city = city,
    province = province,
    postalCode = postalCode,
    regionId = regionId,
    latitude = location.latitude,
    longitude = location.longitude,
    is24h = is24h,
    openingHours = openingHours,
)

internal fun Station.toPriceEntities(): List<PriceEntity> = prices.map { price ->
    PriceEntity(
        stationKey = stationKey(),
        fuel = price.fuel.id,
        priceMillesimal = price.price.value,
        unit = price.unit.name,
        officialUpdatedAt = price.officialUpdatedAt?.toEpochMilliseconds(),
    )
}

internal fun StationEntity.toDomain(prices: List<PriceEntity>): Station = Station(
    id = StationId(country = countryFromIso(country), sourceId = sourceId),
    brand = brand,
    name = name,
    address = address,
    city = city,
    province = province,
    postalCode = postalCode,
    regionId = regionId,
    location = GeoPoint(latitude, longitude),
    is24h = is24h,
    openingHours = openingHours,
    prices = prices.mapNotNull { it.toDomainOrNull() },
)

internal fun PriceEntity.toDomainOrNull(): FuelPrice? {
    val fuel = FuelType.fromId(fuel) ?: return null
    val unitValue = runCatching { PriceUnit.valueOf(unit) }.getOrNull() ?: return null
    return FuelPrice(
        fuel = fuel,
        price = PriceMillesimal(priceMillesimal),
        unit = unitValue,
        officialUpdatedAt = officialUpdatedAt?.let { Instant.fromEpochMilliseconds(it) },
    )
}

private fun countryFromIso(iso: String): Country =
    Country.entries.firstOrNull { it.isoCode == iso } ?: Country.ES
