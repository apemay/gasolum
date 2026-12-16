/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FuelKeyMappingsTest {

    @Test
    fun `maps MITECO fields`() {
        assertEquals(FuelType.DIESEL_A, SpainFuelKeys.fuelFor("Precio Gasoleo A"))
        assertEquals(FuelType.GASOLINE_95_E5, SpainFuelKeys.fuelFor("Precio Gasolina 95 E5"))
        assertEquals(FuelType.LPG, SpainFuelKeys.fuelFor("Precio Gases licuados del petróleo"))
        assertEquals(FuelType.LNG, SpainFuelKeys.fuelFor("Precio Gas Natural Licuado"))
        assertEquals(FuelType.GASOLINE_95_E25, SpainFuelKeys.fuelFor("Precio Gasolina 95 E25"))
        assertEquals(FuelType.GASOLINE_98_E10, SpainFuelKeys.fuelFor("Precio Gasolina 98 E10"))
        assertEquals(FuelType.BIOGAS_CNG, SpainFuelKeys.fuelFor("Precio Biogas Natural Comprimido"))
        assertNull(SpainFuelKeys.fuelFor("Precio Carbón"))
    }

    @Test
    fun `maps Roulez-Eco ids`() {
        assertEquals(FuelType.DIESEL_A, FranceFuelIds.fuelFor(1))
        assertEquals(FuelType.GASOLINE_98, FranceFuelIds.fuelFor(6))
        assertEquals(FuelType.LPG, FranceFuelIds.fuelFor("GPLc"))
        assertEquals(FuelType.GASOLINE_95_E10, FranceFuelIds.fuelFor("E10"))
        assertNull(FranceFuelIds.fuelFor(99))
    }

    @Test
    fun `maps DGEG names and keeps the unit`() {
        assertEquals(
            FuelType.DIESEL_PREMIUM to PriceUnit.LITRE,
            PortugalFuelNames.fuelFor("Gasóleo especial"),
        )
        assertEquals(
            FuelType.CNG to PriceUnit.KILOGRAM,
            PortugalFuelNames.fuelFor("GNC (gás natural comprimido) - €/kg"),
        )
        assertEquals(
            FuelType.CNG_M3 to PriceUnit.CUBIC_METRE,
            PortugalFuelNames.fuelFor("GNC (gás natural comprimido) - €/m3"),
        )
        assertNull(PortugalFuelNames.fuelFor("Gasolina de mistura (motores a 2 tempos)"))
    }

    @Test
    fun `normalises accents, case and symbols`() {
        assertEquals("gasoleo especial", normalizeKey("  Gasóleo   ESPECIAL "))
        assertEquals("gnl (gas natural liquefeito) - e/kg", normalizeKey("GNL (gás natural liquefeito) - €/kg"))
    }
}
