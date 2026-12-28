// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceFilterTest {

    @Test
    fun `range extracts the local minimum and maximum`() {
        val range = priceFilterRange(listOf(1_599, 1_299, 1_499))

        assertEquals(1_299, range?.minMillesimal)
        assertEquals(1_599, range?.maxMillesimal)
        assertTrue(range?.hasRange == true)
    }

    @Test
    fun `a single price has no usable range`() {
        val range = priceFilterRange(listOf(1_499))

        assertFalse(range?.hasRange == true)
        assertNull(priceFilterRange(emptyList()))
    }

    @Test
    fun `the cap follows the slider from all to the cheapest value`() {
        val range = PriceFilterRange(1_000, 2_000)

        assertNull(range.cap(1f))
        assertEquals(1_500, range.cap(0.5f))
        assertEquals(1_000, range.cap(0f))
    }

    @Test
    fun `the track colour follows the price tier`() {
        assertEquals(COLOR_VERY_CHEAP, priceFilterColor(0.1f))
        assertEquals(COLOR_CHEAP, priceFilterColor(0.3f))
        assertEquals(COLOR_MID, priceFilterColor(0.5f))
        assertEquals(COLOR_EXPENSIVE, priceFilterColor(0.7f))
        assertEquals(COLOR_VERY_EXPENSIVE, priceFilterColor(0.9f))
    }
}
