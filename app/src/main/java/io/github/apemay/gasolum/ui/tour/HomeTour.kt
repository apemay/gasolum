// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.apemay.gasolum.R

enum class HomeTourStep(val titleRes: Int, val bodyRes: Int) {
    LOCATION(R.string.tour_step_location_title, R.string.tour_step_location_body),
    ROUTE(R.string.tour_step_route_title, R.string.tour_step_route_body),
    ACCOUNT(R.string.tour_step_account_title, R.string.tour_step_account_body),
    CONTROLS(R.string.tour_step_controls_title, R.string.tour_step_controls_body),
}

@Composable
fun HomeTour(
    targets: Map<HomeTourStep, Rect>,
    onComplete: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(HomeTourStep.LOCATION) }
    BackHandler { onComplete() }

    val scrim = io.github.apemay.gasolum.ui.theme.ForestNight.copy(alpha = 0.75f)
    val border = MaterialTheme.colorScheme.primary
    val target = targets[step]
    val isLastStep = step == HomeTourStep.entries.last()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padding = 6.dp.toPx()
            val radius = 12.dp.toPx()
            val cutout = target?.let {
                Rect(
                    left = it.left - padding,
                    top = it.top - padding,
                    right = it.right + padding,
                    bottom = it.bottom + padding,
                )
            }
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                cutout?.let { addRoundRect(RoundRect(it, CornerRadius(radius))) }
            }
            drawPath(path, scrim)
            cutout?.let {
                drawRoundRect(
                    color = border,
                    topLeft = it.topLeft,
                    size = it.size,
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { } },
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.tour_progress,
                        step.ordinal + 1,
                        HomeTourStep.entries.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(step.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(step.bodyRes),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isLastStep) Arrangement.End else Arrangement.SpaceBetween,
                ) {
                    if (!isLastStep) {
                        TextButton(onClick = onComplete) {
                            Text(stringResource(R.string.tour_skip))
                        }
                    }
                    Button(
                        onClick = {
                            if (isLastStep) {
                                onComplete()
                            } else {
                                step = HomeTourStep.entries[step.ordinal + 1]
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if (isLastStep) R.string.tour_done else R.string.tour_next,
                            ),
                        )
                    }
                }
            }
        }
    }
}
