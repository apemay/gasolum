/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "refuels")
data class RefuelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String? = null,
    @ColumnInfo(name = "filled_at") val filledAt: Long,
    @ColumnInfo(name = "station_key") val stationKey: String,
    @ColumnInfo(name = "station_name") val stationName: String,
    val brand: String,
    val address: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val fuel: String,
    @ColumnInfo(name = "price_millesimal") val priceMillesimal: Int,
    @ColumnInfo(name = "quantity_milli") val quantityMilli: Long,
    val unit: String,
    @ColumnInfo(name = "total_cents") val totalCents: Long,
    @ColumnInfo(name = "reference_price_millesimal") val referencePriceMillesimal: Int? = null,
    val notes: String? = null,
)
