/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import kotlinx.serialization.Serializable

/**
 * A user vehicle. The app keeps one active vehicle at a time; its fuel is the
 * global primary fuel used for routes, sorting and savings calculations.
 *
 * Consumption is expressed in the fuel's own unit per 100 km: L/100 km for
 * petrol/diesel, kg/100 km for CNG/LNG/H₂ and m³/100 km for CNG sold by volume.
 */
@Serializable
data class VehicleProfile(
    val id: String,
    val name: String,
    val fuel: FuelType,
    val consumptionPer100Km: Double? = null,
    val tankAmount: Double? = null,
    val usualFillAmount: Double? = null,
    val referencePriceMillesimal: Int? = null,
) {
    companion object {
        /** Default "usual fill" quantity when no active vehicle overrides it. */
        const val DEFAULT_USUAL_FILL = 45.0
    }
}
