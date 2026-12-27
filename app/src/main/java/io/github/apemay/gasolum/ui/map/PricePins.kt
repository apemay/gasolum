/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import io.github.apemay.gasolum.R
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer

/** Scale used by the compact circular price pins when prices are hidden. */
internal const val COMPACT_PIN_SCALE = 0.72f

private const val PRICE_SIDE_MARGIN_VISUAL_DP = 2f
private const val PREVIOUS_PRICE_AREA_DP = 28f
private const val MAX_PRICE_TEXT = "2,888"

/**
 * Geometry shared by the price pill, its brand logo overlay and its price text.
 * The extra horizontal margin is transparent and only gives the discount badge
 * room to the right of the pin.
 */
internal object PricePin {
    const val SIZE_DP = 38f
    const val ICON_SCALE = 0.88f
    const val WHITE_HEIGHT_DP = SIZE_DP * 0.432f
    const val OUTER_HEIGHT_DP = SIZE_DP * 0.60f * COMPACT_PIN_SCALE / ICON_SCALE
    const val BORDER_DP = (OUTER_HEIGHT_DP - WHITE_HEIGHT_DP) / 2f
    const val MARGIN_DP = 13f
    const val CENTER_Y_FRACTION = 0.40f
    const val BADGE_RADIUS_FRACTION = 0.16f
    const val TEXT_SIZE = 10f

    /** Measured once, including tabular digits, to size the price slot. */
    val MAX_PRICE_TEXT_WIDTH_DP: Float = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TEXT_SIZE
        typeface = Typeface.DEFAULT
        fontFeatureSettings = "tnum"
    }.measureText(MAX_PRICE_TEXT)

    /**
     * Keep the logo/price separation from the previous layout while adding
     * clean, equal margins on both sides of the full [logo + gap + price] group.
     */
    val LOGO_PRICE_GAP_VISUAL_DP: Float =
        ((PREVIOUS_PRICE_AREA_DP * ICON_SCALE - MAX_PRICE_TEXT_WIDTH_DP) / 2f)
            .coerceAtLeast(0f)
    const val WHITE_SIDE_MARGIN_DP = PRICE_SIDE_MARGIN_VISUAL_DP / ICON_SCALE
    val MAX_PRICE_TEXT_WIDTH_IMAGE_DP = MAX_PRICE_TEXT_WIDTH_DP / ICON_SCALE
    val LOGO_PRICE_GAP_DP = LOGO_PRICE_GAP_VISUAL_DP / ICON_SCALE
    val WHITE_WIDTH_DP = WHITE_HEIGHT_DP +
        WHITE_SIDE_MARGIN_DP * 2f +
        LOGO_PRICE_GAP_DP +
        MAX_PRICE_TEXT_WIDTH_IMAGE_DP
    val OUTER_WIDTH_DP = WHITE_WIDTH_DP + BORDER_DP * 2f
    val IMAGE_WIDTH_DP = OUTER_WIDTH_DP + MARGIN_DP * 2f
    val TEXT_CENTER_OFFSET_DP = -WHITE_WIDTH_DP / 2f +
        WHITE_SIDE_MARGIN_DP +
        WHITE_HEIGHT_DP +
        LOGO_PRICE_GAP_DP +
        MAX_PRICE_TEXT_WIDTH_IMAGE_DP / 2f
    val TEXT_OFFSET_X_EM = TEXT_CENTER_OFFSET_DP * ICON_SCALE / TEXT_SIZE
    const val TEXT_OFFSET_Y_EM = -(0.60f * SIZE_DP * ICON_SCALE) / TEXT_SIZE
}

private data class PricePinTier(
    val tier: Int,
    val baseId: String,
    val color: Int,
)

private val PRICE_PIN_TIERS = listOf(
    PricePinTier(0, "price-pin-very-cheap", COLOR_VERY_CHEAP),
    PricePinTier(1, "price-pin-cheap", COLOR_CHEAP),
    PricePinTier(2, "price-pin-mid", COLOR_MID),
    PricePinTier(3, "price-pin-expensive", COLOR_EXPENSIVE),
    PricePinTier(4, "price-pin-very-expensive", COLOR_VERY_EXPENSIVE),
    PricePinTier(-1, "price-pin-neutral", COLOR_NEUTRAL),
)

private fun pricePinImageId(baseId: String, discounted: Boolean, striped: Boolean): String =
    buildString {
        append(baseId)
        if (discounted) append("-discount")
        if (striped) append("-over")
    }

internal fun ensurePricePinImages(context: Context, style: Style) {
    if (style.getImage(pricePinImageId("price-pin-very-cheap", true, true)) != null) return
    PRICE_PIN_TIERS.forEach { spec ->
        listOf(false, true).forEach { discounted ->
            listOf(false, true).forEach { striped ->
                style.addImage(
                    pricePinImageId(spec.baseId, discounted, striped),
                    pricePinBitmap(context, spec.color, discounted = discounted, striped = striped),
                )
            }
        }
    }
}

