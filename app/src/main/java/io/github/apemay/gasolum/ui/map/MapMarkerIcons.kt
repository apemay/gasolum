// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import io.github.apemay.gasolum.R
import kotlin.math.roundToInt

/**
 * Rasterises the same vector drawable used in the text fields. The icon is
 * drawn in white with a thin dark silhouette so it reads on light and dark
 * maps, without any badge or circle around it.
 */
fun markerBitmap(
    context: Context,
    @DrawableRes iconRes: Int,
    sizeDp: Int = 32,
): Bitmap = markerBitmap(context, iconRes, sizeDp, shade = null)

private fun markerBitmap(
    context: Context,
    @DrawableRes iconRes: Int,
    sizeDp: Int,
    shade: ((Canvas, RectF) -> Unit)?,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(32)
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val inset = (size * MARKER_INSET_FRACTION).toInt()
    val halo = (1.5f * density).toInt().coerceAtLeast(1)

    draw(context, iconRes, 0xFF263238.toInt())?.apply {
        setBounds(inset - halo, inset - halo, size - inset + halo, size - inset + halo)
        draw(canvas)
    }
    shade?.invoke(
        canvas,
        RectF(inset.toFloat(), inset.toFloat(), (size - inset).toFloat(), (size - inset).toFloat()),
    )
    draw(context, iconRes, 0xFFFFFFFF.toInt())?.apply {
        setBounds(inset, inset, size - inset, size - inset)
        draw(canvas)
    }
    return bitmap
}

/**
 * The flag's pole base must land exactly on the route endpoint. Rasterise the
 * regular flag and move it so its base circle is at the centre of a larger
 * transparent bitmap; the map layer then uses ICON_ANCHOR_CENTER.
 */
fun routeDestinationMarkerBitmap(
    context: Context,
    sizeDp: Int = 32,
): Bitmap {
    val source = markerBitmap(context, R.drawable.ic_flag_checkered, sizeDp) { canvas, bounds ->
        drawFlagShade(canvas, bounds)
    }
    val inset = (source.width * MARKER_INSET_FRACTION).toInt()
    val content = (source.width - inset * 2).toFloat()
    val anchorX = inset + content * FLAG_BASE_X_FRACTION
    val anchorY = inset + content * FLAG_BASE_Y_FRACTION

    val markerSize = (source.width * 5f / 3f).roundToInt()
    val bitmap = createBitmap(markerSize, markerSize)
    val canvas = Canvas(bitmap)
    val center = markerSize / 2f
    canvas.drawBitmap(source, center - anchorX, center - anchorY, null)
    return bitmap
}

/**
 * The route start marker needs the transparent band between the outer ring and
 * the inner circle shaded so the target reads clearly on the map.
 */
fun routeOriginMarkerBitmap(
    context: Context,
    sizeDp: Int = 32,
): Bitmap = markerBitmap(context, R.drawable.ic_origin, sizeDp) { canvas, bounds ->
    val unit = bounds.width() / 24f
    val cx = bounds.left + 12f * unit
    val cy = bounds.top + 12f * unit
    val ring = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        addCircle(cx, cy, 8f * unit, Path.Direction.CW)
        addCircle(cx, cy, 3f * unit, Path.Direction.CW)
    }
    canvas.drawPath(
        ring,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROUTE_MARKER_SHADE
            style = Paint.Style.FILL
        },
    )
}

private fun drawFlagShade(canvas: Canvas, bounds: RectF) {
    val unit = bounds.width() / 24f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ROUTE_MARKER_SHADE
        style = Paint.Style.FILL
    }
    val transparentSquares = listOf(
        floatArrayOf(12f, 4f, 17f, 9f),
        floatArrayOf(7f, 9f, 12f, 14f),
        floatArrayOf(17f, 9f, 22f, 14f),
    )
    transparentSquares.forEach { square ->
        canvas.drawRect(
            RectF(
                bounds.left + square[0] * unit,
                bounds.top + square[1] * unit,
                bounds.left + square[2] * unit,
                bounds.top + square[3] * unit,
            ),
            paint,
        )
    }
}

/**
 * A traffic sign used at the points where a detour leaves the base route and
 * rejoins it. The two shapes are inverse: one stem forks into two arrows, and
 * two branches merge into one arrow.
 */
