// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelType

/** Localised, human-readable name of a fuel. */
@Composable
fun fuelLabel(fuel: FuelType): String = when (fuel) {
    FuelType.GASOLINE_95_E5 -> stringResource(R.string.fuel_gasoline_95_e5)
    FuelType.GASOLINE_95_E10 -> stringResource(R.string.fuel_gasoline_95_e10)
    FuelType.GASOLINE_95_PREMIUM -> stringResource(R.string.fuel_gasoline_95_premium)
    FuelType.GASOLINE_95_E85 -> stringResource(R.string.fuel_e85)
    FuelType.GASOLINE_95_E25 -> stringResource(R.string.fuel_gasoline_95_e25)
    FuelType.GASOLINE_98 -> stringResource(R.string.fuel_gasoline_98)
    FuelType.GASOLINE_98_E10 -> stringResource(R.string.fuel_gasoline_98_e10)
    FuelType.GASOLINE_100 -> stringResource(R.string.fuel_gasoline_100)
    FuelType.GASOLINE_RENEWABLE -> stringResource(R.string.fuel_gasoline_renewable)
    FuelType.DIESEL_A -> stringResource(R.string.fuel_diesel_a)
    FuelType.DIESEL_PREMIUM -> stringResource(R.string.fuel_diesel_premium)
    FuelType.DIESEL_B -> stringResource(R.string.fuel_diesel_b)
    FuelType.DIESEL_C -> stringResource(R.string.fuel_diesel_c)
    FuelType.DIESEL_RENEWABLE -> stringResource(R.string.fuel_diesel_renewable)
    FuelType.LPG -> stringResource(R.string.fuel_lpg)
    FuelType.CNG -> stringResource(R.string.fuel_cng)
    FuelType.CNG_M3 -> stringResource(R.string.fuel_cng_m3)
    FuelType.LNG -> stringResource(R.string.fuel_lng)
    FuelType.HYDROGEN -> stringResource(R.string.fuel_hydrogen)
    FuelType.ADBLUE -> stringResource(R.string.fuel_adblue)
    FuelType.BIODIESEL -> stringResource(R.string.fuel_biodiesel)
    FuelType.BIOETHANOL -> stringResource(R.string.fuel_bioethanol)
    FuelType.BIOGAS_CNG -> stringResource(R.string.fuel_biogas_cng)
    FuelType.BIOGAS_LNG -> stringResource(R.string.fuel_biogas_lng)
}

/** Small pill that distinguishes the primary fuel in the selection lists. */
@Composable
fun PrimaryFuelBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.fuel_primary),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
