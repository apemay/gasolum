// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.time.Instant

class RefreshPricesUseCaseTest {

    private class RecordingStations : StationRepository {
        var replaceCalls = 0
        var upsertCalls = 0

        override suspend fun upsertAll(stations: List<Station>) {
            upsertCalls++
        }

        override suspend fun replaceCountry(country: Country, stations: List<Station>) {
            replaceCalls++
        }

        override suspend fun nearby(center: GeoPoint, radiusMetres: Int, fuel: FuelType?): List<Station> = emptyList()
        override suspend fun byIds(ids: List<StationId>): List<Station> = emptyList()
        override suspend fun deleteByCountry(country: Country) = Unit
        override suspend fun regionsFor(country: Country): List<String> = emptyList()
        override suspend fun regionsNear(center: GeoPoint, radiusMetres: Int, country: Country): List<String> = emptyList()
        override suspend fun allFor(countries: Set<Country>): List<Station> = emptyList()
        override suspend fun priceTiers(country: Country, fuel: FuelType): PriceTiers? = null
        override suspend fun priceTiers(countries: Set<Country>, fuel: FuelType): PriceTiers? = null
        override suspend fun referencePrice(
            station: Station,
            fuel: FuelType,
            source: PriceReferenceSource,
            minStations: Int,
        ): Int? = null

        override suspend fun deleteAll() = Unit
    }

    private class EmptySpainSource : PriceSource {
        override val country: Country = Country.ES

        override suspend fun fetch(request: PriceRequest): FetchOutcome = FetchOutcome.Fetched(
            stations = emptyList(),
            freshness = DataFreshness(Instant.parse("2026-12-17T16:00:00Z")),
        )
    }

    private class NoSnapshots : SnapshotStore {
        override suspend fun get(country: Country): SourceSnapshot? = null
        override suspend fun save(snapshot: SourceSnapshot) = Unit
        override suspend fun clear() = Unit
    }

    private class RecordingSnapshots(initial: SourceSnapshot? = null) : SnapshotStore {
        var snapshot: SourceSnapshot? = initial

        override suspend fun get(country: Country): SourceSnapshot? =
            snapshot?.takeIf { it.country == country }

        override suspend fun save(snapshot: SourceSnapshot) {
            this.snapshot = snapshot
        }

        override suspend fun clear() {
            snapshot = null
        }
    }

    private class ScriptedSource(
        private val result: FetchOutcome,
    ) : PriceSource {
        override val country: Country = Country.ES
        override suspend fun fetch(request: PriceRequest): FetchOutcome = result
    }

    private class RecordingHistory : PriceHistoryRecorder {
        var day: LocalDate? = null

        override suspend fun record(stations: List<Station>, day: LocalDate) {
            this.day = day
        }
    }

    private val testStation = Station(
        id = StationId(Country.ES, "1"),
        brand = "Test",
        name = null,
        address = "Street",
        city = "City",
        province = "Province",
        postalCode = null,
        location = GeoPoint(40.0, -3.0),
    )

    private fun fetched(
        origin: FetchOrigin = FetchOrigin.OFFICIAL,
        fetchedAt: Instant,
        verifiedAt: Instant,
    ) = FetchOutcome.Fetched(
        stations = listOf(testStation),
        freshness = DataFreshness(fetchedAt = fetchedAt, verifiedAt = verifiedAt),
        origin = origin,
    )

    private val previousSnapshot = SourceSnapshot(
        country = Country.ES,
        fetchedAt = Instant.parse("2026-12-17T10:00:00Z"),
        officialUpdatedAt = null,
        etag = "old-etag",
        lastModified = null,
        stationCount = 3,
        verifiedAt = Instant.parse("2026-12-17T09:00:00Z"),
        lastAttemptAt = Instant.parse("2026-12-17T10:00:00Z"),
        lastAttemptResult = SourceAttemptResult.UPDATED,
        origin = FetchOrigin.OFFICIAL,
    )

    @Test
    fun `an official refresh records its verification and successful attempt`() = runBlocking {
        val repository = RecordingStations()
        val snapshots = RecordingSnapshots(previousSnapshot)
        val fetchedAt = Instant.parse("2026-12-18T12:00:00Z")
        val verifiedAt = Instant.parse("2026-12-18T11:58:00Z")
        val useCase = RefreshPricesUseCase(
            sources = mapOf(
                Country.ES to ScriptedSource(fetched(fetchedAt = fetchedAt, verifiedAt = verifiedAt)),
            ),
            stations = repository,
            snapshots = snapshots,
            clock = { Instant.parse("2026-12-18T12:01:00Z") },
        )

        val report = useCase.refresh(Country.ES)

        assertTrue(report is RefreshReport.Updated)
        val saved = snapshots.snapshot
        assertNotNull(saved)
        assertEquals(verifiedAt, saved?.verifiedAt)
        assertEquals(SourceAttemptResult.UPDATED, saved?.lastAttemptResult)
        assertEquals(Instant.parse("2026-12-18T12:01:00Z"), saved?.lastAttemptAt)
        assertEquals(FetchOrigin.OFFICIAL, saved?.origin)
        assertEquals(1, repository.replaceCalls)
    }

