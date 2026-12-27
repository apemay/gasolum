// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.ui.components.MapControl
import io.github.apemay.gasolum.ui.components.MapAttribution
import io.github.apemay.gasolum.ui.components.MapControls
import io.github.apemay.gasolum.ui.components.MapZoomControls
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.MapStyle
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.ui.branding.BrandLogos
import io.github.apemay.gasolum.ui.formatFuelPrice
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.cos
import kotlin.math.sin

/**
 * MapLibre map with clustered fuel stations. Tap a cluster to zoom in, tap a
 * station to select it.
 */
@Composable
fun StationMapView(
    stations: List<Station>,
    styleUrl: String,
    center: GeoPoint?,
    fuels: List<FuelType>,
    priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>>,
    countries: Set<Country>,
    radiusMetres: Int?,
    showPrices: Boolean = false,
    showBrandLogos: Boolean = true,
    onSelectStation: (Station) -> Unit,
    onMapTap: (GeoPoint) -> Unit,
    myLocation: GeoPoint?,
    onRequestLocation: () -> Unit,
    initialCenter: GeoPoint? = null,
    initialZoom: Double? = null,
    focus: GeoPoint? = null,
    focusZoom: Double = 15.0,
    onFocusConsumed: () -> Unit = {},
    favoritesOnly: Boolean = false,
    onToggleFavorites: (() -> Unit)? = null,
    onOpenLegend: (() -> Unit)? = null,
    priceFilterRange: PriceFilterRange? = null,
    priceFilterFraction: Float = 1f,
    onPriceFilterChange: (Float) -> Unit = {},
    onPriceFilterChangeFinished: () -> Unit = {},
    priceFilterUnit: String = "l",
    onCenterChanged: (GeoPoint) -> Unit = {},
    onCameraChanged: (GeoPoint, Double) -> Unit = { _, _ -> },
    onVisibleRegionChanged: (LatLngBounds?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var satellite by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    val onPrimary = MaterialTheme.colorScheme.onPrimary.toArgb()
    val mapIsDark = styleUrl == MapStyle.DARK ||
        (styleUrl != MapStyle.LIGHT && MaterialTheme.colorScheme.surface.luminance() < 0.5f)
    val radiusColor = if (mapIsDark) Color.White.toArgb() else Color.Black.toArgb()
    val radiusHaloColor = if (mapIsDark) Color.Black.toArgb() else Color.White.toArgb()
    val stationById = remember(stations) {
        stations.associateBy { "${it.id.country.isoCode}:${it.id.sourceId}" }
    }
    val currentById by rememberUpdatedState(stationById)
    val currentOnSelect by rememberUpdatedState(onSelectStation)
    val currentOnMapTap by rememberUpdatedState(onMapTap)
    val currentOnCenterChanged by rememberUpdatedState(onCenterChanged)
    val currentOnCameraChanged by rememberUpdatedState(onCameraChanged)
    val currentOnVisibleRegionChanged by rememberUpdatedState(onVisibleRegionChanged)
    val currentOnFocusConsumed by rememberUpdatedState(onFocusConsumed)
    var lastCenter by remember { mutableStateOf<GeoPoint?>(null) }
    var consumedFocus by remember { mutableStateOf<GeoPoint?>(null) }

    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(Unit) {
        mapView.onStart()
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapRef = map
            map.uiSettings.isCompassEnabled = true
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = false
            map.addOnCameraIdleListener {
                val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
                val point = GeoPoint(target.latitude, target.longitude)
                currentOnCenterChanged(point)
                currentOnCameraChanged(point, map.cameraPosition.zoom)
                runCatching { map.projection.visibleRegion.latLngBounds }
                    .getOrNull()
                    ?.let(currentOnVisibleRegionChanged)
            }
            map.addOnMapClickListener { latLng ->
                val point = map.projection.toScreenLocation(latLng)
                val feature = map.queryRenderedFeatures(point, CLUSTER_LAYER, STATION_LAYER).firstOrNull()
                when {
                    feature == null -> {
                        currentOnMapTap(GeoPoint(latLng.latitude, latLng.longitude))
                        true
                    }
                    feature.hasProperty(PROPERTY_CLUSTER_COUNT) -> {
                        val target = feature.geometry() as? Point
                        if (target != null) {
                            map.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(target.latitude(), target.longitude()),
                                    (map.cameraPosition.zoom + 2.0).coerceAtMost(MAX_ZOOM),
                                ),
                            )
                        }
                        true
                    }
                    else -> {
                        val id = runCatching { feature.getStringProperty(PROPERTY_STATION_ID) }.getOrNull()
                        val station = id?.let { currentById[it] }
                        if (station != null) {
                            currentOnSelect(station)
                            true
                        } else {
                            false
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(mapRef, styleUrl) {
        val map = mapRef ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style -> loadedStyle = style }
    }

    LaunchedEffect(
        loadedStyle, stations, fuels, priceTiersByCountry, countries, center, radiusMetres,
        satellite, primary, onPrimary, radiusColor, radiusHaloColor, showPrices, showBrandLogos,
        myLocation,
    ) {
        val style = loadedStyle ?: return@LaunchedEffect
        runCatching {
            updateStations(
                context, style, stations, fuels, priceTiersByCountry, countries,
                center, radiusMetres, satellite, primary, onPrimary, radiusColor, radiusHaloColor,
                showPrices, showBrandLogos, myLocation,
            )
        }
    }

    LaunchedEffect(mapRef, center, initialCenter, initialZoom, focus) {
        val map = mapRef ?: return@LaunchedEffect
        if (focus != null) {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(focus.latitude, focus.longitude),
                    focusZoom,
                ),
            )
            lastCenter = center
            consumedFocus = focus
            currentOnFocusConsumed()
            return@LaunchedEffect
        }
        if (consumedFocus != null) {
            consumedFocus = null
            return@LaunchedEffect
        }
        val centerChanged = center != lastCenter
        if (centerChanged && center == null) {
            // Removing the selected location must leave the camera where it is.
            lastCenter = null
            return@LaunchedEffect
        }
        val target = if (centerChanged && center != null) center else initialCenter ?: center
        val zoom = if (centerChanged && center != null) {
            11.0
        } else {
            initialZoom ?: if (center != null) 11.0 else 5.0
        }
        val point = target ?: overviewCenter(countries)
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(point.latitude, point.longitude),
                zoom,
            ),
        )
        lastCenter = center
    }

    BoxWithConstraints(modifier = modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        MapAttribution(satellite = satellite, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        Column(
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MapControl(
                iconRes = if (satellite) R.drawable.ic_satellite else R.drawable.ic_map,
                description = stringResource(
                    if (satellite) R.string.map_standard_view
                    else R.string.map_satellite,
                ),
            ) {
                satellite = !satellite
            }
            onToggleFavorites?.let { toggle ->
                MapControl(
                    iconRes = if (favoritesOnly) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border,
                    description = stringResource(R.string.station_favorites_filter),
                    active = favoritesOnly,
                ) {
                    toggle()
                }
            }
            onOpenLegend?.let { openLegend ->
                MapControl(
                    iconRes = R.drawable.ic_palette,
                    description = stringResource(R.string.legend_title),
                ) {
                    openLegend()
                }
            }
        }
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapZoomControls(
                onZoomIn = { mapRef?.animateCamera(CameraUpdateFactory.zoomIn()) },
                onZoomOut = { mapRef?.animateCamera(CameraUpdateFactory.zoomOut()) },
            )
            MapControl(R.drawable.ic_my_location, stringResource(R.string.route_use_location)) {
                val location = myLocation
                if (location != null) {
                    mapRef?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(location.latitude, location.longitude),
                            13.0,
                        ),
                    )
                } else {
                    onRequestLocation()
                }
            }
        }
        priceFilterRange?.takeIf { it.hasRange }?.let { range ->
            val compact = maxHeight < 560.dp
            PriceFilterSlider(
                range = range,
                fraction = priceFilterFraction,
                onFractionChange = onPriceFilterChange,
                onFractionChangeFinished = onPriceFilterChangeFinished,
                unit = priceFilterUnit,
                modifier = Modifier
                    .align(if (compact) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 8.dp),
                tooltipOnLeft = !compact,
            )
        }
    }
}

