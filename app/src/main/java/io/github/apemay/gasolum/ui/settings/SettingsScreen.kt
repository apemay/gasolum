// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.settings

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.BuildConfig
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.parsers.PriceEndpoints
import io.github.apemay.gasolum.ui.components.AnimatedGasolumLogo
import io.github.apemay.gasolum.ui.components.SupportLinkCard
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FetchOrigin
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.SourceAttemptResult
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.ThemeMode
import io.github.apemay.gasolum.ui.components.BackButton
import io.github.apemay.gasolum.ui.fuelLabel
import io.github.apemay.gasolum.ui.countryLabel
import io.github.apemay.gasolum.ui.formatDate
import io.github.apemay.gasolum.ui.formatDateTime

private data class LanguageOption(val tag: String?, val label: String)

private val SettingsCardItemPadding = 12.dp

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenOffline: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenFuels: () -> Unit = {},
    onOpenCountries: () -> Unit = {},
    onOpenModeConditions: () -> Unit = {},
    onOpenDownloadedData: () -> Unit = {},
    onStartTour: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val state by viewModel.state.collectAsState()
    var showLanguage by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showSourceStatus by remember { mutableStateOf(false) }
    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::createBackup) }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::restoreBackup) }
    val backupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let(viewModel::setAutoBackupFolder) }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        locationGranted = granted || hasLocationPermission(context)
        if (!locationGranted) openAppSettings(context)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationGranted = hasLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun onLocationPermissionClick() {
        if (locationGranted) {
            openAppSettings(context)
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        Section(stringResource(R.string.settings_section_appearance)) {
            RowItem(
                title = stringResource(R.string.settings_language),
                summary = languageSummary(state.settings.languageTag),
                onClick = { showLanguage = true },
            )
            SettingDivider()
            SettingGroup {
                SettingsRowLabel(stringResource(R.string.settings_theme))
                SettingsSegmentedRow(
                    options = listOf(
                        ThemeMode.SYSTEM.name to stringResource(R.string.theme_system),
                        ThemeMode.LIGHT.name to stringResource(R.string.theme_light),
                        ThemeMode.DARK.name to stringResource(R.string.theme_dark),
                    ),
                    selected = state.settings.themeMode.name,
                    onSelect = { mode -> ThemeMode.entries.firstOrNull { it.name == mode }?.let(viewModel::setTheme) },
                )
            }
            SettingDivider()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_dynamic_colors),
                    summary = stringResource(R.string.settings_dynamic_colors_summary),
                    checked = state.settings.useDynamicColor,
                    onCheckedChange = viewModel::setDynamicColor,
                )
            }
        }

        Section(stringResource(R.string.settings_section_maps)) {
            SettingGroup {
                SettingsRowLabel(stringResource(R.string.settings_map_theme))
                SettingsSegmentedRow(
                    options = listOf(
                        MapTheme.AUTO.name to stringResource(R.string.map_theme_auto),
                        MapTheme.SYSTEM.name to stringResource(R.string.map_theme_system),
                        MapTheme.DAY.name to stringResource(R.string.map_theme_light),
                        MapTheme.NIGHT.name to stringResource(R.string.map_theme_dark),
                    ),
                    selected = state.settings.mapTheme.name,
                    onSelect = { value ->
                        MapTheme.entries.firstOrNull { it.name == value }?.let(viewModel::setMapTheme)
                    },
                )
                Text(
                    text = stringResource(R.string.settings_map_theme_hint),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            SettingDivider()
            SettingGroup {
                SettingsRowLabel(stringResource(R.string.settings_price_ranking_all))
                SettingsSegmentedRow(
                    options = listOf(
                        "COUNTRY" to stringResource(R.string.settings_price_ranking_per_country),
                        "ALL" to stringResource(R.string.settings_price_ranking_all_countries),
                    ),
                    selected = if (state.settings.priceRankingAllCountries) "ALL" else "COUNTRY",
                    onSelect = { value ->
                        viewModel.setPriceRankingAllCountries(value == "ALL")
                    },
                )
                Text(
                    text = stringResource(R.string.settings_price_ranking_all_summary),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            SettingDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_map_prices),
                summary = stringResource(R.string.settings_show_map_prices_summary),
                checked = state.settings.showMapPrices,
                onCheckedChange = viewModel::setShowMapPrices,
            )
            SettingDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_brand_logos),
                summary = stringResource(R.string.settings_show_brand_logos_summary),
                checked = state.settings.showBrandLogos,
                onCheckedChange = viewModel::setShowBrandLogos,
            )
        }

        Section(stringResource(R.string.settings_section_permissions)) {
            PermissionRow(
                title = stringResource(R.string.settings_location_permission),
                summary = stringResource(R.string.settings_location_privacy_summary),
                granted = locationGranted,
                onClick = ::onLocationPermissionClick,
            )
        }

        Section(stringResource(R.string.settings_section_stations)) {
            RowItem(
                title = stringResource(R.string.settings_fuels),
                summary = fuelsSummary(state.settings.fuels),
                onClick = onOpenFuels,
            )
            SettingDivider()
            RowItem(
                title = stringResource(R.string.settings_country),
                summary = countriesSummary(state.settings.countries),
                onClick = onOpenCountries,
            )
            SettingDivider()
            RowItem(
                title = stringResource(R.string.settings_mode_conditions),
                summary = stringResource(R.string.settings_mode_conditions_summary),
                onClick = onOpenModeConditions,
            )
        }

        Section(
            title = stringResource(R.string.settings_data_prices_title),
            trailing = state.lastPriceUpdateAt?.let { timestamp ->
                stringResource(R.string.settings_last_price_update, formatDateTime(timestamp))
            },
            topPadding = 12.dp,
        ) {
            Text(
                text = stringResource(R.string.settings_data_prices_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
            )
            SettingGroup {
                SettingsRowLabel(stringResource(R.string.settings_interval_min))
                Text(
                    text = stringResource(R.string.settings_interval_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsSegmentedRow(
                    options = AppSettings.INTERVAL_OPTIONS.map { it.toString() to it.toString() },
                    selected = state.settings.refreshIntervalMinutes.toString(),
                    onSelect = { viewModel.setInterval(it.toInt()) },
                )
            }
            SettingDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_wifi_only),
                summary = "",
                checked = state.settings.wifiOnlyUpdates,
                onCheckedChange = viewModel::setWifiOnly,
            )
            SettingDivider()
            val updateStatus = when {
                state.updating -> stringResource(R.string.settings_updating)
                state.updateMessage == "CURRENT" -> stringResource(R.string.settings_update_current)
                state.updateMessage == "FAILED" -> stringResource(R.string.settings_update_failed)
                else -> state.updateMessage
                    ?.takeIf { it.startsWith("UPDATED:") }
                    ?.substringAfter(':')
                    ?.toIntOrNull()
                    ?.let { stringResource(R.string.settings_update_done, it) }
            }
            Button(
                onClick = viewModel::updateNow,
                enabled = !state.updating,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_update_now),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
            if (updateStatus != null) {
                Text(
                    text = updateStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.updateMessage == "FAILED") {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            SettingDivider()
            RowItem(
                title = stringResource(R.string.settings_source_status),
                onClick = {
                    viewModel.loadSourceStatuses()
                    showSourceStatus = true
                },
            )
        }

        Section(
            title = stringResource(R.string.settings_data_search_title),
            topPadding = 12.dp,
        ) {
            Text(
                text = stringResource(R.string.settings_data_search_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_online_search),
                summary = stringResource(R.string.settings_online_search_summary),
                checked = state.settings.onlineSearch,
                onCheckedChange = viewModel::setOnlineSearch,
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_search_only_countries),
                summary = stringResource(R.string.settings_search_only_countries_summary),
                checked = state.settings.searchOnlySelectedCountries,
                onCheckedChange = viewModel::setSearchOnlySelectedCountries,
            )
            SettingDivider()
            RowItem(
                title = stringResource(R.string.settings_offline_maps),
                summary = stringResource(R.string.settings_offline_maps_summary),
                onClick = onOpenOffline,
            )
        }

        Section(
            title = stringResource(R.string.settings_data_osm_title),
            topPadding = 12.dp,
        ) {
            Text(
                text = stringResource(R.string.settings_data_osm_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_osm_facilities),
                summary = stringResource(R.string.settings_osm_facilities_summary),
                checked = state.settings.osmFacilitiesEnabled,
                onCheckedChange = viewModel::setOsmFacilities,
            )
        }

        Section(
            title = stringResource(R.string.settings_data_maps_title),
            topPadding = 12.dp,
        ) {
            Text(
                text = stringResource(R.string.settings_data_maps_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
            )
        }

        Section(stringResource(R.string.settings_section_backup)) {
            RowItem(
                title = stringResource(R.string.settings_manage_downloaded_data),
                summary = stringResource(R.string.settings_manage_downloaded_data_summary),
                onClick = onOpenDownloadedData,
            )
            SettingDivider()
            RowItem(
                title = stringResource(R.string.settings_backup_create),
                summary = stringResource(R.string.settings_backup_create_summary),
                onClick = { createBackupLauncher.launch(viewModel.suggestedBackupName()) },
            )
            SettingDivider()
            RowItem(
                title = stringResource(R.string.settings_backup_restore),
                summary = stringResource(R.string.settings_backup_restore_summary),
                onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
            )
            SettingDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_backup_auto),
                summary = stringResource(R.string.settings_backup_auto_summary),
                checked = state.settings.autoBackupEnabled,
                onCheckedChange = viewModel::setAutoBackup,
            )
            if (state.settings.autoBackupEnabled) {
                BackupIntervalSelector(
                    days = state.settings.autoBackupIntervalDays,
                    onSelect = viewModel::setAutoBackupInterval,
                )
                RowItem(
                    title = stringResource(R.string.settings_backup_folder),
                    summary = state.settings.autoBackupFolderUri?.let {
                        stringResource(R.string.settings_backup_folder_selected)
                    } ?: stringResource(R.string.settings_backup_folder_none),
                    onClick = { backupFolderLauncher.launch(null) },
                )
                state.settings.lastAutoBackupAt?.let { timestamp ->
                    Text(
                        text = stringResource(
                            R.string.settings_backup_last,
                            java.time.Instant.ofEpochMilli(timestamp)
                                .atZone(java.time.ZoneId.systemDefault())
                                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
                    )
                }
            }
            state.backupMessage?.let { message ->
                Text(
                    text = stringResource(
                        when (message) {
                            "EXPORTED" -> R.string.settings_backup_exported
                            "RESTORED" -> R.string.settings_backup_restored
                            "FOLDER" -> R.string.settings_backup_folder_saved
                            else -> R.string.settings_backup_error
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (message == "ERROR") {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
                )
            }
        }

        Section(stringResource(R.string.settings_section_advanced)) {
            RowItem(
                title = stringResource(R.string.settings_advanced_title),
                summary = stringResource(R.string.settings_advanced_warning),
                onClick = { showAdvanced = true },
            )
            SettingDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_long_route_warning),
                summary = stringResource(R.string.settings_long_route_warning_summary),
                checked = state.settings.showLongRouteWarning,
                onCheckedChange = viewModel::setShowLongRouteWarning,
            )
        }

        Section(stringResource(R.string.settings_section_about)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedGasolumLogo(
                            modifier = Modifier.size(38.dp),
                            cornerRadius = 10.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.about_created_by),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.about_version_badge,
                                BuildConfig.VERSION_NAME,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                SupportLinkCard(
                    title = stringResource(R.string.support_source_title),
                    subtitle = stringResource(R.string.support_source_subtitle),
                    iconRes = R.drawable.ic_code,
                    onClick = { uriHandler.openUri(GITHUB_REPO_URL) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SupportLinkCard(
                    title = stringResource(R.string.support_bug_title),
                    subtitle = stringResource(R.string.support_bug_subtitle),
                    iconRes = R.drawable.ic_bug,
                    onClick = { uriHandler.openUri(ISSUES_URL) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SupportLinkCard(
                    title = stringResource(R.string.settings_tour_title),
                    subtitle = stringResource(R.string.settings_tour_summary),
                    iconRes = R.drawable.ic_help,
                    external = false,
                    onClick = onStartTour,
                    modifier = Modifier.fillMaxWidth(),
                )
                SupportLinkCard(
                    title = stringResource(R.string.about_more),
                    subtitle = stringResource(R.string.about_more_subtitle),
                    iconRes = R.drawable.ic_description,
                    external = false,
                    onClick = onOpenAbout,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showLanguage) {
        LanguageDialog(
            selected = state.settings.languageTag,
            onSelect = { tag ->
                viewModel.setLanguage(tag)
                showLanguage = false
            },
            onDismiss = { showLanguage = false },
        )
    }

    if (showAdvanced) {
        AdvancedSettingsDialog(
            state = state,
            onDraft = viewModel::updateDraft,
            onItalyStationsDraft = viewModel::updateItalyStationsDraft,
            onMapStyleDraft = viewModel::updateMapStyleDraft,
            onDismiss = {
                if (viewModel.saveUrls()) showAdvanced = false
            },
        )
    }

    if (showSourceStatus) {
        SourceStatusDialog(
            statuses = state.sourceStatuses,
            onDismiss = { showSourceStatus = false },
        )
    }
}

@Composable
private fun SourceStatusDialog(
    statuses: List<SourceStatusUi>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_source_status_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_source_status_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                if (statuses.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_source_status_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp),
                    ) {
                        itemsIndexed(
                            items = statuses,
                            key = { _, status -> status.country.name },
                        ) { index, status ->
                            SourceStatusRow(status)
                            if (index != statuses.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            }
                        }
                    }
                }
                // Stays above the Close footer so the list clearly continues below.
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}

@Composable
private fun SourceStatusRow(status: SourceStatusUi) {
    if (!status.selected && !status.hasHistory) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = countryLabel(status.country),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.source_status_not_selected) +
                    " · " +
                    stringResource(R.string.source_status_no_data),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = countryLabel(status.country),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            SourceStatusBadge(status)
        }
        SourceStatusField(
            label = stringResource(R.string.source_status_last_download),
            value = status.lastDownloadAt?.let(::formatDateTime) ?: "—",
        )
        SourceStatusField(
            label = stringResource(R.string.source_status_last_verified),
            value = status.lastVerifiedAt?.let(::formatDateTime)
                ?: stringResource(R.string.source_status_unverified),
        )
        SourceStatusField(
            label = stringResource(R.string.source_status_last_attempt),
            value = status.lastAttemptAt?.let(::formatDateTime)
                ?: stringResource(R.string.source_status_no_attempt),
            singleLine = true,
        )
        SourceStatusField(
            label = stringResource(R.string.source_status_result),
            value = status.lastAttemptResult?.let { attemptResultLabel(it) } ?: "—",
            positive = status.lastAttemptResult != null &&
                status.lastAttemptResult != SourceAttemptResult.FAILED,
            error = status.lastAttemptResult == SourceAttemptResult.FAILED,
        )
        SourceStatusField(
            label = stringResource(R.string.source_status_origin),
            value = status.origin?.let { originLabel(it) } ?: "—",
        )
        SourceStatusField(
            label = stringResource(R.string.source_status_stations),
            value = status.stationCount.toString(),
        )
        if (status.lastAttemptResult == SourceAttemptResult.FAILED &&
            !status.lastAttemptMessage.isNullOrBlank()
        ) {
            SourceStatusErrorDetail(status.lastAttemptMessage)
        }
    }
}

@Composable
private fun SourceStatusBadge(status: SourceStatusUi) {
    val selected = status.selected
    val label = if (selected) {
        stringResource(R.string.source_status_active)
    } else {
        stringResource(R.string.source_status_not_selected)
    }
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun SourceStatusField(
    label: String,
    value: String,
    error: Boolean = false,
    positive: Boolean = false,
    singleLine: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = when {
                error -> MaterialTheme.colorScheme.error
                positive -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.End,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SourceStatusErrorDetail(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.source_status_error_detail),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

private val SourceStatusUi.hasHistory: Boolean
    get() = selected ||
        stationCount > 0 ||
        lastDownloadAt != null ||
        lastVerifiedAt != null ||
        lastAttemptAt != null ||
        lastAttemptResult != null ||
        origin != null ||
        !lastAttemptMessage.isNullOrBlank()

@Composable
private fun attemptResultLabel(result: SourceAttemptResult): String = when (result) {
    SourceAttemptResult.UPDATED -> stringResource(R.string.source_status_result_updated)
    SourceAttemptResult.NOT_MODIFIED -> stringResource(R.string.source_status_result_not_modified)
    SourceAttemptResult.FALLBACK -> stringResource(R.string.source_status_result_fallback)
    SourceAttemptResult.FAILED -> stringResource(R.string.source_status_result_failed)
}

@Composable
private fun originLabel(origin: FetchOrigin): String = when (origin) {
    FetchOrigin.OFFICIAL -> stringResource(R.string.source_status_origin_official)
    FetchOrigin.OFFICIAL_HISTORY -> stringResource(R.string.source_status_origin_history)
    FetchOrigin.ARCHIVE -> stringResource(R.string.source_status_origin_archive)
}

@Composable
private fun AdvancedSettingsDialog(
    state: SettingsUiState,
    onDraft: (Country, String) -> Unit,
    onItalyStationsDraft: (String) -> Unit,
    onMapStyleDraft: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.settings_advanced_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.common_close),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_advanced_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(R.string.settings_advanced_save_on_close),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(R.string.settings_map_style_section),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.settings_map_style_section_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.settings_https_only),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    OutlinedTextField(
                        value = state.mapStyleDraft,
                        onValueChange = onMapStyleDraft,
                        label = { Text(stringResource(R.string.settings_map_style_url)) },
                        placeholder = { Text(AppSettings.DEFAULT_MAP_STYLE, maxLines = 1) },
                        isError = state.mapStyleError,
                        supportingText = if (state.mapStyleError) {
                            { Text(stringResource(R.string.settings_invalid_url)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )

                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.settings_price_urls_section),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        text = stringResource(R.string.settings_price_urls_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.settings_https_only),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    Country.entries.forEach { country ->
                        OutlinedTextField(
                            value = state.drafts[country].orEmpty(),
                            onValueChange = { onDraft(country, it) },
                            label = { Text(stringResource(R.string.settings_url_country, countryLabel(country))) },
                            placeholder = { Text(defaultUrl(country), maxLines = 1) },
                            isError = state.errorCountry == country,
                            supportingText = if (state.errorCountry == country) {
                                { Text(stringResource(R.string.settings_invalid_url)) }
                            } else {
                                null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                    OutlinedTextField(
                        value = state.italyStationsDraft,
                        onValueChange = onItalyStationsDraft,
                        label = { Text(stringResource(R.string.settings_url_italy_stations)) },
                        placeholder = { Text(PriceEndpoints.ITALY_STATIONS_DEFAULT, maxLines = 1) },
                        isError = state.italyStationsError,
                        supportingText = if (state.italyStationsError) {
                            { Text(stringResource(R.string.settings_invalid_url)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    summary: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(
                if (granted) R.string.settings_location_granted else R.string.settings_location_denied,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Section(
    title: String,
    trailing: String? = null,
    topPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = topPadding)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            trailing?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
internal fun RowLabel(text: String, verticalPadding: Dp? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(
            start = 16.dp,
            top = verticalPadding ?: 6.dp,
            bottom = verticalPadding ?: 0.dp,
        ),
    )
}

@Composable
private fun RowItem(title: String, summary: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            summary?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 8.dp,
    switchSpacing: Dp = 0.dp,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.isNotBlank()) {
                Text(text = summary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(modifier = Modifier.width(switchSpacing))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SegmentedRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    verticalPadding: Dp = 4.dp,
) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = verticalPadding),
    ) {
        options.forEachIndexed { index, (id, label) ->
            SegmentedButton(
                selected = id == selected,
                onClick = { onSelect(id) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {},
                label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
            )
        }
    }
}

@Composable
private fun SettingsRowLabel(text: String) {
    RowLabel(text, verticalPadding = 0.dp)
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    SwitchRow(
        title = title,
        summary = summary,
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        verticalPadding = SettingsCardItemPadding,
        switchSpacing = 16.dp,
    )
}

@Composable
private fun SettingsSegmentedRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    SegmentedRow(
        options = options,
        selected = selected,
        onSelect = onSelect,
        verticalPadding = 4.dp,
    )
}

@Composable
private fun SettingGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = SettingsCardItemPadding),
        content = content,
    )
}

@Composable
private fun BackupIntervalSelector(days: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = SettingsCardItemPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.settings_backup_interval),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (days == 1) {
                            stringResource(R.string.settings_backup_every_day)
                        } else {
                            stringResource(R.string.settings_backup_every_days, days)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_down),
                        contentDescription = null,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp),
                    )
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                AppSettings.BACKUP_INTERVAL_OPTIONS.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (option == 1) {
                                    stringResource(R.string.settings_backup_every_day)
                                } else {
                                    stringResource(R.string.settings_backup_every_days, option)
                                },
                            )
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageDialog(
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember {
        listOf(
            LanguageOption(null, "System default"),
            LanguageOption("en", "English"),
            LanguageOption("es", "Español"),
            LanguageOption("pt", "Português"),
            LanguageOption("fr", "Français"),
            LanguageOption("it", "Italiano"),
            LanguageOption("sl", "Slovenščina"),
            LanguageOption("hr", "Hrvatski"),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(option.tag) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option.tag == selected, onClick = { onSelect(option.tag) })
                        Text(
                            text = if (option.tag == null) stringResource(R.string.language_system) else option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun countriesSummary(countries: Set<Country>): String {
    val labels = Country.entries.filter { it in countries }.map { countryLabel(it) }
    return labels.joinToString(", ")
}

@Composable
private fun fuelsSummary(fuels: List<FuelType>): String {
    val labels = fuels.map { fuelLabel(it) }
    return labels.joinToString(", ")
}

@Composable
private fun languageSummary(tag: String?): String {
    if (tag == null) return stringResource(R.string.language_system)
    return when (tag) {
        "en" -> "English"
        "es" -> "Español"
        "pt" -> "Português"
        "fr" -> "Français"
        "it" -> "Italiano"
        "sl" -> "Slovenščina"
        "hr" -> "Hrvatski"
        else -> tag
    }
}

private fun hasLocationPermission(context: android.content.Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

private fun openAppSettings(context: android.content.Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

private fun defaultUrl(country: Country): String = when (country) {
    Country.ES -> "…/FiltroProvincia/{provinceId}"
    Country.FR -> "https://donnees.roulez-eco.fr/opendata/instantane"
    Country.PT -> "https://precoscombustiveis.dgeg.gov.pt/api/…"
    Country.IT -> "https://www.mimit.gov.it/images/exportCSV/prezzo_alle_8.csv"
    Country.SI -> "https://goriva.si/api/v1/search/"
    Country.HR -> "https://mzoe-gor.hr/data.json"
}

private const val GITHUB_REPO_URL = "https://github.com/apemay/gasolum"
private const val ISSUES_URL = "https://github.com/apemay/gasolum/issues"
