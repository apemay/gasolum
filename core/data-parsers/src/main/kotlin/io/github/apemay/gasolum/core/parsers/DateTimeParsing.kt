/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Instant

/**
 * The three sources publish local dates without a zone. They are interpreted in
 * the corresponding country's zone (Europe/Madrid, Paris, Lisbon).
 */
internal object DateTimeParsing {

    /** Spain: `12/12/2026 16:26:48`. */
    fun parseSpain(raw: String?, country: Country = Country.ES): Instant? {
        val parts = raw?.trim()?.split(' ', '/', ':') ?: return null
        if (parts.size < 5) return null
        val numbers = parts.mapNotNull { it.toIntOrNull() }
        if (numbers.size < 5) return null
        return toInstant(numbers[2], numbers[1], numbers[0], numbers[3], numbers[4], numbers.getOrElse(5) { 0 }, country)
    }

    /** France: `2026-12-12 08:30:00`. Portugal: `2026-12-12 09:05`. */
    fun parseIso(raw: String?, country: Country): Instant? {
        val parts = raw?.trim()?.split(' ', '-', ':') ?: return null
        val numbers = parts.mapNotNull { it.toIntOrNull() }
        if (numbers.size < 5) return null
        return toInstant(numbers[0], numbers[1], numbers[2], numbers[3], numbers[4], numbers.getOrElse(5) { 0 }, country)
    }

    private fun toInstant(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int,
        country: Country,
    ): Instant? = runCatching {
        LocalDateTime(year, month, day, hour, minute, second)
            .toInstant(TimeZone.of(country.timeZoneId))
    }.getOrNull()
}
