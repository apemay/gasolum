// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.ui.components.BackButton
import io.github.apemay.gasolum.ui.fuelLabel
import java.util.UUID
import java.util.Locale
import kotlin.math.roundToInt
import io.github.apemay.gasolum.ui.formatDecimal
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.fuelQuantityUnit

@Composable
fun VehiclesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val state by viewModel.state.collectAsState()
    var editing by remember { mutableStateOf<VehicleProfile?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<VehicleProfile?>(null) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, end = 12.dp),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.vehicles_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }

        Text(
            text = stringResource(R.string.vehicles_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (state.settings.vehicles.isEmpty()) {
            Text(
                text = stringResource(R.string.vehicles_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            val activeId = state.settings.activeVehicle?.id
            state.settings.vehicles.sortedBy { if (it.id == activeId) 0 else 1 }.forEach { vehicle ->
                VehicleCard(
                    vehicle = vehicle,
                    active = vehicle.id == activeId,
                    onActivate = { viewModel.setActiveVehicle(vehicle.id) },
                    onEdit = { editing = vehicle },
                    onDelete = { deleting = vehicle },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }
        }

        Button(
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(
                text = stringResource(R.string.vehicle_add),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }

    if (creating || editing != null) {
        val current = editing
        VehicleDialog(
            initial = current,
            settings = state.settings,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { vehicle, makeActive ->
                viewModel.saveVehicle(vehicle, makeActive)
                creating = false
                editing = null
            },
        )
    }

    deleting?.let { vehicle ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.vehicle_delete_title)) },
            text = { Text(stringResource(R.string.vehicle_delete_body, vehicle.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteVehicle(vehicle.id)
                        deleting = null
                    },
                ) {
                    Text(stringResource(R.string.vehicle_delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.vehicle_cancel))
                }
            },
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: VehicleProfile,
    active: Boolean,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = { if (!active) onActivate() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
        ),
        border = if (active) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) else null,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            RadioButton(
                selected = active,
                onClick = { if (!active) onActivate() },
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = vehicle.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (active) {
                                Text(
                                    text = stringResource(R.string.vehicle_active),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                        Text(
                            text = vehicleDetails(vehicle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.vehicle_edit))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.vehicle_delete))
                    }
                }
                if (!active) {
                    TextButton(onClick = onActivate) {
                        Text(stringResource(R.string.vehicle_activate))
                    }
                }
            }
        }
    }
}

@Composable
private fun vehicleDetails(vehicle: VehicleProfile): String {
    val parts = buildList {
        add(fuelLabel(vehicle.fuel))
        vehicle.consumptionPer100Km?.let {
            add(stringResource(R.string.vehicle_consumption_summary, formatDecimal(it, 2), fuelQuantityUnit(vehicle.fuel)))
        }
        vehicle.tankAmount?.let {
            add(stringResource(R.string.vehicle_tank_summary, formatDecimal(it, 2), fuelQuantityUnit(vehicle.fuel)))
        }
    }
    return parts.joinToString(" · ")
}

