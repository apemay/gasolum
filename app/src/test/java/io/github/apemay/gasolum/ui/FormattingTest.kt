/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormattingTest {
    @Test
    fun `fixed decimal keeps trailing zeros for quantity and total`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("45.00", formatFixedDecimal(45.0, 2))
            assertEquals("64.76", formatFixedDecimal(64.755, 2))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
