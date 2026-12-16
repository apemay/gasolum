/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.refuel

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.data.local.RefuelDao
import io.github.apemay.gasolum.data.local.RefuelEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RefuelRepositoryImpl(private val dao: RefuelDao) : RefuelRepository {
    override val entries: Flow<List<RefuelEntry>> =
        dao.entries().map { rows -> rows.mapNotNull { it.toDomainOrNull() } }

    override suspend fun all(): List<RefuelEntry> = dao.all().mapNotNull { it.toDomainOrNull() }

    override suspend fun add(entry: RefuelEntry): Long = dao.insert(entry.toEntity())

    override suspend fun update(entry: RefuelEntry) = dao.update(entry.toEntity())

    override suspend fun delete(entry: RefuelEntry) = dao.delete(entry.toEntity())

    override suspend fun replaceAll(entries: List<RefuelEntry>) =
        dao.replaceAll(entries.map { it.toEntity() })

    private fun RefuelEntity.toDomainOrNull(): RefuelEntry? {
        val fuelType = FuelType.entries.firstOrNull { it.id == fuel } ?: return null
        val priceUnit = runCatching { PriceUnit.valueOf(unit) }.getOrNull() ?: return null
        return RefuelEntry(
            id = id,
            vehicleId = vehicleId,
            filledAt = filledAt,
            stationKey = stationKey,
            stationName = stationName,
            brand = brand,
            address = address,
            city = city,
            latitude = latitude,
            longitude = longitude,
            fuel = fuelType,
            priceMillesimal = priceMillesimal,
            quantityMilli = quantityMilli,
            unit = priceUnit,
            totalCents = totalCents,
            referencePriceMillesimal = referencePriceMillesimal,
            notes = notes,
        )
    }

    private fun RefuelEntry.toEntity(): RefuelEntity = RefuelEntity(
        id = id,
        vehicleId = vehicleId,
        filledAt = filledAt,
        stationKey = stationKey,
        stationName = stationName,
        brand = brand,
        address = address,
        city = city,
        latitude = latitude,
        longitude = longitude,
        fuel = fuel.id,
        priceMillesimal = priceMillesimal,
        quantityMilli = quantityMilli,
        unit = unit.name,
        totalCents = totalCents,
        referencePriceMillesimal = referencePriceMillesimal,
        notes = notes,
    )
}
