/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.favoriteDisplayName
import io.github.apemay.gasolum.core.domain.officialName
import io.github.apemay.gasolum.ui.branding.BrandLogos
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.fuelUnitSuffix

/**
 * Persistent summary of the selected station. It replaces the full details
 * sheet when the sheet is dragged down, so the selected station remains
 * visible without covering the map.
 */
@Composable
fun StationMiniBar(
    station: Station,
    fuels: List<FuelType>,
    customName: String? = null,
    showBrandLogos: Boolean = true,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val logo = if (showBrandLogos) BrandLogos.forBrand(station.brand) else null
    val fuel = fuels.firstOrNull { station.priceOf(it) != null }
        ?: station.prices.firstOrNull()?.fuel
    val price = fuel?.let(station::priceOf)
    val name = favoriteDisplayName(customName, station.officialName())

    Surface(
        onClick = onExpand,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            logo?.let {
                BrandLogoBadge(
                    logo = it,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (price != null) {
                Row(
                    modifier = Modifier.padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${formatFuelPrice(price.price.value)} €/${fuelUnitSuffix(price.unit)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (price.appliedDiscount != null) {
                        Icon(
                            imageVector = PercentIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.common_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
