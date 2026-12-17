// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.apemay.gasolum.R
import androidx.core.net.toUri

/** Minimal, clickable attribution replacing MapLibre's logo. */
@Composable
fun MapAttribution(satellite: Boolean = false, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Text(
        text = stringResource(if (satellite) R.string.map_attribution_satellite else R.string.map_attribution),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .clickable {
                ContextCompat.startActivity(
                    context,
                    Intent(Intent.ACTION_VIEW, "https://www.openstreetmap.org/copyright".toUri()),
                    null,
                )
            }
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                MaterialTheme.shapes.extraSmall,
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}
