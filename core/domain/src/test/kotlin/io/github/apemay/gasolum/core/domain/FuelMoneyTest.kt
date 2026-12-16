// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class FuelMoneyTest {
    @Test
    fun `total cents uses millesimal price and thousandths of a unit`() {
        assertEquals(6_138L, FuelMoney.totalCents(priceMillesimal = 1_349, quantityMilli = 45_500))
        assertEquals(135L, FuelMoney.totalCents(priceMillesimal = 1_349, quantityMilli = 1_000))
    }

    @Test
    fun `savings subtracts the extra detour fuel from the gross saving`() {
        val estimate = FuelMoney.savings(
            priceMillesimal = 1_349,
            referenceMillesimal = 1_480,
            quantityMilli = 45_500,
            consumptionPer100Km = 6.5,
            detourDistanceMetres = 6_000,
        )
        assertEquals(596L, estimate?.grossCents)
        assertEquals(53L, estimate?.detourCostCents)
        assertEquals(543L, estimate?.netCents)
    }

    @Test
    fun `savings without consumption keeps the gross estimate only`() {
        val estimate = FuelMoney.savings(
            priceMillesimal = 1_349,
            referenceMillesimal = 1_480,
            quantityMilli = 45_500,
            detourDistanceMetres = 6_000,
        )
        assertEquals(596L, estimate?.grossCents)
        assertNull(estimate?.detourCostCents)
        assertNull(estimate?.netCents)
    }

    @Test
    fun `vehicle profiles round trip through settings JSON`() {
        val vehicle = VehicleProfile(
            id = "car-1",
            name = "Daily",
            fuel = FuelType.GASOLINE_95_E5,
            consumptionPer100Km = 6.5,
            tankAmount = 50.0,
            usualFillAmount = 45.0,
            referencePriceMillesimal = 1_480,
        )
        val encoded = Json.encodeToString(vehicle)
        assertEquals(vehicle, Json.decodeFromString<VehicleProfile>(encoded))
    }

    @Test
    fun `savings rejects an empty quantity`() {
        assertNull(
            FuelMoney.savings(
                priceMillesimal = 1_349,
                referenceMillesimal = 1_480,
                quantityMilli = 0,
            ),
        )
    }
}
