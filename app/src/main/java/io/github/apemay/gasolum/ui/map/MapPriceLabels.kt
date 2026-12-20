/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.TypedValue
import androidx.core.graphics.createBitmap
import java.util.Locale
import kotlin.math.ceil
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.geojson.Feature

internal const val PRICE_LABEL_PROPERTY = "priceLabel"
internal const val PRICE_LABEL_IMAGE_PROPERTY = "priceLabelImage"
private const val CLUSTER_COUNT_PROPERTY = "point_count"

/**
 * Adds a price label image to the map style and attaches its id to the station
 * feature. The image is a compact pill filled with the pin's tier colour, with
 * contrasting bold text, a subtle drop shadow and a short pointed tail.
 */
internal fun addMapPriceLabel(
    context: Context,
    style: Style,
    feature: Feature,
    priceText: String,
    tier: Int,
) {
    val fillColor = priceTierColor(tier)
    val imageId = priceLabelImageId(priceText, fillColor)
    if (style.getImage(imageId) == null) {
        val textColor = if (tier == 2) Color.rgb(26, 26, 26) else Color.WHITE
        style.addImage(imageId, priceLabelBitmap(context, priceText, fillColor, textColor))
    }
    feature.addStringProperty(PRICE_LABEL_PROPERTY, priceText)
    feature.addStringProperty(PRICE_LABEL_IMAGE_PROPERTY, imageId)
}

/**
 * Adds or toggles the optional price labels above station pins. The label is
 * already a bitmap so there is no dark text halo; the tail in the image points
 * down to the pin.
 */
internal fun updateMapPriceLabelLayer(
    style: Style,
    sourceId: String,
    layerId: String,
    excludeClusters: Boolean,
    visible: Boolean,
) {
    val existing = style.getLayer(layerId)
    if (existing != null) {
        existing.setProperties(
            PropertyFactory.visibility(if (visible) Property.VISIBLE else Property.NONE),
        )
        return
    }
    if (!visible) return

    val filter = if (excludeClusters) {
        Expression.all(
            Expression.not(Expression.has(CLUSTER_COUNT_PROPERTY)),
            Expression.has(PRICE_LABEL_IMAGE_PROPERTY),
        )
    } else {
        Expression.has(PRICE_LABEL_IMAGE_PROPERTY)
    }
    style.addLayer(
        SymbolLayer(layerId, sourceId)
            .withFilter(filter)
            .withProperties(
                PropertyFactory.iconImage(Expression.get(PRICE_LABEL_IMAGE_PROPERTY)),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                // The pin glyph is about 27 dp tall. The tail overlaps the
                // top of the pin circle by roughly 2 dp.
                PropertyFactory.iconOffset(arrayOf(0f, -21f)),
            ),
    )
}

private fun priceTierColor(tier: Int): Int = when (tier) {
    0 -> COLOR_VERY_CHEAP
    1 -> COLOR_CHEAP
    2 -> COLOR_MID
    3 -> COLOR_EXPENSIVE
    4 -> COLOR_VERY_EXPENSIVE
    else -> COLOR_NEUTRAL
}

private fun priceLabelImageId(text: String, color: Int): String =
    String.format(Locale.ROOT, "price-label-%06X-%08X", color and 0xFFFFFF, text.hashCode())

private fun priceLabelBitmap(
    context: Context,
    text: String,
    fillColor: Int,
    textColor: Int,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val margin = 0.5f * density
    val shadowOffset = 0.8f * density
    val paddingH = 2.8f * density
    val paddingV = 1.5f * density
    val tailHeight = 4.5f * density
    val tailWidth = 10f * density

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            10.5f,
            context.resources.displayMetrics,
        )
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        color = textColor
    }
    val metrics = textPaint.fontMetrics
    val textHeight = metrics.descent - metrics.ascent
    val pillWidth = textPaint.measureText(text) + paddingH * 2f
    val pillHeight = textHeight + paddingV * 2f
    val width = ceil(pillWidth + margin * 2f).toInt().coerceAtLeast(1)
    val height = ceil(pillHeight + tailHeight + shadowOffset + margin * 2f)
        .toInt()
        .coerceAtLeast(1)

    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val centerX = width / 2f
    val left = margin
    val top = margin
    val right = left + pillWidth
    val bottom = top + pillHeight
    val tipY = bottom + tailHeight

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(61, 0, 0, 0)
        style = Paint.Style.FILL
    }

    // Subtle drop shadow, then the solid pin-coloured bubble. No outline.
    canvas.drawRoundRect(
        left, top + shadowOffset, right, bottom + shadowOffset,
        pillHeight / 2f, pillHeight / 2f, shadow,
    )
    canvas.drawPath(
        Path().apply {
            moveTo(centerX - tailWidth / 2f, bottom + shadowOffset)
            lineTo(centerX + tailWidth / 2f, bottom + shadowOffset)
            lineTo(centerX, tipY + shadowOffset)
            close()
        },
        shadow,
    )

    canvas.drawRoundRect(
        left, top, right, bottom,
        pillHeight / 2f, pillHeight / 2f, fill,
    )
    canvas.drawPath(
        Path().apply {
            moveTo(centerX - tailWidth / 2f, bottom)
            lineTo(centerX + tailWidth / 2f, bottom)
            lineTo(centerX, tipY)
            close()
        },
        fill,
    )

    val baseline = top + pillHeight / 2f - (metrics.ascent + metrics.descent) / 2f
    canvas.drawText(text, centerX, baseline, textPaint)
    return bitmap
}
