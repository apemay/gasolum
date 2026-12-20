/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.search

import java.text.Normalizer
import java.util.Locale

/**
 * Query normalisation shared by the layered place search:
 * accents are optional and common street abbreviations are expanded.
 */
object SearchText {
    private val combiningMarks = Regex("\\p{M}+")
    private val abbreviations = mapOf(
        "cal" to "calle",
        "call" to "calle",
        "cale" to "calle",
        "cl" to "calle",
        "cll" to "calle",
        "c/" to "calle",
        "c" to "calle",
        "av" to "avenida",
        "avd" to "avenida",
        "avda" to "avenida",
        "pl" to "plaza",
        "ctra" to "carretera",
        "pso" to "paseo",
        "rda" to "ronda",
        "cam" to "camino",
        "urb" to "urbanización",
        "pol" to "polígono",
    )
    private val abbreviationRegex = Regex(
        "(?i)(?<![\\p{L}\\p{N}])(" +
            abbreviations.keys.joinToString("|") { Regex.escape(it) } +
            ")(?![\\p{L}\\p{N}])",
    )

    fun foldAccents(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "")

    fun expandAbbreviations(text: String): String =
        abbreviationRegex.replace(text) { match ->
            abbreviations[match.value.lowercase(Locale.ROOT)] ?: match.value
        }

    /**
     * Search queries to try in order. The original is preserved; fallbacks
     * cover accent-folded and abbreviated forms.
     */
    fun variants(query: String): List<String> {
        val original = query.trim()
        val folded = foldAccents(original)
        val expanded = expandAbbreviations(original)
        return listOf(original, folded, expanded, foldAccents(expanded)).distinct()
    }
}
