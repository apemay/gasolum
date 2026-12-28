/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.content.Context
import io.github.apemay.gasolum.BuildConfig
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.AppliedDiscount
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountKind
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.routing.DetourFailure
import io.github.apemay.gasolum.core.domain.routing.DetourLoadState
import io.github.apemay.gasolum.core.domain.routing.DetourResult
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.core.domain.routing.RouteResult
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything that makes a cached route still valid. Price and station data are
 * versioned through the source snapshots; a successful "not modified" refresh
 * changes only attempt/verified timestamps, so it does not invalidate this key.
 */
internal data class RouteCacheIdentity(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val fuel: FuelType,
    val countries: Set<Country>,
    val routeRadiusKm: Int,
    val routeMaxDetourMinutes: Int,
    val routingPreferences: RoutingPreferences,
    val openFilter: OpenFilter,
    val priceRankingAllCountries: Boolean,
    val discountsEnabled: Boolean,
    val discountRules: List<DiscountRule>,
    val dataVersion: String,
    val appVersionCode: Int,
)

internal data class CachedRouteRow(
    val stationKey: String,
    val state: DetourLoadState,
    val failure: DetourFailure?,
    val detour: DetourResult?,
)

internal data class RouteCacheSnapshot(
    val identity: RouteCacheIdentity,
    val base: RouteResult,
    val candidates: List<Station>,
    val rows: List<CachedRouteRow>,
    val priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>>,
)

