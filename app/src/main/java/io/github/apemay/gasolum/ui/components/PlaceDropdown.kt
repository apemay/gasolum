// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.PlaceResult

/** Dropdown attached to a focused place field: map picker plus suggestions. */
@Composable
fun PlaceDropdown(
    results: List<PlaceResult>,
    onMyLocation: () -> Unit,
    onPickOnMap: () -> Unit,
    onSelect: (PlaceResult) -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth().heightIn(max = 220.dp),
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = 194.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                DropdownRow(
                    iconRes = R.drawable.ic_my_location,
                    title = stringResourceSafe(R.string.use_current_location),
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onMyLocation,
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                DropdownRow(
                    iconRes = R.drawable.ic_pin_drop,
                    title = stringResourceSafe(R.string.route_pick_on_map),
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onPickOnMap,
                )
                if (results.isNotEmpty()) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    results.take(6).forEach { place ->
                        DropdownRow(
                            iconRes = R.drawable.ic_origin,
                            title = place.name,
                            subtitle = place.city,
                            onClick = { onSelect(place) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DropdownRow(
    iconRes: Int,
    title: String,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = tint,
        )
        Box(modifier = Modifier.padding(start = 10.dp)) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun stringResourceSafe(id: Int): String = androidx.compose.ui.res.stringResource(id)
