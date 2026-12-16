/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Unit in which a price is published. Portugal mixes several. */
enum class PriceUnit { LITRE, KILOGRAM, CUBIC_METRE, KILOWATT_HOUR }

/**
 * Unit in which each source publishes a fuel by default. Spain publishes LPG
 * in €/L and CNG/LNG/H₂ in €/kg; Portugal mixes them and its own mapping
 * decides the unit.
 */
val FuelType.defaultPriceUnit: PriceUnit
    get() = when (this) {
        FuelType.CNG_M3 -> PriceUnit.CUBIC_METRE
        FuelType.CNG, FuelType.LNG, FuelType.HYDROGEN,
        FuelType.BIOGAS_CNG, FuelType.BIOGAS_LNG,
        -> PriceUnit.KILOGRAM
        FuelType.GASOLINE_95_E85, FuelType.DIESEL_A, FuelType.DIESEL_B,
        FuelType.DIESEL_C, FuelType.DIESEL_PREMIUM, FuelType.GASOLINE_95_E5,
        FuelType.GASOLINE_95_E10, FuelType.GASOLINE_95_PREMIUM,
        FuelType.GASOLINE_95_E25, FuelType.GASOLINE_98, FuelType.GASOLINE_98_E10,
        FuelType.GASOLINE_100, FuelType.GASOLINE_RENEWABLE, FuelType.DIESEL_RENEWABLE,
        FuelType.LPG, FuelType.ADBLUE,
        FuelType.BIODIESEL, FuelType.BIOETHANOL,
        -> PriceUnit.LITRE
    }

/**
 * Price in thousandths of a euro (1,599 € -> 1599). Always an integer: `Double`
 * for money ends up off by a cent when comparing and sorting.
 */
@JvmInline
value class PriceMillesimal(val value: Int) {

    init {
        require(value >= 0) { "Price cannot be negative: $value" }
    }

    fun toEuros(): BigDecimal = BigDecimal(value).movePointLeft(3)

    companion object {
        private val EMPTY_MARKERS = setOf("-", "N/A", "NA", "NAN", "NULL")

        /**
         * Parses the formats published by the three sources:
         * `"1,599"` (ES/PT), `"1.863"` (FR), `"1,599 €"` (PT) and `""`/`"-"` (no data).
         *
         * @param decimalSeparator decimal separator used by the source.
         */
        fun parse(raw: String?, decimalSeparator: Char = ','): PriceMillesimal? {
            val cleaned = raw
                ?.replace("\u00A0", "")
                ?.removeSuffix("€")
                ?.trim()
                ?.replace(" ", "")
                ?: return null
            if (cleaned.isEmpty()) return null
            if (cleaned.uppercase() in EMPTY_MARKERS) return null
            val normalized = cleaned.replace(decimalSeparator, '.')
            if (normalized.count { it == '.' } > 1) return null
            val euros = normalized.toBigDecimalOrNull() ?: return null
            if (euros < BigDecimal.ZERO) return null
            val millesimal = euros.movePointRight(3).setScale(0, RoundingMode.HALF_UP)
            return if (millesimal > Int.MAX_VALUE.toBigDecimal()) null else PriceMillesimal(millesimal.toInt())
        }
    }
}
