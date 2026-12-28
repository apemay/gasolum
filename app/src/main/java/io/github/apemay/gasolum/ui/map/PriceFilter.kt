// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.ui.formatFuelPrice
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Local price interval used by the map price filter. Prices are in millesimal euro. */
data class PriceFilterRange(
    val minMillesimal: Int,
    val maxMillesimal: Int,
) {
    val hasRange: Boolean
        get() = maxMillesimal > minMillesimal

    /**
     * Maximum price allowed by [fraction], or null when the whole price range
     * is allowed. 1 is the top of the slider, 0 the bottom.
     */
    fun cap(fraction: Float): Int? {
        val value = fraction.coerceIn(0f, 1f)
        if (value >= ALL_THRESHOLD) return null
        return minMillesimal +
            ((maxMillesimal - minMillesimal) * value).roundToInt()
    }

    private companion object {
        const val ALL_THRESHOLD = 0.995f
    }
}

fun priceFilterRange(prices: List<Int>): PriceFilterRange? {
    if (prices.isEmpty()) return null
    return PriceFilterRange(prices.minOrNull()!!, prices.maxOrNull()!!)
}

/** Track colour for the maximum allowed price, using the app's price-tier scale. */
internal fun priceFilterColor(fraction: Float): Int = when {
    fraction < 0.2f -> COLOR_VERY_CHEAP
    fraction < 0.4f -> COLOR_CHEAP
    fraction < 0.6f -> COLOR_MID
    fraction < 0.8f -> COLOR_EXPENSIVE
    else -> COLOR_VERY_EXPENSIVE
}

private val CAPSULE_WIDTH = 48.dp
private val CAPSULE_VERTICAL_PADDING = 8.dp
private val HEADER_HEIGHT = 32.dp
private val TRACK_HEIGHT = 152.dp
private val CAPSULE_HEIGHT = HEADER_HEIGHT + TRACK_HEIGHT + CAPSULE_VERTICAL_PADDING * 2
private val TRACK_INSET = 8.dp
private val RAIL_BOTTOM_PADDING = 12.dp
private val TRACK_THICKNESS = 8.dp
private val THUMB_WIDTH = 24.dp
private val THUMB_HEIGHT = 6.dp
private val THUMB_GAP = 2.dp
private val TOOLTIP_GAP = 8.dp

/**
 * Apply the map filter after the user pauses or releases the slider. Moving the
 * thumb itself stays local to this composable, so updating thousands of map
 * markers never runs on every pointer event.
 */
private const val FILTER_SETTLE_DELAY_MS = 180L

/**
 * The top-right map stack is 23.5dp taller than the bottom stack, so the
 * midpoint of the gap between them sits 11.75dp below the centre of the
 * usable map area after the bottom inset is taken out.
 */
internal val PRICE_SLIDER_VERTICAL_OFFSET = 11.75.dp

