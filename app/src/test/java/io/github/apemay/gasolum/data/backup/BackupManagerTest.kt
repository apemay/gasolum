/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.backup

import android.app.Application
import android.net.Uri
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountKind
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FavoriteRoute
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.ThemeMode
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.data.navigation.MapViewMode
import io.github.apemay.gasolum.data.navigation.MapViewport
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.data.refuel.RefuelRepository
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class BackupManagerTest {
    private lateinit var context: Application
    private lateinit var navigation: NavigationStateRepository

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        navigation = NavigationStateRepository(context)
    }

    @Test
    fun exportAndRestoreRoundTripsAllUserData() = runBlocking {
        val sourceSettings = AppSettings(
            refreshIntervalMinutes = 60,
            wifiOnlyUpdates = true,
            spainUrl = "https://spain.example",
            franceUrl = "https://france.example",
            portugalUrl = "https://portugal.example",
            italyUrl = "https://italy.example",
            italyStationsUrl = "https://italy-stations.example",
            sloveniaUrl = "https://slovenia.example",
            croatiaUrl = "https://croatia.example",
            mapStyleUrl = "https://style.example",
            countries = Country.entries.toSet(),
            favoriteStations = setOf("ES:1", "PT:2"),
            favoriteLocations = listOf(FavoriteLocation("place-1", "Valencia", 39.47, -0.37, "Centro")),
            favoriteRoutes = listOf(
                FavoriteRoute("route-1", "Vigo", 42.24, -8.72, "Porto", 41.15, -8.61, "Costa"),
            ),
            favoriteStationNames = mapOf("ES:1" to "Mi estación"),
            openFilter = OpenFilter.CLOSED,
            favoritesOnly = true,
            autoBackupEnabled = true,
            autoBackupIntervalDays = 30,
            autoBackupFolderUri = null,
            lastAutoBackupAt = 1_700_000_000_000L,
            radiusKm = 50,
            fuels = listOf(FuelType.DIESEL_A, FuelType.GASOLINE_95_E5),
            themeMode = ThemeMode.LIGHT,
            languageTag = "es",
            onlineSearch = false,
            searchOnlySelectedCountries = false,
            osmFacilitiesEnabled = true,
            onboardingDone = true,
            appTourCompleted = true,
            useDynamicColor = true,
            routeRadiusKm = 10,
            routeMaxDetourMinutes = 15,
            routeDetourCount = 25,
            routingPreferences = RoutingPreferences(
                avoidTolls = true,
                avoidMotorways = true,
                avoidTrunk = true,
                avoidUnpaved = true,
                avoidFerries = true,
            ),
            hideUnreachableStations = false,
            hideOverLimitStations = true,
            mapTheme = MapTheme.NIGHT,
            priceRankingAllCountries = true,
            showMapPrices = true,
            mapPriceFilterFraction = 0.42f,
            routePriceFilterFraction = 0.73f,
            showBrandLogos = false,
            showLongRouteWarning = false,
            vehicles = listOf(
                VehicleProfile(
                    id = "vehicle-1",
                    name = "Diésel",
                    fuel = FuelType.DIESEL_A,
                    consumptionPer100Km = 5.2,
                    tankAmount = 50.0,
                    usualFillAmount = 40.0,
                    referencePriceMillesimal = 1_450,
                ),
                VehicleProfile(id = "vehicle-2", name = "Gasolina", fuel = FuelType.GASOLINE_95_E5),
            ),
            activeVehicleId = "vehicle-1",
            discountsEnabled = true,
            discountRules = listOf(
                DiscountRule(
                    id = "rule-1",
                    name = "Repsol",
                    kind = DiscountKind.PERCENT,
                    value = 400,
                    fuels = listOf(FuelType.GASOLINE_95_E5),
                    keywords = listOf("repsol"),
                ),
                DiscountRule(
                    id = "rule-2",
                    name = "Estación",
                    kind = DiscountKind.FIXED_PER_LITRE,
                    value = 50,
                    stationKey = "ES:1",
                    excluded = true,
                ),
            ),
        )
        val sourceRefuel = RefuelEntry(
            id = 7,
            vehicleId = "vehicle-1",
            filledAt = 1_700_000_000_000L,
            stationKey = "ES:1",
            stationName = "Estación",
            brand = "Repsol",
            address = "Calle Mayor 1",
            city = "Valencia",
            latitude = 39.47,
            longitude = -0.37,
            fuel = FuelType.GASOLINE_95_E5,
            priceMillesimal = 1_439,
            quantityMilli = 32_450,
            unit = PriceUnit.LITRE,
            totalCents = 46_691,
            referencePriceMillesimal = 1_500,
            notes = "Prueba",
        )
        val sourceSettingsRepository = FakeSettingsRepository(sourceSettings)
        val sourceRefuelRepository = FakeRefuelRepository(listOf(sourceRefuel))
        val sourceManager = BackupManager(context, sourceSettingsRepository, navigation, sourceRefuelRepository)

        navigation.saveHome("Valencia", GeoPoint(39.47, -0.37))
        navigation.saveHomeAutoLocate(false)
        navigation.saveRoute("Vigo", GeoPoint(42.24, -8.72), "Porto", GeoPoint(41.15, -8.61))
        navigation.saveLastMode("ROUTE")
        navigation.saveMapViews(
            mapOf(
                MapViewMode.NEARBY to MapViewport(GeoPoint(39.47, -0.37), 12.0),
                MapViewMode.ROUTE to MapViewport(GeoPoint(42.24, -8.72), 9.0),
            ),
        )

        val file = File(context.cacheDir, "gasolum-full-backup.json")
        val uri = Uri.fromFile(file)
        sourceManager.export(uri).getOrThrow()
        assertTrue(file.length() > 0)

        // Simulate a fresh installation and a different navigation state.
        navigation.saveHome("Madrid", GeoPoint(40.42, -3.70))
        navigation.saveHomeAutoLocate(true)
        navigation.saveRoute("Sevilla", GeoPoint(37.39, -5.99), "", null)
        navigation.saveLastMode("NEARBY")
        navigation.saveMapView("NEARBY", GeoPoint(40.42, -3.70), 8.0)

        val targetSettingsRepository = FakeSettingsRepository(AppSettings())
        val targetRefuelRepository = FakeRefuelRepository(emptyList())
        val targetManager = BackupManager(context, targetSettingsRepository, navigation, targetRefuelRepository)
        val restored = targetManager.restore(uri).getOrThrow()

        assertEquals(sourceSettings, restored)
        assertEquals(listOf(sourceRefuel), targetRefuelRepository.all())
        val restoredNavigation = navigation.load()
        assertEquals("Valencia", restoredNavigation.homeQuery)
        assertEquals(GeoPoint(39.47, -0.37), restoredNavigation.homeCenter)
        assertFalse(restoredNavigation.homeAutoLocate)
        assertEquals("Vigo", restoredNavigation.originQuery)
        assertEquals("Porto", restoredNavigation.destinationQuery)
        assertEquals("ROUTE", restoredNavigation.lastMode)
        assertEquals(GeoPoint(39.47, -0.37), restoredNavigation.mapViews[MapViewMode.NEARBY]?.center)
        assertEquals(12.0, restoredNavigation.mapViews[MapViewMode.NEARBY]?.zoom)
        assertEquals(GeoPoint(42.24, -8.72), restoredNavigation.mapViews[MapViewMode.ROUTE]?.center)
        assertEquals(9.0, restoredNavigation.mapViews[MapViewMode.ROUTE]?.zoom)
    }


    @Test
    fun onboardingRestoreCanKeepOnboardingOpen() = runBlocking {
        val sourceSettingsRepository = FakeSettingsRepository(
            AppSettings(
                countries = setOf(Country.ES),
                fuels = listOf(FuelType.DIESEL_A),
                onboardingDone = true,
            ),
        )
        val sourceManager = BackupManager(
            context,
            sourceSettingsRepository,
            navigation,
            FakeRefuelRepository(emptyList()),
        )
        val file = File(context.cacheDir, "gasolum-onboarding-backup.json")
        val uri = Uri.fromFile(file)
        sourceManager.export(uri).getOrThrow()

        val targetSettingsRepository = FakeSettingsRepository(AppSettings())
        val targetManager = BackupManager(
            context,
            targetSettingsRepository,
            navigation,
            FakeRefuelRepository(emptyList()),
        )
        val restored = targetManager.restore(uri, onboardingDoneOverride = false).getOrThrow()

        assertFalse(restored.onboardingDone)
        assertFalse(targetSettingsRepository.current().onboardingDone)
        assertEquals(setOf(Country.ES), restored.countries)
        assertEquals(listOf(FuelType.DIESEL_A), restored.fuels)
    }

    @Test
    fun legacyBackupWithoutNewFieldsPreservesCurrentSettings() = runBlocking {
        val current = AppSettings(
            favoriteLocations = listOf(FavoriteLocation("p", "Casa", 1.0, 2.0)),
            favoriteRoutes = listOf(FavoriteRoute("r", "A", 1.0, 2.0, "B", 3.0, 4.0)),
            favoriteStationNames = mapOf("ES:1" to "Actual"),
            routeDetourCount = 50,
            hideOverLimitStations = true,
            osmFacilitiesEnabled = true,
            priceRankingAllCountries = true,
            showMapPrices = true,
            showBrandLogos = false,
            appTourCompleted = true,
            discountsEnabled = true,
            onboardingDone = true,
            autoBackupFolderUri = "content://current/folder",
        )
        navigation.saveHome("Madrid", GeoPoint(40.42, -3.70))
        navigation.saveHomeAutoLocate(false)
        navigation.saveLastMode("NEARBY")
        navigation.saveMapView("NEARBY", GeoPoint(40.42, -3.70), 8.0)
        val settings = FakeSettingsRepository(current)
        val manager = BackupManager(context, settings, navigation, FakeRefuelRepository(emptyList()))
        val file = File(context.cacheDir, "gasolum-legacy-v0.1.json")
        file.writeText(
            """
            {
              "app": "gasolum",
              "version": 2,
              "createdAt": "2026-01-01T00:00:00Z",
              "settings": {
                "languageTag": "fr",
                "themeMode": "DARK",
                "mapTheme": "NIGHT",
                "wifiOnlyUpdates": true,
                "favoriteStations": ["ES:9"],
                "spainUrl": "https://legacy.example"
              },
              "navigation": {
                "homeQuery": "Legacy",
                "homeCenter": {"latitude": 41.0, "longitude": 2.0},
                "lastMode": "ROUTE"
              }
            }
            """.trimIndent(),
        )

        manager.restore(Uri.fromFile(file)).getOrThrow()

        val restored = settings.current()
        assertEquals("fr", restored.languageTag)
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(MapTheme.NIGHT, restored.mapTheme)
        assertTrue(restored.wifiOnlyUpdates)
        assertEquals(setOf("ES:9"), restored.favoriteStations)
        assertEquals("https://legacy.example", restored.spainUrl)
        // Absent fields from the old schema preserve the current values.
        assertEquals(current.favoriteLocations, restored.favoriteLocations)
        assertEquals(current.favoriteRoutes, restored.favoriteRoutes)
        assertEquals(current.favoriteStationNames, restored.favoriteStationNames)
        assertEquals(current.routeDetourCount, restored.routeDetourCount)
        assertTrue(restored.hideOverLimitStations)
        assertTrue(restored.osmFacilitiesEnabled)
        assertTrue(restored.priceRankingAllCountries)
        assertTrue(restored.showMapPrices)
        assertFalse(restored.showBrandLogos)
        assertTrue(restored.appTourCompleted)
        assertTrue(restored.discountsEnabled)
        assertTrue(restored.onboardingDone)
        assertEquals(current.autoBackupFolderUri, restored.autoBackupFolderUri)
        assertTrue(restored.showMapPrices)

        val restoredNavigation = navigation.load()
        assertEquals("Legacy", restoredNavigation.homeQuery)
        assertEquals(GeoPoint(41.0, 2.0), restoredNavigation.homeCenter)
        assertEquals("ROUTE", restoredNavigation.lastMode)
        // v0.1 did not export this field; keep the device setting.
        assertFalse(restoredNavigation.homeAutoLocate)
    }

    @Test
    fun legacyBackupRestoresThePersistedHomeAutoLocateValue() = runBlocking {
        val settings = FakeSettingsRepository(AppSettings())
        val manager = BackupManager(context, settings, navigation, FakeRefuelRepository(emptyList()))
        navigation.saveHomeAutoLocate(true)
        val file = File(context.cacheDir, "gasolum-legacy-v0.3.json")
        file.writeText(
            """
            {
              "app": "gasolum",
              "version": 4,
              "createdAt": "2026-02-01T00:00:00Z",
              "settings": {
                "languageTag": "pt",
                "favoriteStationNames": {"ES:2": "Porto"}
              },
              "navigation": {
                "homeQuery": "Porto",
                "homeAutoLocate": false
              }
            }
            """.trimIndent(),
        )

        manager.restore(Uri.fromFile(file)).getOrThrow()

        assertEquals("pt", settings.current().languageTag)
        assertEquals(mapOf("ES:2" to "Porto"), settings.current().favoriteStationNames)
        assertFalse(navigation.load().homeAutoLocate)
    }

    private class FakeSettingsRepository(initial: AppSettings) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state
        override suspend fun current(): AppSettings = state.value
        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            state.value = transform(state.value)
        }
    }

    private class FakeRefuelRepository(initial: List<RefuelEntry>) : RefuelRepository {
        private val state = MutableStateFlow(initial)
        override val entries: Flow<List<RefuelEntry>> = state
        override suspend fun all(): List<RefuelEntry> = state.value
        override suspend fun add(entry: RefuelEntry): Long {
            state.value = state.value + entry
            return entry.id
        }
        override suspend fun update(entry: RefuelEntry) {
            state.value = state.value.map { if (it.id == entry.id) entry else it }
        }
        override suspend fun delete(entry: RefuelEntry) {
            state.value = state.value.filterNot { it.id == entry.id }
        }
        override suspend fun replaceAll(entries: List<RefuelEntry>) {
            state.value = entries
        }
    }
}
