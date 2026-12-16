/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

/**
 * Countries supported by the app. Each one has its own official price source,
 * time zone and price format.
 */
enum class Country(val isoCode: String, val timeZoneId: String) {
    ES("ES", "Europe/Madrid"),
    FR("FR", "Europe/Paris"),
    PT("PT", "Europe/Lisbon"),
    IT("IT", "Europe/Rome"),
    SI("SI", "Europe/Ljubljana"),
    HR("HR", "Europe/Zagreb"),
}
