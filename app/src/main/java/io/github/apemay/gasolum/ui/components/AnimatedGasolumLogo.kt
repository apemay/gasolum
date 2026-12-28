/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private val GasolumGreen = Color(0xFFB8F2D0)
private val GasolumDark = Color(0xFF132A23)

// The pump continues a little below the drop, over the background colour, so
// its anti-aliased lower edge cannot leave a dark seam on the droplet at small sizes.
private const val PumpBottom = 500f

private data class SplashParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
)

private data class LogoAnimation(
    val scaleX: Float,
    val scaleY: Float,
    val splashes: List<SplashParticle>,
)

/**
 * The Gasolum drop falling into its final logo shape.
 *
 * The pump silhouette is always drawn in the background colour, so it stays
 * hidden until the dark drop grows behind it and reveals the cut-out. The
 * animation starts when the logo becomes visible and can be replayed by
 * tapping it; it never blocks the surrounding screen.
 */
@Composable
fun AnimatedGasolumLogo(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
) {
    val progress = remember { Animatable(1f) }
    var trigger by remember { mutableIntStateOf(0) }
    var isVisible by remember { mutableStateOf(false) }
    val windowSize = LocalWindowInfo.current.containerSize

    LaunchedEffect(isVisible) {
        if (isVisible) trigger += 1
    }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1400, easing = LinearEasing),
        )
    }

    val dropPath = remember { dropPath() }
    val pumpPath = remember { pumpPath() }
    val interactionSource = remember { MutableInteractionSource() }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .onGloballyPositioned { coordinates ->
                val rect = coordinates.boundsInWindow()
                val nowVisible = windowSize.width > 0 && windowSize.height > 0 &&
                    rect.bottom > 0f && rect.top < windowSize.height.toFloat() &&
                    rect.right > 0f && rect.left < windowSize.width.toFloat()
                if (nowVisible != isVisible) isVisible = nowVisible
            }
            .clickable(
                // A ripple would tint the logo background while the drop animates.
                interactionSource = interactionSource,
                indication = null,
            ) { trigger += 1 }
            .semantics { contentDescription = "Gasolum" },
    ) {
        drawGasolumLogo(progress.value, dropPath, pumpPath)
    }
}

private fun DrawScope.drawGasolumLogo(
    progress: Float,
    dropPath: Path,
    pumpPath: Path,
) {
    val animation = logoAnimation(progress)
    drawRect(GasolumGreen)
    val side = size.minDimension
    withTransform({
        translate(
            (size.width - side) / 2f,
            (size.height - side) / 2f,
        )
        scale(side / 512f, side / 512f, pivot = Offset.Zero)
        translate(245.77f, 262.8f)
        scale(0.93f, 0.93f, pivot = Offset.Zero)
        translate(-256f, -271f)
    }) {
        withTransform({
            translate(256f, 24f)
            scale(animation.scaleX, animation.scaleY, pivot = Offset.Zero)
            translate(-256f, -24f)
        }) {
            drawPath(dropPath, GasolumDark)
        }
        animation.splashes.forEach { splash ->
            if (splash.radius > 0f) {
                drawCircle(GasolumDark, splash.radius, Offset(splash.x, splash.y))
            }
        }
        // The pump is fixed and painted with the background colour, so it is
        // hidden until the drop behind it reveals the final cut-out.
        drawPath(pumpPath, GasolumGreen)
    }
}

