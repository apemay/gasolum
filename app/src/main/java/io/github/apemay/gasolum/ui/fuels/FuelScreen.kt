// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.fuels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.ui.fuelLabel
import io.github.apemay.gasolum.ui.settings.SettingsViewModel
import io.github.apemay.gasolum.ui.settings.settingsViewModelFactory
import io.github.apemay.gasolum.ui.components.BackButton

private data class FuelCategory(val titleRes: Int, val fuels: List<FuelType>)

private val CATEGORIES = listOf(
    FuelCategory(
        R.string.fuel_section_gasoline,
        listOf(
            FuelType.GASOLINE_95_E5,
            FuelType.GASOLINE_95_E10,
            FuelType.GASOLINE_95_PREMIUM,
            FuelType.GASOLINE_98,
            FuelType.GASOLINE_95_E85,
            FuelType.GASOLINE_95_E25,
            FuelType.GASOLINE_98_E10,
            FuelType.GASOLINE_100,
            FuelType.GASOLINE_RENEWABLE,
        ),
    ),
    FuelCategory(
        R.string.fuel_section_diesel,
        listOf(FuelType.DIESEL_A, FuelType.DIESEL_PREMIUM, FuelType.DIESEL_RENEWABLE),
    ),
    FuelCategory(
        R.string.fuel_section_gas,
        listOf(
            FuelType.LPG,
            FuelType.CNG,
            FuelType.CNG_M3,
            FuelType.LNG,
            FuelType.BIOGAS_CNG,
            FuelType.BIOGAS_LNG,
        ),
    ),
    FuelCategory(
        R.string.fuel_section_other,
        listOf(FuelType.HYDROGEN),
    ),
)

/** Categorised multi-select of the fuels shown in the list and the map. */
@Composable
fun FuelScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val state by viewModel.state.collectAsState()
    val selected = state.settings.fuels
    var fuelLocked by remember { mutableStateOf(false) }

    fun toggle(fuel: FuelType) {
        fuelLocked = false
        if (fuel in selected && state.settings.vehicles.any { it.fuel == fuel }) {
            fuelLocked = true
            return
        }
        val next = when {
            fuel in selected && selected.size == 1 -> selected
            fuel in selected -> selected - fuel
            selected.size >= AppSettings.MAX_FUELS -> selected
            else -> selected + fuel
        }
        if (next != selected && !viewModel.setFuels(next)) fuelLocked = true
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, top = 4.dp)) {
            BackButton(onBack)
            Text(text = stringResource(R.string.fuel_screen_title), style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            text = stringResource(R.string.fuel_screen_hint, AppSettings.MAX_FUELS),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (fuelLocked) {
            Text(
                text = stringResource(R.string.fuel_vehicle_locked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        CATEGORIES.forEach { category ->
            Text(
                text = stringResource(category.titleRes).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
            )
            category.fuels.forEach { fuel ->
                val checked = fuel in selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { toggle(fuel) }
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 44.dp) {
                        Checkbox(checked = checked, onCheckedChange = { toggle(fuel) })
                    }
                    Text(
                        text = fuelLabel(fuel),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                    if (checked && fuel == selected.firstOrNull()) {
                        Text(
                            text = stringResource(R.string.fuel_primary),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
        }

        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onBack) {
                Text(stringResource(R.string.fuels_done))
            }
        }
    }
}
