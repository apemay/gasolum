/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.data.refresh.PriceRefreshUiState
import io.github.apemay.gasolum.ui.formatDecimal

/**
 * The price-refresh status sits below the map instead of covering it. The map
 * gets the remaining height and shrinks/grows with the bar's animated
 * visibility. Reuses the same wording and progress as the onboarding download.
 */
@Composable
fun PriceRefreshBar(
    state: PriceRefreshUiState,
    modifier: Modifier = Modifier,
) {
    val processing = state.processing
    val totalItems = state.totalItems
    val processedItems = state.processedItems
    val totalBytes = state.totalBytes
    val progress = when {
        processing && totalItems != null && totalItems > 0 && processedItems != null ->
            processedItems.toFloat() / totalItems.toFloat()
        !processing && totalBytes != null && totalBytes > 0 ->
            state.bytesRead.toFloat() / totalBytes.toFloat()
        else -> null
    }
    val title = if (processing) {
        stringResource(R.string.onboarding_download_processing)
    } else {
        stringResource(R.string.price_update_title)
    }
    val detail = when {
        processing && processedItems != null && totalItems != null && totalItems > 0 ->
            stringResource(
                R.string.onboarding_processing_items,
                processedItems,
                totalItems,
            )
        processing && processedItems != null ->
            stringResource(
                R.string.onboarding_processing_items_unknown,
                processedItems,
            )
        !processing && totalBytes != null && totalBytes > 0 ->
            stringResource(
                R.string.onboarding_download_progress,
                formatDecimal(state.bytesRead / 1_048_576.0, 1),
                formatDecimal(totalBytes / 1_048_576.0, 1),
            )
        !processing && state.bytesRead > 0 ->
            stringResource(
                R.string.onboarding_download_progress_unknown,
                formatDecimal(state.bytesRead / 1_048_576.0, 1),
            )
        else -> null
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = detail ?: stringResource(R.string.price_update_preparing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (progress ?: 0f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, top = 6.dp)
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

/** Same visual language for the detour calculation, shown below the map. */
@Composable
fun DetourProgressBar(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.route_detours_calculating),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
