// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.ui.components.DiscountRuleDialog
import io.github.apemay.gasolum.ui.components.PercentIcon
import io.github.apemay.gasolum.ui.components.formatDiscountValue
import io.github.apemay.gasolum.ui.fuelLabel

@Composable
fun DiscountsTab(
    rules: List<DiscountRule>,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onSave: (DiscountRule) -> Unit,
    onDelete: (DiscountRule) -> Unit,
    onToggleRule: (DiscountRule, Boolean) -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DiscountRule?>(null) }
    var deleting by remember { mutableStateOf<DiscountRule?>(null) }
    val brandRules = rules.filterNot { it.isStationOverride }
    val stationRules = rules.filter { it.isStationOverride }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = stringResource(R.string.discounts_apply_global),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.discounts_global_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )
    }

    if (rules.isNotEmpty() && !enabled) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.discounts_inactive_warning),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
            )
        }
    }

    Button(
        onClick = { adding = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = PercentIcon,
            contentDescription = null,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(stringResource(R.string.discounts_add))
    }

    if (rules.isEmpty()) {
        Text(
            text = stringResource(R.string.discounts_empty),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp),
        )
        Text(
            text = stringResource(R.string.discounts_empty_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    } else {
        if (brandRules.isNotEmpty()) {
            RuleSectionTitle(stringResource(R.string.discounts_section_brand))
            brandRules.forEach { rule ->
                DiscountRuleCard(rule, onEdit = { editing = rule }, onDelete = { deleting = rule }, onToggle = { onToggleRule(rule, it) })
            }
        }
        if (stationRules.isNotEmpty()) {
            RuleSectionTitle(stringResource(R.string.discounts_section_station))
            Text(
                text = stringResource(R.string.discounts_station_section_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            )
            stationRules.forEach { rule ->
                DiscountRuleCard(rule, onEdit = { editing = rule }, onDelete = { deleting = rule }, onToggle = { onToggleRule(rule, it) })
            }
        }
    }

    if (adding) {
        DiscountRuleDialog(
            existingRules = rules,
            discountsEnabled = enabled,
            onDismiss = { adding = false },
            onSave = { rule ->
                onSave(rule)
                adding = false
            },
        )
    }
    editing?.let { rule ->
        DiscountRuleDialog(
            initial = rule,
            stationKey = rule.stationKey,
            stationName = rule.name,
            stationBrand = rule.name,
            existingRules = rules,
            discountsEnabled = enabled,
            onDismiss = { editing = null },
            onSave = { updated ->
                onSave(updated)
                editing = null
            },
        )
    }
    deleting?.let { rule ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.discounts_delete_title)) },
            text = { Text(stringResource(R.string.discounts_delete_body, rule.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(rule)
                        deleting = null
                    },
                ) {
                    Text(stringResource(R.string.discounts_delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.discounts_cancel))
                }
            },
        )
    }
}

@Composable
private fun RuleSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun DiscountRuleCard(
    rule: DiscountRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = when {
                            rule.excluded -> stringResource(R.string.discounts_excluded)
                            else -> formatDiscountValue(rule.kind, rule.value)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (!rule.excluded) {
                        Text(
                            text = fuelScopeLabel(rule.fuels),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        if (!rule.isStationOverride && rule.keywords.isNotEmpty()) {
                            Text(
                                text = rule.keywords.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    if (rule.isStationOverride) {
                        Text(
                            text = stringResource(R.string.discounts_scope_station),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                Switch(checked = rule.enabled, onCheckedChange = onToggle)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.discounts_edit_action))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.discounts_delete_action))
                }
            }
        }
    }
}

@Composable
private fun fuelScopeLabel(fuels: List<FuelType>): String =
    if (fuels.isEmpty()) {
        stringResource(R.string.discounts_all_fuels)
    } else {
        fuels.map { fuelLabel(it) }.joinToString(", ")
    }
