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
import io.github.apemay.gasolum.ui.branding.BrandLogo
import java.util.WeakHashMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory

/** Scale used by the compact circular price pins when prices are hidden. */
internal const val COMPACT_PIN_SCALE = 0.72f

/** Linear scale applied to the selected station pin, its price label and badge. */
internal const val SELECTED_PIN_SCALE = 1.5f
internal const val COMPACT_PIN_RADIUS_FRACTION = 0.30f
internal const val COMPACT_PIN_INNER_RADIUS_FRACTION = 0.72f
internal const val COMPACT_PIN_BADGE_X_FACTOR = 0.92f
internal const val COMPACT_PIN_BADGE_Y_FACTOR = 0.52f
internal const val SELECTED_STATION_PROPERTY = "selected"
internal const val PRICE_PIN_IMAGE_PROPERTY = "pricePinImage"
internal const val PRICE_PIN_SORT_KEY_PROPERTY = "priceSortKey"

private const val PRICE_SIDE_MARGIN_VISUAL_DP = 2f
private const val PREVIOUS_PRICE_AREA_DP = 28f
private const val MAX_PRICE_TEXT = "2,888"
private const val PRICE_TEXT_PADDING_DP = 1.5f
private const val MID_TIER_DARK_CONTENT = 0xFF1A1A1A.toInt()
private const val LIGHT_CONTENT = 0xFFFFFFFF.toInt()

/**
 * Geometry shared by the price pill, its baked brand logo and its price text.
 * The extra horizontal margin is transparent and only gives the discount badge
 * room to the right of the pin.
 */
internal object PricePin {
    const val SIZE_DP = 38f
    const val ICON_SCALE = 0.88f
    const val OUTER_HEIGHT_DP =
        SIZE_DP * COMPACT_PIN_RADIUS_FRACTION * 2f * COMPACT_PIN_SCALE / ICON_SCALE
    const val BORDER_DP =
        SIZE_DP * COMPACT_PIN_RADIUS_FRACTION * COMPACT_PIN_SCALE *
            (1f - COMPACT_PIN_INNER_RADIUS_FRACTION) / ICON_SCALE
    const val WHITE_HEIGHT_DP = OUTER_HEIGHT_DP - BORDER_DP * 2f
    const val MARGIN_DP = 13f
    const val CENTER_Y_FRACTION = 0.40f
    const val BADGE_RADIUS_FRACTION = 0.16f
    const val TEXT_SIZE = 10f

    /** Measured once, including tabular digits, to size the price slot. */
    val MAX_PRICE_TEXT_WIDTH_DP: Float = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TEXT_SIZE
        typeface = Typeface.DEFAULT_BOLD
        fontFeatureSettings = "tnum"
    }.measureText(MAX_PRICE_TEXT)
    val MAX_PRICE_TEXT_SLOT_WIDTH_DP = MAX_PRICE_TEXT_WIDTH_DP + PRICE_TEXT_PADDING_DP

    /**
     * Keep the logo/price separation from the previous layout while adding
     * clean, equal margins on both sides of the full [logo + gap + price] group.
     */
    val LOGO_PRICE_GAP_VISUAL_DP: Float =
        ((PREVIOUS_PRICE_AREA_DP * ICON_SCALE - MAX_PRICE_TEXT_WIDTH_DP) / 2f)
            .coerceAtLeast(0f)
    const val WHITE_SIDE_MARGIN_DP = PRICE_SIDE_MARGIN_VISUAL_DP / ICON_SCALE
    val MAX_PRICE_TEXT_SLOT_WIDTH_IMAGE_DP = MAX_PRICE_TEXT_SLOT_WIDTH_DP / ICON_SCALE
    val LOGO_PRICE_GAP_DP = LOGO_PRICE_GAP_VISUAL_DP / ICON_SCALE
    val WHITE_WIDTH_DP = WHITE_HEIGHT_DP +
        WHITE_SIDE_MARGIN_DP * 2f +
        LOGO_PRICE_GAP_DP +
        MAX_PRICE_TEXT_SLOT_WIDTH_IMAGE_DP
    val OUTER_WIDTH_DP = WHITE_WIDTH_DP + BORDER_DP * 2f
    val IMAGE_WIDTH_DP = OUTER_WIDTH_DP + MARGIN_DP * 2f
    val TEXT_CENTER_OFFSET_DP = -WHITE_WIDTH_DP / 2f +
        WHITE_SIDE_MARGIN_DP +
        WHITE_HEIGHT_DP +
        LOGO_PRICE_GAP_DP +
        MAX_PRICE_TEXT_SLOT_WIDTH_IMAGE_DP / 2f
    val TEXT_OFFSET_X_EM = TEXT_CENTER_OFFSET_DP * ICON_SCALE / TEXT_SIZE
    const val TEXT_OFFSET_Y_EM =
        -(SIZE_DP * (1f - CENTER_Y_FRACTION) * ICON_SCALE) / TEXT_SIZE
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

internal data class PricePinImageSpec(
    val baseId: String,
    val color: Int,
    val discounted: Boolean,
    val striped: Boolean,
    val selected: Boolean,
    val brand: BrandLogo?,
) {
    val imageId: String
        get() = pricePinImageId(baseId, discounted, striped, selected, brand?.slug)
}

internal fun pricePinImageSpec(
    tier: Int,
    discounted: Boolean,
    striped: Boolean,
    selected: Boolean,
    brand: BrandLogo?,
): PricePinImageSpec {
    val tierSpec = PRICE_PIN_TIERS.firstOrNull { it.tier == tier } ?: PRICE_PIN_TIERS.last()
    return PricePinImageSpec(
        baseId = tierSpec.baseId,
        color = tierSpec.color,
        discounted = discounted,
        striped = striped,
        selected = selected,
        brand = brand,
    )
}

