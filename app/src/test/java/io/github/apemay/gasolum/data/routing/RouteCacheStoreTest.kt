/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.app.Application
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.AppliedDiscount
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountKind
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.SourceSnapshot
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.routing.DetourLoadState
import io.github.apemay.gasolum.core.domain.routing.DetourResult
import io.github.apemay.gasolum.core.domain.routing.RouteResult
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RouteCacheStoreTest {
    private lateinit var context: Application
    private lateinit var snapshots: FakeSnapshots
    private lateinit var store: RouteCacheStore

    @Before
    fun setUp() = runBlocking {
        context = RuntimeEnvironment.getApplication()
        snapshots = FakeSnapshots()
        store = RouteCacheStore(context, snapshots, appVersionCode = 7)
        store.clear()
    }

    @Test
    fun roundTripsRouteStationsDetoursAndTiers() = runBlocking {
        val settings = AppSettings(
            countries = setOf(Country.ES),
            fuels = listOf(FuelType.GASOLINE_95_E5),
            routeRadiusKm = 7,
            routeMaxDetourMinutes = 9,
            routingPreferences = RoutingPreferences(avoidFerries = true),
            priceRankingAllCountries = true,
            discountsEnabled = true,
            discountRules = listOf(
                DiscountRule(
                    id = "rule-1",
                    name = "Member",
                    kind = DiscountKind.PERCENT,
                    value = 500,
                    fuels = listOf(FuelType.GASOLINE_95_E5),
                ),
            ),
        )
        val origin = GeoPoint(38.27, -0.69)
        val destination = GeoPoint(38.34, -0.48)
        val station = Station(
            id = StationId(Country.ES, "station-1"),
            brand = "Repsol",
            name = "Station",
            address = "Calle 1",
            city = "Alicante",
            province = "Alicante",
            postalCode = "03001",
            regionId = "03",
            location = GeoPoint(38.3, -0.6),
            is24h = true,
            openingHours = "24h",
            prices = listOf(
                FuelPrice(
                    fuel = FuelType.GASOLINE_95_E5,
                    price = PriceMillesimal(1499),
                    unit = PriceUnit.LITRE,
                    officialUpdatedAt = Instant.fromEpochMilliseconds(1_700_000_000_000),
                    appliedDiscount = AppliedDiscount(
                        ruleId = "rule-1",
                        name = "Member",
                        kind = DiscountKind.PERCENT,
                        value = 500,
                        saving = PriceMillesimal(75),
                    ),
                ),
            ),
        )
        val detour = DetourResult(
            station = station,
            detourDistanceMetres = 1200,
            detourTimeSeconds = 180,
            totalTimeSeconds = 1500,
            priceMillesimal = 1499,
            routeGeometry = listOf(origin, station.location, destination),
        )
        val snapshot = RouteCacheSnapshot(
            identity = store.identity(origin, destination, settings),
            base = RouteResult(
                distanceMetres = 12_000,
                timeSeconds = 900,
                geometry = listOf(origin, destination),
            ),
            candidates = listOf(station),
            rows = listOf(
                CachedRouteRow(
                    stationKey = "ES:station-1",
                    state = DetourLoadState.READY,
                    failure = null,
                    detour = detour,
                ),
            ),
            priceTiersByCountry = mapOf(
                Country.ES to mapOf(
                    FuelType.GASOLINE_95_E5 to PriceTiers(listOf(1400, 1450, 1500, 1550)),
                ),
            ),
        )

        store.save(snapshot)
        val loaded = store.load()

        assertEquals(snapshot, loaded)
        store.clear()
        assertNull(store.load())
    }


    @Test
    fun identityTracksRouteInputsButNotUiOnlySettings() = runBlocking {
        val origin = GeoPoint(38.27, -0.69)
        val destination = GeoPoint(38.34, -0.48)
        val settings = AppSettings(
            countries = setOf(Country.ES),
            fuels = listOf(FuelType.GASOLINE_95_E5),
        )
        val baseline = store.identity(origin, destination, settings)

        assertNotEquals(
            baseline,
            store.identity(origin, destination, settings.copy(routeRadiusKm = 8)),
        )
        assertNotEquals(
            baseline,
            store.identity(
                origin,
                destination,
                settings.copy(routingPreferences = RoutingPreferences(avoidTolls = true)),
            ),
        )
        assertNotEquals(
            baseline,
            store.identity(origin, destination, settings.copy(fuels = listOf(FuelType.DIESEL_A))),
        )
        assertEquals(
            baseline,
            store.identity(
                origin,
                destination,
                settings.copy(
                    showMapPrices = !settings.showMapPrices,
                    showBrandLogos = !settings.showBrandLogos,
                    routeDetourCount = 0,
                ),
            ),
        )
    }

    @Test
    fun dataVersionChangesOnlyWhenSourceDataChanges() = runBlocking {
        val settings = AppSettings(countries = setOf(Country.ES))
        val origin = GeoPoint(38.27, -0.69)
        val destination = GeoPoint(38.34, -0.48)
        val first = store.identity(origin, destination, settings)

        snapshots.snapshot = SourceSnapshot(
            country = Country.ES,
            fetchedAt = Instant.fromEpochMilliseconds(1_000),
            officialUpdatedAt = null,
            etag = null,
            lastModified = null,
            stationCount = 100,
            verifiedAt = Instant.fromEpochMilliseconds(2_000),
            lastAttemptAt = Instant.fromEpochMilliseconds(2_000),
        )
        val second = store.identity(origin, destination, settings)
        assertNotEquals(first.dataVersion, second.dataVersion)

        snapshots.snapshot = snapshots.snapshot!!.copy(
            verifiedAt = Instant.fromEpochMilliseconds(3_000),
            lastAttemptAt = Instant.fromEpochMilliseconds(3_000),
        )
        val third = store.identity(origin, destination, settings)
        assertEquals(second.dataVersion, third.dataVersion)
    }

    private class FakeSnapshots : SnapshotStore {
        var snapshot: SourceSnapshot? = null
        override suspend fun get(country: Country): SourceSnapshot? =
            snapshot?.takeIf { it.country == country }
        override suspend fun save(snapshot: SourceSnapshot) {
            this.snapshot = snapshot
        }
        override suspend fun clear() {
            snapshot = null
        }
    }
}