@Composable
internal fun PriceFilterSlider(
    range: PriceFilterRange,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onFractionChangeFinished: () -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    tooltipOnLeft: Boolean = true,
) {
    var localFraction by remember { mutableFloatStateOf(fraction.coerceIn(0f, 1f)) }
    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(fraction) {
        if (!isDragging) localFraction = fraction.coerceIn(0f, 1f)
    }
    val value = localFraction
    val cap = range.cap(value)
    val color = if (cap == null) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(priceFilterColor(value))
    }
    val label = if (cap == null) {
        stringResource(R.string.price_filter_all)
    } else {
        formatFuelPrice(cap)
    }
    val tooltipLabel = if (cap == null) {
        stringResource(R.string.price_filter_all)
    } else {
        stringResource(
            R.string.price_filter_max,
            formatFuelPrice(cap),
            unit,
        )
    }
    val capsuleColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    val currentOnFractionChange = rememberUpdatedState(onFractionChange)
    val currentOnFractionChangeFinished = rememberUpdatedState(onFractionChangeFinished)
    val density = LocalDensity.current
    val headerHeightPx = with(density) { HEADER_HEIGHT.toPx() }
    val trackHeightPx = with(density) { TRACK_HEIGHT.toPx() }
    val capsulePaddingPx = with(density) { CAPSULE_VERTICAL_PADDING.toPx() }
    val trackInsetPx = with(density) { TRACK_INSET.toPx() }
    val railBottomPaddingPx = with(density) { RAIL_BOTTOM_PADDING.toPx() }
    val capsuleWidthPx = with(density) { CAPSULE_WIDTH.toPx() }
    val tooltipGapPx = with(density) { TOOLTIP_GAP.toPx() }
    val trackTop = capsulePaddingPx + headerHeightPx
    val thumbCenterY = trackTop + trackInsetPx +
        (1f - value) * (trackHeightPx - trackInsetPx * 2f - railBottomPaddingPx)

    fun fractionForY(y: Float): Float {
        val top = trackTop + trackInsetPx
        val bottom = trackTop + trackHeightPx - trackInsetPx - railBottomPaddingPx
        return (1f - (y - top) / (bottom - top)).coerceIn(0f, 1f)
    }

    LaunchedEffect(isDragging, localFraction) {
        if (!isDragging) return@LaunchedEffect
        delay(FILTER_SETTLE_DELAY_MS)
        currentOnFractionChange.value(localFraction)
    }

    Box(modifier = modifier.width(CAPSULE_WIDTH)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = capsuleColor,
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CAPSULE_HEIGHT)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            isDragging = true
                            localFraction = fractionForY(down.position.y)
                            down.consume()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.pressed) {
                                        localFraction = fractionForY(change.position.y)
                                        change.consume()
                                    } else {
                                        break
                                    }
                                }
                            } finally {
                                isDragging = false
                                currentOnFractionChange.value(localFraction)
                                currentOnFractionChangeFinished.value()
                            }
                        }
                    }
                    .semantics {
                        progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                        setProgress { target ->
                            val next = target.coerceIn(0f, 1f)
                            localFraction = next
                            currentOnFractionChange.value(next)
                            currentOnFractionChangeFinished.value()
                            true
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HEADER_HEIGHT)
                        .offset(y = CAPSULE_VERTICAL_PADDING)
                        .align(Alignment.TopCenter),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            textAlign = TextAlign.Center,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TRACK_HEIGHT)
                        .offset(y = -CAPSULE_VERTICAL_PADDING)
                        .align(Alignment.BottomCenter),
                ) {
                    val trackX = size.width / 2f
                    val top = TRACK_INSET.toPx()
                    val bottom = size.height - TRACK_INSET.toPx() - RAIL_BOTTOM_PADDING.toPx()
                    val thumbY = top + (1f - value) * (bottom - top)
                    val activeColor = color
                    val inactiveColor = activeColor.copy(alpha = 0.28f)
                    drawLine(
                        color = inactiveColor,
                        start = Offset(trackX, top),
                        end = Offset(trackX, bottom),
                        strokeWidth = TRACK_THICKNESS.toPx(),
                        cap = StrokeCap.Round,
                    )
                    if (value > 0.001f) {
                        drawLine(
                            color = activeColor,
                            start = Offset(trackX, thumbY),
                            end = Offset(trackX, bottom),
                            strokeWidth = TRACK_THICKNESS.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    val haloWidth = THUMB_WIDTH.toPx() + THUMB_GAP.toPx() * 2f
                    val haloHeight = THUMB_HEIGHT.toPx() + THUMB_GAP.toPx() * 2f
                    drawRoundRect(
                        color = capsuleColor,
                        topLeft = Offset(trackX - haloWidth / 2f, thumbY - haloHeight / 2f),
                        size = Size(haloWidth, haloHeight),
                        cornerRadius = CornerRadius(haloHeight / 2f),
                    )
                    val thumbWidth = THUMB_WIDTH.toPx()
                    val thumbHeight = THUMB_HEIGHT.toPx()
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(trackX - thumbWidth / 2f, thumbY - thumbHeight / 2f),
                        size = Size(thumbWidth, thumbHeight),
                        cornerRadius = CornerRadius(thumbHeight / 2f),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.tooltipPlacement(
                tooltipOnLeft = tooltipOnLeft,
                anchorY = thumbCenterY,
                parentWidth = capsuleWidthPx,
                gap = tooltipGapPx,
            ),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1B1B1B),
                contentColor = Color.White,
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = tooltipLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private fun Modifier.tooltipPlacement(
    tooltipOnLeft: Boolean,
    anchorY: Float,
    parentWidth: Float,
    gap: Float,
): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    val x = if (tooltipOnLeft) {
        -placeable.width - gap
    } else {
        parentWidth + gap
    }
    val y = anchorY - placeable.height / 2f
    layout(0, 0) {
        placeable.place(x.roundToInt(), y.roundToInt())
    }
}
