// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.ui.fuelLabel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import io.github.apemay.gasolum.ui.formatDecimal
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.formatMoneyCents
import io.github.apemay.gasolum.ui.fuelUnitSuffix

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RefuelHistoryTab(
    entries: List<RefuelEntry>,
    vehicles: List<VehicleProfile>,
    onAddVehicle: () -> Unit,
    onManageVehicles: () -> Unit,
    onDuplicate: (RefuelEntry) -> Unit,
    onEdit: (RefuelEntry) -> Unit,
    onDelete: (RefuelEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var vehicleFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val filtered = remember(entries, vehicleFilter) {
        if (vehicleFilter == null) entries else entries.filter { it.vehicleId == vehicleFilter }
    }
    val vehicleNames = remember(vehicles) { vehicles.associate { it.id to it.name } }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vehicles_label),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (vehicles.isNotEmpty()) {
                        TextButton(onClick = onManageVehicles) {
                            Text(stringResource(R.string.vehicles_manage))
                        }
                    }
                    IconButton(onClick = onAddVehicle) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.vehicle_add),
                        )
                    }
                }
                if (vehicles.isEmpty()) {
                    Text(
                        text = stringResource(R.string.vehicles_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = vehicleFilter == null,
                            onClick = { vehicleFilter = null },
                            label = { Text(stringResource(R.string.refuel_all_vehicles)) },
                        )
                        vehicles.forEach { vehicle ->
                            FilterChip(
                                selected = vehicleFilter == vehicle.id,
                                onClick = { vehicleFilter = vehicle.id },
                                label = {
                                    Text(
                                        text = vehicle.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.widthIn(max = 200.dp),
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.refuel_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.refuel_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val totalCents = filtered.sumOf { it.totalCents }
            val totalQuantity = filtered.sumOf { it.quantityMilli }
            val commonUnit = filtered.map { it.unit }.distinct().singleOrNull()
            val commonFuel = filtered.map { it.fuel }.distinct().singleOrNull()
            val average = if (commonFuel != null && totalQuantity > 0) {
                (totalCents * 10000.0 / totalQuantity)
            } else {
                null
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryCard(
                    label = stringResource(R.string.refuel_total_spent),
                    value = "${formatMoneyCents(totalCents)} €",
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    label = stringResource(R.string.refuel_count),
                    value = filtered.size.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
            if (commonUnit != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SummaryCard(
                        label = stringResource(R.string.refuel_total_quantity),
                        value = stringResource(
                            R.string.refuel_quantity_value,
                            formatDecimal(totalQuantity / 1000.0, 2),
                            fuelUnitSuffix(commonUnit),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (average != null) {
                        SummaryCard(
                            label = stringResource(R.string.refuel_average_price),
                            value = stringResource(
                                R.string.refuel_price_value,
                                formatFuelPrice(average),
                                fuelUnitSuffix(commonUnit),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            MonthlySpendChart(filtered)
            Text(
                text = stringResource(R.string.refuel_history),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            filtered.forEachIndexed { index, entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val date = DateTimeFormatter.ofPattern("dd/MM/yyyy")
                        .format(Instant.ofEpochMilli(entry.filledAt).atZone(ZoneId.systemDefault()))
                    val vehicleName = entry.vehicleId?.let { vehicleNames[it] }
                        ?: stringResource(R.string.refuel_no_vehicle)
                    val notes = entry.notes
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$date · $vehicleName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = fuelLabel(entry.fuel),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = entry.stationName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!notes.isNullOrBlank()) {
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${formatMoneyCents(entry.totalCents)} €",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(
                                R.string.refuel_quantity_value,
                                formatDecimal(entry.quantityMilli / 1000.0, 2),
                                fuelUnitSuffix(entry.unit),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onDuplicate(entry) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = stringResource(R.string.refuel_duplicate),
                        )
                    }
                    IconButton(onClick = { onEdit(entry) }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.refuel_edit))
                    }
                    IconButton(onClick = { onDelete(entry) }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.refuel_delete))
                    }
                }
                if (index < filtered.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MonthlySpendChart(entries: List<RefuelEntry>) {
    val months = remember(entries) {
        val current = YearMonth.now()
        val formatter = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
        (5 downTo 0).map { offset ->
            val month = current.minusMonths(offset.toLong())
            val total = entries
                .filter {
                    val date = Instant.ofEpochMilli(it.filledAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    YearMonth.from(date) == month
                }
                .sumOf { it.totalCents }
            Triple(month, total, formatter.format(month.atDay(1)))
        }
    }
    val max = months.maxOfOrNull { it.second } ?: 0L
    if (max <= 0L) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.refuel_monthly_chart),
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(140.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            months.forEach { (_, total, label) ->
                val ratio = (total.toDouble() / max.toDouble()).toFloat()
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(18.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (total > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((80 * ratio).dp.coerceAtLeast(2.dp))
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                    ),
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
