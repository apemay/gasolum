/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleFilterSelectionTest {
    @Test
    fun supportsMultipleVehiclesAndReturnsToAllWhenTheLastOneIsCleared() {
        var selected = emptySet<String>()

        selected = toggleVehicleFilterSelection(selected, "a")
        assertEquals(setOf("a"), selected)

        selected = toggleVehicleFilterSelection(selected, "b")
        assertEquals(setOf("a", "b"), selected)

        selected = toggleVehicleFilterSelection(selected, "a")
        assertEquals(setOf("b"), selected)

        selected = toggleVehicleFilterSelection(selected, "b")
        assertEquals(emptySet<String>(), selected)
    }
}
