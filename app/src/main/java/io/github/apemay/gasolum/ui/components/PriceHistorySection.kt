/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.data.history.PriceHistoryPoint
import io.github.apemay.gasolum.data.history.PriceHistoryRepository
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.fuelUnitSuffix
import org.koin.core.context.GlobalContext
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HistoryState(
    val loading: Boolean = true,
    val points: List<PriceHistoryPoint> = emptyList(),
)

/**
 * History for the fuel currently being compared. Spanish stations are
 * back-filled from the Ministry's product-filtered history endpoint (cached in
 * Room); other sources do not expose history yet and show that honestly.
 */
@Composable
fun PriceHistorySection(
    station: Station,
    fuel: FuelType,
    modifier: Modifier = Modifier,
) {
    val repository: PriceHistoryRepository = remember { GlobalContext.get().get() }
    val days = PriceHistoryRepository.DEFAULT_DAYS
    val state by produceState(
        initialValue = HistoryState(),
        key1 = station.id,
        key2 = fuel to station.priceOf(fuel)?.price?.value,
    ) {
        value = HistoryState(loading = true)
        value = HistoryState(
            loading = false,
            points = runCatching { repository.load(station, fuel, days) }.getOrDefault(emptyList()),
        )
    }

    HorizontalDivider(modifier = modifier.padding(vertical = 8.dp))
    Column {
        Text(
            text = stringResource(R.string.price_history_title, days),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        when {
            state.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.price_history_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.points.size < 2 -> Text(
                text = stringResource(
                    if (station.id.country == Country.ES) {
                        R.string.price_history_none
                    } else {
                        R.string.price_history_unavailable
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> PriceHistoryChart(
                points = state.points,
                fuel = fuel,
            )
        }
    }
}

@Composable
private fun PriceHistoryChart(
    points: List<PriceHistoryPoint>,
    fuel: FuelType,
) {
    val minPrice = points.minOf { it.price.value }
    val maxPrice = points.maxOf { it.price.value }
    val firstDay = points.first().day
    val lastDay = points.last().day
    val daySpan = (lastDay.toEpochDay() - firstDay.toEpochDay()).coerceAtLeast(1L)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    val labelStyle = MaterialTheme.typography.labelSmall
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val unit = fuelUnitSuffix(fuel.defaultPriceUnit)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${formatFuelPrice(maxPrice)} €/$unit",
                style = labelStyle,
                color = labelColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${formatFuelPrice(minPrice)} €/$unit",
                style = labelStyle,
                color = labelColor,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .padding(vertical = 3.dp),
        ) {
            val top = 4.dp.toPx()
            val bottom = size.height - 4.dp.toPx()
            val span = (maxPrice - minPrice).coerceAtLeast(1)
            val path = Path()
            points.forEachIndexed { index, point ->
                val x = (point.day.toEpochDay() - firstDay.toEpochDay()).toFloat() / daySpan.toFloat() * size.width
                val y = top + (maxPrice - point.price.value).toFloat() / span.toFloat() * (bottom - top)
                if (index == 0 || point.day.toEpochDay() - points[index - 1].day.toEpochDay() > 1) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx(),
            )
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            val last = points.last()
            val lastX = (last.day.toEpochDay() - firstDay.toEpochDay()).toFloat() / daySpan.toFloat() * size.width
            val lastY = top + (maxPrice - last.price.value).toFloat() / span.toFloat() * (bottom - top)
            drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = firstDay.format(dateFormatter),
                style = labelStyle,
                color = labelColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = lastDay.format(dateFormatter),
                style = labelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
