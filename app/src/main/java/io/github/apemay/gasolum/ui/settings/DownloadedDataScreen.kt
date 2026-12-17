// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.ui.components.BackButton
import kotlinx.coroutines.launch

@Composable
fun DownloadedDataScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val pricesDeleted = stringResource(R.string.downloaded_prices_deleted)
    val searchDeleted = stringResource(R.string.downloaded_search_deleted)
    val servicesDeleted = stringResource(R.string.downloaded_services_deleted)
    val routesDeleted = stringResource(R.string.downloaded_routes_deleted)

    fun delete(message: String, action: () -> Unit) {
        action()
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack)
                Text(
                    text = stringResource(R.string.downloaded_data_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                text = stringResource(R.string.downloaded_data_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))

            DownloadedDataCard(
                title = stringResource(R.string.downloaded_prices_title),
                summary = stringResource(R.string.downloaded_prices_summary),
                sizeText = formatSize(context, state.priceBytes),
                deleteEnabled = state.priceBytes > 0,
                onDelete = {
                    delete(pricesDeleted) {
                        viewModel.clearData()
                    }
                },
            )
            DownloadedDataCard(
                title = stringResource(R.string.downloaded_search_title),
                summary = stringResource(R.string.downloaded_search_summary),
                sizeText = formatSize(context, state.searchIndexBytes),
                deleteEnabled = state.searchIndexBytes > 0,
                onDelete = {
                    delete(searchDeleted) {
                        viewModel.clearSearchIndex()
                    }
                },
            )
            DownloadedDataCard(
                title = stringResource(R.string.downloaded_services_title),
                summary = stringResource(R.string.downloaded_services_summary),
                sizeText = formatSize(context, state.servicesBytes),
                deleteEnabled = state.servicesBytes > 0,
                onDelete = {
                    delete(servicesDeleted) {
                        viewModel.clearOsmFacilities()
                    }
                },
            )
            DownloadedDataCard(
                title = stringResource(R.string.downloaded_routes_title),
                summary = stringResource(R.string.downloaded_routes_summary),
                sizeText = formatSize(context, state.routeSegmentBytes),
                deleteEnabled = state.routeSegmentBytes > 0,
                onDelete = {
                    delete(routesDeleted) {
                        viewModel.clearRouteSegments()
                    }
                },
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun DownloadedDataCard(
    title: String,
    summary: String,
    sizeText: String,
    deleteEnabled: Boolean,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sizeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = onDelete,
                    enabled = deleteEnabled,
                ) {
                    Text(stringResource(R.string.downloaded_delete))
                }
            }
        }
    }
}

private fun formatSize(context: android.content.Context, bytes: Long): String =
    android.text.format.Formatter.formatFileSize(context, bytes)
