/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import java.util.Locale
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer

internal const val PRICE_LABEL_PROPERTY = "priceLabel"
private const val CLUSTER_COUNT_PROPERTY = "point_count"

/**
 * Adds or toggles the optional price text above station pins. The text colour
 * is matched to the same price tier that colours the pin; the value itself is
 * the already discounted primary-fuel price stored in the station.
 */
internal fun updateMapPriceLabelLayer(
    style: Style,
    sourceId: String,
    layerId: String,
    tierProperty: String,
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

    val priceColor = Expression.match(
        Expression.get(tierProperty),
        Expression.literal(0), Expression.literal(colorLiteral(COLOR_VERY_CHEAP)),
        Expression.literal(1), Expression.literal(colorLiteral(COLOR_CHEAP)),
        Expression.literal(2), Expression.literal(colorLiteral(COLOR_MID)),
        Expression.literal(3), Expression.literal(colorLiteral(COLOR_EXPENSIVE)),
        Expression.literal(4), Expression.literal(colorLiteral(COLOR_VERY_EXPENSIVE)),
        Expression.literal(colorLiteral(COLOR_NEUTRAL)),
    )
    val filter = if (excludeClusters) {
        Expression.all(
            Expression.not(Expression.has(CLUSTER_COUNT_PROPERTY)),
            Expression.has(PRICE_LABEL_PROPERTY),
        )
    } else {
        Expression.has(PRICE_LABEL_PROPERTY)
    }
    style.addLayer(
        SymbolLayer(layerId, sourceId)
            .withFilter(filter)
            .withProperties(
                PropertyFactory.textField(Expression.get(PRICE_LABEL_PROPERTY)),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(11f),
                PropertyFactory.textColor(priceColor),
                PropertyFactory.textHaloColor(0xCC000000.toInt()),
                PropertyFactory.textHaloWidth(0.9f),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_BOTTOM),
                PropertyFactory.textOffset(arrayOf(0f, -2.6f)),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
    )
}

/** MapLibre colour expressions need CSS colour strings, not ARGB integers. */
private fun colorLiteral(color: Int): String =
    String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)