class RouteCacheStore(
    private val context: Context,
    private val snapshots: SnapshotStore,
    private val appVersionCode: Int = BuildConfig.VERSION_CODE,
) {
    private val json = Json {
        encodeDefaults = false
        explicitNulls = false
        ignoreUnknownKeys = true
    }
    private val mutex = Mutex()

    internal suspend fun identity(
        origin: GeoPoint,
        destination: GeoPoint,
        settings: AppSettings,
    ): RouteCacheIdentity = RouteCacheIdentity(
        origin = origin,
        destination = destination,
        fuel = settings.primaryFuel,
        countries = settings.countries.toSet(),
        routeRadiusKm = settings.routeRadiusKm,
        routeMaxDetourMinutes = settings.routeMaxDetourMinutes,
        routingPreferences = settings.routingPreferences,
        openFilter = settings.openFilter,
        priceRankingAllCountries = settings.priceRankingAllCountries,
        discountsEnabled = settings.discountsEnabled,
        discountRules = settings.discountRules.sortedBy { it.id },
        dataVersion = dataVersion(settings.countries),
        appVersionCode = appVersionCode,
    )

    internal suspend fun load(): RouteCacheSnapshot? = withContext(Dispatchers.IO) {
        val file = cacheFile()
        if (!file.exists()) return@withContext null
        runCatching {
            val text = GZIPInputStream(file.inputStream()).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
            json.decodeFromString<RouteCacheFile>(text).toDomain()
        }.getOrNull()
    }

    internal suspend fun save(snapshot: RouteCacheSnapshot) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val target = cacheFile()
                val temporary = File(target.parentFile, "${target.name}.tmp")
                runCatching {
                    target.parentFile?.mkdirs()
                    GZIPOutputStream(FileOutputStream(temporary)).use { output ->
                        output.write(
                            json.encodeToString<RouteCacheFile>(snapshot.toDto())
                                .toByteArray(Charsets.UTF_8),
                        )
                    }
                    if (!temporary.renameTo(target)) {
                        target.delete()
                        if (!temporary.renameTo(target)) temporary.delete()
                    }
                }.onFailure {
                    temporary.delete()
                }
            }
        }
    }

    internal suspend fun clear() {
        withContext(Dispatchers.IO) {
            mutex.withLock { cacheFile().delete() }
        }
    }

    private suspend fun dataVersion(countries: Set<Country>): String {
        val parts = mutableListOf<String>()
        for (country in countries.sortedBy { it.isoCode }) {
            val snapshot = snapshots.get(country)
            parts += listOf(
                country.isoCode,
                snapshot?.fetchedAt?.toEpochMilliseconds() ?: -1L,
                snapshot?.officialUpdatedAt?.toEpochMilliseconds() ?: -1L,
                snapshot?.stationCount ?: -1,
            ).joinToString(":")
        }
        return parts.joinToString("|")
    }

    private fun cacheFile(): File = File(context.filesDir, CACHE_FILE_NAME)

    private companion object {
        const val CACHE_FILE_NAME = "route-cache.json.gz"
        const val CACHE_VERSION = 2
    }

    private fun RouteCacheSnapshot.toDto() = RouteCacheFile(
        version = CACHE_VERSION,
        identity = identity.toDto(),
        base = base.toDto(),
        candidates = candidates.map { it.toDto() },
        rows = rows.map { row ->
            CachedRowDto(
                stationKey = row.stationKey,
                state = row.state.name,
                failure = row.failure?.name,
                detour = row.detour?.let { detour ->
                    DetourDto(
                        distanceMetres = detour.detourDistanceMetres,
                        timeSeconds = detour.detourTimeSeconds,
                        totalTimeSeconds = detour.totalTimeSeconds,
                        priceMillesimal = detour.priceMillesimal,
                        geometry = detour.routeGeometry.map { it.toDto() },
                    )
                },
            )
        },
        tiers = priceTiersByCountry.flatMap { (country, fuels) ->
            fuels.mapNotNull { (fuel, tiers) ->
                tiers?.let { TierCutsDto(country.isoCode, fuel.id, it.cuts) }
            }
        },
    )

    private fun RouteCacheFile.toDomain(): RouteCacheSnapshot? {
        if (version != CACHE_VERSION) return null
        val identity = identity.toDomain() ?: return null
        val candidates = candidates.mapNotNull { it.toDomain() }
        val byKey = candidates.associateBy {
            "${it.id.country.isoCode}:${it.id.sourceId}"
        }
        val rows = rows.mapNotNull { row ->
            val station = byKey[row.stationKey] ?: return@mapNotNull null
            val state = runCatching { DetourLoadState.valueOf(row.state) }
                .getOrDefault(DetourLoadState.UNKNOWN)
            var failure = row.failure?.let { value ->
                runCatching { DetourFailure.valueOf(value) }.getOrNull()
            }
            val detour = row.detour?.let { detour ->
                DetourResult(
                    station = station,
                    detourDistanceMetres = detour.distanceMetres,
                    detourTimeSeconds = detour.timeSeconds,
                    totalTimeSeconds = detour.totalTimeSeconds,
                    priceMillesimal = detour.priceMillesimal,
                    routeGeometry = detour.geometry.map { it.toDomain() },
                )
            }
            if (state == DetourLoadState.READY && detour == null) {
                return@mapNotNull CachedRouteRow(
                    stationKey = row.stationKey,
                    state = DetourLoadState.UNKNOWN,
                    failure = null,
                    detour = null,
                )
            }
            if (state == DetourLoadState.FAILED && failure == DetourFailure.OVER_LIMIT && detour == null) {
                failure = DetourFailure.UNREACHABLE
            }
            CachedRouteRow(
                stationKey = row.stationKey,
                state = state,
                failure = failure,
                detour = detour,
            )
        }
        val tiers = mutableMapOf<Country, MutableMap<FuelType, PriceTiers?>>()
        this.tiers.forEach { tier ->
            val country = Country.entries.firstOrNull { it.isoCode == tier.country } ?: return@forEach
            val fuel = FuelType.fromId(tier.fuel) ?: return@forEach
            tiers.getOrPut(country) { mutableMapOf() }[fuel] = PriceTiers(tier.cuts)
        }
        return RouteCacheSnapshot(
            identity = identity,
            base = base.toDomain(),
            candidates = candidates,
            rows = rows,
            priceTiersByCountry = tiers,
        )
    }

    private fun RouteCacheIdentity.toDto() = IdentityDto(
        origin = origin.toDto(),
        destination = destination.toDto(),
        fuel = fuel.id,
        countries = countries.map { it.isoCode }.sorted(),
        routeRadiusKm = routeRadiusKm,
        routeMaxDetourMinutes = routeMaxDetourMinutes,
        routingPreferences = routingPreferences,
        openFilter = openFilter.name,
        priceRankingAllCountries = priceRankingAllCountries,
        discountsEnabled = discountsEnabled,
        discountRules = discountRules,
        dataVersion = dataVersion,
        appVersionCode = appVersionCode,
    )

    private fun IdentityDto.toDomain(): RouteCacheIdentity? {
        val countries = countries.mapNotNull { iso ->
            Country.entries.firstOrNull { it.isoCode == iso }
        }.toSet()
        if (countries.size != this.countries.distinct().size) return null
        val fuel = FuelType.fromId(fuel) ?: return null
        val filter = runCatching { OpenFilter.valueOf(openFilter) }.getOrNull() ?: return null
        return RouteCacheIdentity(
            origin = origin.toDomain(),
            destination = destination.toDomain(),
            fuel = fuel,
            countries = countries,
            routeRadiusKm = routeRadiusKm,
            routeMaxDetourMinutes = routeMaxDetourMinutes,
            routingPreferences = routingPreferences,
            openFilter = filter,
            priceRankingAllCountries = priceRankingAllCountries,
            discountsEnabled = discountsEnabled,
            discountRules = discountRules,
            dataVersion = dataVersion,
            appVersionCode = appVersionCode,
        )
    }

    private fun GeoPoint.toDto() = PointDto(latitude, longitude)

    private fun PointDto.toDomain() = GeoPoint(latitude, longitude)

    private fun RouteResult.toDto() = RouteDto(
        distanceMetres = distanceMetres,
        timeSeconds = timeSeconds,
        geometry = geometry.map { it.toDto() },
    )

    private fun RouteDto.toDomain() = RouteResult(
        distanceMetres = distanceMetres,
        timeSeconds = timeSeconds,
        geometry = geometry.map { it.toDomain() },
    )

    private fun Station.toDto() = StationDto(
        country = id.country.isoCode,
        sourceId = id.sourceId,
        brand = brand,
        name = name,
        address = address,
        city = city,
        province = province,
        postalCode = postalCode,
        regionId = regionId,
        latitude = location.latitude,
        longitude = location.longitude,
        is24h = is24h,
        openingHours = openingHours,
        prices = prices.map { price ->
            StationPriceDto(
                fuel = price.fuel.id,
                priceMillesimal = price.price.value,
                unit = price.unit.name,
                officialUpdatedAt = price.officialUpdatedAt?.toEpochMilliseconds(),
                appliedDiscount = price.appliedDiscount?.let { discount ->
                    AppliedDiscountDto(
                        ruleId = discount.ruleId,
                        name = discount.name,
                        kind = discount.kind.name,
                        value = discount.value,
                        saving = discount.saving.value,
                        stationOverride = discount.stationOverride,
                    )
                },
            )
        },
    )

    private fun StationDto.toDomain(): Station? {
        val country = Country.entries.firstOrNull { it.isoCode == country } ?: return null
        return Station(
            id = StationId(country, sourceId),
            brand = brand,
            name = name,
            address = address,
            city = city,
            province = province,
            postalCode = postalCode,
            regionId = regionId,
            location = GeoPoint(latitude, longitude),
            is24h = is24h,
            openingHours = openingHours,
            prices = prices.mapNotNull { it.toDomain() },
        )
    }

    private fun StationPriceDto.toDomain(): FuelPrice? {
        val fuel = FuelType.fromId(fuel) ?: return null
        val unit = runCatching { PriceUnit.valueOf(unit) }.getOrNull() ?: return null
        return FuelPrice(
            fuel = fuel,
            price = PriceMillesimal(priceMillesimal),
            unit = unit,
            officialUpdatedAt = officialUpdatedAt?.let { Instant.fromEpochMilliseconds(it) },
            appliedDiscount = appliedDiscount?.let { discount ->
                val kind = runCatching { DiscountKind.valueOf(discount.kind) }.getOrNull() ?: return@let null
                AppliedDiscount(
                    ruleId = discount.ruleId,
                    name = discount.name,
                    kind = kind,
                    value = discount.value,
                    saving = PriceMillesimal(discount.saving),
                    stationOverride = discount.stationOverride,
                )
            },
        )
    }
}

