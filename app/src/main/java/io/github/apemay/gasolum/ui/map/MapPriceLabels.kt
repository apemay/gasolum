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
 * feature. The image is a small white pill, outlined and lettered in the pin's
 * tier colour, with a short tail that visually joins it to the pin.
 */
internal fun addMapPriceLabel(
    context: Context,
    style: Style,
    feature: Feature,
    priceText: String,
    tier: Int,
) {
    val color = priceTierColor(tier)
    val imageId = priceLabelImageId(priceText, color)
    if (style.getImage(imageId) == null) {
        style.addImage(imageId, priceLabelBitmap(context, priceText, color))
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
                // The current pin glyph is 27 dp tall after iconSize 0.72;
                // this places the bubble tail just into the top of the pin.
                PropertyFactory.iconOffset(arrayOf(0f, -22f)),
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

private fun priceLabelBitmap(context: Context, text: String, color: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val stroke = 1.2f * density
    val margin = stroke
    val paddingH = 6f * density
    val paddingV = 3.5f * density
    val tailHeight = 4.5f * density
    val tailWidth = 9f * density

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            10.5f,
            context.resources.displayMetrics,
        )
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        this.color = color
    }
    val metrics = textPaint.fontMetrics
    val textHeight = metrics.descent - metrics.ascent
    val pillWidth = textPaint.measureText(text) + paddingH * 2f
    val pillHeight = textHeight + paddingV * 2f
    val width = ceil(pillWidth + margin * 2f).toInt().coerceAtLeast(1)
    val height = ceil(pillHeight + tailHeight + margin * 2f).toInt().coerceAtLeast(1)

    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val left = margin
    val top = margin
    val right = width - margin
    val bottom = top + pillHeight
    val radius = pillHeight / 2f

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = Color.WHITE
        style = Paint.Style.FILL
    }
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    canvas.drawRoundRect(left, top, right, bottom, radius, radius, fill)
    canvas.drawRoundRect(left, top, right, bottom, radius, radius, border)

    val baseY = bottom - stroke
    val tipY = height - margin
    val tail = Path().apply {
        moveTo(width / 2f - tailWidth / 2f, baseY)
        lineTo(width / 2f + tailWidth / 2f, baseY)
        lineTo(width / 2f, tipY)
        close()
    }
    canvas.drawPath(tail, fill)
    canvas.drawLine(width / 2f - tailWidth / 2f, baseY, width / 2f, tipY, border)
    canvas.drawLine(width / 2f + tailWidth / 2f, baseY, width / 2f, tipY, border)

    val baseline = top + pillHeight / 2f - (metrics.ascent + metrics.descent) / 2f
    canvas.drawText(text, width / 2f, baseline, textPaint)
    return bitmap
}
