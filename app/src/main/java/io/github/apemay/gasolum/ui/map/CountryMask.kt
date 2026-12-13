/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.map

import android.content.Context
import io.github.apemay.gasolum.core.domain.Country
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection

/**
 * Shades the supported countries that are **not** selected and outlines the
 * active ones. Uses a small simplified Natural Earth 1:50m extract bundled as
 * `assets/countries.geojson`.
 */
object CountryMask {

    private const val MASK_SOURCE = "country-mask-source"
    private const val ACTIVE_SOURCE = "country-active-source"
    private const val MASK_LAYER = "country-mask-layer"
    private const val ACTIVE_LAYER = "country-active-layer"

    private var cache: FeatureCollection? = null

    fun update(context: Context, style: org.maplibre.android.maps.Style, selected: Set<Country>, primary: Int) {
        if (selected.isEmpty()) return
        val all = cache ?: runCatching {
            val text = context.assets.open("countries.geojson").bufferedReader().use { it.readText() }
            FeatureCollection.fromJson(text)
        }.getOrNull()?.also { cache = it } ?: return

        val activeCodes = selected.map { it.isoCode }.toSet()
        val unselected = all.features().orEmpty().filter { it.getStringProperty("iso") !in activeCodes }
        val active = all.features().orEmpty().filter { it.getStringProperty("iso") in activeCodes }
        val unselectedCollection = FeatureCollection.fromFeatures(unselected)
        val activeCollection = FeatureCollection.fromFeatures(active)

        val maskSource = style.getSourceAs<GeoJsonSource>(MASK_SOURCE)
        if (maskSource != null) {
            maskSource.setGeoJson(unselectedCollection)
        } else {
            style.addSource(GeoJsonSource(MASK_SOURCE, unselectedCollection))
            style.addLayer(
                FillLayer(MASK_LAYER, MASK_SOURCE).withProperties(
                    PropertyFactory.fillColor(0xFF4F5F55.toInt()),
                    PropertyFactory.fillOpacity(0.38f),
                ),
            )
        }

        val activeSource = style.getSourceAs<GeoJsonSource>(ACTIVE_SOURCE)
        if (activeSource != null) {
            activeSource.setGeoJson(activeCollection)
        } else {
            style.addSource(GeoJsonSource(ACTIVE_SOURCE, activeCollection))
            style.addLayer(
                LineLayer(ACTIVE_LAYER, ACTIVE_SOURCE).withProperties(
                    PropertyFactory.lineColor(primary),
                    PropertyFactory.lineWidth(1.4f),
                    PropertyFactory.lineOpacity(0.55f),
                ),
            )
        }
    }
}
