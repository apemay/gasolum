// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelType

/** Localised, human-readable name of a fuel. */
@Composable
fun fuelLabel(fuel: FuelType): String = when (fuel) {
    FuelType.GASOLINE_95_E5 -> stringResource(R.string.fuel_gasoline_95_e5)
    FuelType.GASOLINE_95_E10 -> stringResource(R.string.fuel_gasoline_95_e10)
    FuelType.GASOLINE_95_PREMIUM -> stringResource(R.string.fuel_gasoline_95_premium)
    FuelType.GASOLINE_98 -> stringResource(R.string.fuel_gasoline_98)
    FuelType.GASOLINE_95_E85 -> stringResource(R.string.fuel_e85)
    FuelType.DIESEL_A -> stringResource(R.string.fuel_diesel_a)
    FuelType.DIESEL_PREMIUM -> stringResource(R.string.fuel_diesel_premium)
    FuelType.DIESEL_B -> stringResource(R.string.fuel_diesel_b)
    FuelType.DIESEL_C -> stringResource(R.string.fuel_diesel_c)
    FuelType.LPG -> stringResource(R.string.fuel_lpg)
    FuelType.CNG -> stringResource(R.string.fuel_cng)
    FuelType.LNG -> stringResource(R.string.fuel_lng)
    FuelType.HYDROGEN -> stringResource(R.string.fuel_hydrogen)
    FuelType.ADBLUE -> stringResource(R.string.fuel_adblue)
    FuelType.BIODIESEL -> stringResource(R.string.fuel_biodiesel)
    FuelType.BIOETHANOL -> stringResource(R.string.fuel_bioethanol)
    FuelType.FUEL_OIL -> stringResource(R.string.fuel_oil)
}
