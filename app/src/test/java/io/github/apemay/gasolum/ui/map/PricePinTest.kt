/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import android.app.Application
import io.github.apemay.gasolum.ui.branding.BrandLogos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PricePinTest {

    @Test
    fun `price pin border matches the compact pin border`() {
        val compactBorder = PricePin.SIZE_DP *
            COMPACT_PIN_RADIUS_FRACTION *
            COMPACT_PIN_SCALE *
            (1f - COMPACT_PIN_INNER_RADIUS_FRACTION)
        assertEquals(compactBorder, PricePin.BORDER_DP * PricePin.ICON_SCALE, 0.001f)
    }

    @Test
    fun `selected pins use dark content only on the mid tier`() {
        assertEquals(0xFF1A1A1A.toInt(), selectedPinContentColor(COLOR_MID))
        assertEquals(0xFFFFFFFF.toInt(), selectedPinContentColor(COLOR_CHEAP))
        assertEquals(0xFFFFFFFF.toInt(), selectedPinContentColor(COLOR_VERY_CHEAP))
    }

    @Test
    fun `branded price pins get their own image ids`() {
        val brand = BrandLogos.forBrand("Repsol")
        val generic = pricePinImageSpec(
            tier = 0,
            discounted = false,
            striped = true,
            selected = true,
            brand = null,
        )
        val branded = pricePinImageSpec(
            tier = 0,
            discounted = false,
            striped = true,
            selected = true,
            brand = brand,
        )
        assertNotEquals(generic.imageId, branded.imageId)
        assertEquals("${generic.imageId}-brand-repsol", branded.imageId)
    }
}
