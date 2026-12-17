// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat

/**
 * Rasterises the same vector drawable used in the text fields. The icon is
 * drawn in white with a thin dark silhouette so it reads on light and dark
 * maps, without any badge or circle around it.
 */
fun markerBitmap(
    context: Context,
    @DrawableRes iconRes: Int,
    sizeDp: Int = 32,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(32)
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val inset = (size * 0.15f).toInt()
    val halo = (1.5f * density).toInt().coerceAtLeast(1)

    draw(context, iconRes, 0xFF263238.toInt())?.apply {
        setBounds(inset - halo, inset - halo, size - inset + halo, size - inset + halo)
        draw(canvas)
    }
    draw(context, iconRes, 0xFFFFFFFF.toInt())?.apply {
        setBounds(inset, inset, size - inset, size - inset)
        draw(canvas)
    }
    return bitmap
}

private fun draw(context: Context, @DrawableRes iconRes: Int, color: Int): Drawable? =
    ContextCompat.getDrawable(context, iconRes)?.mutate()?.also { drawable ->
        DrawableCompat.setTint(drawable, color)
    }

/** Applies an alpha channel to an ARGB colour. */
fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)
