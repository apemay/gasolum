// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.ui.components.BackButton
import io.github.apemay.gasolum.ui.components.DetourCountSelector

/**
 * The same filters and route options as each mode's Conditions button. They are
 * common settings, so changing them here is reflected in every mode.
 */
@Composable
fun ModeConditionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val state by viewModel.state.collectAsState()
    val settings = state.settings

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.settings_mode_conditions),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Text(
            text = stringResource(R.string.mode_conditions_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        SectionTitle(stringResource(R.string.mode_conditions_common))
        Text(
            text = stringResource(R.string.mode_conditions_common_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        RowLabel(stringResource(R.string.station_status_filter))
        SegmentedRow(
            options = listOf(
                OpenFilter.ALL.name to stringResource(R.string.open_filter_all),
                OpenFilter.OPEN.name to stringResource(R.string.open_filter_open),
                OpenFilter.CLOSED.name to stringResource(R.string.open_filter_closed),
            ),
            selected = settings.openFilter.name,
            onSelect = { value -> OpenFilter.entries.firstOrNull { it.name == value }?.let(viewModel::setOpenFilter) },
        )
        SwitchRow(
            title = stringResource(R.string.mode_conditions_favorites),
            summary = if (settings.favoriteStations.isEmpty()) {
                stringResource(R.string.mode_conditions_favorites_empty)
            } else {
                stringResource(R.string.mode_conditions_favorites_summary)
            },
            checked = settings.favoritesOnly,
            enabled = settings.favoriteStations.isNotEmpty(),
            onCheckedChange = viewModel::setFavoritesOnly,
        )

        SectionTitle(stringResource(R.string.mode_conditions_nearby))
        Text(
            text = stringResource(R.string.mode_conditions_nearby_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        RowLabel(stringResource(R.string.settings_radius_km))
        SegmentedRow(
            options = AppSettings.RADIUS_OPTIONS.map { it.toString() to it.toString() },
            selected = settings.radiusKm.toString(),
            onSelect = { viewModel.setRadius(it.toInt()) },
        )

        SectionTitle(stringResource(R.string.mode_conditions_route))
        RowLabel(stringResource(R.string.settings_route_radius))
        SegmentedRow(
            options = listOf("1", "3", "5", "10", "25").map { it to it },
            selected = settings.routeRadiusKm.toString(),
            onSelect = { viewModel.setRouteRadius(it.toInt()) },
        )
        RowLabel(stringResource(R.string.settings_route_detour_minutes))
        SegmentedRow(
            options = listOf(
                "1" to "1",
                "3" to "3",
                "5" to "5",
                "10" to "10",
                "0" to stringResource(R.string.settings_route_all),
            ),
            selected = settings.routeMaxDetourMinutes.toString(),
            onSelect = { viewModel.setRouteMaxDetour(it.toInt()) },
        )
        DetourCountSelector(
            selected = settings.routeDetourCount,
            onSelect = viewModel::setRouteDetourCount,
        )
        RouteAvoidanceOptions(
            preferences = settings.routingPreferences,
            onPreferencesChange = viewModel::setRoutingPreferences,
        )
        SwitchRow(
            title = stringResource(R.string.settings_hide_over_limit),
            summary = stringResource(R.string.settings_hide_over_limit_summary),
            checked = settings.hideOverLimitStations,
            onCheckedChange = viewModel::setHideOverLimit,
        )
        SwitchRow(
            title = stringResource(R.string.settings_hide_unreachable),
            summary = stringResource(R.string.settings_hide_unreachable_summary),
            checked = settings.hideUnreachableStations,
            onCheckedChange = viewModel::setHideUnreachable,
        )
        Text(
            text = stringResource(R.string.settings_route_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 4.dp),
    )
}
