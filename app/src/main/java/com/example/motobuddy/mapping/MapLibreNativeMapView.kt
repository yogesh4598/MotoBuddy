package com.example.motobuddy.mapping

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.motobuddy.R
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

object MapLibreConstants {
    const val OPENFREEMAP_LIBERTY_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    val CHENNAI_LAT_LNG = LatLng(13.0827, 80.2707)
    const val DEFAULT_ZOOM = 11.5
    const val NAVIGATION_ZOOM = 17.0
}

@Composable
fun MapLibreNativeMapView(
    modifier: Modifier = Modifier,
    styleUrl: String = MapLibreConstants.OPENFREEMAP_LIBERTY_STYLE_URL,
    centerLatLng: LatLng = MapLibreConstants.CHENNAI_LAT_LNG,
    zoomLevel: Double = MapLibreConstants.DEFAULT_ZOOM,
    userLat: Double? = null,
    userLon: Double? = null,
    userBearing: Float? = null,
    recenterTrigger: Int = 0,
    zoomInTrigger: Int = 0,
    zoomOutTrigger: Int = 0,
    routePoints: List<RoutePoint> = emptyList(),
    poiList: List<PlaceSearchResult> = emptyList(),
    focusedPoiLat: Double? = null,
    focusedPoiLon: Double? = null,
    curveWarningLat: Double? = null,
    curveWarningLon: Double? = null,
    isCurveOverspeed: Boolean = false,
    originName: String = "Start",
    destName: String = "Destination",
    routeColorHex: String = "#00D4FF",
    routeCasingColorHex: String? = null,
    useStartFinishPins: Boolean = false,
    useTextureMode: Boolean = false,
    bottomCameraPaddingPx: Int = 72,
    onMapReady: ((MapLibreMap) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isStyleLoaded by remember { mutableStateOf(false) }
    var mapLoadError by remember { mutableStateOf<String?>(null) }
    var activeMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var activeStyle by remember { mutableStateOf<Style?>(null) }
    var hasInitialZoomedToUser by remember { mutableStateOf(false) }

    val mapView = remember(context, useTextureMode) {
        if (useTextureMode) {
            val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
            MapView(context, options)
        } else {
            MapView(context)
        }
    }

    DisposableEffect(mapView, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        mapView.onCreate(Bundle())
        var mapStarted = false
        var mapResumed = false

        fun startMap() {
            if (!mapStarted) {
                mapView.onStart()
                mapStarted = true
            }
        }

        fun resumeMap() {
            startMap()
            if (!mapResumed) {
                mapView.onResume()
                mapResumed = true
            }
        }

        fun pauseMap() {
            if (mapResumed) {
                mapView.onPause()
                mapResumed = false
            }
        }

        fun stopMap() {
            pauseMap()
            if (mapStarted) {
                mapView.onStop()
                mapStarted = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> startMap()
                Lifecycle.Event.ON_RESUME -> resumeMap()
                Lifecycle.Event.ON_PAUSE -> pauseMap()
                Lifecycle.Event.ON_STOP -> stopMap()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)

        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startMap()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resumeMap()

        mapView.getMapAsync { mapLibreMap ->
            activeMap = mapLibreMap
            mapLibreMap.cameraPosition = CameraPosition.Builder()
                .target(centerLatLng)
                .zoom(zoomLevel)
                .build()
            mapLibreMap.uiSettings.setAllGesturesEnabled(true)
            mapLibreMap.uiSettings.isAttributionEnabled = true
            mapLibreMap.uiSettings.isLogoEnabled = true
            mapLoadError = null

            mapLibreMap.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                activeStyle = style
                isStyleLoaded = true
                mapLoadError = null
                onMapReady?.invoke(mapLibreMap)
            }
        }

        onDispose {
            lifecycle.removeObserver(observer)
            stopMap()
            mapView.onDestroy()
            activeMap = null
            activeStyle = null
            isStyleLoaded = false
        }
    }

    // Render / Update Aprilia Top-View Motorcycle Location Marker Layer with Proportional Cyan Halo
    LaunchedEffect(userLat, userLon, userBearing, isStyleLoaded, activeMap, activeStyle) {
        val style = activeStyle
        val riderSourceId = "motobuddy-rider-source"
        val riderLayerId = "motobuddy-rider-layer"
        val haloLayerId = "motobuddy-halo-layer"
        if (style == null || !isStyleLoaded) return@LaunchedEffect

        if (userLat == null || userLon == null || !userLat.isFinite() || !userLon.isFinite()) {
            if (style.getLayer(riderLayerId) != null) style.removeLayer(riderLayerId)
            if (style.getLayer(haloLayerId) != null) style.removeLayer(haloLayerId)
            if (style.getSource(riderSourceId) != null) style.removeSource(riderSourceId)
            return@LaunchedEffect
        }

        val iconImageName = "ic_aprilia_marker"

        if (style.getImage(iconImageName) == null) {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_aprilia_marker)
                ?: ContextCompat.getDrawable(context, R.drawable.ic_rider_motorcycle)

            if (drawable != null) {
                val origW = drawable.intrinsicWidth.coerceAtLeast(1)
                val origH = drawable.intrinsicHeight.coerceAtLeast(1)

                val fullBitmap = Bitmap.createBitmap(origW, origH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(fullBitmap)
                drawable.setBounds(0, 0, origW, origH)
                drawable.draw(canvas)

                // Scale high-resolution top-down Aprilia cutout to constant ~54dp screen-space height
                val density = context.resources.displayMetrics.density
                val targetHeightPx = (54 * density).toInt().coerceAtLeast(36)
                val aspectRatio = origW.toFloat() / origH.toFloat()
                val targetWidthPx = (targetHeightPx * aspectRatio).toInt().coerceAtLeast(24)

                val scaledBitmap = Bitmap.createScaledBitmap(fullBitmap, targetWidthPx, targetHeightPx, true)
                style.addImage(iconImageName, scaledBitmap)
            }
        }

        val point = Point.fromLngLat(userLon, userLat)
        val feature = Feature.fromGeometry(point)
        val bearingVal = if (userBearing != null && userBearing >= 0f) userBearing else 0f
        feature.addNumberProperty("bearing", bearingVal)

        val existingSource = style.getSource(riderSourceId) as? GeoJsonSource
        if (existingSource == null) {
            style.addSource(GeoJsonSource(riderSourceId, feature))
        } else {
            existingSource.setGeoJson(feature)
        }

        // 1. Proportional Cyan Circular Halo Layer (Behind Motorcycle)
        if (style.getLayer(haloLayerId) == null) {
            val haloLayer = CircleLayer(haloLayerId, riderSourceId).apply {
                setProperties(
                    PropertyFactory.circleColor(Color.parseColor("#00D4FF")),
                    PropertyFactory.circleRadius(12f),
                    PropertyFactory.circleOpacity(0.3f),
                    PropertyFactory.circleBlur(0.4f)
                )
            }
            style.addLayer(haloLayer)
        }

        // 2. Fixed Screen-Space Aprilia Top-View Motorcycle Marker Symbol Layer
        if (style.getLayer(riderLayerId) == null) {
            val riderLayer = SymbolLayer(riderLayerId, riderSourceId).apply {
                setProperties(
                    PropertyFactory.iconImage(iconImageName),
                    PropertyFactory.iconRotate(Expression.get("bearing")),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.iconSize(1.0f) // Fixed 54dp screen-space size across all zoom levels
                )
            }
            style.addLayer(riderLayer)
        }
    }

    // Handle Automatic First GPS Camera Zoom (~17.0 zoom to actual user coordinates)
    LaunchedEffect(userLat, userLon, isStyleLoaded, activeMap) {
        val map = activeMap
        if (map != null && isStyleLoaded && userLat != null && userLon != null && !hasInitialZoomedToUser) {
            if (routePoints.isEmpty()) {
                mapView.post {
                    runCatching {
                        val cam = CameraPosition.Builder()
                            .target(LatLng(userLat, userLon))
                            .zoom(MapLibreConstants.NAVIGATION_ZOOM)
                            .tilt(45.0)
                            .bearing((userBearing ?: 0f).toDouble())
                            .build()
                        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 1500)
                    }
                }
            }
            hasInitialZoomedToUser = true
        }
    }

    val latestRoutePoints by rememberUpdatedState(routePoints)

    // Handle Manual Recenter FAB Button Tap Trigger
    LaunchedEffect(recenterTrigger) {
        val map = activeMap
        if (map != null && recenterTrigger > 0) {
            if (useStartFinishPins && latestRoutePoints.isNotEmpty()) {
                val validPoints = filterValidRoutePoints(latestRoutePoints)
                fitCameraToRoutePoints(map, mapView, validPoints, bottomCameraPaddingPx) { err ->
                    mapLoadError = err
                }
            } else if (userLat != null && userLon != null) {
                mapView.post {
                    runCatching {
                        val cam = CameraPosition.Builder()
                            .target(LatLng(userLat, userLon))
                            .zoom(MapLibreConstants.NAVIGATION_ZOOM)
                            .tilt(45.0)
                            .bearing((userBearing ?: 0f).toDouble())
                            .build()
                        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 1200)
                    }
                }
            }
        }
    }

    // Handle Zoom In Trigger
    LaunchedEffect(zoomInTrigger) {
        val map = activeMap
        if (map != null && zoomInTrigger > 0) {
            mapView.post {
                runCatching {
                    map.animateCamera(CameraUpdateFactory.zoomIn(), 300)
                }
            }
        }
    }

    // Handle Zoom Out Trigger
    LaunchedEffect(zoomOutTrigger) {
        val map = activeMap
        if (map != null && zoomOutTrigger > 0) {
            mapView.post {
                runCatching {
                    map.animateCamera(CameraUpdateFactory.zoomOut(), 300)
                }
            }
        }
    }

    // Draw/replace GeoJSON Route Line Layer (+ optional Strava Start/Finish circle pins)
    LaunchedEffect(
        routePoints,
        routeColorHex,
        routeCasingColorHex,
        useStartFinishPins,
        isStyleLoaded,
        activeMap,
        activeStyle
    ) {
        val map = activeMap
        val style = activeStyle
        if (map == null || style == null || !isStyleLoaded) return@LaunchedEffect

        val sourceId = "motobuddy-osrm-route-source"
        val casingLayerId = "motobuddy-osrm-route-casing-layer"
        val layerId = "motobuddy-osrm-route-layer"
        val startSourceId = "motobuddy-route-start-source"
        val startLayerId = "motobuddy-route-start-layer"
        val finishSourceId = "motobuddy-route-finish-source"
        val finishLayerId = "motobuddy-route-finish-layer"
        val haloLayerId = "motobuddy-halo-layer"

        fun addOrderedLayer(layer: Layer) {
            if (style.getLayer(haloLayerId) != null) {
                style.addLayerBelow(layer, haloLayerId)
            } else {
                style.addLayer(layer)
            }
        }

        fun removeLineLayers() {
            if (style.getLayer(layerId) != null) style.removeLayer(layerId)
            if (style.getLayer(casingLayerId) != null) style.removeLayer(casingLayerId)
            if (style.getSource(sourceId) != null) style.removeSource(sourceId)
        }

        fun removePinLayers() {
            if (style.getLayer(finishLayerId) != null) style.removeLayer(finishLayerId)
            if (style.getSource(finishSourceId) != null) style.removeSource(finishSourceId)
            if (style.getLayer(startLayerId) != null) style.removeLayer(startLayerId)
            if (style.getSource(startSourceId) != null) style.removeSource(startSourceId)
        }

        val validPoints = filterValidRoutePoints(routePoints)
        if (validPoints.isEmpty()) {
            removeLineLayers()
            removePinLayers()
            return@LaunchedEffect
        }

        if (validPoints.size >= 2) {
            val geoJsonPoints = validPoints.map { Point.fromLngLat(it.longitude, it.latitude) }
            val lineString = LineString.fromLngLats(geoJsonPoints)
            val existingSource = style.getSource(sourceId) as? GeoJsonSource
            if (existingSource == null) {
                style.addSource(GeoJsonSource(sourceId, lineString))
            } else {
                existingSource.setGeoJson(lineString)
            }

            if (routeCasingColorHex != null) {
                if (style.getLayer(casingLayerId) == null) {
                    val casingLayer = LineLayer(casingLayerId, sourceId).apply {
                        setProperties(
                            PropertyFactory.lineColor(Color.parseColor(routeCasingColorHex)),
                            PropertyFactory.lineWidth(10f),
                            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                            PropertyFactory.lineOpacity(0.95f)
                        )
                    }
                    addOrderedLayer(casingLayer)
                }
            } else if (style.getLayer(casingLayerId) != null) {
                style.removeLayer(casingLayerId)
            }

            if (style.getLayer(layerId) == null) {
                val routeLayer = LineLayer(layerId, sourceId).apply {
                    setProperties(
                        PropertyFactory.lineColor(Color.parseColor(routeColorHex)),
                        PropertyFactory.lineWidth(if (useStartFinishPins) 6.5f else 6f),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                        PropertyFactory.lineOpacity(0.98f)
                    )
                }
                addOrderedLayer(routeLayer)
            }
        } else {
            removeLineLayers()
        }

        if (useStartFinishPins) {
            val startFeature = Feature.fromGeometry(Point.fromLngLat(validPoints.first().longitude, validPoints.first().latitude))
            val existingStartSrc = style.getSource(startSourceId) as? GeoJsonSource
            if (existingStartSrc == null) {
                style.addSource(GeoJsonSource(startSourceId, startFeature))
            } else {
                existingStartSrc.setGeoJson(startFeature)
            }
            if (style.getLayer(startLayerId) == null) {
                addOrderedLayer(
                    CircleLayer(startLayerId, startSourceId).apply {
                        setProperties(
                            PropertyFactory.circleRadius(7.5f),
                            PropertyFactory.circleColor(Color.parseColor("#00E676")),
                            PropertyFactory.circleStrokeWidth(2.5f),
                            PropertyFactory.circleStrokeColor(Color.WHITE)
                        )
                    }
                )
            }

            if (validPoints.size >= 2) {
                val endFeature = Feature.fromGeometry(Point.fromLngLat(validPoints.last().longitude, validPoints.last().latitude))
                val existingEndSrc = style.getSource(finishSourceId) as? GeoJsonSource
                if (existingEndSrc == null) {
                    style.addSource(GeoJsonSource(finishSourceId, endFeature))
                } else {
                    existingEndSrc.setGeoJson(endFeature)
                }
                if (style.getLayer(finishLayerId) == null) {
                    addOrderedLayer(
                        CircleLayer(finishLayerId, finishSourceId).apply {
                            setProperties(
                                PropertyFactory.circleRadius(8.5f),
                                PropertyFactory.circleColor(Color.parseColor(routeColorHex)),
                                PropertyFactory.circleStrokeWidth(3f),
                                PropertyFactory.circleStrokeColor(Color.WHITE)
                            )
                        }
                    )
                }
            } else {
                if (style.getLayer(finishLayerId) != null) style.removeLayer(finishLayerId)
                if (style.getSource(finishSourceId) != null) style.removeSource(finishSourceId)
            }
        } else {
            removePinLayers()
            val latLngPoints = validPoints.map { LatLng(it.latitude, it.longitude) }
            map.clear()
            if (latLngPoints.isNotEmpty()) {
                map.addMarker(MarkerOptions().position(latLngPoints.first()).title("Start: $originName"))
                if (latLngPoints.size >= 2) {
                    map.addMarker(MarkerOptions().position(latLngPoints.last()).title("Destination: $destName"))
                }
            }
        }

        fitCameraToRoutePoints(map, mapView, validPoints, bottomCameraPaddingPx) { err ->
            mapLoadError = err
        }
    }

    // Render nearby POI markers (petrol pumps, repair shops, etc.) and fit camera around user + POIs
    LaunchedEffect(poiList.size, userLat, userLon, isStyleLoaded, activeMap) {
        val map = activeMap ?: return@LaunchedEffect
        if (!isStyleLoaded || routePoints.isNotEmpty()) return@LaunchedEffect

        if (poiList.isEmpty()) {
            if (userLat != null && userLon != null) {
                mapView.post {
                    runCatching {
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(LatLng(userLat, userLon), 13.5),
                            800
                        )
                    }
                }
            }
            return@LaunchedEffect
        }

        map.clear()
        val boundsBuilder = LatLngBounds.Builder()
        var includedCount = 0

        if (userLat != null && userLon != null) {
            boundsBuilder.include(LatLng(userLat, userLon))
            includedCount++
        }

        var singlePoiPos: LatLng? = null
        poiList.take(15).forEach { poi ->
            val pLat = poi.latitude
            val pLon = poi.longitude
            if (pLat != null && pLon != null && pLat.isFinite() && pLon.isFinite()) {
                val pos = LatLng(pLat, pLon)
                if (singlePoiPos == null) singlePoiPos = pos
                val distLabel = poi.distanceKm?.let { String.format(java.util.Locale.US, "%.1f km", it) } ?: ""
                map.addMarker(
                    MarkerOptions()
                        .position(pos)
                        .title(poi.name)
                        .snippet(distLabel)
                )
                boundsBuilder.include(pos)
                includedCount++
            }
        }

        if (focusedPoiLat != null && focusedPoiLon != null && focusedPoiLat.isFinite() && focusedPoiLon.isFinite()) {
            mapView.post {
                runCatching {
                    map.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(focusedPoiLat, focusedPoiLon), 15.2),
                        700
                    )
                }
            }
        } else if (includedCount >= 2) {
            val bounds = boundsBuilder.build()
            mapView.post {
                runCatching {
                    map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 72), 900)
                }
            }
        } else if (userLat != null && userLon != null) {
            mapView.post {
                runCatching {
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(userLat, userLon), 13.5), 800)
                }
            }
        } else if (singlePoiPos != null) {
            mapView.post {
                runCatching {
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(singlePoiPos!!, 14.2), 800)
                }
            }
        }
    }

    // Focus camera when user taps a POI card in Nearby lists
    LaunchedEffect(focusedPoiLat, focusedPoiLon, isStyleLoaded, activeMap) {
        val map = activeMap ?: return@LaunchedEffect
        if (!isStyleLoaded || routePoints.isNotEmpty()) return@LaunchedEffect
        if (focusedPoiLat != null && focusedPoiLon != null && focusedPoiLat.isFinite() && focusedPoiLon.isFinite()) {
            mapView.post {
                runCatching {
                    map.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(focusedPoiLat, focusedPoiLon), 15.4),
                        650
                    )
                }
            }
        }
    }

    // Dedicated Curve-Ahead Apex Warning Pin (updates smoothly without camera jump)
    LaunchedEffect(curveWarningLat, curveWarningLon, isCurveOverspeed, isStyleLoaded, activeStyle) {
        val style = activeStyle ?: return@LaunchedEffect
        if (!isStyleLoaded) return@LaunchedEffect

        val sourceId = "motobuddy-curve-apex-source"
        val haloLayerId = "motobuddy-curve-apex-halo-layer"
        val dotLayerId = "motobuddy-curve-apex-dot-layer"

        val cLat = curveWarningLat
        val cLon = curveWarningLon
        if (cLat == null || cLon == null || !cLat.isFinite() || !cLon.isFinite()) {
            if (style.getLayer(dotLayerId) != null) style.removeLayer(dotLayerId)
            if (style.getLayer(haloLayerId) != null) style.removeLayer(haloLayerId)
            if (style.getSource(sourceId) != null) style.removeSource(sourceId)
            return@LaunchedEffect
        }

        val feature = Feature.fromGeometry(Point.fromLngLat(cLon, cLat))
        val existingSource = style.getSource(sourceId) as? GeoJsonSource
        if (existingSource == null) {
            style.addSource(GeoJsonSource(sourceId, feature))
        } else {
            existingSource.setGeoJson(feature)
        }

        val dotHex = if (isCurveOverspeed) "#FF453A" else "#FF8A00"
        if (style.getLayer(haloLayerId) == null) {
            style.addLayer(
                CircleLayer(haloLayerId, sourceId).apply {
                    setProperties(
                        PropertyFactory.circleRadius(14f),
                        PropertyFactory.circleColor(Color.parseColor(dotHex)),
                        PropertyFactory.circleOpacity(0.28f)
                    )
                }
            )
        } else {
            (style.getLayer(haloLayerId) as? CircleLayer)?.setProperties(
                PropertyFactory.circleColor(Color.parseColor(dotHex))
            )
        }

        if (style.getLayer(dotLayerId) == null) {
            style.addLayer(
                CircleLayer(dotLayerId, sourceId).apply {
                    setProperties(
                        PropertyFactory.circleRadius(7f),
                        PropertyFactory.circleColor(Color.parseColor(dotHex)),
                        PropertyFactory.circleStrokeWidth(2.5f),
                        PropertyFactory.circleStrokeColor(Color.WHITE)
                    )
                }
            )
        } else {
            (style.getLayer(dotLayerId) as? CircleLayer)?.setProperties(
                PropertyFactory.circleColor(Color.parseColor(dotHex))
            )
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        if (!isStyleLoaded && mapLoadError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color(0xFF0B0F14).copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = androidx.compose.ui.graphics.Color(0xFF00D4FF))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading OpenStreetMap…",
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        mapLoadError?.let { message ->
            Surface(
                color = androidx.compose.ui.graphics.Color(0xFF401D24),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)
            ) {
                Text(message, color = androidx.compose.ui.graphics.Color.White, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
            }
        }
    }
}

