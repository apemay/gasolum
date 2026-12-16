/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Estimated saving for a purchase of [quantity] units at a station. */
data class SavingsEstimate(
    val priceDifferenceMillesimal: Int,
    val quantity: Double,
    val grossCents: Long,
    val detourCostCents: Long?,
    val netCents: Long?,
)

/** Money helpers used by refuel records and savings calculations. */
object FuelMoney {
    /** Total price in cents for [quantityMilli] units at [priceMillesimal] €/unit. */
    fun totalCents(priceMillesimal: Int, quantityMilli: Long): Long =
        BigDecimal.valueOf(priceMillesimal.toLong())
            .multiply(BigDecimal.valueOf(quantityMilli))
            .movePointLeft(4)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

    /**
     * Compares a station against a reference price, optionally charging the
     * extra fuel consumed by a detour. The detour distance is the total extra
     * distance returned by BRouter (out and back); it must not be doubled.
     */
    fun savings(
        priceMillesimal: Int,
        referenceMillesimal: Int,
        quantityMilli: Long,
        consumptionPer100Km: Double? = null,
        detourDistanceMetres: Int? = null,
    ): SavingsEstimate? {
        if (quantityMilli <= 0) return null
        val gross = BigDecimal.valueOf((referenceMillesimal - priceMillesimal).toLong())
            .multiply(BigDecimal.valueOf(quantityMilli))
            .movePointLeft(4)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        val detourCost = if (
            consumptionPer100Km != null &&
            consumptionPer100Km > 0 &&
            detourDistanceMetres != null &&
            detourDistanceMetres > 0
        ) {
            val extraKm = BigDecimal.valueOf(detourDistanceMetres.toLong()).movePointLeft(3)
            val fuelUsed = extraKm
                .multiply(BigDecimal.valueOf(consumptionPer100Km))
                .movePointLeft(2)
            fuelUsed
                .multiply(BigDecimal.valueOf(priceMillesimal.toLong()))
                .movePointLeft(1)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } else {
            null
        }
        return SavingsEstimate(
            priceDifferenceMillesimal = referenceMillesimal - priceMillesimal,
            quantity = quantityMilli / 1000.0,
            grossCents = gross,
            detourCostCents = detourCost,
            netCents = detourCost?.let { gross - it },
        )
    }
}
