/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.di

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.PriceSource
import io.github.apemay.gasolum.core.domain.RefreshPricesUseCase
import io.github.apemay.gasolum.core.domain.PriceHistoryRecorder
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.domain.OfflineRegionStore
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.core.domain.routing.CalculateDetoursUseCase
import io.github.apemay.gasolum.core.domain.routing.RoutingEngine
import io.github.apemay.gasolum.core.parsers.HttpPriceSource
import io.github.apemay.gasolum.core.parsers.SourceOverrides
import io.github.apemay.gasolum.data.local.OsmPlaceDao
import io.github.apemay.gasolum.data.local.RefuelDao
import io.github.apemay.gasolum.data.local.OsmFacilitiesDao
import io.github.apemay.gasolum.data.local.StationDao
import io.github.apemay.gasolum.data.local.StationsDatabase
import io.github.apemay.gasolum.data.local.PriceHistoryDatabase
import io.github.apemay.gasolum.data.local.PriceHistoryDao
import io.github.apemay.gasolum.data.local.UserDatabase
import io.github.apemay.gasolum.data.local.MapsDatabase
import io.github.apemay.gasolum.data.location.AndroidLocationProvider
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.data.network.AppUserAgent
import io.github.apemay.gasolum.data.network.ConnectivityChecker
import io.github.apemay.gasolum.data.theme.SystemThemeResolver
import io.github.apemay.gasolum.data.repository.RoomSnapshotStore
import io.github.apemay.gasolum.data.refresh.PriceRefreshManager
import io.github.apemay.gasolum.data.archive.PriceArchiveClient
import io.github.apemay.gasolum.data.archive.ArchiveFallbackPriceSource
import io.github.apemay.gasolum.data.repository.StationRepositoryImpl
import io.github.apemay.gasolum.data.history.PriceHistoryRepository
import io.github.apemay.gasolum.data.routing.BrouterRoutingEngine
import io.github.apemay.gasolum.data.routing.NavigatorHandoff
import io.github.apemay.gasolum.data.backup.BackupManager
import io.github.apemay.gasolum.data.osm.OsmRegionInstaller
import io.github.apemay.gasolum.data.osm.OsmFacilitiesRepository
import io.github.apemay.gasolum.data.search.CompositeGeocodingRepository
import io.github.apemay.gasolum.data.search.PhotonPlaceSearch
import io.github.apemay.gasolum.data.search.StationPlaceSearch
import io.github.apemay.gasolum.data.routing.RouteCacheStore
import io.github.apemay.gasolum.data.routing.SegmentManager
import io.github.apemay.gasolum.data.refuel.RefuelRepository
import io.github.apemay.gasolum.data.refuel.RefuelRepositoryImpl
import io.github.apemay.gasolum.data.settings.SettingsRepositoryImpl
import io.github.apemay.gasolum.ui.offline.OfflineViewModel
import io.github.apemay.gasolum.ui.route.RouteViewModel
import io.github.apemay.gasolum.ui.settings.SettingsViewModel
import io.github.apemay.gasolum.work.PriceRefreshScheduler
import io.github.apemay.gasolum.ui.home.HomeViewModel
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.HttpTimeoutConfig
import androidx.work.WorkManager
import io.ktor.client.engine.cio.CIO
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/**
 * Koin root module.
 */
val appModule = module {
    single { StationsDatabase.build(androidContext()) }
    single<StationDao> { get<StationsDatabase>().stationDao() }
    single { PriceHistoryDatabase.build(androidContext()) }
    single<PriceHistoryDao> { get<PriceHistoryDatabase>().priceHistoryDao() }
    single { MapsDatabase.build(androidContext()) }
    single<OsmPlaceDao> { get<MapsDatabase>().osmPlaceDao() }
    single<OsmFacilitiesDao> { get<MapsDatabase>().osmFacilitiesDao() }
    single { UserDatabase.build(androidContext()) }
    single<RefuelDao> { get<UserDatabase>().refuelDao() }
    single<RefuelRepository> { RefuelRepositoryImpl(get()) }
    single<StationRepository> { StationRepositoryImpl(get()) }
    single { PriceHistoryRepository(get(), get(), AppUserAgent.value, get(), get()) }
    single<PriceHistoryRecorder> { get<PriceHistoryRepository>() }
    single<SnapshotStore> { RoomSnapshotStore(get()) }
    single { RouteCacheStore(androidContext(), get()) }
    single { AndroidLocationProvider(androidContext()) }
    single { ConnectivityChecker(androidContext()) }
    single { NavigationStateRepository(androidContext()) }
    single { SystemThemeResolver(androidContext()) }
    single<SettingsRepository> { SettingsRepositoryImpl(androidContext()) }
    single { PriceRefreshScheduler(androidContext()) }
    single { SegmentManager(androidContext(), AppUserAgent.value) }
    single<RoutingEngine>(createdAtStart = true) { BrouterRoutingEngine(androidContext(), get()) }
    single { CalculateDetoursUseCase(get()) }
    single { NavigatorHandoff(androidContext()) }
    single { WorkManager.getInstance(androidContext()) }
    single { OsmRegionInstaller(androidContext(), get(), AppUserAgent.value) }
    single { OsmFacilitiesRepository(get(), get(), get(), AppUserAgent.value) }
    single { StationPlaceSearch(get()) }
    single { PhotonPlaceSearch(get(), AppUserAgent.value) }
    single<GeocodingRepository> { CompositeGeocodingRepository(get(), get(), get(), get()) }
    single<OfflineRegionStore> { get<OsmRegionInstaller>() }

    single {
        HttpClient(CIO) {
            install(UserAgent) {
                agent = AppUserAgent.value
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000
                socketTimeoutMillis = 60_000
                // Large .pbf downloads must not be aborted by the request timeout.
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }
    }
    single { PriceArchiveClient(get(), AppUserAgent.value) }
    single<Map<Country, PriceSource>> {
        val settings: SettingsRepository = get()
        val archive: PriceArchiveClient = get()
        Country.entries.associateWith { country ->
            ArchiveFallbackPriceSource(
                official = HttpPriceSource(
                    country = country,
                    client = get(),
                    userAgent = AppUserAgent.value,
                    overridesProvider = {
                        val current = settings.current()
                        SourceOverrides(
                            spain = current.spainUrl,
                            france = current.franceUrl,
                            portugal = current.portugalUrl,
                            italyPrices = current.italyUrl,
                            italyStations = current.italyStationsUrl,
                            slovenia = current.sloveniaUrl,
                            croatia = current.croatiaUrl,
                        )
                    },
                ),
                archive = archive,
            )
        }
    }

    single { RefreshPricesUseCase(sources = get(), stations = get(), snapshots = get(), history = get()) }
    single { PriceRefreshManager(get()) }

    single { BackupManager(androidContext(), get(), get(), get()) }

    viewModel { HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), androidContext().applicationContext as android.app.Application, get(), get(), get(), get()) }
    viewModel { RouteViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { OfflineViewModel(get(), get()) }
}
