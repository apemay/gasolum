// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.offline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.OfflineRegion
import io.github.apemay.gasolum.ui.components.BackButton
import org.koin.core.context.GlobalContext

@Composable
fun OfflineScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: OfflineViewModel = viewModel(factory = offlineViewModelFactory())
    val state by viewModel.state.collectAsState()

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.offline_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Text(
            text = stringResource(R.string.offline_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        state.installed.forEach { installed ->
            val region = state.regions.firstOrNull { it.id == installed.regionId }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.offline_installed, installed.name, installed.placeCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(
                            R.string.offline_installed_date,
                            formatDate(installed.installedAt.toEpochMilliseconds()),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (region != null) {
                    TextButton(
                        onClick = { viewModel.install(region) },
                        enabled = state.installingRegionId == null,
                    ) {
                        Text(stringResource(R.string.offline_update))
                    }
                }
                TextButton(onClick = { viewModel.delete(installed) }) {
                    Text(stringResource(R.string.offline_delete))
                }
            }
        }
        if (state.installed.isNotEmpty()) {
            TextButton(onClick = viewModel::deleteAll) {
                Text(stringResource(R.string.offline_delete_all))
            }
            HorizontalDivider()
        }

        if (state.installingRegionId != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (state.progress < 70) R.string.offline_downloading else R.string.offline_indexing,
                        state.progress,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (state.progress < 70 && state.totalBytes > 0) {
                    Text(
                        text = stringResource(
                            R.string.offline_downloaded_size,
                            formatSize(state.downloadedBytes),
                            formatSize(state.totalBytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { state.progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = viewModel::cancel) {
                Text(stringResource(R.string.offline_cancel))
            }
        }

        state.errorMessage?.let { message ->
            Text(
                text = if (message == "cancelled") {
                    stringResource(R.string.offline_cancelled)
                } else {
                    stringResource(R.string.offline_error, message)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.regions) { region ->
                RegionRow(
                    region = region,
                    progress = state.progress,
                    installing = state.installingRegionId == region.id,
                    installed = state.installed.any { it.regionId == region.id },
                    onInstall = { viewModel.install(region) },
                    onDelete = { state.installed.firstOrNull { it.regionId == region.id }?.let(viewModel::delete) },
                )
            }
        }
    }
}

@Composable
private fun formatSize(bytes: Long): String =
    android.text.format.Formatter.formatFileSize(androidx.compose.ui.platform.LocalContext.current, bytes)

private fun formatDate(epochMillis: Long): String =
    java.time.Instant.ofEpochMilli(epochMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))

@Composable
private fun RegionRow(
    region: OfflineRegion,
    progress: Int,
    installing: Boolean,
    installed: Boolean,
    onInstall: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = region.name, style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.offline_size, region.approxSizeMb),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        when {
            installing -> Text(
                text = stringResource(
                    if (progress < 70) R.string.offline_downloading else R.string.offline_indexing,
                    progress,
                ),
                style = MaterialTheme.typography.labelMedium,
            )
            installed -> Row {
                TextButton(onClick = onInstall) {
                    Text(stringResource(R.string.offline_update))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.offline_delete))
                }
            }
            else -> TextButton(onClick = onInstall) { Text(stringResource(R.string.offline_download)) }
        }
    }
    HorizontalDivider()
}

@Composable
private fun offlineViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val koin = GlobalContext.get()
        return OfflineViewModel(koin.get(), koin.get()) as T
    }
}