internal fun pricePinIconExpression(
    striped: Boolean,
    useDiscount: Boolean,
): Expression {
    fun tierExpression(discounted: Boolean): Expression {
        val args = buildList {
            PRICE_PIN_TIERS.forEach { spec ->
                add(Expression.literal(spec.tier))
                add(Expression.literal(pricePinImageId(spec.baseId, discounted, striped)))
            }
            add(Expression.literal(pricePinImageId(PRICE_PIN_TIERS.last().baseId, discounted, striped)))
        }
        return Expression.match(Expression.get("tier"), *args.toTypedArray())
    }
    val base = tierExpression(discounted = false)
    if (!useDiscount) return base
    return Expression.match(
        Expression.get("discounted"),
        Expression.literal(1), tierExpression(discounted = true),
        base,
    )
}

private fun pricePinBitmap(
    context: Context,
    color: Int,
    discounted: Boolean,
    striped: Boolean,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val height = (PricePin.SIZE_DP * density).toInt().coerceAtLeast(48)
    val scale = height / PricePin.SIZE_DP
    val width = (PricePin.IMAGE_WIDTH_DP * scale).toInt()

    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val cx = width / 2f
    val cy = height * PricePin.CENTER_Y_FRACTION
    val outerHalfW = PricePin.OUTER_WIDTH_DP * scale / 2f
    val outerHalfH = PricePin.OUTER_HEIGHT_DP * scale / 2f
    val outerLeft = cx - outerHalfW
    val outerTop = cy - outerHalfH
    val outerRight = cx + outerHalfW
    val outerBottom = cy + outerHalfH
    val whiteHalfH = PricePin.WHITE_HEIGHT_DP * scale / 2f
    val whiteLeft = cx - PricePin.WHITE_WIDTH_DP * scale / 2f
    val whiteRight = whiteLeft + PricePin.WHITE_WIDTH_DP * scale
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    val body = Path().apply {
        addRoundRect(
            RectF(outerLeft, outerTop, outerRight, outerBottom),
            outerHalfH,
            outerHalfH,
            Path.Direction.CW,
        )
    }
    val tail = Path().apply {
        moveTo(cx, height * 0.98f)
        lineTo(cx - whiteHalfH, outerBottom - PricePin.SIZE_DP * 0.12f * scale)
        lineTo(cx + whiteHalfH, outerBottom - PricePin.SIZE_DP * 0.12f * scale)
        close()
    }
    canvas.drawPath(body, fill)
    canvas.drawPath(tail, fill)
    if (striped) {
        val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.argb(185, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = height * 0.045f
            strokeCap = Paint.Cap.ROUND
        }
        val hatchPath = Path().apply {
            addPath(body)
            addPath(tail)
        }
        canvas.withClip(hatchPath) {
            var offset = -height.toFloat()
            while (offset < height * 2f) {
                drawLine(cx - height, cy + offset, cx + height, cy + offset - height * 2f, hatch)
                offset += height * 0.12f
            }
        }
    }

    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(
        whiteLeft,
        cy - whiteHalfH,
        whiteRight,
        cy + whiteHalfH,
        whiteHalfH,
        whiteHalfH,
        white,
    )

    val logoCx = whiteLeft + PricePin.WHITE_SIDE_MARGIN_DP * scale + whiteHalfH
    val iconSize = whiteHalfH * 2f * 0.8f
    val icon = ContextCompat.getDrawable(context, R.drawable.ic_local_gas_station)?.mutate()
    if (icon != null) {
        androidx.core.graphics.drawable.DrawableCompat.setTint(icon, color)
        val left = (logoCx - iconSize / 2f).toInt()
        val top = (cy - iconSize / 2f).toInt()
        icon.setBounds(left, top, left + iconSize.toInt(), top + iconSize.toInt())
        icon.draw(canvas)
    }

    if (discounted) {
        val badgeRadius = PricePin.BADGE_RADIUS_FRACTION * PricePin.SIZE_DP * scale
        val badgeX = cx + (PricePin.OUTER_WIDTH_DP / 2f + 6f) * scale
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFF2C46D.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(badgeX, cy, badgeRadius, badgeFill)
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = height * 0.025f
        }
        canvas.drawCircle(badgeX, cy, badgeRadius, badgeBorder)
        val percent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFF143624.toInt()
            textSize = badgeRadius * 1.25f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val metrics = percent.fontMetrics
        canvas.drawText(
            "%",
            badgeX,
            cy - (metrics.ascent + metrics.descent) / 2,
            percent,
        )
    }
    return bitmap
}

internal fun updateLayerVisibility(style: Style, layerId: String, visible: Boolean) {
    style.getLayer(layerId)?.setProperties(
        PropertyFactory.visibility(if (visible) Property.VISIBLE else Property.NONE),
    )
}
