/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import java.time.ZonedDateTime

enum class StationOpenState { OPEN, CLOSED, UNKNOWN }

data class StationOpening(val state: StationOpenState, val schedule: String?)

/**
 * Best-effort parser for the Spanish MITECO `Horario` string. France and
 * Portugal do not publish opening hours in their official feeds.
 */
fun stationOpening(station: Station, now: ZonedDateTime = ZonedDateTime.now()): StationOpening {
    if (station.is24h) return StationOpening(StationOpenState.OPEN, "24 h")
    val raw = station.openingHours?.trim().orEmpty()
    if (raw.isBlank()) return StationOpening(StationOpenState.UNKNOWN, null)
    if (Regex("24\\s*H", RegexOption.IGNORE_CASE).containsMatchIn(raw) && !raw.contains(":")) {
        return StationOpening(StationOpenState.OPEN, raw)
    }
    val segments = raw.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    var parsed = false
    var dayMatched = false
    var open = false
    for (segment in segments) {
        val parts = segment.split(':', limit = 2)
        if (parts.size != 2) continue
        val days = parseDays(parts[0]) ?: continue
        parsed = true
        if (now.dayOfWeek.value !in days) continue
        dayMatched = true
        val times = parts[1]
        if (Regex("24\\s*H", RegexOption.IGNORE_CASE).containsMatchIn(times)) {
            open = true
            break
        }
        val intervals = Regex(
            "(\\d{1,2})[:.](\\d{2})\\s*[-–]\\s*(\\d{1,2})[:.](\\d{2})",
        ).findAll(times)
        val minutes = now.hour * 60 + now.minute
        for (match in intervals) {
            val start = match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
            val end = match.groupValues[3].toInt() * 60 + match.groupValues[4].toInt()
            val inside = if (end <= start) minutes >= start || minutes < end else minutes in start..end
            if (inside) {
                open = true
                break
            }
        }
        if (open) break
    }
    val state = when {
        !parsed -> StationOpenState.UNKNOWN
        open -> StationOpenState.OPEN
        else -> StationOpenState.CLOSED
    }
    return StationOpening(state, raw)
}

private fun parseDays(raw: String): Set<Int>? {
    val clean = raw.uppercase().replace(".", "").replace(" ", "")
    val map = mapOf('L' to 1, 'M' to 2, 'X' to 3, 'J' to 4, 'V' to 5, 'S' to 6, 'D' to 7)
    val result = mutableSetOf<Int>()
    var found = false
    for (token in clean.split(',')) {
        if (token.isEmpty()) continue
        if (token.contains('-') || token.contains("–") || token.contains("A")) {
            val parts = token.split(Regex("[-–]|A")).filter { it.isNotEmpty() }
            if (parts.size == 2) {
                val start = map[parts[0].firstOrNull()] ?: continue
                val end = map[parts[1].firstOrNull()] ?: continue
                found = true
                if (start <= end) {
                    for (day in start..end) result += day
                } else {
                    for (day in start..7) result += day
                    for (day in 1..end) result += day
                }
            }
        } else {
            token.forEach { char ->
                map[char]?.let {
                    found = true
                    result += it
                }
            }
        }
    }
    return if (found) result else null
}
