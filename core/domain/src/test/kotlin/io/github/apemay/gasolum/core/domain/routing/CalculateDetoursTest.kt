/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain.routing

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CalculateDetoursTest {

    private val madrid = GeoPoint(40.4168, -3.7038)
    private val guadalajara = GeoPoint(40.6294, -3.1618)

    private class FakeEngine : RoutingEngine {
        var calls = 0
        val requests = mutableListOf<RouteRequest>()
        override suspend fun route(request: RouteRequest): RoutingOutcome {
            calls++
            requests += request
            val points = listOfNotNull(request.origin, request.via, request.destination)
            val distance = points.zipWithNext().sumOf { (a, b) ->
                GeoMath.distanceMetres(a, b).toInt()
            }
            return RoutingOutcome.Success(
                RouteResult(
                    distanceMetres = distance,
                    timeSeconds = distance / 25,
                    geometry = points,
                ),
            )
        }

        override suspend fun hasMapData(point: GeoPoint): Boolean = true
    }

    private fun station(lat: Double, lon: Double, price: Int): Station = Station(
        id = StationId(Country.ES, "$lat-$lon"),
        brand = "TEST",
        name = null,
        address = "Calle",
        city = "Ciudad",
        province = "MADRID",
        postalCode = null,
        location = GeoPoint(lat, lon),
        prices = listOf(
            FuelPrice(FuelType.DIESEL_A, PriceMillesimal(price), PriceUnit.LITRE),
        ),
    )

    @Test
    fun `discards stations outside the corridor`() = runBlocking {
        val engine = FakeEngine()
        val useCase = CalculateDetoursUseCase(engine, parallelism = 2)
        val near = station(40.52, -3.43, 1500)
        val far = station(41.60, -4.60, 1400)

        val outcome = useCase.calculate(madrid, guadalajara, listOf(near, far), FuelType.DIESEL_A)

        assertTrue(outcome is DetourOutcome.Success)
        val results = (outcome as DetourOutcome.Success).results
        assertEquals(1, results.size)
        assertEquals(near.id, results.single().station.id)
    }

    @Test
    fun `computes the real detour and sorts by price`() = runBlocking {
        val useCase = CalculateDetoursUseCase(FakeEngine(), parallelism = 2)
        val onRoute = station(40.52, -3.43, 1500)
        val slightlyOff = station(40.60, -3.20, 1400)

        val outcome = useCase.calculate(
            madrid,
            guadalajara,
            listOf(onRoute, slightlyOff),
            FuelType.DIESEL_A,
            DetourConfig(maxRadiusMetres = 20_000, maxDetourMinutes = 30),
        ) as DetourOutcome.Success

        assertEquals(2, outcome.results.size)
        assertTrue(outcome.results.all { it.detourTimeSeconds >= 0 })
        assertEquals(1400, outcome.results[0].priceMillesimal)
        assertEquals(1500, outcome.results[1].priceMillesimal)
        assertTrue(
            outcome.results.all {
                it.routeGeometry.first() == madrid && it.routeGeometry.last() == guadalajara
            },
        )
    }

    @Test
    fun `routing preferences reach the base route and every detour`() = runBlocking {
        val preferences = RoutingPreferences(
            avoidTolls = true,
            avoidMotorways = true,
            avoidTrunk = true,
            avoidUnpaved = true,
            avoidFerries = true,
        )
        val engine = FakeEngine()
        val useCase = CalculateDetoursUseCase(engine, parallelism = 2)
        val station = station(40.52, -3.43, 1500)
        val config = DetourConfig(
            maxRadiusMetres = 20_000,
            maxDetourMinutes = 30,
            routingPreferences = preferences,
        )

        useCase.calculate(madrid, guadalajara, listOf(station), FuelType.DIESEL_A, config)

        assertTrue(engine.requests.size >= 2)
        assertTrue(engine.requests.all { it.preferences == preferences })
    }

    @Test
    fun `changing routing preferences invalidates the session cache`() = runBlocking {
        val engine = FakeEngine()
        val useCase = CalculateDetoursUseCase(engine, parallelism = 2)
        val station = station(40.52, -3.43, 1500)

        useCase.calculate(madrid, guadalajara, listOf(station), FuelType.DIESEL_A)
        val afterDefault = engine.calls
        useCase.calculate(
            madrid,
            guadalajara,
            listOf(station),
            FuelType.DIESEL_A,
            DetourConfig(routingPreferences = RoutingPreferences(avoidTolls = true)),
        )

        assertTrue(engine.calls > afterDefault)
    }

    @Test
    fun `the session cache avoids recalculation`() = runBlocking {
        val engine = FakeEngine()
        val useCase = CalculateDetoursUseCase(engine, parallelism = 2)
        val station = station(40.52, -3.43, 1500)

        useCase.calculate(madrid, guadalajara, listOf(station), FuelType.DIESEL_A)
        val afterFirst = engine.calls
        useCase.calculate(madrid, guadalajara, listOf(station), FuelType.DIESEL_A)

        assertEquals(afterFirst, engine.calls)
    }

    @Test
    fun `filters detours above the maximum minutes`() = runBlocking {
        val useCase = CalculateDetoursUseCase(FakeEngine(), parallelism = 2)
        val farAway = station(40.60, -3.60, 1500)

        val outcome = useCase.calculate(
            madrid,
            guadalajara,
            listOf(farAway),
            FuelType.DIESEL_A,
            DetourConfig(maxRadiusMetres = 50_000, maxDetourMinutes = 1),
        ) as DetourOutcome.Success

        assertTrue(outcome.results.isEmpty())
    }

    @Test
    fun `the distance to the polyline is small for a point on the route`() {
        val useCase = CalculateDetoursUseCase(FakeEngine(), parallelism = 2)
        val midpoint = GeoPoint(
            (madrid.latitude + guadalajara.latitude) / 2,
            (madrid.longitude + guadalajara.longitude) / 2,
        )
        val distance = useCase.distanceToPolyline(midpoint, listOf(madrid, guadalajara))
        assertTrue(distance < 100, "distancia=$distance")
    }
}
