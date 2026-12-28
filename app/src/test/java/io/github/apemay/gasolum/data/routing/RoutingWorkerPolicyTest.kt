/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutingWorkerPolicyTest {
    private val gib = 1024L * 1024L * 1024L

    @Test
    fun highEndHardwareUsesFourWorkers() {
        assertEquals(4, RoutingWorkerPolicy.workerCountForHardware(cores = 8, totalRamBytes = 12 * gib))
    }

    @Test
    fun mediumHardwareUsesThreeWorkers() {
        assertEquals(3, RoutingWorkerPolicy.workerCountForHardware(cores = 6, totalRamBytes = 6 * gib))
    }

    @Test
    fun lowEndOrUnknownMemoryUsesTwoWorkers() {
        assertEquals(2, RoutingWorkerPolicy.workerCountForHardware(cores = 8, totalRamBytes = 4 * gib))
        assertEquals(2, RoutingWorkerPolicy.workerCountForHardware(cores = 8, totalRamBytes = null))
        assertEquals(2, RoutingWorkerPolicy.workerCountForHardware(cores = 4, totalRamBytes = 8 * gib))
    }

    @Test
    fun workerCountNeverExceedsAvailableCores() {
        assertEquals(1, RoutingWorkerPolicy.workerCountForHardware(cores = 1, totalRamBytes = 8 * gib))
    }
}
