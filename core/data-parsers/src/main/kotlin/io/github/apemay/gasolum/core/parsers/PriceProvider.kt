/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country

/**
 * Official price source. Endpoints and licences are verified and documented in
 * `docs/fuentes-de-datos.md`; if any of them changes, each parser's contract test
 * must fail before the app does.
 */
enum class PriceProvider(
    val country: Country,
    val displayName: String,
    val endpoint: String,
    val license: String,
    val supportsConditionalGet: Boolean,
    val publishesPerStationTimestamp: Boolean,
) {
    MITECO(
        country = Country.ES,
        displayName = "MITECO (Spain)",
        endpoint = PriceEndpoints.SPAIN_DEFAULT,
        license = "CC BY 4.0",
        supportsConditionalGet = false,
        publishesPerStationTimestamp = false,
    ),
    ROULEZ_ECO(
        country = Country.FR,
        displayName = "Prix des carburants (Roulez-Éco)",
        endpoint = PriceEndpoints.FRANCE_DEFAULT,
        license = "Licence Ouverte 2.0",
        supportsConditionalGet = true,
        publishesPerStationTimestamp = true,
    ),
    DGEG(
        country = Country.PT,
        displayName = "DGEG (Portugal)",
        endpoint = PriceEndpoints.PORTUGAL_DEFAULT,
        license = "No explicit licence (unofficial)",
        supportsConditionalGet = false,
        publishesPerStationTimestamp = true,
    ),
    MIMIT(
        country = Country.IT,
        displayName = "MIMIT (Italy)",
        endpoint = PriceEndpoints.ITALY_PRICES_DEFAULT,
        license = "IODL 2.0",
        supportsConditionalGet = false,
        publishesPerStationTimestamp = true,
    ),
    GORIVA_SI(
        country = Country.SI,
        displayName = "goriva.si (Slovenia)",
        endpoint = PriceEndpoints.SLOVENIA_DEFAULT,
        license = "No explicit licence (government-regulated)",
        supportsConditionalGet = false,
        publishesPerStationTimestamp = false,
    ),
    MZOE(
        country = Country.HR,
        displayName = "MZOE (Croatia)",
        endpoint = PriceEndpoints.CROATIA_DEFAULT,
        license = "No explicit licence",
        supportsConditionalGet = false,
        publishesPerStationTimestamp = false,
    ),
}
