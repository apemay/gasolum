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

    private const val SPAIN_HISTORY_DEFAULT =
        "https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/" +
            "PreciosCarburantes/EstacionesTerrestresHist"

    const val FRANCE_DEFAULT = "https://donnees.roulez-eco.fr/opendata/instantane"

    const val PORTUGAL_DEFAULT =
        "https://precoscombustiveis.dgeg.gov.pt/api/PrecoComb/PesquisarPostos" +
            "?qtdPorPagina={pageSize}&pagina={page}"

    const val ITALY_PRICES_DEFAULT =
        "https://www.mimit.gov.it/images/exportCSV/prezzo_alle_8.csv"

    const val ITALY_STATIONS_DEFAULT =
        "https://www.mimit.gov.it/images/exportCSV/anagrafica_impianti_attivi.csv"

    const val SLOVENIA_DEFAULT = "https://goriva.si/api/v1/search/"

    const val CROATIA_DEFAULT = "https://mzoe-gor.hr/data.json"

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

    /**
     * The current Spanish API has returned an empty list from time to time while
     * the historical endpoint for the previous day still has the full dump.
     * Dates use the format expected by the endpoint (dd-MM-yyyy).
     */
    fun spainHistory(date: String, provinceId: String? = null): String {
        require(date.matches(Regex("\\d{2}-\\d{2}-\\d{4}"))) { "Invalid Spanish history date" }
        return if (provinceId == null) {
            "$SPAIN_HISTORY_DEFAULT/$date"
        } else {
            require(provinceId.all(Char::isDigit)) { "Province id must be numeric" }
            "$SPAIN_HISTORY_DEFAULT/FiltroProvincia/$date/$provinceId"
        }
    }

    /**
     * Product-filtered historical dump (about 85 KB per day and province).
     * The official product ids are the ones used by the Ministry's open-data
     * service; the history view uses them to avoid downloading every fuel of a
     * province just to draw one station's chart.
     */
    fun spainHistoryProduct(date: String, provinceId: String, productId: Int): String {
        require(date.matches(Regex("\\d{2}-\\d{2}-\\d{4}"))) { "Invalid Spanish history date" }
        require(provinceId.all(Char::isDigit)) { "Province id must be numeric" }
        require(productId > 0) { "Product id must be positive" }
        return "$SPAIN_HISTORY_DEFAULT/FiltroProvinciaProducto/$date/$provinceId/$productId"
    }

    fun france(override: String? = null): String = normalizeOverride(override) ?: FRANCE_DEFAULT

    fun italyPrices(override: String? = null): String =
        normalizeOverride(override) ?: ITALY_PRICES_DEFAULT

    fun italyStations(override: String? = null): String =
        normalizeOverride(override) ?: ITALY_STATIONS_DEFAULT

    fun slovenia(override: String? = null): String =
        normalizeOverride(override)
            ?: "$SLOVENIA_DEFAULT?position=46.15,14.99&radius=200000&franchise=&name=&o="

    fun croatia(override: String? = null): String =
        normalizeOverride(override) ?: CROATIA_DEFAULT

    fun portugal(page: Int, pageSize: Int, override: String? = null): String {
        require(page >= 1) { "Page starts at 1" }
        require(pageSize in 1..50_000) { "Page size out of range" }
        val template = normalizeOverride(override) ?: PORTUGAL_DEFAULT
        return template
            .replace("{page}", page.toString())
            .replace("{pageSize}", pageSize.toString())
    }
}