private fun filterValidRoutePoints(points: List<RoutePoint>): List<RoutePoint> {
    return points.filter {
        it.latitude.isFinite() && it.longitude.isFinite() &&
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
    }
}

private fun fitCameraToRoutePoints(
    map: MapLibreMap,
    mapView: MapView,
    validPoints: List<RoutePoint>,
    bottomPaddingPx: Int,
    onError: (String?) -> Unit
) {
    if (validPoints.isEmpty()) return

    val latLngPoints = validPoints.map { LatLng(it.latitude, it.longitude) }
    mapView.post {
        if (latLngPoints.size == 1) {
            runCatching {
                val cam = CameraPosition.Builder()
                    .target(latLngPoints.first())
                    .zoom(15.8)
                    .tilt(0.0)
                    .bearing(0.0)
                    .build()
                map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 700)
                onError(null)
            }
            return@post
        }

        val minLat = latLngPoints.minOf { it.latitude }
        val maxLat = latLngPoints.maxOf { it.latitude }
        val minLon = latLngPoints.minOf { it.longitude }
        val maxLon = latLngPoints.maxOf { it.longitude }
        val latSpan = maxLat - minLat
        val lonSpan = maxLon - minLon
        val center = LatLng((minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)

        if (latSpan < 0.00018 && lonSpan < 0.00018) {
            runCatching {
                val cam = CameraPosition.Builder()
                    .target(center)
                    .zoom(16.0)
                    .tilt(0.0)
                    .bearing(0.0)
                    .build()
                map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 700)
                onError(null)
            }
            return@post
        }

        val boundsBuilder = LatLngBounds.Builder()
        latLngPoints.forEach { boundsBuilder.include(it) }
        val bounds = boundsBuilder.build()
        runCatching {
            map.animateCamera(
                CameraUpdateFactory.newLatLngBounds(bounds, 88, 72, 88, bottomPaddingPx),
                850
            )
            onError(null)
        }.onFailure {
            runCatching {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(center, 14.0), 700)
                onError(null)
            }.onFailure { error ->
                onError("Route was drawn, but camera could not fit bounds: ${error.message}")
            }
        }
    }
}
