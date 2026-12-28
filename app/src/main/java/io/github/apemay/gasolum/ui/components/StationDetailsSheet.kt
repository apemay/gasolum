/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelMoney
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.core.domain.OsmStationFacilities
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceReferenceSource
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.favoriteDisplayName
import io.github.apemay.gasolum.core.domain.officialName
import io.github.apemay.gasolum.core.domain.StationOpenState
import io.github.apemay.gasolum.core.domain.stationOpening
import io.github.apemay.gasolum.core.domain.routing.DetourFailure
import io.github.apemay.gasolum.core.domain.routing.DetourLoadState
import io.github.apemay.gasolum.core.domain.routing.DetourResult
import io.github.apemay.gasolum.data.osm.OsmFacilitiesRepository
import java.time.ZonedDateTime
import org.koin.core.context.GlobalContext
import java.util.Locale
import io.github.apemay.gasolum.ui.branding.BrandLogos
import io.github.apemay.gasolum.ui.formatDecimal
import io.github.apemay.gasolum.ui.formatDistance
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.formatMoneyCents
import io.github.apemay.gasolum.ui.fuelUnitSuffix
import io.github.apemay.gasolum.ui.fuelLabel

@Composable
fun StationDetailsSheet(
    station: Station,
    fuels: List<FuelType>,
    customName: String? = null,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRenameFavorite: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onNavigate: (() -> Unit)? = null,
    onShowOnMap: (() -> Unit)? = null,
    center: GeoPoint? = null,
    detour: DetourResult? = null,
    detourState: DetourLoadState? = null,
    detourFailure: DetourFailure? = null,
    verifiedAtMillis: Long? = null,
    activeVehicle: VehicleProfile? = null,
    onAddRefuel: (() -> Unit)? = null,
    onConfigureDiscount: (() -> Unit)? = null,
    osmDetailsEnabled: Boolean = false,
    showBrandLogos: Boolean = true,
    referenceSource: PriceReferenceSource = PriceReferenceSource.Country,
    showDetails: Boolean = true,
) {
    val now = remember { ZonedDateTime.now() }
    val opening = remember(station.openingHours, station.is24h, now.toLocalDate()) {
        stationOpening(station, now)
    }
    val primaryFuel = fuels.firstOrNull { station.priceOf(it) != null }
        ?: station.prices.firstOrNull()?.fuel
    val primaryPrice = primaryFuel?.let(station::priceOf)
    val selectedFuel = fuels.firstOrNull { station.priceOf(it) != null } ?: primaryFuel
    val brandLogo = if (showBrandLogos) BrandLogos.forBrand(station.brand) else null
    val topHeightReporter = LocalStationDetailsTopHeight.current
    val prices = station.prices.sortedBy { it.fuel.ordinal }
    val tripColor = if (detourFailure == DetourFailure.OVER_LIMIT) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val distanceText = when {
        detour != null -> stringResource(
            R.string.station_detour_summary,
            formatDistance(detour.detourDistanceMetres.toDouble()),
            detour.detourTimeSeconds / 60,
        )
        center != null -> stringResource(
            R.string.station_distance_from_you,
            formatDistance(GeoMath.distanceMetres(center, station.location)),
        )
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = StationDetailsBottomPadding,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { topHeightReporter?.invoke(it.height) },
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, bottom = 2.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant)
                    .align(Alignment.CenterHorizontally),
            )

            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        brandLogo?.let { logo ->
                            BrandLogoBadge(
                                logo = logo,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                        Text(
                            text = favoriteDisplayName(customName, station.officialName()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isFavorite) {
                            onRenameFavorite?.let { rename ->
                                IconButton(
                                    onClick = rename,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit),
                                        contentDescription = stringResource(R.string.profile_rename_edit),
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isFavorite) R.drawable.ic_favorite_filled
                                    else R.drawable.ic_favorite_border,
                                ),
                                contentDescription = stringResource(
                                    if (isFavorite) R.string.station_favorite_remove
                                    else R.string.station_favorite_add,
                                ),
                                modifier = Modifier.size(20.dp),
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        onShowOnMap?.let { showOnMap ->
                            IconButton(
                                onClick = showOnMap,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_map),
                                    contentDescription = stringResource(R.string.station_show_on_map),
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        onConfigureDiscount?.let { configureDiscount ->
                            IconButton(
                                onClick = configureDiscount,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = PercentIcon,
                                    contentDescription = stringResource(R.string.discounts_station_action),
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Text(
                        text = listOfNotNull(
                            station.address.takeIf { it.isNotBlank() },
                            station.city.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.widthIn(min = 96.dp, max = 128.dp),
                ) {
                    if (primaryPrice != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = priceText(primaryPrice.price.value, primaryPrice.unit),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            if (primaryPrice.appliedDiscount != null) {
                                Icon(
                                    imageVector = PercentIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp).padding(start = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = fuelLabel(primaryFuel),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        StationPriceAge(
                            verifiedAtMillis = verifiedAtMillis,
                            maxLines = 2,
                        )
                    }
                }
            }

            primaryPrice?.appliedDiscount?.let { discount ->
                val prefix = if (discount.stationOverride) {
                    stringResource(R.string.discounts_applied_station)
                } else {
                    stringResource(R.string.discounts_applied_brand, discount.name)
                }
                val discountText = formatAppliedDiscount(discount)
                val discountColor = MaterialTheme.colorScheme.secondary
                Text(
                    text = buildAnnotatedString {
                        append(prefix)
                        append(" (")
                        withStyle(SpanStyle(color = discountColor)) {
                            append(discountText)
                        }
                        append(")")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StationStatusChip(opening.state)
                    opening.schedule?.let { schedule ->
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = schedule,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                val showDetourState = detourState == DetourLoadState.CALCULATING ||
                    (detourState == DetourLoadState.FAILED && detour == null)
                if (showDetourState) {
                    if (detourState == DetourLoadState.CALCULATING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_directions_car),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = tripColor,
                        )
                    }
                    Text(
                        text = stringResource(
                            when (detourState) {
                                DetourLoadState.CALCULATING -> R.string.route_detour_calculating
                                DetourLoadState.FAILED -> when (detourFailure) {
                                    DetourFailure.UNREACHABLE -> R.string.route_detour_unreachable
                                    DetourFailure.OVER_LIMIT -> R.string.route_detour_over_limit
                                    null -> R.string.route_detour_failed
                                }
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tripColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                } else {
                    distanceText?.let { text ->
                        Icon(
                            painter = painterResource(R.drawable.ic_directions_car),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = tripColor,
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelSmall,
                            color = tripColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                }
            }

            if (onAddRefuel != null || onNavigate != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    onAddRefuel?.let { register ->
                        OutlinedButton(
                            onClick = register,
                            modifier = Modifier.weight(1f).height(34.dp),
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_local_gas_station),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.refuel_register),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                    onNavigate?.let { navigate ->
                        Button(
                            onClick = navigate,
                            modifier = Modifier.weight(1f).height(34.dp),
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_directions),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.station_directions),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }

        }

        if (showDetails) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            val comparisonFuel = activeVehicle?.fuel ?: selectedFuel
            if (comparisonFuel != null) {
                Spacer(modifier = Modifier.height(8.dp))
                ComparisonSection(
                    station = station,
                    vehicle = activeVehicle,
                    fuel = comparisonFuel,
                    referenceSource = referenceSource,
                )
                PriceHistorySection(
                    station = station,
                    fuel = comparisonFuel,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (prices.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.station_fuels_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                prices.chunked(2).forEachIndexed { index, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { price ->
                            val selected = price.fuel == selectedFuel
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = fuelLabel(price.fuel),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = priceText(price.price.value, price.unit),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                        if (price.appliedDiscount != null) {
                                            Icon(
                                                imageVector = PercentIcon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(14.dp).padding(start = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                    if (index != prices.chunked(2).lastIndex) Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if (osmDetailsEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                OsmFacilitiesSection(station)
            }
        }
    }
}

private sealed interface OsmFacilitiesState {
    data object Loading : OsmFacilitiesState
    data class Loaded(val facilities: OsmStationFacilities) : OsmFacilitiesState
    data object Failed : OsmFacilitiesState
}

@Composable
private fun OsmFacilitiesSection(station: Station) {
    val repository: OsmFacilitiesRepository = remember { GlobalContext.get().get() }
    val state by produceState<OsmFacilitiesState>(
        initialValue = OsmFacilitiesState.Loading,
        station.id,
    ) {
        value = runCatching { repository.facilitiesFor(station) }.fold(
            onSuccess = { result ->
                if (result == null) OsmFacilitiesState.Failed
                else OsmFacilitiesState.Loaded(result)
            },
            onFailure = { OsmFacilitiesState.Failed },
        )
    }
    val toiletsLabel = stringResource(R.string.osm_facility_toilets)
    val shopLabel = stringResource(R.string.osm_facility_shop)
    val carWashLabel = stringResource(R.string.osm_facility_car_wash)
    val airLabel = stringResource(R.string.osm_facility_air)
    val waterLabel = stringResource(R.string.osm_facility_water)
    val motorhomeLabel = stringResource(R.string.osm_facility_motorhome)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.osm_facilities_title),
                style = MaterialTheme.typography.titleSmall,
            )
            if (state == OsmFacilitiesState.Loading) {
                Spacer(modifier = Modifier.width(6.dp))
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
            }
        }
        when (val current = state) {
            OsmFacilitiesState.Loading -> Text(
                text = stringResource(R.string.osm_facilities_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OsmFacilitiesState.Failed -> Text(
                text = stringResource(R.string.osm_facilities_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is OsmFacilitiesState.Loaded -> {
                val f = current.facilities
                val labels = buildList {
                    if (f.toilets) add(toiletsLabel)
                    if (f.shop) add(shopLabel)
                    if (f.carWash) add(carWashLabel)
                    if (f.compressedAir) add(airLabel)
                    if (f.drinkingWater) add(waterLabel)
                    if (f.motorhome) add(motorhomeLabel)
                }
                if (labels.isEmpty()) {
                    Text(
                        text = stringResource(R.string.osm_facilities_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    labels.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { label -> OsmFacilityChip(label) }
                        }
                    }
                }
            }
        }
        Text(
            text = stringResource(R.string.osm_facilities_attribution),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OsmFacilityChip(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ComparisonSection(
    station: Station,
    vehicle: VehicleProfile?,
    fuel: FuelType,
    referenceSource: PriceReferenceSource,
) {
    // Callers pass the station projected with the user's discounts, so this is
    // the final price. The repository median uses stored official prices.
    val price = station.priceOf(fuel) ?: return
    val stationRepository: StationRepository = remember { GlobalContext.get().get() }
    val reference by produceState<Int?>(
        initialValue = vehicle?.referencePriceMillesimal,
        station.id,
        fuel,
        vehicle?.id,
        vehicle?.referencePriceMillesimal,
        referenceSource,
    ) {
        value = vehicle?.referencePriceMillesimal ?: runCatching {
            stationRepository.referencePrice(station, fuel, referenceSource)
        }.getOrNull()
    }
    val referencePrice = reference ?: return
    val quantityAmount = vehicle?.usualFillAmount
        ?: vehicle?.tankAmount
        ?: VehicleProfile.DEFAULT_USUAL_FILL
    val quantityMilli = (quantityAmount * 1000).toLong().takeIf { it > 0 } ?: return
    val estimate = FuelMoney.savings(
        priceMillesimal = price.price.value,
        referenceMillesimal = referencePrice,
        quantityMilli = quantityMilli,
    ) ?: return
    val difference = price.price.value - referencePrice
    val referenceLine = if (vehicle?.referencePriceMillesimal != null) {
        stringResource(
            R.string.savings_vs_reference,
            signedPrice(difference),
            fuelUnitSuffix(price.unit),
            priceText(referencePrice, price.unit),
        )
    } else {
        val medianScope = when (referenceSource) {
            is PriceReferenceSource.Radius -> stringResource(
                R.string.savings_median_within,
                referenceSource.radiusMetres / 1000,
            )
            is PriceReferenceSource.Route -> stringResource(R.string.savings_median_route)
            PriceReferenceSource.Country -> stringResource(R.string.savings_median_country)
        }
        stringResource(
            R.string.savings_vs_median,
            signedPrice(difference),
            fuelUnitSuffix(price.unit),
            medianScope,
            priceText(referencePrice, price.unit),
        )
    }
    val context = vehicle?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(
            R.string.savings_standard_tank,
            formatDecimal(quantityAmount, 0),
        )
    val savingText = when {
        estimate.grossCents > 0 -> stringResource(
            R.string.savings_positive,
            formatMoneyCents(estimate.grossCents),
            context,
        )
        estimate.grossCents < 0 -> stringResource(
            R.string.savings_negative,
            formatMoneyCents(kotlin.math.abs(estimate.grossCents)),
            context,
        )
        else -> stringResource(
            R.string.savings_zero,
            formatMoneyCents(0),
            context,
        )
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = referenceLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = savingText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    estimate.grossCents > 0 -> MaterialTheme.colorScheme.primary
                    estimate.grossCents < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

private fun signedPrice(difference: Int): String {
    val sign = when {
        difference > 0 -> "+"
        difference < 0 -> "−"
        else -> ""
    }
    return "$sign${formatFuelPrice(kotlin.math.abs(difference))}"
}

private fun priceText(millesimal: Int, unit: PriceUnit): String {
    return "${formatFuelPrice(millesimal)} €/${fuelUnitSuffix(unit)}"
}
