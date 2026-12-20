// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R

private const val OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright"
private const val OPENMAPTILES_ATTRIBUTION = "https://openmaptiles.org/docs/terminology/attribution/"
private const val OPENFREEMAP = "https://openfreemap.org/"

/**
 * Compact map attribution. "© OpenStreetMap" remains visible at all times, as
 * required by the OSM attribution guidelines; the remaining credits and links
 * (OpenMapTiles, OpenFreeMap and, in satellite mode, Esri) are behind the
 * expand control. The expanded panel also links to the ODbL and OpenMapTiles
 * licence information.
 */
@Composable
fun MapAttribution(satellite: Boolean = false, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    var expanded by remember { mutableStateOf(false) }
    val compact = stringResource(
        if (satellite) R.string.map_attribution_satellite else R.string.map_attribution,
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 2.dp,
                shadowElevation = 3.dp,
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (satellite) {
                        AttributionLine(
                            text = stringResource(R.string.map_attribution_satellite_credit),
                        )
                    }
                    AttributionLine(
                        text = stringResource(R.string.map_attribution_osm),
                        onClick = { uriHandler.openUri(OSM_COPYRIGHT) },
                    )
                    AttributionLine(
                        text = stringResource(R.string.map_attribution_openmaptiles),
                        onClick = { uriHandler.openUri(OPENMAPTILES_ATTRIBUTION) },
                    )
                    AttributionLine(
                        text = stringResource(R.string.map_attribution_openfreemap),
                        onClick = { uriHandler.openUri(OPENFREEMAP) },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        ) {
            Row(
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = compact,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_down),
                    contentDescription = stringResource(
                        if (expanded) R.string.map_attribution_collapse
                        else R.string.map_attribution_expand,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 1.dp)
                        .size(14.dp)
                        .rotate(if (expanded) 180f else 0f),
                )
            }
        }
    }
}

@Composable
private fun AttributionLine(text: String, onClick: (() -> Unit)? = null) {
    val link = onClick != null
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (link) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        textDecoration = if (link) TextDecoration.Underline else null,
        modifier = Modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
    )
}
