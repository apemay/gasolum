// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelMoney
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.core.domain.officialName
import io.github.apemay.gasolum.ui.fuelLabel
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import io.github.apemay.gasolum.ui.formatFixedDecimal
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.formatMoneyCents
import io.github.apemay.gasolum.ui.fuelUnitSuffix

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefuelDialog(
    station: Station? = null,
    initial: RefuelEntry? = null,
    duplicate: Boolean = false,
    vehicles: List<VehicleProfile>,
    activeVehicle: VehicleProfile?,
    onDismiss: () -> Unit,
    onSave: (RefuelEntry) -> Unit,
) {
    val stationPrices = station?.prices
        ?.map { it.fuel }
        ?.filter { it.isAutomotive }
        ?.distinct()
        .orEmpty()
    val fuelOptions = stationPrices.ifEmpty {
        listOfNotNull(initial?.fuel, activeVehicle?.fuel, vehicles.firstOrNull()?.fuel)
            .distinct()
            .ifEmpty { listOf(FuelType.DIESEL_A) }
    }.let { options -> (options + listOfNotNull(initial?.fuel)).distinct() }
    val stationTitle = station?.officialName() ?: initial?.stationName.orEmpty()
    val initialVehicleId = initial?.vehicleId?.takeIf { id -> vehicles.any { it.id == id } }
        ?: activeVehicle?.id?.takeIf { id -> vehicles.any { it.id == id } }
    var fuel by remember(initial?.id, station?.id) {
        mutableStateOf(
            initial?.fuel?.takeIf { it in fuelOptions }
                ?: activeVehicle?.fuel?.takeIf { it in fuelOptions }
                ?: fuelOptions.first(),
        )
    }
    var selectedVehicleId by remember(initial?.id, station?.id) { mutableStateOf(initialVehicleId) }
    var priceText by remember(initial?.id, station?.id) {
        mutableStateOf(
            (initial?.priceMillesimal ?: station?.priceOf(fuel)?.price?.value)
                ?.let(::formatFuelPrice).orEmpty(),
        )
    }
    val defaultQuantity = activeVehicle?.usualFillAmount?.takeIf { it > 0 } ?: VehicleProfile.DEFAULT_USUAL_FILL
    var quantityText by remember(initial?.id) {
        mutableStateOf(
            initial?.quantityMilli?.let(::formatQuantity)
                ?: formatFixedDecimal(defaultQuantity, 2),
        )
    }
    var totalText by remember(initial?.id) {
        mutableStateOf(
            initial?.totalCents?.takeIf { it > 0 }?.let(::formatMoneyCents)
                ?: parseOptionalPrice(priceText)?.let { price ->
                    formatMoneyCents(
                        FuelMoney.totalCents(price, (defaultQuantity * 1000).roundToLong()),
                    )
                }.orEmpty(),
        )
    }
    var amountMode by remember(initial?.id) { mutableStateOf(RefuelAmountMode.QUANTITY) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var filledAt by remember(initial?.id) { mutableLongStateOf(initial?.filledAt ?: System.currentTimeMillis()) }
    var showDate by remember { mutableStateOf(false) }
    var showFuelMenu by remember { mutableStateOf(false) }
    var showVehicleMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val unit = fuel.defaultPriceUnit
    val quantityError = stringResource(R.string.refuel_quantity_invalid)
    val priceError = stringResource(R.string.refuel_price_invalid)
    val totalError = stringResource(R.string.refuel_total_invalid)

    fun recalculatedTotal(quantityRaw: String, priceRaw: String): String {
        val parsedPrice = parseOptionalPrice(priceRaw) ?: return ""
        val parsedQuantity = parseOptionalNumber(quantityRaw)?.takeIf { it > 0 } ?: return ""
        val quantityMilli = (parsedQuantity * 1000).roundToLong()
        return formatMoneyCents(FuelMoney.totalCents(parsedPrice, quantityMilli))
    }

    fun recalculatedQuantity(totalRaw: String, priceRaw: String): String {
        val parsedPrice = parseOptionalPrice(priceRaw) ?: return ""
        val parsedTotal = parseOptionalCents(totalRaw) ?: return ""
        val quantityMilli = (parsedTotal * 10_000.0 / parsedPrice).roundToLong()
        return quantityMilli.takeIf { it > 0 }?.let(::formatQuantity).orEmpty()
    }

    fun chooseFuel(other: FuelType) {
        fuel = other
        showFuelMenu = false
        if (station != null) {
            station.priceOf(other)?.price?.value?.let { newPrice ->
                val formatted = formatFuelPrice(newPrice)
                priceText = formatted
                if (amountMode == RefuelAmountMode.QUANTITY) {
                    totalText = recalculatedTotal(quantityText, formatted)
                } else {
                    quantityText = recalculatedQuantity(totalText, formatted)
                }
            }
        }
    }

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
                        if (initial == null || duplicate) R.string.refuel_new_title else R.string.refuel_edit_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stationTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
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
                                    onClick = { chooseFuel(option) },
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showVehicleMenu = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                vehicles.firstOrNull { it.id == selectedVehicleId }?.name
                                    ?: stringResource(R.string.refuel_no_vehicle),
                            )
                        }
                        DropdownMenu(
                            expanded = showVehicleMenu,
                            onDismissRequest = { showVehicleMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.refuel_no_vehicle)) },
                                onClick = {
                                    selectedVehicleId = null
                                    showVehicleMenu = false
                                },
                            )
                            vehicles.forEach { vehicle ->
                                DropdownMenuItem(
                                    text = { Text(vehicle.name) },
                                    onClick = {
                                        selectedVehicleId = vehicle.id
                                        showVehicleMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showDate = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            R.string.refuel_date_value,
                            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())
                                .format(Instant.ofEpochMilli(filledAt).atZone(ZoneId.systemDefault())),
                        ),
                    )
                }
                RefuelNumberStepperField(
                    value = priceText,
                    onValueChange = { newPrice ->
                        priceText = newPrice
                        error = null
                        if (amountMode == RefuelAmountMode.QUANTITY) {
                            totalText = recalculatedTotal(quantityText, newPrice)
                        } else {
                            quantityText = recalculatedQuantity(totalText, newPrice)
                        }
                    },
                    label = stringResource(R.string.refuel_price, fuelUnitSuffix(unit)),
                    step = 0.001,
                    decimals = 3,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = amountMode == RefuelAmountMode.QUANTITY,
                        onClick = {
                            amountMode = RefuelAmountMode.QUANTITY
                            error = null
                            totalText = recalculatedTotal(quantityText, priceText)
                        },
                        label = { Text(stringResource(R.string.refuel_mode_quantity)) },
                    )
                    FilterChip(
                        selected = amountMode == RefuelAmountMode.TOTAL,
                        onClick = {
                            amountMode = RefuelAmountMode.TOTAL
                            error = null
                            quantityText = recalculatedQuantity(totalText, priceText)
                        },
                        label = { Text(stringResource(R.string.refuel_mode_total)) },
                    )
                }
                Text(
                    text = stringResource(R.string.refuel_amount_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RefuelNumberStepperField(
                    value = quantityText,
                    onValueChange = { newQuantity ->
                        quantityText = newQuantity
                        error = null
                        totalText = recalculatedTotal(newQuantity, priceText)
                    },
                    label = stringResource(R.string.refuel_quantity, fuelUnitSuffix(unit)),
                    step = 1.0,
                    decimals = 2,
                    enabled = amountMode == RefuelAmountMode.QUANTITY,
                )
                RefuelNumberStepperField(
                    value = totalText,
                    onValueChange = { newTotal ->
                        totalText = newTotal
                        error = null
                        quantityText = recalculatedQuantity(newTotal, priceText)
                    },
                    label = stringResource(R.string.refuel_total),
                    step = 1.0,
                    decimals = 2,
                    enabled = amountMode == RefuelAmountMode.TOTAL,
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.refuel_notes)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.refuel_cancel))
                    }
                    Button(
                        onClick = {
                            val parsedPrice = parseOptionalPrice(priceText)
                            if (parsedPrice == null || parsedPrice <= 0) {
                                error = priceError
                                return@Button
                            }
                            val enteredQuantity = parseOptionalNumber(quantityText)
                            val enteredTotal = parseOptionalCents(totalText)
                            val quantityMilli: Long
                            val totalCents: Long
                            when (amountMode) {
                                RefuelAmountMode.QUANTITY -> {
                                    if (enteredQuantity == null || enteredQuantity <= 0) {
                                        error = quantityError
                                        return@Button
                                    }
                                    quantityMilli = (enteredQuantity * 1000).roundToLong()
                                    totalCents = FuelMoney.totalCents(parsedPrice, quantityMilli)
                                }
                                RefuelAmountMode.TOTAL -> {
                                    if (enteredTotal == null) {
                                        error = totalError
                                        return@Button
                                    }
                                    quantityMilli = (enteredTotal * 10_000.0 / parsedPrice).roundToLong()
                                    if (quantityMilli <= 0) {
                                        error = totalError
                                        return@Button
                                    }
                                    totalCents = enteredTotal
                                }
                            }
                            val source = station
                            val entry = RefuelEntry(
                                id = if (duplicate) 0 else initial?.id ?: 0,
                                vehicleId = selectedVehicleId,
                                filledAt = filledAt,
                                stationKey = source?.let { "${it.id.country.isoCode}:${it.id.sourceId}" }
                                    ?: initial?.stationKey.orEmpty(),
                                stationName = source?.officialName() ?: initial?.stationName.orEmpty(),
                                brand = source?.brand ?: initial?.brand.orEmpty(),
                                address = source?.address ?: initial?.address.orEmpty(),
                                city = source?.city ?: initial?.city.orEmpty(),
                                latitude = source?.location?.latitude ?: initial?.latitude ?: 0.0,
                                longitude = source?.location?.longitude ?: initial?.longitude ?: 0.0,
                                fuel = fuel,
                                priceMillesimal = parsedPrice,
                                quantityMilli = quantityMilli,
                                unit = unit,
                                totalCents = totalCents,
                                referencePriceMillesimal = initial?.referencePriceMillesimal,
                                notes = notes.trim().takeIf { it.isNotEmpty() },
                            )
                            onSave(entry)
                        },
                    ) {
                        Text(stringResource(R.string.refuel_save))
                    }
                }
            }
        }
    }

    if (showDate) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = filledAt.toUtcDateMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selected ->
                            filledAt = selected.toLocalDateWithTime(filledAt)
                        }
                        showDate = false
                    },
                ) {
                    Text(stringResource(R.string.refuel_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) {
                    Text(stringResource(R.string.refuel_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private enum class RefuelAmountMode { QUANTITY, TOTAL }


@Composable
private fun RefuelNumberStepperField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    step: Double,
    decimals: Int,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onValueChange(adjustStepperNumber(value, -step, decimals)) },
            enabled = enabled,
        ) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        IconButton(
            onClick = { onValueChange(adjustStepperNumber(value, step, decimals)) },
            enabled = enabled,
        ) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

private fun adjustStepperNumber(raw: String, delta: Double, decimals: Int): String {
    val current = parseOptionalNumber(raw) ?: 0.0
    return formatStepperNumber((current + delta).coerceAtLeast(0.0), decimals)
}

private fun formatStepperNumber(value: Double, decimals: Int): String = formatFixedDecimal(value, decimals)

private fun parseOptionalNumber(raw: String): Double? =
    raw.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()

private fun parseOptionalPrice(raw: String): Int? {
    val value = parseOptionalNumber(raw) ?: return null
    return (value * 1000).roundToInt().takeIf { it > 0 }
}

private fun parseOptionalCents(raw: String): Long? {
    val value = parseOptionalNumber(raw) ?: return null
    return (value * 100).roundToLong().takeIf { it > 0 }
}

private fun formatQuantity(milli: Long): String = formatFixedDecimal(milli / 1000.0, 2)

private fun Long.toUtcDateMillis(): Long =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDateWithTime(reference: Long): Long {
    val date = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
    val time: LocalTime = Instant.ofEpochMilli(reference).atZone(ZoneId.systemDefault()).toLocalTime()
    return date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
