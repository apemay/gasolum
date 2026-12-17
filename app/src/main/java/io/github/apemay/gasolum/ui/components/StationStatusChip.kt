// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.StationOpenState

/**
 * Shared opening-state chip for station lists and station sheets.
 * It uses only an outline and coloured text, not a filled background.
 */
@Composable
internal fun StationStatusChip(state: StationOpenState) {
    val color = when (state) {
        StationOpenState.OPEN -> MaterialTheme.colorScheme.primary
        StationOpenState.CLOSED -> MaterialTheme.colorScheme.error
        StationOpenState.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color),
    ) {
        Text(
            text = stringResource(
                when (state) {
                    StationOpenState.OPEN -> R.string.station_open_female
                    StationOpenState.CLOSED -> R.string.station_closed_female
                    StationOpenState.UNKNOWN -> R.string.station_hours_unknown
                },
            ),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
