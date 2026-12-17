/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.network

import io.github.apemay.gasolum.BuildConfig

/**
 * Single identifying User-Agent for every request made by Gasolum itself.
 * Kept independent of the HTTP engine and of the app's UI language.
 */
object AppUserAgent {
    const val PROJECT_URL = "https://github.com/apemay/gasolum"
    val value: String = "Gasolum/${BuildConfig.VERSION_NAME} (+$PROJECT_URL)"
}
