/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import android.content.Context
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.GeoPoint
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val CURRENT_LOCATION_SOURCE = "current-location"
private const val CURRENT_LOCATION_LAYER = "current-location-marker"
private const val CURRENT_LOCATION_ICON = "current-location-icon"

/**
 * Draws the user's own position with the app's "my location" crosshair, using
 * the same white-on-dark-halo marker style as the origin and destination.
 * A null location keeps the layer empty; the source and layer are only created
 * once so subsequent position updates are cheap.
 */
internal fun updateCurrentLocationMarker(
    context: Context,
    style: Style,
    location: GeoPoint?,
) {
    if (style.getImage(CURRENT_LOCATION_ICON) == null) {
        style.addImage(
            CURRENT_LOCATION_ICON,
            markerBitmap(context, R.drawable.ic_my_location, sizeDp = 30),
        )
    }
    val collection = if (location != null) {
        FeatureCollection.fromFeatures(
            listOf(
                Feature.fromGeometry(
                    Point.fromLngLat(location.longitude, location.latitude),
                ),
            ),
        )
    } else {
        FeatureCollection.fromFeatures(emptyList())
    }
    val existing = style.getSourceAs<GeoJsonSource>(CURRENT_LOCATION_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(CURRENT_LOCATION_SOURCE, collection))
    style.addLayer(
        SymbolLayer(CURRENT_LOCATION_LAYER, CURRENT_LOCATION_SOURCE).withProperties(
            PropertyFactory.iconImage(CURRENT_LOCATION_ICON),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}
