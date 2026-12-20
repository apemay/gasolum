/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Fuel prices are always stored as thousandths of a euro per unit. */
fun formatFuelPrice(millesimal: Int): String =
    String.format(Locale.getDefault(), "%.3f", millesimal / 1_000.0)

fun formatFuelPrice(millesimal: Double): String =
    String.format(Locale.getDefault(), "%.3f", millesimal / 1_000.0)

fun formatMoneyCents(cents: Long): String =
    String.format(Locale.getDefault(), "%.2f", cents / 100.0)

fun formatDecimal(value: Double, decimals: Int): String =
    String.format(Locale.getDefault(), "%.${decimals}f", value)
        .trimEnd('0')
        .trimEnd('.', ',')

/** Fixed number of decimals, including trailing zeros (e.g. 45.00). */
fun formatFixedDecimal(value: Double, decimals: Int): String =
    String.format(Locale.getDefault(), "%.${decimals}f", value)

fun fuelUnitSuffix(unit: PriceUnit): String = when (unit) {
    PriceUnit.LITRE -> "l"
    PriceUnit.KILOGRAM -> "kg"
    PriceUnit.CUBIC_METRE -> "m³"
    PriceUnit.KILOWATT_HOUR -> "kWh"
}

fun fuelQuantityUnit(fuel: FuelType): String = fuelUnitSuffix(fuel.defaultPriceUnit)

fun formatDistance(metres: Double): String =
    if (metres < 1_000) "${metres.toInt()} m"
    else String.format(Locale.getDefault(), "%.1f km", metres / 1_000)

fun formatDistance(metres: Int): String = formatDistance(metres.toDouble())

fun formatDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

fun formatDateTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))

