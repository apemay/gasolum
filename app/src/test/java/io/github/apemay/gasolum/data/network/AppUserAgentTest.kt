/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.network

import io.github.apemay.gasolum.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUserAgentTest {
    @Test
    fun `user agent contains the dynamic app version and project url`() {
        assertEquals(
            "Gasolum/${BuildConfig.VERSION_NAME} (+${AppUserAgent.PROJECT_URL})",
            AppUserAgent.value,
        )
    }
}
