/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.branding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BrandLogosTest {

    @Test
    fun `matches brands case-insensitively and ignores accents and punctuation`() {
        assertEquals("repsol", BrandLogos.forBrand("Repsol")?.slug)
        assertEquals("moeve", BrandLogos.forBrand("CEPSA")?.slug)
        assertEquals("ip", BrandLogos.forBrand("Api-Ip")?.slug)
        assertEquals("leclerc", BrandLogos.forBrand("E.Leclerc")?.slug)
        assertEquals("intermarche", BrandLogos.forBrand("Intermarché")?.slug)
        assertEquals("repsol", BrandLogos.forBrand("REPSOL BUTANO")?.slug)
    }

    @Test
    fun `unknown or empty brands keep the generic icon`() {
        assertNull(BrandLogos.forBrand(null))
        assertNull(BrandLogos.forBrand(""))
        assertNull(BrandLogos.forBrand("Unknown Local Fuel"))
    }

    @Test
    fun `slugs and aliases are unique`() {
        val logos = BrandLogos.all
        assertNotNull(logos)
        assertEquals(logos.size, logos.map { it.slug }.distinct().size)
        val aliases = logos.flatMap { it.aliases }
        assertEquals(aliases.size, aliases.distinct().size)
    }
}
