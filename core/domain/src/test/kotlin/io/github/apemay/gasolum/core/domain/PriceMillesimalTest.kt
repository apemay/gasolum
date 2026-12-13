/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PriceMillesimalTest {

    @Test
    fun `parses Spanish prices with decimal comma`() {
        assertEquals(PriceMillesimal(1599), PriceMillesimal.parse("1,599"))
        assertEquals(PriceMillesimal(1369), PriceMillesimal.parse("1,369"))
    }

    @Test
    fun `parses French prices with decimal point`() {
        assertEquals(PriceMillesimal(1863), PriceMillesimal.parse("1.863", decimalSeparator = '.'))
    }

    @Test
    fun `parses Portuguese prices with the euro symbol`() {
        assertEquals(PriceMillesimal(1599), PriceMillesimal.parse("1,599 €"))
    }

    @Test
    fun `returns null when there is no value`() {
        assertNull(PriceMillesimal.parse(""))
        assertNull(PriceMillesimal.parse("   "))
        assertNull(PriceMillesimal.parse(null))
        assertNull(PriceMillesimal.parse("-"))
        assertNull(PriceMillesimal.parse("N/A"))
    }

    @Test
    fun `rounds to thousandths`() {
        assertEquals(PriceMillesimal(1235), PriceMillesimal.parse("1,2345"))
    }

    @Test
    fun `converts to euros`() {
        assertEquals("1.599", PriceMillesimal(1599).toEuros().toPlainString())
    }
}
