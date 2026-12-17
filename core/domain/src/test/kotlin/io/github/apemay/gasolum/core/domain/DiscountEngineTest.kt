// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DiscountEngineTest {
    private val station = Station(
        id = StationId(Country.ES, "123"),
        brand = "Estación de Servicio Repsol",
        name = "Repsol Campsa",
        address = "Calle Mayor 1",
        city = "Madrid",
        province = "Madrid",
        postalCode = "28001",
        location = GeoPoint(40.0, -3.0),
        prices = listOf(
            FuelPrice(FuelType.GASOLINE_95_E5, PriceMillesimal(1600), PriceUnit.LITRE),
            FuelPrice(FuelType.CNG, PriceMillesimal(2000), PriceUnit.KILOGRAM),
        ),
    )

    private fun settings(vararg rules: DiscountRule, enabled: Boolean = true) = AppSettings(
        discountsEnabled = enabled,
        discountRules = rules.toList(),
    )

    private fun rule(
        id: String = "r1",
        name: String = "Repsol",
        kind: DiscountKind = DiscountKind.FIXED_PER_LITRE,
        value: Int = 50,
        fuels: List<FuelType> = emptyList(),
        keywords: List<String> = listOf("repsol"),
        stationKey: String? = null,
        excluded: Boolean = false,
        enabled: Boolean = true,
    ) = DiscountRule(id, name, kind, value, fuels, keywords, stationKey, excluded, enabled)

    @Test
    fun `fixed discount applies only to litre prices`() {
        val result = DiscountEngine.applyStation(station, settings(rule(value = 50)))
        val petrol = result.priceOf(FuelType.GASOLINE_95_E5)
        val cng = result.priceOf(FuelType.CNG)
        assertEquals(1550, petrol?.price?.value)
        assertEquals(2000, cng?.price?.value)
        assertNull(cng?.appliedDiscount)
    }

    @Test
    fun `percentage discount applies to any price unit`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(rule(kind = DiscountKind.PERCENT, value = 800)),
        )
        assertEquals(1472, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertEquals(1840, result.priceOf(FuelType.CNG)?.price?.value)
    }

    @Test
    fun `highest saving wins among matching brand rules`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(
                rule(id = "fixed", name = "Fixed", value = 50),
                rule(id = "percent", name = "Percent", kind = DiscountKind.PERCENT, value = 800),
            ),
        )
        val price = result.priceOf(FuelType.GASOLINE_95_E5)!!
        assertEquals(128, price.appliedDiscount?.saving?.value)
        assertEquals("Percent", price.appliedDiscount?.name)
    }


    @Test
    fun `brand keyword matches an uppercase station brand case insensitively`() {
        val result = DiscountEngine.applyStation(
            station.copy(brand = "AVANZA LOW COST"),
            settings(rule(name = "avan", kind = DiscountKind.PERCENT, value = 500, keywords = listOf("avan"))),
        )
        val price = result.priceOf(FuelType.GASOLINE_95_E5)!!
        assertEquals(1520, price.price.value)
        assertEquals("avan", price.appliedDiscount?.name)
        assertFalse(price.appliedDiscount?.stationOverride == true)
    }


    @Test
    fun `matching brand rules are found for uppercase station brands`() {
        val matches = DiscountEngine.matchingBrandRules(
            brand = "TAMOIL",
            name = null,
            rules = listOf(
                rule(name = "tamoil", kind = DiscountKind.PERCENT, value = 100, keywords = listOf("tamoil")),
                rule(id = "disabled", name = "Disabled", kind = DiscountKind.PERCENT, value = 500, keywords = listOf("tamoil"), enabled = false),
                rule(id = "other", name = "Other", kind = DiscountKind.PERCENT, value = 200, keywords = listOf("repsol")),
            ),
        )
        assertEquals(listOf("tamoil"), matches.map { it.name })
    }

    @Test
    fun `station override wins for covered fuels and brand rules remain for others`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(
                rule(id = "brand", name = "Brand", kind = DiscountKind.PERCENT, value = 800),
                rule(
                    id = "station",
                    name = "Station",
                    value = 10,
                    fuels = listOf(FuelType.GASOLINE_95_E5),
                    keywords = emptyList(),
                    stationKey = "ES:123",
                ),
            ),
        )
        assertEquals(1590, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertEquals("Station", result.priceOf(FuelType.GASOLINE_95_E5)?.appliedDiscount?.name)
        assertTrue(result.priceOf(FuelType.GASOLINE_95_E5)?.appliedDiscount?.stationOverride == true)
        assertFalse(result.priceOf(FuelType.CNG)?.appliedDiscount?.stationOverride == true)
        // The station rule does not cover CNG, so the brand percentage still applies.
        assertEquals(1840, result.priceOf(FuelType.CNG)?.price?.value)
    }

    @Test
    fun `station exclusion blocks every brand rule`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(
                rule(id = "brand", name = "Brand", kind = DiscountKind.PERCENT, value = 800),
                rule(
                    id = "exclude",
                    name = "Excluded",
                    kind = DiscountKind.PERCENT,
                    value = 0,
                    keywords = emptyList(),
                    stationKey = "ES:123",
                    excluded = true,
                ),
            ),
        )
        assertEquals(1600, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertNull(result.priceOf(FuelType.GASOLINE_95_E5)?.appliedDiscount)
    }

    @Test
    fun `disabled global switch returns official prices`() {
        val result = DiscountEngine.applyStation(station, settings(rule(), enabled = false))
        assertEquals(1600, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
    }

    @Test
    fun `short aliases match whole words only`() {
        val bp = station.copy(brand = "Grupo Abp", name = null)
        val result = DiscountEngine.applyStation(
            bp,
            settings(rule(name = "BP", keywords = listOf("bp"))),
        )
        assertEquals(1600, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertNull(result.priceOf(FuelType.GASOLINE_95_E5)?.appliedDiscount)
        assertNotNull(
            DiscountEngine.applyStation(
                station.copy(brand = "BP", name = null),
                settings(rule(name = "BP", keywords = listOf("bp"))),
            ).priceOf(FuelType.GASOLINE_95_E5)?.appliedDiscount,
        )
    }

    @Test
    fun `fixed discount never goes below zero`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(rule(value = 10_000)),
        )
        assertEquals(0, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertEquals(1600, result.priceOf(FuelType.GASOLINE_95_E5)?.appliedDiscount?.saving?.value)
    }


    @Test
    fun `disabled rule is ignored`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(rule(enabled = false)),
        )
        assertEquals(1600, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
    }

    @Test
    fun `fixed station override does not block brand discount on a non-litre fuel`() {
        val result = DiscountEngine.applyStation(
            station,
            settings(
                rule(id = "brand", name = "Brand", kind = DiscountKind.PERCENT, value = 800),
                rule(
                    id = "station",
                    name = "Station",
                    value = 10,
                    keywords = emptyList(),
                    stationKey = "ES:123",
                ),
            ),
        )
        // The fixed override applies only to the litre fuel; CNG falls back to the brand rule.
        assertEquals(1590, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
        assertEquals(1840, result.priceOf(FuelType.CNG)?.price?.value)
        assertEquals("Brand", result.priceOf(FuelType.CNG)?.appliedDiscount?.name)
    }


    @Test
    fun `overlapping keywords are rejected case and accent insensitively`() {
        val existing = rule(id = "a", keywords = listOf("repsol"))
        assertNotNull(DiscountEngine.keywordConflict(listOf("REPS"), listOf(existing)))
        assertNotNull(DiscountEngine.keywordConflict(listOf("sol"), listOf(existing)))
        assertNotNull(DiscountEngine.keywordConflict(listOf("repsol"), listOf(rule(id = "b", keywords = listOf("reps")))))
        // Editing the same rule is not a conflict with itself.
        assertNull(DiscountEngine.keywordConflict(listOf("repsol"), listOf(existing), excludingId = "a"))
    }

    @Test
    fun `partial keyword still matches the station name`() {
        val result = DiscountEngine.applyStation(
            station.copy(brand = "Tamoil", name = null),
            settings(rule(name = "Tamoil", keywords = listOf("tamo"))),
        )
        assertEquals(1550, result.priceOf(FuelType.GASOLINE_95_E5)?.price?.value)
    }

    @Test
    fun `price tiers can be rebuilt from projected final prices`() {
        val tiers = PriceTiers.fromPrices(listOf(1000, 2000, 3000, 4000, 5000))
        assertEquals(4, tiers?.cuts?.size)
        assertEquals(2, tiers?.tierFor(3500))
    }
}
