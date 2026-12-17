// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.Station

/** Shared price-age line used by station rows and station details. */
@Composable
internal fun StationPriceAge(
    station: Station,
    freshnessAgeMinutes: Long?,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
) {
    val updated = station.prices.mapNotNull { it.officialUpdatedAt }.maxOrNull()
    val text = when {
        updated != null -> stringResource(
            R.string.station_changed_ago,
            relativeAge(System.currentTimeMillis() - updated.toEpochMilliseconds()),
        )
        freshnessAgeMinutes != null -> stringResource(
            R.string.station_updated_ago,
            relativeAge(freshnessAgeMinutes * 60_000),
        )
        else -> stringResource(R.string.station_price_date_unknown)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "€",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun relativeAge(millis: Long): String {
    val minutes = (millis / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> "menos de 1 min"
        minutes < 60 -> "$minutes min"
        minutes < 48 * 60 -> "${minutes / 60} h"
        else -> "${minutes / (24 * 60)} d"
    }
}
