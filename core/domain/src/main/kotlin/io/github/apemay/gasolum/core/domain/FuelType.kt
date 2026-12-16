/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import kotlinx.serialization.Serializable

/**
 * Canonical fuel catalogue, independent of how each official source names them.
 * Anything not listed here is ignored during normalization.
 *
 * Gases are split by the unit they are sold in: CNG is sold by mass (kg) in some
 * countries and by volume (m³) in others. Keeping them as separate canonical
 * types prevents sorting or price tiers from comparing €/kg with €/m³.
 */
@Serializable
enum class FuelType(val id: String, val isAutomotive: Boolean) {
    GASOLINE_95_E5("gasoline_95_e5", true),
    GASOLINE_95_E10("gasoline_95_e10", true),
    GASOLINE_95_PREMIUM("gasoline_95_premium", true),
    GASOLINE_95_E85("gasoline_95_e85", true),
    GASOLINE_95_E25("gasoline_95_e25", true),
    GASOLINE_98("gasoline_98", true),
    GASOLINE_98_E10("gasoline_98_e10", true),
    GASOLINE_100("gasoline_100", true),
    GASOLINE_RENEWABLE("gasoline_renewable", true),
    DIESEL_A("diesel_a", true),
    DIESEL_PREMIUM("diesel_premium", true),
    DIESEL_B("diesel_b", false),
    DIESEL_C("diesel_c", false),
    DIESEL_RENEWABLE("diesel_renewable", true),
    LPG("lpg", true),
    CNG("cng", true),
    CNG_M3("cng_m3", true),
    LNG("lng", true),
    HYDROGEN("hydrogen", true),
    ADBLUE("adblue", false),
    BIODIESEL("biodiesel", false),
    BIOETHANOL("bioethanol", false),
    BIOGAS_CNG("biogas_cng", true),
    BIOGAS_LNG("biogas_lng", true),
    ;

    companion object {
        private val byId = entries.associateBy(FuelType::id)

        fun fromId(id: String): FuelType? = byId[id]

        /** Fuels offered in the UI filters. */
        val automotive: List<FuelType> = entries.filter(FuelType::isAutomotive)
    }
}
