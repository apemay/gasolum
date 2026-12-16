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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefuelDialog(
    station: Station? = null,
    initial: RefuelEntry? = null,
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
                ?.let(::formatPrice).orEmpty(),
        )
    }
    var quantityText by remember(initial?.id) {
        mutableStateOf(initial?.quantityMilli?.let(::formatQuantity).orEmpty())
    }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var filledAt by remember(initial?.id) { mutableStateOf(initial?.filledAt ?: System.currentTimeMillis()) }
    var showDate by remember { mutableStateOf(false) }
    var showFuelMenu by remember { mutableStateOf(false) }
    var showVehicleMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val unit = fuel.defaultPriceUnit
    val price = parseOptionalPrice(priceText)
    val quantity = parseOptionalNumber(quantityText)?.let { (it * 1000).roundToLong() }
    val totalCents = if (price != null && quantity != null) FuelMoney.totalCents(price, quantity) else null
    val quantityError = stringResource(R.string.refuel_quantity_invalid)
    val priceError = stringResource(R.string.refuel_price_invalid)

    fun chooseFuel(other: FuelType) {
        fuel = other
        showFuelMenu = false
        if (station != null) {
            station.priceOf(other)?.price?.value?.let { priceText = formatPrice(it) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(
                        if (initial == null) R.string.refuel_new_title else R.string.refuel_edit_title,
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
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it; error = null },
                    label = { Text(stringResource(R.string.refuel_quantity, quantityUnit(unit))) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text(stringResource(R.string.refuel_price, quantityUnit(unit))) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(
                        R.string.refuel_total_value,
                        totalCents?.let { formatCents(it) } ?: "—",
                    ),
                    style = MaterialTheme.typography.titleSmall,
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
                            val parsedQuantity = parseOptionalNumber(quantityText)
                            if (parsedQuantity == null || parsedQuantity <= 0) {
                                error = quantityError
                                return@Button
                            }
                            if (parsedPrice == null || parsedPrice <= 0) {
                                error = priceError
                                return@Button
                            }
                            val quantityMilli = (parsedQuantity * 1000).roundToLong()
                            val source = station
                            val entry = RefuelEntry(
                                id = initial?.id ?: 0,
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
                                totalCents = FuelMoney.totalCents(parsedPrice, quantityMilli),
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

private fun parseOptionalNumber(raw: String): Double? =
    raw.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()

private fun parseOptionalPrice(raw: String): Int? {
    val value = parseOptionalNumber(raw) ?: return null
    return (value * 1000).roundToInt().takeIf { it > 0 }
}

private fun formatNumber(value: Double): String =
    String.format(Locale.getDefault(), "%.2f", value).trimEnd('0').trimEnd('.', ',')

private fun formatQuantity(milli: Long): String = formatNumber(milli / 1000.0)

private fun formatPrice(millesimal: Int): String =
    String.format(Locale.getDefault(), "%.3f", millesimal / 1000.0)

private fun formatCents(cents: Long): String =
    String.format(Locale.getDefault(), "%.2f", cents / 100.0)

private fun quantityUnit(unit: PriceUnit): String = when (unit) {
    PriceUnit.LITRE -> "l"
    PriceUnit.KILOGRAM -> "kg"
    PriceUnit.CUBIC_METRE -> "m³"
    PriceUnit.KILOWATT_HOUR -> "kWh"
}

private fun Long.toUtcDateMillis(): Long =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDateWithTime(reference: Long): Long {
    val date = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
    val time: LocalTime = Instant.ofEpochMilli(reference).atZone(ZoneId.systemDefault()).toLocalTime()
    return date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
