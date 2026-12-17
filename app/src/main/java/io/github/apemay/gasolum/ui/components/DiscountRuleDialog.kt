// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.DiscountBrands
import io.github.apemay.gasolum.core.domain.DiscountEngine
import io.github.apemay.gasolum.core.domain.DiscountKind
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.ui.fuelLabel
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import java.util.UUID

private enum class StationDiscountMode { OWN, EXCLUDE }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DiscountRuleDialog(
    initial: DiscountRule? = null,
    stationKey: String? = null,
    stationName: String? = null,
    stationBrand: String? = null,
    existingRules: List<DiscountRule> = emptyList(),
    discountsEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (DiscountRule) -> Unit,
) {
    val fallbackName = stringResource(R.string.discounts_station_fallback_name)
    val stationDisplayName = stationName ?: initial?.name ?: fallbackName
    val initialPreset = remember(initial?.id) {
        initial?.keywords?.let { keywords ->
            DiscountBrands.presets.firstOrNull { it.keywords == keywords }
        }
    }
    var presetName by remember(initial?.id, stationKey) {
        mutableStateOf(initialPreset?.name)
    }
    var keywordsText by remember(initial?.id, stationKey) {
        mutableStateOf(initial?.keywords?.joinToString(", ").orEmpty())
    }
    var stationMode by remember(initial?.id, stationKey) {
        mutableStateOf(
            if (initial?.excluded == true) StationDiscountMode.EXCLUDE else StationDiscountMode.OWN,
        )
    }
    var kind by remember(initial?.id, stationKey) {
        mutableStateOf(
            initial?.kind?.takeIf { initial.excluded.not() } ?: DiscountKind.PERCENT,
        )
    }
    var valueText by remember(initial?.id, stationKey) {
        mutableStateOf(
            initial
                ?.takeIf { it.excluded.not() && it.value > 0 }
                ?.let { rule ->
                    if (rule.kind == DiscountKind.FIXED_PER_LITRE) formatFixedInput(rule.value)
                    else formatPercentInput(rule.value)
                }
                .orEmpty(),
        )
    }
    var allFuels by remember(initial?.id, stationKey) {
        mutableStateOf(initial?.fuels?.isEmpty() ?: true)
    }
    var selectedFuels by remember(initial?.id, stationKey) {
        mutableStateOf(initial?.fuels?.toSet() ?: emptySet())
    }
    var error by remember { mutableStateOf<Int?>(null) }
    val preset = presetName?.let(DiscountBrands::find)
    val isExclusion = stationKey != null && stationMode == StationDiscountMode.EXCLUDE
    val matchingBrandRules = remember(stationKey, stationBrand, stationName, existingRules) {
        if (stationKey == null) {
            emptyList()
        } else {
            DiscountEngine.matchingBrandRules(stationBrand.orEmpty(), stationName, existingRules)
        }
    }
    val selectableFuels = remember(kind) {
        val all = FuelType.automotive
        if (kind == DiscountKind.FIXED_PER_LITRE) {
            all.filter { it.defaultPriceUnit == PriceUnit.LITRE }
        } else {
            all
        }
    }
    val keywords = parseDiscountKeywords(keywordsText)
    val errorKeyword = stringResource(R.string.discounts_error_keyword)
    val errorValue = stringResource(R.string.discounts_error_value)
    val errorPercent = stringResource(R.string.discounts_error_percent)
    val errorFuels = stringResource(R.string.discounts_error_fuels)
    val errorConflict = stringResource(R.string.discounts_error_conflict)

    fun selectKind(newKind: DiscountKind) {
        kind = newKind
        if (newKind == DiscountKind.FIXED_PER_LITRE) {
            selectedFuels = selectedFuels.filter { it.defaultPriceUnit == PriceUnit.LITRE }.toSet()
        }
        error = null
    }

    fun trySave() {
        val parsed = parseDiscountValue(kind, valueText)
        val conflict = if (stationKey == null) {
            DiscountEngine.keywordConflict(keywords, existingRules, initial?.id)
        } else {
            null
        }
        error = when {
            stationKey == null && keywords.isEmpty() -> R.string.discounts_error_keyword
            conflict != null -> R.string.discounts_error_conflict
            isExclusion -> null
            parsed == null || parsed <= 0 -> R.string.discounts_error_value
            kind == DiscountKind.PERCENT && parsed > DiscountEngineScale -> R.string.discounts_error_percent
            !allFuels && selectedFuels.none { it in selectableFuels } -> R.string.discounts_error_fuels
            else -> null
        }
        if (error != null) return
        val effectiveValue = if (isExclusion) 0 else (parsed ?: 0)
        val effectiveFuels = if (isExclusion || allFuels) {
            emptyList()
        } else {
            selectedFuels.filter { it in selectableFuels }.toList()
        }
        val effectiveKeywords = if (stationKey != null || isExclusion) emptyList() else keywords
        val name = when {
            stationKey != null -> stationDisplayName
            preset != null -> preset.name
            else -> keywords.firstOrNull().orEmpty()
        }
        onSave(
            DiscountRule(
                id = initial?.id ?: UUID.randomUUID().toString(),
                name = name,
                kind = kind,
                value = effectiveValue,
                fuels = effectiveFuels,
                keywords = effectiveKeywords,
                stationKey = stationKey,
                excluded = isExclusion,
                enabled = initial?.enabled ?: true,
            ),
        )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = PercentIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(
                            when {
                                stationKey != null -> R.string.discounts_station_title
                                initial == null -> R.string.discounts_rule_new
                                else -> R.string.discounts_rule_edit
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                if (!discountsEnabled) {
                    Text(
                        text = stringResource(R.string.discounts_global_disabled_rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                if (stationKey != null) {
                    Text(
                        text = stationDisplayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.discounts_station_priority),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (matchingBrandRules.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.discounts_station_brand_match,
                                matchingBrandRules.joinToString(", ") { rule ->
                                    "${rule.name} (${formatDiscountValue(rule.kind, rule.value)})"
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = stationMode == StationDiscountMode.OWN,
                            onClick = { stationMode = StationDiscountMode.OWN; error = null },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {},
                            label = { Text(stringResource(R.string.discounts_mode_own), maxLines = 1) },
                        )
                        SegmentedButton(
                            selected = stationMode == StationDiscountMode.EXCLUDE,
                            onClick = { stationMode = StationDiscountMode.EXCLUDE; error = null },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {},
                            label = { Text(stringResource(R.string.discounts_mode_exclude), maxLines = 1) },
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isExclusion) R.string.discounts_exclude_note else R.string.discounts_own_note,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!isExclusion) {
                    if (stationKey == null) {
                        Text(
                            text = stringResource(R.string.discounts_brand_presets),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            DiscountBrands.presets.sortedBy { it.name.lowercase() }.forEach { brand ->
                                FilterChip(
                                    selected = presetName == brand.name,
                                    onClick = {
                                        presetName = brand.name
                                        keywordsText = brand.keywords.joinToString(", ")
                                        error = null
                                    },
                                    label = { Text(brand.name) },
                                )
                            }
                            FilterChip(
                                selected = presetName == null,
                                onClick = {
                                    presetName = null
                                    error = null
                                },
                                label = { Text(stringResource(R.string.discounts_brand_other)) },
                            )
                        }
                        OutlinedTextField(
                            value = keywordsText,
                            onValueChange = { value ->
                                keywordsText = value
                                if (presetName != null) {
                                    val selected = DiscountBrands.find(presetName.orEmpty())
                                    if (selected == null ||
                                        value != selected.keywords.joinToString(", ")
                                    ) {
                                        presetName = null
                                    }
                                }
                                error = null
                            },
                            label = { Text(stringResource(R.string.discounts_brand_keywords)) },
                            placeholder = { Text(stringResource(R.string.discounts_brand_custom_hint)) },
                            supportingText = {
                                Text(stringResource(R.string.discounts_brand_keywords_hint))
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Text(
                        text = stringResource(R.string.discounts_kind),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = kind == DiscountKind.FIXED_PER_LITRE,
                            onClick = { selectKind(DiscountKind.FIXED_PER_LITRE) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {},
                            label = { Text(stringResource(R.string.discounts_fixed), maxLines = 1) },
                        )
                        SegmentedButton(
                            selected = kind == DiscountKind.PERCENT,
                            onClick = { selectKind(DiscountKind.PERCENT) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {},
                            label = { Text(stringResource(R.string.discounts_percent), maxLines = 1) },
                        )
                    }
                    DiscountNumberStepperField(
                        value = valueText,
                        onValueChange = {
                            valueText = it
                            error = null
                        },
                        kind = kind,
                        placeholder = stringResource(
                            if (kind == DiscountKind.FIXED_PER_LITRE) {
                                R.string.discounts_value_fixed_hint
                            } else {
                                R.string.discounts_value_percent_hint
                            },
                        ),
                    )
                    if (kind == DiscountKind.FIXED_PER_LITRE) {
                        Text(
                            text = stringResource(R.string.discounts_fixed_litre_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.discounts_fuels),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.discounts_all_fuels),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Switch(
                            checked = allFuels,
                            onCheckedChange = {
                                allFuels = it
                                error = null
                            },
                        )
                    }
                    if (!allFuels) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            selectableFuels.forEach { fuel ->
                                FilterChip(
                                    selected = fuel in selectedFuels,
                                    onClick = {
                                        selectedFuels = if (fuel in selectedFuels) {
                                            selectedFuels - fuel
                                        } else {
                                            selectedFuels + fuel
                                        }
                                        error = null
                                    },
                                    label = { Text(fuelLabel(fuel)) },
                                )
                            }
                        }
                    }
                }

                error?.let { message ->
                    Text(
                        text = when (message) {
                            R.string.discounts_error_keyword -> errorKeyword
                            R.string.discounts_error_value -> errorValue
                            R.string.discounts_error_percent -> errorPercent
                            R.string.discounts_error_conflict -> errorConflict
                            else -> errorFuels
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.discounts_cancel))
                    }
                    Button(onClick = ::trySave) {
                        Text(stringResource(R.string.discounts_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscountNumberStepperField(
    value: String,
    onValueChange: (String) -> Unit,
    kind: DiscountKind,
    placeholder: String,
) {
    val step = if (kind == DiscountKind.FIXED_PER_LITRE) 0.01 else 1.0
    val decimals = if (kind == DiscountKind.FIXED_PER_LITRE) 3 else 2
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(stringResource(R.string.discounts_value)) },
            placeholder = { Text(placeholder) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onValueChange(adjustStepperValue(value, -step, decimals)) }) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        IconButton(onClick = { onValueChange(adjustStepperValue(value, step, decimals)) }) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

private fun adjustStepperValue(raw: String, delta: Double, decimals: Int): String {
    val current = raw.trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val next = (current + BigDecimal.valueOf(delta)).max(BigDecimal.ZERO)
    return String.format(Locale.getDefault(), "%.${decimals}f", next.toDouble())
        .trimEnd('0')
        .trimEnd('.', ',')
}

private fun parseDiscountKeywords(text: String): List<String> =
    text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

private fun parseDiscountValue(kind: DiscountKind, text: String): Int? {
    val parsed = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    val multiplied = when (kind) {
        DiscountKind.FIXED_PER_LITRE -> parsed.multiply(BigDecimal(1000))
        DiscountKind.PERCENT -> parsed.multiply(BigDecimal(100))
    }
    return runCatching { multiplied.setScale(0, RoundingMode.HALF_UP).toInt() }.getOrNull()
}

private const val DiscountEngineScale = 10_000
