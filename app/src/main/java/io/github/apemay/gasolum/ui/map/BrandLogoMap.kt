/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import io.github.apemay.gasolum.ui.branding.BrandLogo
import io.github.apemay.gasolum.ui.branding.BrandLogos
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer

internal const val BRAND_LOGO_PROPERTY = "brandLogo"
private const val CLUSTER_COUNT_PROPERTY = "point_count"

/** Adds the logo overlay images to the MapLibre style once. */
internal fun ensureBrandLogoImages(context: Context, style: Style) {
    BrandLogos.all.forEach { logo ->
        if (style.getImage(logo.imageId) == null) {
            style.addImage(logo.imageId, brandLogoOverlayBitmap(context, logo))
        }
    }
}

/**
 * Adds a symbol layer that puts the brand logo inside the white circle of the
 * underlying pin. The base pin stays in place for the tier colour, tail,
 * discount badge and the generic icon fallback.
 */
internal fun addBrandLogoLayer(
    style: Style,
    sourceId: String,
    layerId: String,
    excludeClusters: Boolean,
) {
    if (BrandLogos.all.isEmpty() || style.getLayer(layerId) != null) return
    val imageExpression = brandLogoImageExpression() ?: return
    val visible = Expression.not(
        Expression.eq(Expression.get(SELECTED_STATION_PROPERTY), Expression.literal(1)),
    )
    val filter = if (excludeClusters) {
        Expression.all(
            Expression.not(Expression.has(CLUSTER_COUNT_PROPERTY)),
            Expression.has(BRAND_LOGO_PROPERTY),
            visible,
        )
    } else {
        Expression.all(
            Expression.has(BRAND_LOGO_PROPERTY),
            visible,
        )
    }
    style.addLayer(
        SymbolLayer(layerId, sourceId)
            .withFilter(filter)
            .withProperties(
                PropertyFactory.iconImage(imageExpression),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(COMPACT_PIN_SCALE),
            ),
    )
}

private fun brandLogoImageExpression(): Expression? {
    val logos = BrandLogos.all
    if (logos.isEmpty()) return null
    val args = buildList {
        logos.forEach { logo ->
            add(Expression.literal(logo.slug))
            add(Expression.literal(logo.imageId))
        }
        add(Expression.literal(logos.first().imageId))
    }
    return Expression.match(Expression.get(BRAND_LOGO_PROPERTY), *args.toTypedArray())
}

/** Transparent image matching the pin geometry, with only the logo circle. */
private fun brandLogoOverlayBitmap(context: Context, logo: BrandLogo): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (38 * density).toInt().coerceAtLeast(48)
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val cx = size * 0.5f
    val cy = size * 0.40f
    val r = size * COMPACT_PIN_RADIUS_FRACTION
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, r * COMPACT_PIN_INNER_RADIUS_FRACTION, white)
    val drawable = ContextCompat.getDrawable(context, logo.pinDrawableRes)?.mutate() ?: return bitmap
    val box = r * 1.15f
    val intrinsicWidth = drawable.intrinsicWidth.toFloat()
    val intrinsicHeight = drawable.intrinsicHeight.toFloat()
    if (intrinsicWidth <= 0f || intrinsicHeight <= 0f) return bitmap
    val scale = minOf(box / intrinsicWidth, box / intrinsicHeight)
    val width = intrinsicWidth * scale
    val height = intrinsicHeight * scale
    val left = (cx - width / 2f).toInt()
    val top = (cy - height / 2f).toInt()
    drawable.setBounds(left, top, left + width.toInt(), top + height.toInt())
    drawable.draw(canvas)
    return bitmap
}
