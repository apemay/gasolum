// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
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
            radiusMetres: Int,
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
}
