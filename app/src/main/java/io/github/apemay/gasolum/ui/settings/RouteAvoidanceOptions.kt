/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences

/**
 * Expandable "Avoid" block shared by the route conditions sheet and the
 * per-mode settings screen. It only affects routing and detour calculations.
 */
@Composable
internal fun RouteAvoidanceOptions(
    preferences: RoutingPreferences,
    onPreferencesChange: (RoutingPreferences) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val tolls = stringResource(R.string.route_avoid_tolls)
    val motorways = stringResource(R.string.route_avoid_motorways)
    val trunk = stringResource(R.string.route_avoid_trunk)
    val unpaved = stringResource(R.string.route_avoid_unpaved)
    val ferries = stringResource(R.string.route_avoid_ferries)
    val activeLabels = listOfNotNull(
        tolls.takeIf { preferences.avoidTolls },
        motorways.takeIf { preferences.avoidMotorways },
        trunk.takeIf { preferences.avoidTrunk },
        unpaved.takeIf { preferences.avoidUnpaved },
        ferries.takeIf { preferences.avoidFerries },
    )
    val summary = if (!preferences.hasAny) {
        stringResource(R.string.route_avoid_none)
    } else {
        activeLabels.joinToString(", ")
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = horizontalPadding, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.route_avoid_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (expanded) {
                    Icons.Filled.KeyboardArrowUp
                } else {
                    Icons.Filled.KeyboardArrowDown
                },
                contentDescription = null,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                SwitchRow(
                    title = tolls,
                    summary = "",
                    checked = preferences.avoidTolls,
                    onCheckedChange = {
                        onPreferencesChange(preferences.copy(avoidTolls = it))
                    },
                    horizontalPadding = horizontalPadding,
                )
                SwitchRow(
                    title = motorways,
                    summary = "",
                    checked = preferences.avoidMotorways,
                    onCheckedChange = {
                        onPreferencesChange(preferences.copy(avoidMotorways = it))
                    },
                    horizontalPadding = horizontalPadding,
                )
                SwitchRow(
                    title = trunk,
                    summary = "",
                    checked = preferences.avoidTrunk,
                    onCheckedChange = {
                        onPreferencesChange(preferences.copy(avoidTrunk = it))
                    },
                    horizontalPadding = horizontalPadding,
                )
                SwitchRow(
                    title = unpaved,
                    summary = "",
                    checked = preferences.avoidUnpaved,
                    onCheckedChange = {
                        onPreferencesChange(preferences.copy(avoidUnpaved = it))
                    },
                    horizontalPadding = horizontalPadding,
                )
                SwitchRow(
                    title = ferries,
                    summary = "",
                    checked = preferences.avoidFerries,
                    onCheckedChange = {
                        onPreferencesChange(preferences.copy(avoidFerries = it))
                    },
                    horizontalPadding = horizontalPadding,
                )
            }
        }
    }
}