private fun logoAnimation(progress: Float): LogoAnimation {
    val p = progress.coerceIn(0f, 1f)
    if (p >= 1f) return LogoAnimation(1f, 1f, emptyList())

    var scaleX: Float
    var scaleY: Float
    var splash1 = SplashParticle(92f, 435f, 0f)
    var splash2 = SplashParticle(425f, 450f, 0f)
    var splash3 = SplashParticle(415f, 420f, 0f)

    if (p < 0.60f) {
        val raw = p / 0.60f
        val eased = raw * raw * raw
        val stretch = sin(raw * PI).toFloat() * 0.26f
        scaleY = 0.02f + 0.98f * eased
        scaleX = maxOf(0.02f, scaleY * (1f - stretch))
    } else {
        val t = (p - 0.60f) / 0.40f
        val damp = exp((-t * 2.6f).toDouble()).toFloat()
        val oscillation = sin(t * PI * 2.3).toFloat() * damp
        scaleY = 1f - abs(oscillation) * 0.14f
        scaleX = 1f + oscillation * 0.18f

        val p1 = (t / 0.85f).coerceAtMost(1f)
        if (p1 < 1f) {
            val m1 = 1f - (1f - p1) * (1f - p1)
            splash1 = SplashParticle(
                x = 92f - m1 * 52f,
                y = 435f - sin(p1 * PI).toFloat() * 72f,
                radius = (1f - p1.pow(1.3f)) * 12.5f,
            )
        }
        val p2 = (t / 0.70f).coerceAtMost(1f)
        if (p2 < 1f) {
            val m2 = 1f - (1f - p2) * (1f - p2)
            splash2 = SplashParticle(
                x = 425f + m2 * 64f,
                y = 450f - sin(p2 * PI).toFloat() * 38f,
                radius = (1f - p2.pow(1.4f)) * 9.5f,
            )
        }
        val p3 = ((t - 0.08f) / 0.65f).coerceIn(0f, 1f)
        if (p3 > 0f && p3 < 1f) {
            val m3 = 1f - (1f - p3) * (1f - p3)
            splash3 = SplashParticle(
                x = 415f + m3 * 38f,
                y = 420f - sin(p3 * PI).toFloat() * 65f,
                radius = (1f - p3) * 6.5f,
            )
        }
    }
    return LogoAnimation(scaleX, scaleY, listOf(splash1, splash2, splash3))
}

private fun dropPath(): Path = Path().apply {
    fillType = PathFillType.NonZero
    moveTo(256f, 24f)
    cubicTo(315f, 115f, 456f, 225f, 456f, 368f)
    cubicTo(456f, 444f, 408f, 478f, 358f, 486f)
    lineTo(154f, 486f)
    cubicTo(110f, 478f, 78f, 442f, 78f, 368f)
    cubicTo(78f, 240f, 245f, 145f, 256f, 24f)
    close()
}

private fun pumpPath(): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    moveTo(358f, PumpBottom)
    lineTo(358f, 468f)
    cubicTo(358f, 461f, 352f, 456f, 345f, 456f)
    lineTo(334f, 456f)
    lineTo(334f, 372f)
    lineTo(348f, 372f)
    cubicTo(351f, 372f, 354f, 374f, 354f, 378f)
    lineTo(354f, 422f)
    cubicTo(354f, 439f, 367f, 452f, 384f, 452f)
    cubicTo(401f, 452f, 414f, 439f, 414f, 422f)
    lineTo(414f, 338f)
    cubicTo(414f, 329f, 410f, 321f, 404f, 315f)
    lineTo(374f, 285f)
    cubicTo(369f, 280f, 361f, 280f, 356f, 285f)
    cubicTo(351f, 290f, 351f, 298f, 356f, 303f)
    lineTo(388f, 335f)
    cubicTo(392f, 339f, 394f, 344f, 394f, 350f)
    lineTo(394f, 422f)
    cubicTo(394f, 428f, 389f, 432f, 384f, 432f)
    cubicTo(379f, 432f, 374f, 428f, 374f, 422f)
    lineTo(374f, 378f)
    cubicTo(374f, 362f, 364f, 352f, 348f, 352f)
    lineTo(334f, 352f)
    lineTo(334f, 268f)
    cubicTo(334f, 244f, 314f, 226f, 290f, 226f)
    lineTo(222f, 226f)
    cubicTo(198f, 226f, 178f, 244f, 178f, 268f)
    lineTo(178f, 456f)
    lineTo(167f, 456f)
    cubicTo(160f, 456f, 154f, 461f, 154f, 468f)
    lineTo(154f, PumpBottom)
    close()
    moveTo(220f, 250f)
    lineTo(292f, 250f)
    cubicTo(302f, 250f, 310f, 258f, 310f, 268f)
    lineTo(310f, 320f)
    cubicTo(310f, 328f, 304f, 334f, 296f, 334f)
    lineTo(216f, 334f)
    cubicTo(208f, 334f, 202f, 328f, 202f, 320f)
    lineTo(202f, 268f)
    cubicTo(202f, 258f, 210f, 250f, 220f, 250f)
    close()
}