@Composable
internal fun VehicleDialog(
    initial: VehicleProfile?,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (VehicleProfile, Boolean) -> Unit,
) {
    val fuelOptions = (FuelType.automotive + listOfNotNull(initial?.fuel))
        .distinct()
        .ifEmpty { listOf(FuelType.DIESEL_A) }
    val initialFuel = initial?.fuel?.takeIf { it in fuelOptions } ?: settings.primaryFuel
    val defaultName = stringResource(R.string.vehicle_default_name)
    val nameError = stringResource(R.string.vehicle_error_name)
    val numberError = stringResource(R.string.vehicle_error_number)
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: defaultName) }
    var fuel by remember(initial?.id) { mutableStateOf(initialFuel) }
    val isNew = initial == null
    var consumption by remember(initial?.id) {
        mutableStateOf(
            initial?.consumptionPer100Km?.let(::formatEditableNumber)
                ?: if (isNew) formatEditableNumber(6.5) else "",
        )
    }
    var tank by remember(initial?.id) {
        mutableStateOf(
            initial?.tankAmount?.let(::formatEditableNumber)
                ?: if (isNew) formatEditableNumber(50.0) else "",
        )
    }
    var usualFill by remember(initial?.id) {
        mutableStateOf(
            initial?.usualFillAmount?.let(::formatEditableNumber)
                ?: if (isNew) formatEditableNumber(VehicleProfile.DEFAULT_USUAL_FILL) else "",
        )
    }
    var reference by remember(initial?.id) {
        mutableStateOf(initial?.referencePriceMillesimal?.let(::formatPriceInput).orEmpty())
    }
    var makeActive by remember(initial?.id) {
        mutableStateOf(initial == null || initial.id == settings.activeVehicle?.id || settings.vehicles.isEmpty())
    }
    var showFuelMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val isCurrentActive = initial?.id != null && initial.id == settings.activeVehicle?.id
    val canChangeActive = initial == null || !isCurrentActive
    val unit = fuelQuantityUnit(fuel)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(
                        if (initial == null) R.string.vehicle_add_title else R.string.vehicle_edit_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(stringResource(R.string.vehicle_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.vehicle_fuel),
                    style = MaterialTheme.typography.labelLarge,
                )
                androidx.compose.foundation.layout.Box {
                    OutlinedButton(
                        onClick = { showFuelMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(fuelLabel(fuel))
                    }
                    DropdownMenu(
                        expanded = showFuelMenu,
                        onDismissRequest = { showFuelMenu = false },
                    ) {
                        fuelOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(fuelLabel(option)) },
                                onClick = {
                                    fuel = option
                                    showFuelMenu = false
                                },
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(
                        if (isCurrentActive || makeActive) {
                            R.string.vehicle_fuel_hint_active
                        } else {
                            R.string.vehicle_fuel_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NumberStepperField(
                    value = consumption,
                    onValueChange = { consumption = it; error = null },
                    label = stringResource(R.string.vehicle_consumption, unit),
                    step = 0.1,
                )
                NumberStepperField(
                    value = tank,
                    onValueChange = { tank = it; error = null },
                    label = stringResource(R.string.vehicle_tank, unit),
                    step = 1.0,
                )
                NumberStepperField(
                    value = usualFill,
                    onValueChange = { usualFill = it; error = null },
                    label = stringResource(R.string.vehicle_usual_fill, unit),
                    step = 1.0,
                )
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it; error = null },
                    label = { Text(stringResource(R.string.vehicle_reference, unit)) },
                    supportingText = { Text(stringResource(R.string.vehicle_reference_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (canChangeActive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.vehicle_make_active),
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = makeActive,
                            onCheckedChange = { makeActive = it },
                        )
                    }
                }
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.vehicle_cancel))
                    }
                    Button(
                        onClick = {
                            val cleanedName = name.trim()
                            if (cleanedName.isEmpty()) {
                                error = nameError
                                return@Button
                            }
                            val consumptionValue = parseOptionalNumber(consumption)
                            val tankValue = parseOptionalNumber(tank)
                            val usualValue = parseOptionalNumber(usualFill)
                            val referenceValue = parseOptionalPrice(reference)
                            if (
                                consumption.isNotBlank() && (consumptionValue == null || consumptionValue <= 0) ||
                                tank.isNotBlank() && (tankValue == null || tankValue <= 0) ||
                                usualFill.isNotBlank() && (usualValue == null || usualValue <= 0) ||
                                reference.isNotBlank() && (referenceValue == null || referenceValue <= 0)
                            ) {
                                error = numberError
                                return@Button
                            }
                            onSave(
                                VehicleProfile(
                                    id = initial?.id ?: UUID.randomUUID().toString(),
                                    name = cleanedName,
                                    fuel = fuel,
                                    consumptionPer100Km = consumptionValue,
                                    tankAmount = tankValue,
                                    usualFillAmount = usualValue,
                                    referencePriceMillesimal = referenceValue,
                                ),
                                canChangeActive && makeActive,
                            )
                        },
                    ) {
                        Text(stringResource(R.string.vehicle_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberStepperField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    step: Double,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onValueChange(adjustNumber(value, -step)) }) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        IconButton(onClick = { onValueChange(adjustNumber(value, step)) }) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

private fun adjustNumber(raw: String, delta: Double): String {
    val current = parseOptionalNumber(raw) ?: 0.0
    return formatEditableNumber((current + delta).coerceAtLeast(0.0))
}

private fun parseOptionalNumber(raw: String): Double? =
    raw.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()

private fun parseOptionalPrice(raw: String): Int? {
    val value = parseOptionalNumber(raw) ?: return null
    return (value * 1000).roundToInt()
}

private fun formatEditableNumber(value: Double): String = formatDecimal(value, 2)

private fun formatPriceInput(millesimal: Int): String = formatFuelPrice(millesimal)
