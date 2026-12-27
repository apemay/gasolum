// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ContextualFlowRow
import androidx.compose.foundation.layout.ContextualFlowRowOverflow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import io.github.apemay.gasolum.ui.formatDate
import io.github.apemay.gasolum.ui.formatFixedDecimal
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.formatMoneyCents
import io.github.apemay.gasolum.ui.fuelUnitSuffix

@Suppress("DEPRECATION")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RefuelHistoryTab(
    entries: List<RefuelEntry>,
    vehicles: List<VehicleProfile>,
    onManageVehicles: () -> Unit,
    onDuplicate: (RefuelEntry) -> Unit,
    onEdit: (RefuelEntry) -> Unit,
    onDelete: (RefuelEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vehicleFilterSaver = listSaver<Set<String>, String>(
        save = { it.toList() },
        restore = { it.toSet() },
    )
    var selectedVehicleIds by rememberSaveable(stateSaver = vehicleFilterSaver) {
        mutableStateOf(emptySet())
    }
    var vehicleMaxLines by rememberSaveable { mutableIntStateOf(3) }
    val availableVehicleIds = remember(vehicles) { vehicles.map { it.id }.toSet() }
    val activeVehicleIds = remember(selectedVehicleIds, availableVehicleIds) {
        selectedVehicleIds.filterTo(mutableSetOf()) { it in availableVehicleIds }
    }
    val allVehiclesSelected = activeVehicleIds.isEmpty()
    val filtered = remember(entries, activeVehicleIds) {
        if (activeVehicleIds.isEmpty()) {
            entries
        } else {
            entries.filter { it.vehicleId in activeVehicleIds }
        }
    }
    val vehicleNames = remember(vehicles) { vehicles.associate { it.id to it.name } }
    var openMenuId by rememberSaveable { mutableStateOf<Long?>(null) }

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
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                        TextButton(
                            onClick = onManageVehicles,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text(stringResource(R.string.vehicles_manage))
                        }
                    }
                    if (vehicles.isEmpty()) {
                        Text(
                            text = stringResource(R.string.vehicles_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        ContextualFlowRow(
                            itemCount = vehicles.size + 1,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            maxLines = vehicleMaxLines,
                            overflow = ContextualFlowRowOverflow.expandIndicator {
                                val hidden = (totalItemCount - shownItemCount).coerceAtLeast(1)
                                VehicleFilterChip(
                                    label = pluralStringResource(R.plurals.vehicles_more, hidden, hidden),
                                    selected = false,
                                    onClick = { vehicleMaxLines = Int.MAX_VALUE },
                                )
                            },
                        ) { index ->
                            if (index == 0) {
                                VehicleFilterChip(
                                    label = stringResource(R.string.refuel_all_vehicles),
                                    selected = allVehiclesSelected,
                                    onClick = { selectedVehicleIds = emptySet() },
                                )
                            } else {
                                val vehicle = vehicles[index - 1]
                                VehicleFilterChip(
                                    label = vehicle.name,
                                    selected = vehicle.id in activeVehicleIds,
                                    onClick = {
                                        selectedVehicleIds = toggleVehicleFilterSelection(
                                            activeVehicleIds,
                                            vehicle.id,
                                        )
                                    },
                                    modifier = Modifier.widthIn(max = 200.dp),
                                )
                            }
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
                            formatFixedDecimal(totalQuantity / 1000.0, 2),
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
                RefuelHistoryRow(
                    entry = entry,
                    vehicleName = entry.vehicleId?.let { vehicleNames[it] }
                        ?: stringResource(R.string.refuel_no_vehicle),
                    menuExpanded = openMenuId == entry.id,
                    onMenuClick = { openMenuId = entry.id },
                    onMenuDismiss = { if (openMenuId == entry.id) openMenuId = null },
                    onDuplicate = {
                        openMenuId = null
                        onDuplicate(entry)
                    },
                    onEdit = {
                        openMenuId = null
                        onEdit(entry)
                    },
                    onDelete = {
                        openMenuId = null
                        onDelete(entry)
                    },
                )
                if (index < filtered.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
private fun RefuelHistoryRow(
    entry: RefuelEntry,
    vehicleName: String,
    menuExpanded: Boolean,
    onMenuClick: () -> Unit,
    onMenuDismiss: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val note = entry.notes?.trim()?.takeIf { it.isNotEmpty() }
    val unit = fuelUnitSuffix(entry.unit)
    val unitPrice = stringResource(
        R.string.refuel_price_value,
        formatFuelPrice(entry.priceMillesimal),
        unit,
    )
    val quantity = stringResource(
        R.string.refuel_quantity_value,
        formatFixedDecimal(entry.quantityMilli / 1000.0, 2),
        unit,
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatDate(entry.filledAt)} · $vehicleName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${fuelLabel(entry.fuel)} · $unitPrice",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.stationName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$quantity · ${formatMoneyCents(entry.totalCents)} €",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            note?.let { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.refuel_more_actions),
                    )
                }
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = onMenuDismiss,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.refuel_duplicate)) },
                    onClick = onDuplicate,
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = null,
                        )
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.refuel_edit)) },
                    onClick = onEdit,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                        )
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.refuel_delete)) },
                    onClick = onDelete,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                        )
                    },
                )
            }
        }
    }
}

internal fun toggleVehicleFilterSelection(
    selected: Set<String>,
    vehicleId: String,
): Set<String> = if (vehicleId in selected) selected - vehicleId else selected + vehicleId

@Composable
private fun VehicleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        modifier = modifier.height(32.dp),
    )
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
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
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