    @Test
    fun `historical fallback keeps the snapshot verification date and is marked as fallback`() = runBlocking {
        val repository = RecordingStations()
        val snapshots = RecordingSnapshots(previousSnapshot)
        val history = RecordingHistory()
        val historyDate = Instant.parse("2026-12-16T12:00:00Z")
        val useCase = RefreshPricesUseCase(
            sources = mapOf(
                Country.ES to ScriptedSource(
                    fetched(
                        origin = FetchOrigin.OFFICIAL_HISTORY,
                        fetchedAt = Instant.parse("2026-12-18T12:00:00Z"),
                        verifiedAt = historyDate,
                    ),
                ),
            ),
            stations = repository,
            snapshots = snapshots,
            history = history,
            today = { LocalDate.of(2026, 12, 18) },
            clock = { Instant.parse("2026-12-18T12:01:00Z") },
        )

        val report = useCase.refresh(Country.ES)

        assertTrue(report is RefreshReport.Updated)
        val saved = snapshots.snapshot
        assertEquals(historyDate, saved?.verifiedAt)
        assertEquals(SourceAttemptResult.FALLBACK, saved?.lastAttemptResult)
        assertEquals(FetchOrigin.OFFICIAL_HISTORY, saved?.origin)
        assertEquals(LocalDate.of(2026, 12, 16), history.day)
    }

    @Test
    fun `a failed attempt preserves the last useful snapshot`() = runBlocking {
        val repository = RecordingStations()
        val snapshots = RecordingSnapshots(previousSnapshot)
        val attemptAt = Instant.parse("2026-12-18T12:01:00Z")
        val useCase = RefreshPricesUseCase(
            sources = mapOf(
                Country.ES to ScriptedSource(FetchOutcome.Failed("source unavailable")),
            ),
            stations = repository,
            snapshots = snapshots,
            clock = { attemptAt },
        )

        val report = useCase.refresh(Country.ES)

        assertTrue(report is RefreshReport.Failed)
        val saved = snapshots.snapshot
        assertEquals(previousSnapshot.fetchedAt, saved?.fetchedAt)
        assertEquals(previousSnapshot.verifiedAt, saved?.verifiedAt)
        assertEquals(previousSnapshot.stationCount, saved?.stationCount)
        assertEquals(SourceAttemptResult.FAILED, saved?.lastAttemptResult)
        assertEquals("source unavailable", saved?.lastAttemptMessage)
        assertEquals(attemptAt, saved?.lastAttemptAt)
        assertEquals(0, repository.replaceCalls)
    }

    @Test
    fun `a not-modified response refreshes verification without touching data`() = runBlocking {
        val repository = RecordingStations()
        val snapshots = RecordingSnapshots(previousSnapshot)
        val attemptAt = Instant.parse("2026-12-18T12:01:00Z")
        val useCase = RefreshPricesUseCase(
            sources = mapOf(Country.ES to ScriptedSource(FetchOutcome.NotModified)),
            stations = repository,
            snapshots = snapshots,
            clock = { attemptAt },
        )

        val report = useCase.refresh(Country.ES)

        assertTrue(report is RefreshReport.NotModified)
        val saved = snapshots.snapshot
        assertEquals(previousSnapshot.fetchedAt, saved?.fetchedAt)
        assertEquals(previousSnapshot.stationCount, saved?.stationCount)
        assertEquals(attemptAt, saved?.verifiedAt)
        assertEquals(SourceAttemptResult.NOT_MODIFIED, saved?.lastAttemptResult)
        assertEquals(0, repository.replaceCalls)
    }

    @Test
    fun `an empty fetched country is a failure and never replaces existing data`() = runBlocking {
        val repository = RecordingStations()
        val useCase = RefreshPricesUseCase(
            sources = mapOf(Country.ES to EmptySpainSource()),
            stations = repository,
            snapshots = NoSnapshots(),
        )

        val report = useCase.refresh(Country.ES)

        assertTrue(report is RefreshReport.Failed)
        assertEquals(0, repository.replaceCalls)
        assertEquals(0, repository.upsertCalls)
    }

    @Test
    fun `a failure without a previous snapshot records an empty attempt snapshot`() = runBlocking {
        val snapshots = RecordingSnapshots()
        val attemptAt = Instant.parse("2026-12-18T12:01:00Z")
        val useCase = RefreshPricesUseCase(
            sources = mapOf(Country.ES to ScriptedSource(FetchOutcome.Failed("no network"))),
            stations = RecordingStations(),
            snapshots = snapshots,
            clock = { attemptAt },
        )

        useCase.refresh(Country.ES)

        val saved = snapshots.snapshot
        assertEquals(0, saved?.stationCount)
        assertNull(saved?.verifiedAt)
        assertEquals(SourceAttemptResult.FAILED, saved?.lastAttemptResult)
        assertEquals("no network", saved?.lastAttemptMessage)
    }
}
