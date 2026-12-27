/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.geojson.Feature

internal const val PRICE_LABEL_PROPERTY = "priceLabel"
private const val CLUSTER_COUNT_PROPERTY = "point_count"

/** Attaches the formatted price that the price layer reads from the feature. */
internal fun addPriceText(feature: Feature, priceText: String) {
    feature.addStringProperty(PRICE_LABEL_PROPERTY, priceText)
}

/**
 * Draws the price inside the white pill of the price pin. The pin image is
 * anchored at the feature point, so this layer uses the same anchor plus a
 * fixed offset in ems to centre the text in the pill's price slot.
 */
internal fun updatePriceTextLayer(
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
            Expression.has(PRICE_LABEL_PROPERTY),
        )
    } else {
        Expression.has(PRICE_LABEL_PROPERTY)
    }
    // Noto Sans Regular uses tabular (equal-advance) digits, so every formatted
    // price has the same width and the slot computed for "2,888" fits all of them.
    style.addLayer(
        SymbolLayer(layerId, sourceId)
            .withFilter(filter)
            .withProperties(
                PropertyFactory.textField(Expression.get(PRICE_LABEL_PROPERTY)),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(PricePin.TEXT_SIZE),
                PropertyFactory.textColor(priceTextColorExpression()),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_CENTER),
                PropertyFactory.textOffset(
                    arrayOf(PricePin.TEXT_OFFSET_X_EM, PricePin.TEXT_OFFSET_Y_EM),
                ),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
    )
}

private fun priceTextColorExpression(): Expression = Expression.match(
    Expression.get("tier"),
    Expression.literal(0), Expression.color(COLOR_VERY_CHEAP),
    Expression.literal(1), Expression.color(COLOR_CHEAP),
    Expression.literal(2), Expression.color(COLOR_MID),
    Expression.literal(3), Expression.color(COLOR_EXPENSIVE),
    Expression.literal(4), Expression.color(COLOR_VERY_EXPENSIVE),
    Expression.color(COLOR_NEUTRAL),
)