fun routeEventMarkerBitmap(
    context: Context,
    split: Boolean,
    backgroundColor: Int,
    sizeDp: Int = 20,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(48)
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val s = size.toFloat()
    val cx = s / 2f
    val cy = s / 2f

    canvas.drawCircle(
        cx,
        cy,
        s * 0.46f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF263238.toInt()
            style = Paint.Style.FILL
        },
    )
    canvas.drawCircle(
        cx,
        cy,
        s * 0.41f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = backgroundColor
            style = Paint.Style.FILL
        },
    )
    canvas.drawCircle(
        cx,
        cy,
        s * 0.41f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = s * 0.025f
        },
    )
    val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = s * 0.075f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    if (split) {
        val splitY = cy + s * 0.02f
        val tipY = cy - s * 0.22f
        val left = cx - s * 0.19f
        val right = cx + s * 0.19f
        canvas.drawLine(cx, cy + s * 0.20f, cx, splitY, arrow)
        canvas.drawLine(cx, splitY, left, tipY, arrow)
        canvas.drawLine(cx, splitY, right, tipY, arrow)
        drawArrowHead(canvas, left, tipY, left - cx, tipY - splitY, s, arrow)
        drawArrowHead(canvas, right, tipY, right - cx, tipY - splitY, s, arrow)
    } else {
        val mergeY = cy + s * 0.02f
        val topY = cy - s * 0.22f
        val left = cx - s * 0.19f
        val right = cx + s * 0.19f
        val bottom = cy + s * 0.20f
        canvas.drawLine(left, topY, cx, mergeY, arrow)
        canvas.drawLine(right, topY, cx, mergeY, arrow)
        canvas.drawLine(cx, mergeY, cx, bottom, arrow)
        drawArrowHead(canvas, cx, bottom, 0f, 1f, s, arrow)
    }
    return bitmap
}

private fun drawArrowHead(
    canvas: Canvas,
    tipX: Float,
    tipY: Float,
    directionX: Float,
    directionY: Float,
    size: Float,
    paint: Paint,
) {
    val angle = kotlin.math.atan2(directionY.toDouble(), directionX.toDouble())
    val length = size * 0.11f
    listOf(-0.55, 0.55).forEach { offset ->
        val branch = angle + offset
        canvas.drawLine(
            tipX,
            tipY,
            tipX - (kotlin.math.cos(branch) * length).toFloat(),
            tipY - (kotlin.math.sin(branch) * length).toFloat(),
            paint,
        )
    }
}

/**
 * A transparent outline in the app's selection colour. It is drawn on top of
 * the normal route pin, so it works for price chips and brand-logo pins without
 * covering their contents.
 */
fun routeSelectedPinBitmap(
    context: Context,
    pricePin: Boolean,
    color: Int,
    sizeDp: Int = 38,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val height = (sizeDp * density).toInt().coerceAtLeast(48)
    val scale = height / PricePin.SIZE_DP
    val width = if (pricePin) (PricePin.IMAGE_WIDTH_DP * scale).toInt() else height
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val path = if (pricePin) {
        pricePinOutlinePath(width, height, scale)
    } else {
        genericPinOutlinePath(height)
    }
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = 0xFF263238.toInt()
        style = Paint.Style.STROKE
        strokeWidth = height * 0.065f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = height * 0.032f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawPath(path, halo)
    canvas.drawPath(path, highlight)
    return bitmap
}

private fun genericPinOutlinePath(size: Int): Path {
    val s = size.toFloat()
    val cx = s * 0.5f
    val cy = s * 0.40f
    val r = s * 0.30f
    val circle = Path().apply {
        addCircle(cx, cy, r, Path.Direction.CW)
    }
    val tail = Path().apply {
        moveTo(cx, s * 0.98f)
        lineTo(cx - r * 0.72f, cy + r * 0.60f)
        lineTo(cx + r * 0.72f, cy + r * 0.60f)
        close()
    }
    return Path().apply { op(circle, tail, Path.Op.UNION) }
}

private fun pricePinOutlinePath(width: Int, height: Int, scale: Float): Path {
    val cx = width / 2f
    val cy = height * PricePin.CENTER_Y_FRACTION
    val outerHalfW = PricePin.OUTER_WIDTH_DP * scale / 2f
    val outerHalfH = PricePin.OUTER_HEIGHT_DP * scale / 2f
    val body = Path().apply {
        addRoundRect(
            RectF(
                cx - outerHalfW,
                cy - outerHalfH,
                cx + outerHalfW,
                cy + outerHalfH,
            ),
            outerHalfH,
            outerHalfH,
            Path.Direction.CW,
        )
    }
    val whiteHalfH = PricePin.WHITE_HEIGHT_DP * scale / 2f
    val tail = Path().apply {
        moveTo(cx, height * 0.98f)
        lineTo(cx - whiteHalfH, cy + outerHalfH - PricePin.SIZE_DP * 0.12f * scale)
        lineTo(cx + whiteHalfH, cy + outerHalfH - PricePin.SIZE_DP * 0.12f * scale)
        close()
    }
    return Path().apply { op(body, tail, Path.Op.UNION) }
}

private fun draw(context: Context, @DrawableRes iconRes: Int, color: Int): Drawable? =
    ContextCompat.getDrawable(context, iconRes)?.mutate()?.also { drawable ->
        DrawableCompat.setTint(drawable, color)
    }

/** Applies an alpha channel to an ARGB colour. */
fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

private const val ROUTE_MARKER_SHADE = 0x80808080.toInt()
private const val MARKER_INSET_FRACTION = 0.15f
private const val FLAG_BASE_X_FRACTION = 5f / 24f
private const val FLAG_BASE_Y_FRACTION = 21f / 24f
