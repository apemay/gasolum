/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

/**
 * Default URLs for each source and resolution of the URLs the user can override
 * in Advanced settings.
 *
 * Rules:
 * - an empty or blank override means "use the default URL";
 * - the override must be `https://` (`http` is not accepted so the app's
 *   security is not weakened);
 * - the available placeholders are `{provinceId}` (Spain), `{page}` and
 *   `{pageSize}` (Portugal). If the override does not include them, it is used
 *   as is, which is what is needed when the user points to a full dump.
 */
object PriceEndpoints {

    const val SPAIN_DEFAULT =
        "https://energia.serviciosmin.gob.es/ServiciosRESTCarburantes/" +
            "PreciosCarburantes/EstacionesTerrestres/FiltroProvincia/{provinceId}"

    const val FRANCE_DEFAULT = "https://donnees.roulez-eco.fr/opendata/instantane"

    const val PORTUGAL_DEFAULT =
        "https://precoscombustiveis.dgeg.gov.pt/api/PrecoComb/PesquisarPostos" +
            "?qtdPorPagina={pageSize}&pagina={page}"

    /** Normalizes what the user types: trims and turns empty into `null`. */
    fun normalizeOverride(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        require(trimmed.startsWith("https://", ignoreCase = true)) {
            "La URL debe empezar por https://"
        }
        return trimmed
    }

    fun spain(provinceId: String, override: String? = null): String {
        require(provinceId.all(Char::isDigit)) { "Province id must be numeric" }
        val template = normalizeOverride(override) ?: SPAIN_DEFAULT
        return if (template.contains("{provinceId}")) {
            template.replace("{provinceId}", provinceId)
        } else {
            template
        }
    }

    fun france(override: String? = null): String = normalizeOverride(override) ?: FRANCE_DEFAULT

    fun portugal(page: Int, pageSize: Int, override: String? = null): String {
        require(page >= 1) { "Page starts at 1" }
        require(pageSize in 1..50_000) { "Page size out of range" }
        val template = normalizeOverride(override) ?: PORTUGAL_DEFAULT
        return template
            .replace("{page}", page.toString())
            .replace("{pageSize}", pageSize.toString())
    }
}