@Serializable
private data class RouteCacheFile(
    val version: Int,
    val identity: IdentityDto,
    val base: RouteDto,
    val candidates: List<StationDto>,
    val rows: List<CachedRowDto>,
    val tiers: List<TierCutsDto> = emptyList(),
)

@Serializable
private data class IdentityDto(
    val origin: PointDto,
    val destination: PointDto,
    val fuel: String,
    val countries: List<String>,
    val routeRadiusKm: Int,
    val routeMaxDetourMinutes: Int,
    val routingPreferences: RoutingPreferences = RoutingPreferences(),
    val openFilter: String,
    val priceRankingAllCountries: Boolean,
    val discountsEnabled: Boolean,
    val discountRules: List<DiscountRule> = emptyList(),
    val dataVersion: String,
    val appVersionCode: Int,
)

@Serializable
private data class RouteDto(
    val distanceMetres: Int,
    val timeSeconds: Int,
    val geometry: List<PointDto>,
)

@Serializable
private data class PointDto(
    val latitude: Double,
    val longitude: Double,
)

@Serializable
private data class StationDto(
    val country: String,
    val sourceId: String,
    val brand: String,
    val name: String? = null,
    val address: String,
    val city: String,
    val province: String? = null,
    val postalCode: String? = null,
    val regionId: String? = null,
    val latitude: Double,
    val longitude: Double,
    val is24h: Boolean = false,
    val openingHours: String? = null,
    val prices: List<StationPriceDto> = emptyList(),
)

@Serializable
private data class StationPriceDto(
    val fuel: String,
    val priceMillesimal: Int,
    val unit: String,
    val officialUpdatedAt: Long? = null,
    val appliedDiscount: AppliedDiscountDto? = null,
)

@Serializable
private data class AppliedDiscountDto(
    val ruleId: String,
    val name: String,
    val kind: String,
    val value: Int,
    val saving: Int,
    val stationOverride: Boolean = false,
)

@Serializable
private data class CachedRowDto(
    val stationKey: String,
    val state: String,
    val failure: String? = null,
    val detour: DetourDto? = null,
)

@Serializable
private data class DetourDto(
    val distanceMetres: Int,
    val timeSeconds: Int,
    val totalTimeSeconds: Int,
    val priceMillesimal: Int? = null,
    val geometry: List<PointDto> = emptyList(),
)

@Serializable
private data class TierCutsDto(
    val country: String,
    val fuel: String,
    val cuts: List<Int>,
)
