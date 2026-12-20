/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.history

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.PriceHistoryRecorder
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.parsers.PriceEndpoints
import io.github.apemay.gasolum.core.parsers.SpainPriceHistoryParser
import io.github.apemay.gasolum.data.archive.PriceArchiveClient
import io.github.apemay.gasolum.data.local.HistoryFetchEntity
import io.github.apemay.gasolum.data.local.PriceHistoryDao
import io.github.apemay.gasolum.data.local.PriceHistoryEntity
import io.github.apemay.gasolum.data.local.stationKey
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class PriceHistoryPoint(
    val day: LocalDate,
    val price: PriceMillesimal,
)

/**
 * Price history cache. Spain exposes a product-filtered daily history endpoint;
 * other sources do not. The optional public price archive supplies rolling
 * per-fuel history for Spain, France and Italy when the local series is too
 * short, and local daily snapshots continue to build history for every country.
 */
class PriceHistoryRepository(
    private val dao: PriceHistoryDao,
    private val client: HttpClient,
    private val userAgent: String,
    private val settings: SettingsRepository,
    private val archive: PriceArchiveClient,
) : PriceHistoryRecorder {
    suspend fun load(station: Station, fuel: FuelType, days: Int = DEFAULT_DAYS): List<PriceHistoryPoint> =
        withContext(Dispatchers.IO) {
            val today = LocalDate.now()
            val fromDay = today.minusDays(days.toLong()).toEpochDay()
            if (station.id.country == Country.ES) {
                try {
                    ensureSpainHistory(station, fuel, days)
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // A failed history download leaves the cached points usable.
                }
            }
            val beforeArchive = dao.points(station.stationKey(), fuel.id, fromDay)
                .count { it.day < today.toEpochDay() }
            if (beforeArchive < days) {
                try {
                    ensureArchiveHistory(station, fuel, days, today)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // The optional archive is a fallback; local history remains.
                }
            }
            val previous = dao.points(station.stationKey(), fuel.id, fromDay)
                .filter { it.day < today.toEpochDay() }
                .map { PriceHistoryPoint(LocalDate.ofEpochDay(it.day), PriceMillesimal(it.priceMillesimal)) }
            val current = runCatching {
                station.priceOf(fuel)?.let { PriceHistoryPoint(today, it.price) }
            }.getOrNull()
            previous + listOfNotNull(current)
        }

    suspend fun clear() = withContext(Dispatchers.IO) {
        dao.clearPoints()
        dao.clearFetches()
    }

    override suspend fun record(stations: List<Station>, day: java.time.LocalDate) = withContext(Dispatchers.IO) {
        val selected = settings.current().fuels.toSet()
        if (selected.isEmpty()) return@withContext
        val rows = stations.flatMap { station ->
            station.prices
                .filter { it.fuel in selected }
                .map { price ->
                    PriceHistoryEntity(
                        stationKey = station.stationKey(),
                        fuel = price.fuel.id,
                        day = day.toEpochDay(),
                        priceMillesimal = price.price.value,
                    )
                }
        }
        if (rows.isNotEmpty()) dao.insertPoints(rows)
    }

    private suspend fun ensureArchiveHistory(
        station: Station,
        fuel: FuelType,
        days: Int,
        today: LocalDate,
    ) {
        val history = archive.history(station.id.country, fuel) ?: return
        val values = history.stations[station.id.sourceId] ?: return
        val firstDay = today.minusDays(days.toLong())
        val rows = values.mapNotNull { (date, millesimal) ->
            val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return@mapNotNull null
            if (day < firstDay || day >= today) return@mapNotNull null
            PriceHistoryEntity(
                stationKey = station.stationKey(),
                fuel = fuel.id,
                day = day.toEpochDay(),
                priceMillesimal = millesimal,
            )
        }
        if (rows.isNotEmpty()) dao.insertPoints(rows)
    }

    private suspend fun ensureSpainHistory(station: Station, fuel: FuelType, days: Int) {
        val province = station.regionId?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val productId = SPAIN_PRODUCT_IDS[fuel] ?: return
        val today = LocalDate.now()
        val fromDay = today.minusDays(days.toLong()).toEpochDay()
        val have = dao.fetchedDays(province, fuel.id, fromDay).toSet()
        val missing = (1..days)
            .map { today.minusDays(it.toLong()) }
            .filter { it.toEpochDay() !in have }
        if (missing.isEmpty()) return
        val gate = Semaphore(PARALLEL_REQUESTS)
        coroutineScope {
            missing.map { day ->
                async {
                    gate.withPermit {
                        val date = day.format(DAY_FORMAT)
                        val url = PriceEndpoints.spainHistoryProduct(date, province, productId)
                        val response = try {
                            client.get(url) {
                                header(HttpHeaders.Accept, "application/json")
                                header(HttpHeaders.UserAgent, userAgent)
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            return@withPermit 0
                        }
                        if (!response.status.isSuccess()) return@withPermit 0
                        val prices = try {
                            SpainPriceHistoryParser.parse(response.bodyAsText())
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            return@withPermit 0
                        }.takeIf { it.isNotEmpty() } ?: return@withPermit 0
                        val fetchedAt = System.currentTimeMillis()
                        dao.insertPoints(
                            prices.map { (id, price) ->
                                PriceHistoryEntity(
                                    stationKey = "${Country.ES.isoCode}:$id",
                                    fuel = fuel.id,
                                    day = day.toEpochDay(),
                                    priceMillesimal = price.value,
                                )
                            },
                        )
                        dao.insertFetch(HistoryFetchEntity(province, fuel.id, day.toEpochDay(), fetchedAt))
                        1
                    }
                }
            }.awaitAll()
        }
    }

    companion object {
        const val DEFAULT_DAYS = 30
        private const val PARALLEL_REQUESTS = 4
        val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

        /**
         * `IDProducto` values of the Ministry's product catalogue. This is a
         * technical mapping used only to request the official history endpoint;
         * it is not a hand-maintained description of fuels.
         */
        val SPAIN_PRODUCT_IDS: Map<FuelType, Int> = mapOf(
            FuelType.GASOLINE_95_E5 to 1,
            FuelType.GASOLINE_95_E10 to 23,
            FuelType.GASOLINE_95_PREMIUM to 20,
            FuelType.GASOLINE_98 to 3,
            FuelType.GASOLINE_98_E10 to 21,
            FuelType.DIESEL_A to 4,
            FuelType.DIESEL_PREMIUM to 5,
            FuelType.DIESEL_B to 6,
            FuelType.BIODIESEL to 8,
            FuelType.GASOLINE_95_E85 to 25,
            FuelType.BIOETHANOL to 16,
            FuelType.LPG to 17,
            FuelType.CNG to 18,
            FuelType.LNG to 19,
            FuelType.HYDROGEN to 22,
            FuelType.GASOLINE_95_E25 to 24,
            FuelType.ADBLUE to 26,
            FuelType.DIESEL_RENEWABLE to 27,
        )
    }
}
