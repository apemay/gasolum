// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.apemay.gasolum.R

/**
 * Shared price verification line used by station rows and station details.
 * It reports how old the official snapshot represented by the station is,
 * not when its source says the price changed.
 */
@Composable
internal fun StationPriceAge(
    verifiedAtMillis: Long?,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
) {
    val nowMillis = LocalNowMillis.current.value
    val ageMinutes = verifiedAtMillis?.let {
        ((nowMillis - it) / 60_000L).coerceAtLeast(0L)
    }
    val text = when {
        ageMinutes == null -> stringResource(R.string.station_price_unverified)
        ageMinutes < 2 -> stringResource(R.string.station_verified_now)
        else -> stringResource(
            R.string.station_verified_ago,
            relativeAgeLabel(ageMinutes),
        )
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun relativeAgeLabel(ageMinutes: Long): String {
    val minutes = ageMinutes.coerceAtLeast(0)
    return when {
        minutes < 60 -> stringResource(R.string.relative_minutes, minutes.toInt())
        minutes < 48 * 60 -> stringResource(R.string.relative_hours, (minutes / 60).toInt())
        else -> stringResource(R.string.relative_days, (minutes / (24 * 60)).toInt())
    }
}
