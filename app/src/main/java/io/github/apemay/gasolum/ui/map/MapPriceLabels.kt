/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue
import org.maplibre.geojson.Feature

internal const val PRICE_LABEL_PROPERTY = "priceLabel"

/** Attaches the formatted price that the price layer reads from the feature. */
internal fun addPriceText(feature: Feature, priceText: String) {
    feature.addStringProperty(PRICE_LABEL_PROPERTY, priceText)
}

/**
 * Properties used by the price-pin symbol layer itself, so each price label
 * shares symbol ordering with its pin instead of being drawn in a separate
 * layer above every other pin.
 */
internal fun priceTextProperties(
    textSize: Expression = Expression.literal(PricePin.TEXT_SIZE),
): Array<PropertyValue<*>> = arrayOf(
    PropertyFactory.textField(Expression.get(PRICE_LABEL_PROPERTY)),
    PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
    PropertyFactory.textSize(textSize),
    PropertyFactory.textColor(priceTextColorExpression()),
    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_CENTER),
    PropertyFactory.textOffset(
        arrayOf(PricePin.TEXT_OFFSET_X_EM, PricePin.TEXT_OFFSET_Y_EM),
    ),
    PropertyFactory.textAllowOverlap(true),
    PropertyFactory.textIgnorePlacement(true),
)

internal fun selectedIconSizeExpression(standardSize: Float): Expression = Expression.match(
    Expression.get(SELECTED_STATION_PROPERTY),
    Expression.literal(1), Expression.literal(standardSize * SELECTED_PIN_SCALE),
    Expression.literal(standardSize),
)

internal fun selectedTextSizeExpression(
    standardSize: Float = PricePin.TEXT_SIZE,
): Expression = Expression.match(
    Expression.get(SELECTED_STATION_PROPERTY),
    Expression.literal(1), Expression.literal(standardSize * SELECTED_PIN_SCALE),
    Expression.literal(standardSize),
)

private fun priceTextColorExpression(): Expression {
    val normal = Expression.match(
        Expression.get("tier"),
        Expression.literal(0), Expression.color(COLOR_VERY_CHEAP),
        Expression.literal(1), Expression.color(COLOR_CHEAP),
        Expression.literal(2), Expression.color(COLOR_MID),
        Expression.literal(3), Expression.color(COLOR_EXPENSIVE),
        Expression.literal(4), Expression.color(COLOR_VERY_EXPENSIVE),
        Expression.color(COLOR_NEUTRAL),
    )
    val selected = Expression.match(
        Expression.get("tier"),
        Expression.literal(2), Expression.color(0xFF1A1A1A.toInt()),
        Expression.color(0xFFFFFFFF.toInt()),
    )
    return Expression.match(
        Expression.get(SELECTED_STATION_PROPERTY),
        Expression.literal(1), selected,
        normal,
    )
}
