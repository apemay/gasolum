// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationOpenState
import io.github.apemay.gasolum.core.domain.stationOpening
import io.github.apemay.gasolum.ui.fuelLabel
import java.util.Locale

@Composable
internal fun StationRow(
    station: Station,
    fuels: List<FuelType>,
    center: GeoPoint?,
    showCountryCode: Boolean,
    onClick: () -> Unit,
    onNavigate: () -> Unit,
    onShowOnMap: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    freshnessAgeMinutes: Long? = null,
    modifier: Modifier = Modifier,
    extraInfo: (@Composable () -> Unit)? = null,
    striped: Boolean = false,
) {
    val fuel = fuels.firstOrNull { station.priceOf(it) != null }
        ?: station.prices.firstOrNull()?.fuel
    val price = fuel?.let(station::priceOf)
    val opening = stationOpening(station)
    val distance = center?.let { GeoMath.distanceMetres(it, station.location) }
    val address = station.address.ifBlank { station.city }
    val detail = buildList {
        distance?.let { add(distanceText(it)) }
        add(address)
    }.joinToString(" · ")
    val prefix = if (showCountryCode) "${station.id.country.isoCode} · " else ""
    val stripeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .then(
                if (striped) {
                    Modifier.drawWithContent {
                        drawContent()
                        val step = 14.dp.toPx()
                        val stroke = 2.dp.toPx()
                        val stripe = stripeColor
                        clipRect {
                            var x = -size.height
                            while (x < size.width) {
                                drawLine(
                                    color = stripe,
                                    start = androidx.compose.ui.geometry.Offset(x, size.height),
                                    end = androidx.compose.ui.geometry.Offset(x + size.height, 0f),
                                    strokeWidth = stroke,
                                )
                                x += step
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = station.brand.ifBlank { station.city },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFavorite) R.drawable.ic_favorite_filled
                                else R.drawable.ic_favorite_border,
                            ),
                            contentDescription = stringResource(R.string.station_favorites_filter),
                            modifier = Modifier.size(16.dp),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onShowOnMap,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_map),
                            contentDescription = stringResource(R.string.station_show_on_map),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onNavigate,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_directions),
                            contentDescription = stringResource(R.string.station_directions),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StationStatusChip(opening.state)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = prefix + detail,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                extraInfo?.invoke()
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 140.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = price?.let {
                            "${formatPrice(it.price.value)} €/${unitSuffix(it.unit)}"
                        } ?: "—",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (price?.appliedDiscount != null) {
                        Icon(
                            imageVector = PercentIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp).padding(start = 2.dp),
                        )
                    }
                }
                fuel?.let {
                    Text(
                        text = fuelLabel(it),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    StationPriceAge(
                        station = station,
                        freshnessAgeMinutes = freshnessAgeMinutes,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private fun distanceText(metres: Double): String =
    if (metres < 1_000) "${metres.toInt()} m"
    else String.format(Locale.getDefault(), "%.1f km", metres / 1_000)

private fun formatPrice(millesimal: Int): String =
    String.format(Locale.getDefault(), "%.3f", millesimal / 1_000.0)

private fun unitSuffix(unit: PriceUnit): String = when (unit) {
    PriceUnit.LITRE -> "l"
    PriceUnit.KILOGRAM -> "kg"
    PriceUnit.CUBIC_METRE -> "m³"
    PriceUnit.KILOWATT_HOUR -> "kWh"
}
