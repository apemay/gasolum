/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

/**
 * Canonical fuel catalogue, independent of how each official source names them.
 * Anything not listed here is ignored during normalization.
 */
enum class FuelType(val id: String, val isAutomotive: Boolean) {
    GASOLINE_95_E5("gasoline_95_e5", true),
    GASOLINE_95_E10("gasoline_95_e10", true),
    GASOLINE_95_PREMIUM("gasoline_95_premium", true),
    GASOLINE_95_E85("gasoline_95_e85", true),
    GASOLINE_98("gasoline_98", true),
    DIESEL_A("diesel_a", true),
    DIESEL_PREMIUM("diesel_premium", true),
    DIESEL_B("diesel_b", true),
    DIESEL_C("diesel_c", false),
    LPG("lpg", true),
    CNG("cng", true),
    LNG("lng", true),
    HYDROGEN("hydrogen", true),
    ADBLUE("adblue", false),
    BIODIESEL("biodiesel", false),
    BIOETHANOL("bioethanol", false),
    FUEL_OIL("fuel_oil", false),
    ;

    companion object {
        private val byId = entries.associateBy(FuelType::id)

        fun fromId(id: String): FuelType? = byId[id]

        /** Fuels offered in the UI filters. */
        val automotive: List<FuelType> = entries.filter(FuelType::isAutomotive)
    }
}
