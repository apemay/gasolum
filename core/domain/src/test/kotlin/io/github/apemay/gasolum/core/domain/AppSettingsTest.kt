/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppSettingsTest {
    @Test
    fun `new installations calculate all detours and search only selected countries`() {
        val settings = AppSettings()

        assertEquals(25, settings.routeDetourCount)
        assertTrue(settings.searchOnlySelectedCountries)
        assertFalse(settings.showMapPrices)
        assertTrue(settings.showBrandLogos)
        assertTrue(settings.showLongRouteWarning)
    }
}
