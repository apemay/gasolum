/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {
    @Test
    fun `accents are optional`() {
        assertEquals("Calle Capitan Dema", SearchText.foldAccents("Calle Capitán Dema"))
    }

    @Test
    fun `street abbreviations are expanded`() {
        assertEquals("calle capitán dema", SearchText.expandAbbreviations("cal capitán dema"))
        assertEquals("avenida de la constitución", SearchText.expandAbbreviations("avda de la constitución"))
        assertEquals("calle mayor", SearchText.expandAbbreviations("c/ mayor"))
    }

    @Test
    fun `variants include folded and expanded queries`() {
        val variants = SearchText.variants("cal Capitán Dema")

        assertTrue(variants.contains("cal Capitan Dema"))
        assertTrue(variants.contains("calle Capitán Dema"))
        assertTrue(variants.contains("calle Capitan Dema"))
    }
}
