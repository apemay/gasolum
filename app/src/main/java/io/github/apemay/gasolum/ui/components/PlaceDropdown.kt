// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.favoriteLocationDisplayName
import io.github.apemay.gasolum.core.domain.PlaceResult

/** Dropdown attached to a focused place field: map picker plus suggestions. */
@Composable
fun PlaceDropdown(
    results: List<PlaceResult>,
    favorites: List<FavoriteLocation> = emptyList(),
    onMyLocation: () -> Unit,
    onPickOnMap: () -> Unit,
    onFavoriteSelected: (FavoriteLocation) -> Unit = {},
    onSelect: (PlaceResult) -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth().heightIn(max = 220.dp),
    ) {
        var showFavorites by remember { mutableStateOf(false) }
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                DropdownAction(
                    iconRes = R.drawable.ic_my_location,
                    title = stringResourceSafe(R.string.search_my_location_short),
                    modifier = Modifier.weight(1f),
                    onClick = onMyLocation,
                )
                DropdownAction(
                    iconRes = R.drawable.ic_pin_drop,
                    title = stringResourceSafe(R.string.search_map_short),
                    modifier = Modifier.weight(1f),
                    onClick = onPickOnMap,
                )
                DropdownAction(
                    iconRes = R.drawable.ic_favorite_border,
                    title = stringResourceSafe(R.string.search_favorites_short),
                    modifier = Modifier.weight(1f),
                    onClick = { showFavorites = !showFavorites },
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(
                modifier = Modifier
                    .heightIn(max = 194.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                when {
                    showFavorites && favorites.isEmpty() -> {
                        Text(
                            text = stringResourceSafe(R.string.search_no_favorite_locations),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                    showFavorites -> {
                        favorites.take(6).forEach { favorite ->
                            DropdownRow(
                                iconRes = R.drawable.ic_favorite_filled,
                                title = favoriteLocationDisplayName(favorite.customName, favorite.name),
                                subtitle = "%.5f, %.5f".format(favorite.latitude, favorite.longitude),
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = { onFavoriteSelected(favorite) },
                            )
                        }
                    }
                    results.isNotEmpty() -> {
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
}

@Composable
private fun DropdownAction(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Box(modifier = Modifier.padding(start = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