internal fun selectedPinContentColor(color: Int): Int =
    if (color == COLOR_MID) MID_TIER_DARK_CONTENT else LIGHT_CONTENT

/**
 * MapLibre draws every icon in a symbol layer before any of its text unless the
 * features have distinct sort keys. A distinct key per station lets each pin
 * and its label render as one unit. Negated latitude preserves the previous
 * viewport-y stacking for north-up maps; longitude breaks rare latitude ties.
 */
internal fun pricePinSortKey(latitude: Double, longitude: Double): Double =
    -latitude + longitude * 1e-9

internal fun selectedPinImageId(id: String): String = "${id}_selected"

private fun pricePinImageId(
    baseId: String,
    discounted: Boolean,
    striped: Boolean,
    selected: Boolean,
    brandSlug: String?,
): String = buildString {
    append(baseId)
    if (discounted) append("-discount")
    if (striped) append("-over")
    if (selected) append("-selected")
    if (brandSlug != null) append("-brand-").append(brandSlug)
}

internal fun ensurePricePinImages(context: Context, style: Style) {
    if (style.getImage(
            pricePinImageId("price-pin-very-cheap", true, true, true, brandSlug = null),
        ) != null
    ) {
        return
    }
    PRICE_PIN_TIERS.forEach { spec ->
        listOf(false, true).forEach { discounted ->
            listOf(false, true).forEach { striped ->
                listOf(false, true).forEach { selected ->
                    style.addImage(
                        pricePinImageId(spec.baseId, discounted, striped, selected, brandSlug = null),
                        pricePinBitmap(
                            context,
                            spec.color,
                            discounted = discounted,
                            striped = striped,
                            selected = selected,
                            brand = null,
                        ),
                    )
                }
            }
        }
    }
}

private val brandPricePinImagesByStyle = WeakHashMap<Style, Set<String>>()

internal fun ensureBrandPricePinImages(
    context: Context,
    style: Style,
    specs: Collection<PricePinImageSpec>,
): Set<String> {
    val brandedSpecs = specs.filter { it.brand != null }
    val needed = brandedSpecs.map { it.imageId }.toSet()
    brandedSpecs.distinctBy { it.imageId }.forEach { spec ->
        if (style.getImage(spec.imageId) == null) {
            runCatching {
                style.addImage(
                    spec.imageId,
                    pricePinBitmap(
                        context,
                        spec.color,
                        discounted = spec.discounted,
                        striped = spec.striped,
                        selected = spec.selected,
                        brand = spec.brand,
                    ),
                )
            }
        }
    }
    return needed
}

internal fun pruneBrandPricePinImages(style: Style, needed: Set<String>) {
    val previous = brandPricePinImagesByStyle[style].orEmpty()
    (previous - needed).forEach { id ->
        runCatching { style.removeImage(id) }
    }
    brandPricePinImagesByStyle[style] = needed
}

private fun pricePinBitmap(
    context: Context,
    color: Int,
    discounted: Boolean,
    striped: Boolean,
    selected: Boolean,
    brand: BrandLogo?,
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

    if (!selected) {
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
    }

    val logoCx = whiteLeft + PricePin.WHITE_SIDE_MARGIN_DP * scale + whiteHalfH
    val iconSize = whiteHalfH * 2f * 0.8f
    if (brand != null) {
        val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(logoCx, cy, whiteHalfH, circle)
        val logo = ContextCompat.getDrawable(context, brand.pinDrawableRes)?.mutate()
        if (logo != null) {
            val intrinsicWidth = logo.intrinsicWidth.toFloat()
            val intrinsicHeight = logo.intrinsicHeight.toFloat()
            if (intrinsicWidth > 0f && intrinsicHeight > 0f) {
                val logoScale = minOf(iconSize / intrinsicWidth, iconSize / intrinsicHeight)
                val logoWidth = intrinsicWidth * logoScale
                val logoHeight = intrinsicHeight * logoScale
                val left = (logoCx - logoWidth / 2f).toInt()
                val top = (cy - logoHeight / 2f).toInt()
                logo.setBounds(left, top, left + logoWidth.toInt(), top + logoHeight.toInt())
                logo.draw(canvas)
            }
        }
    } else {
        val icon = ContextCompat.getDrawable(context, R.drawable.ic_local_gas_station)?.mutate()
        if (icon != null) {
            androidx.core.graphics.drawable.DrawableCompat.setTint(
                icon,
                if (selected) selectedPinContentColor(color) else color,
            )
            val left = (logoCx - iconSize / 2f).toInt()
            val top = (cy - iconSize / 2f).toInt()
            icon.setBounds(left, top, left + iconSize.toInt(), top + iconSize.toInt())
            icon.draw(canvas)
        }
    }

    if (discounted) {
        val badgeRadius = PricePin.BADGE_RADIUS_FRACTION * PricePin.SIZE_DP * scale
        // Mirror the compact badge's overlap relative to the logo circle, using
        // the right rounded end of the price pill as that reference circle.
        val badgeX = whiteRight - whiteHalfH +
            whiteHalfH * (COMPACT_PIN_BADGE_X_FACTOR / COMPACT_PIN_INNER_RADIUS_FRACTION)
        val badgeY = cy -
            whiteHalfH * (COMPACT_PIN_BADGE_Y_FACTOR / COMPACT_PIN_INNER_RADIUS_FRACTION)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFF2C46D.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(badgeX, badgeY, badgeRadius, badgeFill)
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = height * 0.025f
        }
        canvas.drawCircle(badgeX, badgeY, badgeRadius, badgeBorder)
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
            badgeY - (metrics.ascent + metrics.descent) / 2,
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
