/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FavoritesTest {
    @Test
    fun `a renamed location uses the custom name without the original`() {
        assertEquals(
            "Casa de Cuenca",
            favoriteLocationDisplayName(" Casa de Cuenca ", "39.12345, -0.12345"),
        )
    }

    @Test
    fun `a location without a custom name keeps its official label`() {
        assertEquals(
            "Cuenca",
            favoriteLocationDisplayName(null, "Cuenca"),
        )
        assertEquals(
            "39.12345, -0.12345",
            favoriteLocationDisplayName("  ", "39.12345, -0.12345"),
        )
    }
}