internal fun pinBitmap(
    context: Context,
    color: Int,
    striped: Boolean = false,
    discounted: Boolean = false,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (38 * density).toInt().coerceAtLeast(48)
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    val cx = size * 0.5f
    val cy = size * 0.40f
    val r = size * 0.30f
    canvas.drawCircle(cx, cy, r, fill)
    val tail = Path().apply {
        moveTo(cx, size * 0.98f)
        lineTo(cx - r * 0.72f, cy + r * 0.60f)
        lineTo(cx + r * 0.72f, cy + r * 0.60f)
        close()
    }
    canvas.drawPath(tail, fill)
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.WHITE }
    canvas.drawCircle(cx, cy, r * 0.72f, white)
    if (striped) {
        val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.argb(185, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = size * 0.045f
            strokeCap = Paint.Cap.ROUND
        }
        fun drawHatch(clip: Path) {
            canvas.withClip(clip) {
                var offset = -size.toFloat()
                while (offset < size * 2f) {
                    drawLine(cx - size, cy + offset, cx + size, cy + offset - size * 2f, hatch)
                    offset += size * 0.12f
                }
            }
        }
        drawHatch(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })
        drawHatch(tail)
    }
    val iconSize = (r * 1.15f).toInt()
    val icon = ContextCompat.getDrawable(context, R.drawable.ic_local_gas_station)?.mutate()
    if (icon != null) {
        DrawableCompat.setTint(icon, color)
        val leftIcon = (cx - iconSize / 2f).toInt()
        val topIcon = (cy - iconSize / 2f).toInt()
        icon.setBounds(leftIcon, topIcon, leftIcon + iconSize, topIcon + iconSize)
        icon.draw(canvas)
    }
    if (discounted) {
        val badgeRadius = size * 0.19f
        val badgeX = cx + r * 0.92f
        val badgeY = cy - r * 0.52f
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFF2C46D.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(badgeX, badgeY, badgeRadius, badgeFill)
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = size * 0.035f
        }
        canvas.drawCircle(badgeX, badgeY, badgeRadius, badgeBorder)
        val percent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFF143624.toInt()
            textSize = size * 0.25f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val metrics = percent.fontMetrics
        canvas.drawText(
            "%",
            badgeX,
            badgeY - (metrics.ascent + metrics.descent) / 2,
            percent,
        )
    }
    return bitmap
}

