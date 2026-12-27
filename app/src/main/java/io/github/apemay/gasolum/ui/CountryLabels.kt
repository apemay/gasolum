/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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

@DrawableRes
fun countryFlagRes(country: Country): Int = when (country) {
    Country.ES -> R.drawable.ic_flag_es
    Country.FR -> R.drawable.ic_flag_fr
    Country.PT -> R.drawable.ic_flag_pt
    Country.IT -> R.drawable.ic_flag_it
    Country.SI -> R.drawable.ic_flag_si
    Country.HR -> R.drawable.ic_flag_hr
}

@Composable
fun CountryFlag(
    country: Country,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(countryFlagRes(country)),
        contentDescription = null,
        modifier = modifier.size(width = 24.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)),
    )
}
