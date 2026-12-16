/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

/**
 * A refuel recorded by the user. Station data is copied into the record so the
 * history remains readable even if the official station disappears.
 *
 * Quantity is stored in thousandths of the fuel's unit (litres, kg or m³);
 * price is in thousandths of a euro per unit and total is in cents.
 */
data class RefuelEntry(
    val id: Long = 0,
    val vehicleId: String? = null,
    val filledAt: Long,
    val stationKey: String,
    val stationName: String,
    val brand: String,
    val address: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val fuel: FuelType,
    val priceMillesimal: Int,
    val quantityMilli: Long,
    val unit: PriceUnit,
    val totalCents: Long,
    val referencePriceMillesimal: Int? = null,
    val notes: String? = null,
)
