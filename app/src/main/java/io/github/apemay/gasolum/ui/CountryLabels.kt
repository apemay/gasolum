/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.Country

@Composable
fun countryLabel(country: Country): String = when (country) {
    Country.ES -> stringResource(R.string.country_spain)
    Country.FR -> stringResource(R.string.country_france)
    Country.PT -> stringResource(R.string.country_portugal)
    Country.IT -> stringResource(R.string.country_italy)
    Country.SI -> stringResource(R.string.country_slovenia)
    Country.HR -> stringResource(R.string.country_croatia)
}