private fun updateStations(
    context: Context,
    style: Style,
    stations: List<Station>,
    fuels: List<FuelType>,
    priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>>,
    countries: Set<Country>,
    center: GeoPoint?,
    radiusMetres: Int?,
    satellite: Boolean,
    primary: Int,
    onPrimary: Int,
    radiusColor: Int,
    radiusHaloColor: Int,
    showPrices: Boolean,
    showBrandLogos: Boolean,
    myLocation: GeoPoint?,
) {
    ensurePinImages(context, style)
    ensurePricePinImages(context, style)
    ensureBrandLogoImages(context, style)
    ensureBrandPriceLogoImages(context, style)
    CountryMask.update(context, style, countries, primary)
    updateSatelliteView(style, satellite)
    updateRadius(style, center, radiusMetres, radiusColor, radiusHaloColor)
    updateCenterMarker(context, style, center)
    val features = stations.take(MAX_MARKERS).map { station ->
        val priceFuel = fuels.firstOrNull { station.priceOf(it) != null }
        val price = priceFuel?.let { station.priceOf(it)?.price?.value }
        val tiers = priceFuel?.let { priceTiersByCountry[station.id.country]?.get(it) }
        val tier = if (price == null || tiers == null) -1 else tiers.tierFor(price)
        val feature = Feature.fromGeometry(
            Point.fromLngLat(station.location.longitude, station.location.latitude),
        )
        feature.addStringProperty(
            PROPERTY_STATION_ID,
            "${station.id.country.isoCode}:${station.id.sourceId}",
        )
        feature.addNumberProperty(PROPERTY_TIER, tier)
        feature.addNumberProperty(PROPERTY_CLUSTER_TIER, if (tier >= 0) tier else 0)
        feature.addNumberProperty(PROPERTY_CLUSTER_PRICED, if (tier >= 0) 1 else 0)
        feature.addNumberProperty(
            PROPERTY_DISCOUNTED,
            if (priceFuel?.let { station.priceOf(it)?.appliedDiscount != null } == true) 1 else 0,
        )
        if (showBrandLogos) {
            BrandLogos.forBrand(station.brand)?.let { feature.addStringProperty(BRAND_LOGO_PROPERTY, it.slug) }
        }
        price?.let { addPriceText(feature, formatFuelPrice(it)) }
        feature
    }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(SOURCE_ID)
    if (existing != null) {
        existing.setGeoJson(collection)
        addBrandLogoLayer(style, SOURCE_ID, BRAND_LOGO_LAYER, excludeClusters = true)
        addPricePinLayers(style, showPrices)
        updateCurrentLocationMarker(context, style, myLocation)
        return
    }
    val options = GeoJsonOptions()
        .withCluster(true)
        .withClusterRadius(50)
        .withClusterMaxZoom(9)
        .withClusterProperty(
            PROPERTY_CLUSTER_TIER_SUM,
            Expression.literal("+"),
            Expression.get(PROPERTY_CLUSTER_TIER),
        )
        .withClusterProperty(
            PROPERTY_CLUSTER_PRICED_COUNT,
            Expression.literal("+"),
            Expression.get(PROPERTY_CLUSTER_PRICED),
        )
    style.addSource(GeoJsonSource(SOURCE_ID, collection, options))
    val averageTier = Expression.division(
        Expression.get(PROPERTY_CLUSTER_TIER_SUM),
        Expression.max(Expression.get(PROPERTY_CLUSTER_PRICED_COUNT), Expression.literal(1)),
    )
    val clusterColor = Expression.switchCase(
        Expression.lte(Expression.get(PROPERTY_CLUSTER_PRICED_COUNT), Expression.literal(0)),
        Expression.literal(CLUSTER_COLOR_NEUTRAL),
        Expression.lt(averageTier, Expression.literal(0.5)),
        Expression.literal(CLUSTER_COLOR_VERY_CHEAP),
        Expression.lt(averageTier, Expression.literal(1.5)),
        Expression.literal(CLUSTER_COLOR_CHEAP),
        Expression.lt(averageTier, Expression.literal(2.5)),
        Expression.literal(CLUSTER_COLOR_MID),
        Expression.lt(averageTier, Expression.literal(3.5)),
        Expression.literal(CLUSTER_COLOR_EXPENSIVE),
        Expression.literal(CLUSTER_COLOR_VERY_EXPENSIVE),
    )
    style.addLayer(
        CircleLayer(CLUSTER_LAYER, SOURCE_ID)
            .withFilter(Expression.has(PROPERTY_CLUSTER_COUNT))
            .withProperties(
                PropertyFactory.circleRadius(16f),
                PropertyFactory.circleColor(clusterColor),
                PropertyFactory.circleOpacity(0.9f),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
            ),
    )
    style.addLayer(
        SymbolLayer(CLUSTER_COUNT_LAYER, SOURCE_ID)
            .withFilter(Expression.has(PROPERTY_CLUSTER_COUNT))
            .withProperties(
                PropertyFactory.textField(Expression.get(PROPERTY_CLUSTER_COUNT)),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor(android.graphics.Color.WHITE),
                PropertyFactory.textHaloColor(0xCC000000.toInt()),
                PropertyFactory.textHaloWidth(1f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
    )
    val baseIconExpression = Expression.match(
        Expression.get(PROPERTY_TIER),
        Expression.literal(0), Expression.literal(PIN_VERY_CHEAP),
        Expression.literal(1), Expression.literal(PIN_CHEAP),
        Expression.literal(2), Expression.literal(PIN_MID),
        Expression.literal(3), Expression.literal(PIN_EXPENSIVE),
        Expression.literal(4), Expression.literal(PIN_VERY_EXPENSIVE),
        Expression.literal(PIN_NEUTRAL),
    )
    val discountedIconExpression = Expression.match(
        Expression.get(PROPERTY_TIER),
        Expression.literal(0), Expression.literal(PIN_VERY_CHEAP_DISCOUNT),
        Expression.literal(1), Expression.literal(PIN_CHEAP_DISCOUNT),
        Expression.literal(2), Expression.literal(PIN_MID_DISCOUNT),
        Expression.literal(3), Expression.literal(PIN_EXPENSIVE_DISCOUNT),
        Expression.literal(4), Expression.literal(PIN_VERY_EXPENSIVE_DISCOUNT),
        Expression.literal(PIN_NEUTRAL_DISCOUNT),
    )
    val iconExpression = Expression.match(
        Expression.get(PROPERTY_DISCOUNTED),
        Expression.literal(1), discountedIconExpression,
        baseIconExpression,
    )
    style.addLayer(
        SymbolLayer(STATION_LAYER, SOURCE_ID)
            .withFilter(Expression.not(Expression.has(PROPERTY_CLUSTER_COUNT)))
            .withProperties(
                PropertyFactory.iconImage(iconExpression),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(COMPACT_PIN_SCALE),
            ),
    )
    addBrandLogoLayer(style, SOURCE_ID, BRAND_LOGO_LAYER, excludeClusters = true)
    addPricePinLayers(style, showPrices)
    updateCurrentLocationMarker(context, style, myLocation)
}

private fun updateRadius(
    style: Style,
    center: GeoPoint?,
    radiusMetres: Int?,
    radiusColor: Int,
    radiusHaloColor: Int,
) {
    val collection = if (center != null && radiusMetres != null && radiusMetres > 0) {
        FeatureCollection.fromFeatures(listOf(Feature.fromGeometry(circlePolygon(center, radiusMetres))))
    } else {
        FeatureCollection.fromFeatures(emptyList())
    }
    val fillColor = withAlpha(radiusColor, 0x26)
    val haloColor = withAlpha(radiusHaloColor, 0x99)
    val lineColor = withAlpha(radiusColor, 0xE6)
    val dash = arrayOf(2.5f, 1.8f)
    val existing = style.getSourceAs<GeoJsonSource>(RADIUS_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        style.getLayer(RADIUS_FILL_LAYER)?.let { layer ->
            (layer as? FillLayer)?.setProperties(PropertyFactory.fillColor(fillColor))
        }
        val haloLayer = style.getLayer(RADIUS_HALO_LAYER) as? LineLayer
        if (haloLayer == null) {
            style.addLayerBelow(
                LineLayer(RADIUS_HALO_LAYER, RADIUS_SOURCE).withProperties(
                    PropertyFactory.lineColor(haloColor),
                    PropertyFactory.lineWidth(5f),
                    PropertyFactory.lineDasharray(dash),
                ),
                RADIUS_LINE_LAYER,
            )
        } else {
            haloLayer.setProperties(
                PropertyFactory.lineColor(haloColor),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineDasharray(dash),
            )
        }
        style.getLayer(RADIUS_LINE_LAYER)?.let { layer ->
            (layer as? LineLayer)?.setProperties(
                PropertyFactory.lineColor(lineColor),
                PropertyFactory.lineWidth(2.5f),
                PropertyFactory.lineDasharray(dash),
            )
        }
        return
    }
    style.addSource(GeoJsonSource(RADIUS_SOURCE, collection))
    style.addLayer(
        FillLayer(RADIUS_FILL_LAYER, RADIUS_SOURCE).withProperties(
            PropertyFactory.fillColor(fillColor),
        ),
    )
    style.addLayer(
        LineLayer(RADIUS_HALO_LAYER, RADIUS_SOURCE).withProperties(
            PropertyFactory.lineColor(haloColor),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineDasharray(dash),
        ),
    )
    style.addLayer(
        LineLayer(RADIUS_LINE_LAYER, RADIUS_SOURCE).withProperties(
            PropertyFactory.lineColor(lineColor),
            PropertyFactory.lineWidth(2.5f),
            PropertyFactory.lineDasharray(dash),
        ),
    )
}

private fun updateSatelliteView(style: Style, enabled: Boolean) {
    if (style.getSource(SATELLITE_SOURCE) == null) {
        val tiles = TileSet("satellite", SATELLITE_URL).apply {
            attribution = "Esri, Maxar, Earthstar Geographics"
            minZoom = 0f
            maxZoom = 19f
        }
        style.addSource(RasterSource(SATELLITE_SOURCE, tiles, 256))
        val layer = RasterLayer(SATELLITE_LAYER, SATELLITE_SOURCE)
        val below = style.getLayer(CLUSTER_LAYER)
        if (below != null) {
            style.addLayerBelow(layer, CLUSTER_LAYER)
        } else {
            style.addLayer(layer)
        }
    }
    style.getLayer(SATELLITE_LAYER)?.setProperties(
        PropertyFactory.visibility(if (enabled) Property.VISIBLE else Property.NONE),
    )
}

private fun updateCenterMarker(context: Context, style: Style, center: GeoPoint?) {
    if (style.getImage(CENTER_ICON) == null) {
        style.addImage(CENTER_ICON, markerBitmap(context, R.drawable.ic_origin))
    }
    val collection = if (center != null) {
        FeatureCollection.fromFeatures(
            listOf(Feature.fromGeometry(Point.fromLngLat(center.longitude, center.latitude))),
        )
    } else {
        FeatureCollection.fromFeatures(emptyList())
    }
    val existing = style.getSourceAs<GeoJsonSource>(CENTER_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(CENTER_SOURCE, collection))
    style.addLayer(
        SymbolLayer(CENTER_LAYER, CENTER_SOURCE).withProperties(
            PropertyFactory.iconImage(CENTER_ICON),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}

private fun circlePolygon(center: GeoPoint, radiusMetres: Int): Polygon {
    val points = (0..CIRCLE_SEGMENTS).map { index ->
        val angle = 2.0 * Math.PI * index / CIRCLE_SEGMENTS
        val dLat = radiusMetres * cos(angle) / METRES_PER_DEGREE
        val dLon = radiusMetres * sin(angle) /
            (METRES_PER_DEGREE * cos(Math.toRadians(center.latitude)).coerceAtLeast(0.1))
        Point.fromLngLat(center.longitude + dLon, center.latitude + dLat)
    }
    return Polygon.fromLngLats(listOf(points))
}

private fun addPricePinLayers(style: Style, showPrices: Boolean) {
    if (style.getLayer(STATION_PRICE_LAYER) == null) {
        style.addLayer(
            SymbolLayer(STATION_PRICE_LAYER, SOURCE_ID)
                .withFilter(Expression.not(Expression.has(PROPERTY_CLUSTER_COUNT)))
                .withProperties(
                    PropertyFactory.iconImage(
                        pricePinIconExpression(striped = false, useDiscount = true),
                    ),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.iconSize(PricePin.ICON_SCALE),
                ),
        )
    }
    addBrandPriceLogoLayer(style, SOURCE_ID, BRAND_LOGO_PRICE_LAYER, excludeClusters = true)
    updatePriceTextLayer(
        style, SOURCE_ID, PRICE_TEXT_LAYER,
        excludeClusters = true, visible = showPrices,
    )
    updateLayerVisibility(style, STATION_LAYER, !showPrices)
    updateLayerVisibility(style, BRAND_LOGO_LAYER, !showPrices)
    updateLayerVisibility(style, STATION_PRICE_LAYER, showPrices)
    updateLayerVisibility(style, BRAND_LOGO_PRICE_LAYER, showPrices)
}

private fun ensurePinImages(context: Context, style: Style) {
    if (style.getImage(PIN_CHEAP_DISCOUNT) != null) return
    style.addImage(PIN_VERY_CHEAP, pinBitmap(context, COLOR_VERY_CHEAP))
    style.addImage(PIN_CHEAP, pinBitmap(context, COLOR_CHEAP))
    style.addImage(PIN_MID, pinBitmap(context, COLOR_MID))
    style.addImage(PIN_EXPENSIVE, pinBitmap(context, COLOR_EXPENSIVE))
    style.addImage(PIN_VERY_EXPENSIVE, pinBitmap(context, COLOR_VERY_EXPENSIVE))
    style.addImage(PIN_NEUTRAL, pinBitmap(context, COLOR_NEUTRAL))
    style.addImage(PIN_VERY_CHEAP_DISCOUNT, pinBitmap(context, COLOR_VERY_CHEAP, discounted = true))
    style.addImage(PIN_CHEAP_DISCOUNT, pinBitmap(context, COLOR_CHEAP, discounted = true))
    style.addImage(PIN_MID_DISCOUNT, pinBitmap(context, COLOR_MID, discounted = true))
    style.addImage(PIN_EXPENSIVE_DISCOUNT, pinBitmap(context, COLOR_EXPENSIVE, discounted = true))
    style.addImage(PIN_VERY_EXPENSIVE_DISCOUNT, pinBitmap(context, COLOR_VERY_EXPENSIVE, discounted = true))
    style.addImage(PIN_NEUTRAL_DISCOUNT, pinBitmap(context, COLOR_NEUTRAL, discounted = true))
}

private fun overviewCenter(countries: Set<Country>): GeoPoint = when {
    countries.size == 1 && Country.FR in countries -> GeoPoint(46.6, 2.4)
    countries.size == 1 && Country.PT in countries -> GeoPoint(39.5, -8.0)
    countries.size == 1 && Country.IT in countries -> GeoPoint(42.8, 12.5)
    countries.size == 1 && Country.SI in countries -> GeoPoint(46.15, 14.99)
    countries.size == 1 && Country.HR in countries -> GeoPoint(45.1, 15.2)
    else -> SPAIN_CENTER
}

private const val SOURCE_ID = "stations"
private const val RADIUS_SOURCE = "search-radius"
private const val RADIUS_FILL_LAYER = "search-radius-fill"
private const val RADIUS_HALO_LAYER = "search-radius-halo"
private const val RADIUS_LINE_LAYER = "search-radius-line"
private const val CENTER_SOURCE = "search-center"
private const val CENTER_LAYER = "search-center-marker"
private const val CENTER_ICON = "search-center-icon"
private const val SATELLITE_SOURCE = "satellite"
private const val SATELLITE_LAYER = "satellite-layer"
private const val SATELLITE_URL =
    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
private const val CIRCLE_SEGMENTS = 72
private const val METRES_PER_DEGREE = 111_320.0
private const val CLUSTER_LAYER = "stations-clusters"
private const val CLUSTER_COUNT_LAYER = "stations-cluster-count"
private const val STATION_LAYER = "stations-points"
private const val BRAND_LOGO_LAYER = "stations-brand-logos"
private const val STATION_PRICE_LAYER = "stations-price-points"
private const val BRAND_LOGO_PRICE_LAYER = "stations-brand-logos-price"
private const val PRICE_TEXT_LAYER = "stations-price-text"
private const val PROPERTY_STATION_ID = "stationId"
private const val PROPERTY_TIER = "tier"
private const val PROPERTY_CLUSTER_TIER = "clusterTier"
private const val PROPERTY_CLUSTER_PRICED = "clusterPriced"
private const val PROPERTY_CLUSTER_TIER_SUM = "tierSum"
private const val PROPERTY_CLUSTER_PRICED_COUNT = "pricedCount"
private const val CLUSTER_COLOR_VERY_CHEAP = "#1B5E20"
private const val CLUSTER_COLOR_CHEAP = "#43A047"
private const val CLUSTER_COLOR_MID = "#F9A825"
private const val CLUSTER_COLOR_EXPENSIVE = "#EF6C00"
private const val CLUSTER_COLOR_VERY_EXPENSIVE = "#C62828"
private const val CLUSTER_COLOR_NEUTRAL = "#607D8B"
internal const val PIN_VERY_CHEAP = "pin-very-cheap"
internal const val PIN_CHEAP = "pin-cheap"
internal const val PIN_MID = "pin-mid"
internal const val PIN_EXPENSIVE = "pin-expensive"
internal const val PIN_VERY_EXPENSIVE = "pin-very-expensive"
internal const val PIN_NEUTRAL = "pin-neutral"
private const val PIN_VERY_CHEAP_DISCOUNT = "pin-very-cheap-discount"
private const val PIN_CHEAP_DISCOUNT = "pin-cheap-discount"
private const val PIN_MID_DISCOUNT = "pin-mid-discount"
private const val PIN_EXPENSIVE_DISCOUNT = "pin-expensive-discount"
private const val PIN_VERY_EXPENSIVE_DISCOUNT = "pin-very-expensive-discount"
private const val PIN_NEUTRAL_DISCOUNT = "pin-neutral-discount"
internal const val COLOR_VERY_CHEAP = 0xFF1B5E20.toInt()
internal const val COLOR_CHEAP = 0xFF43A047.toInt()
internal const val COLOR_MID = 0xFFF9A825.toInt()
internal const val COLOR_EXPENSIVE = 0xFFEF6C00.toInt()
internal const val COLOR_VERY_EXPENSIVE = 0xFFC62828.toInt()
internal const val COLOR_NEUTRAL = 0xFF607D8B.toInt()
private const val PROPERTY_DISCOUNTED = "discounted"
private const val PROPERTY_CLUSTER_COUNT = "point_count"
private const val MAX_MARKERS = 25_000
private const val MAX_ZOOM = 16.0
private val SPAIN_CENTER = GeoPoint(40.4168, -3.7038)
