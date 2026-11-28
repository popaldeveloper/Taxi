package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.LiveMapActivity
import com.example.R
import com.example.data.i18n.AppStrings
import com.example.data.i18n.ProvideAppLocale
import com.example.data.i18n.findActivity
import com.example.data.location.CorridorCoordinates
import com.example.data.location.LiveTripLocation
import com.example.data.model.AppLanguage
import com.example.data.model.RouteCode
import com.example.ui.theme.AppBackgroundWhite
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.AppMutedGrey
import com.example.ui.theme.AppOutline
import com.example.ui.theme.AppSurfaceLightGrey
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.TaxiYellow
import com.example.ui.theme.TaxiYellowContainer
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun hasConfiguredMapsApiKey(apiKey: String = BuildConfig.MAPS_API_KEY): Boolean =
    apiKey.isNotBlank() && apiKey != "MY_MAPS_API_KEY" && !apiKey.contains("PLACEHOLDER", ignoreCase = true)

internal fun vectorDrawableToBitmap(context: Context, @DrawableRes vectorResId: Int): Bitmap? {
    val vectorDrawable = ContextCompat.getDrawable(context, vectorResId) ?: return null
    val width = vectorDrawable.intrinsicWidth.takeIf { it > 0 } ?: 96
    val height = vectorDrawable.intrinsicHeight.takeIf { it > 0 } ?: 96
    vectorDrawable.setBounds(0, 0, width, height)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    vectorDrawable.draw(canvas)
    return bitmap
}

internal fun vectorToBitmapDescriptor(context: Context, @DrawableRes vectorResId: Int): BitmapDescriptor =
    runCatching {
        val bitmap = vectorDrawableToBitmap(context, vectorResId)
            ?: return@runCatching BitmapDescriptorFactory.defaultMarker()
        BitmapDescriptorFactory.fromBitmap(bitmap)
    }.getOrElse {
        BitmapDescriptorFactory.defaultMarker()
    }

internal fun openLiveLocationInExternalMaps(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String
) {
    val uri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    val targetContext: Context = context.findActivity() ?: context
    if (targetContext !is Activity) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { targetContext.startActivity(intent) }
}

@Composable
fun LiveCorridorMapCard(
    language: AppLanguage,
    routeCode: RouteCode,
    liveLocation: LiveTripLocation?,
    modifier: Modifier = Modifier,
    extraMarkers: List<LiveTripLocation> = emptyList(),
    sosPin: Pair<Double, Double>? = null,
    sosLabel: String = "SOS Alert",
    titleOverride: String? = null,
    testTagPrefix: String = "live_corridor_map"
) {
    ProvideAppLocale(language = language) {
        val context = LocalContext.current
        val mapsKeyConfigured = remember { hasConfiguredMapsApiKey() }
        val activePoint = remember(liveLocation, sosPin) {
            when {
                liveLocation != null && liveLocation.hasValidCoordinates() ->
                    LatLng(liveLocation.latitude, liveLocation.longitude)
                sosPin != null ->
                    LatLng(sosPin.first, sosPin.second)
                else -> null
            }
        }
        val routeLine = remember(routeCode) { CorridorCoordinates.polylineForRoute(routeCode) }
        val origin = remember(routeCode) { CorridorCoordinates.originForRoute(routeCode) }
        val destination = remember(routeCode) { CorridorCoordinates.destinationForRoute(routeCode) }

        val updatedTimeLabel = remember(liveLocation?.updatedAtMs) {
            val ts = liveLocation?.updatedAtMs ?: 0L
            if (ts > 0L) {
                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ts))
            } else {
                ""
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = AppSurfaceLightGrey,
            border = BorderStroke(1.dp, AppOutline),
            modifier = modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TaxiYellow,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = null,
                                    tint = AppCharcoal,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = titleOverride ?: stringResource(R.string.live_map_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = AppCharcoal
                            )
                            Text(
                                text = AppStrings.routeTitle(routeCode),
                                style = MaterialTheme.typography.labelSmall,
                                color = AppMutedGrey
                            )
                        }
                    }

                    val hasLive = liveLocation != null && liveLocation.hasValidCoordinates()
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (hasLive) StatusSuccessBg else TaxiYellowContainer,
                        border = BorderStroke(1.dp, if (hasLive) StatusSuccess else TaxiYellow)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (hasLive) Icons.Default.MyLocation else Icons.Default.Route,
                                contentDescription = null,
                                tint = if (hasLive) StatusSuccess else AppCharcoal,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (hasLive) {
                                    stringResource(R.string.live_map_badge_live)
                                } else {
                                    stringResource(R.string.live_map_badge_standby)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (hasLive) StatusSuccess else AppCharcoal
                            )
                        }
                    }
                }

                if (mapsKeyConfigured) {
                    GoogleMapEmbedBox(
                        routeLine = routeLine,
                        origin = origin.latLng to (if (language == AppLanguage.UR) origin.nameUr else origin.nameEn),
                        destination = destination.latLng to (if (language == AppLanguage.UR) destination.nameUr else destination.nameEn),
                        liveLocation = liveLocation,
                        extraMarkers = extraMarkers,
                        sosPin = sosPin,
                        sosLabel = sosLabel,
                        testTagPrefix = testTagPrefix,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(195.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AppBackgroundWhite,
                        border = BorderStroke(1.dp, AppOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_key_notice")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = AppCharcoal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.live_map_corridor_preview),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = AppCharcoal
                                )
                            }
                            Text(
                                text = stringResource(R.string.live_map_api_key_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppMutedGrey
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AppBackgroundWhite,
                    border = BorderStroke(1.dp, AppOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (activePoint != null) StatusSuccess else AppMutedGrey,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = when {
                                        liveLocation != null && liveLocation.hasValidCoordinates() -> {
                                            val speedPart = if (liveLocation.speedKmh > 0.5) {
                                                " • ${liveLocation.speedKmh.toInt()} km/h"
                                            } else {
                                                ""
                                            }
                                            val timePart = if (updatedTimeLabel.isNotBlank()) " • $updatedTimeLabel" else ""
                                            "${liveLocation.formattedCoords()}$speedPart$timePart"
                                        }
                                        sosPin != null ->
                                            String.format(Locale.US, "%.5f, %.5f", sosPin.first, sosPin.second)
                                        else -> stringResource(R.string.live_map_waiting_gps)
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = if (activePoint != null) JetBrainsMonoFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = AppCharcoal
                                )
                                if (liveLocation != null && liveLocation.hasValidCoordinates()) {
                                    val point = LatLng(liveLocation.latitude, liveLocation.longitude)
                                    val destName = if (language == AppLanguage.UR) destination.nameUr else destination.nameEn
                                    val distKm = remember(routeCode, point) {
                                        CorridorCoordinates.remainingDistanceKm(routeCode, point)
                                    }
                                    val onCorridor = remember(routeCode, point) {
                                        CorridorCoordinates.isOnCorridor(routeCode, point)
                                    }
                                    val distanceLabel = if (onCorridor) {
                                        stringResource(R.string.live_map_distance_on_corridor, distKm, destName)
                                    } else {
                                        stringResource(R.string.live_map_distance_off_corridor, distKm, destName)
                                    }
                                    val infoLine = listOf(
                                        liveLocation.driverName,
                                        liveLocation.vehicleSummary,
                                        distanceLabel
                                    ).filter { it.isNotBlank() }.joinToString(" • ")
                                    Text(
                                        text = infoLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppMutedGrey
                                    )
                                }
                            }
                        }

                        val launchLatLng = activePoint ?: origin.latLng
                        val launchLabel = if (activePoint != null) {
                            liveLocation?.driverName?.ifBlank { "Live Taxi" } ?: sosLabel
                        } else {
                            "Quetta - Karachi N-25"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    LiveMapActivity.launch(
                                        context = context,
                                        bookingId = liveLocation?.bookingId.orEmpty(),
                                        routeCode = routeCode,
                                        sosPin = sosPin,
                                        sosLabel = sosLabel
                                    )
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = AppCharcoal),
                                modifier = Modifier.testTag("${testTagPrefix}_open_fullscreen")
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.btn_live_map_fullscreen),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            TextButton(
                                onClick = {
                                    openLiveLocationInExternalMaps(
                                        context = context,
                                        latitude = launchLatLng.latitude,
                                        longitude = launchLatLng.longitude,
                                        label = launchLabel
                                    )
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = AppMutedGrey),
                                modifier = Modifier.testTag("${testTagPrefix}_open_external")
                            ) {
                                Text(
                                    text = stringResource(R.string.admin_sos_btn_open_map),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleMapEmbedBox(
    routeLine: List<LatLng>,
    origin: Pair<LatLng, String>,
    destination: Pair<LatLng, String>,
    liveLocation: LiveTripLocation?,
    extraMarkers: List<LiveTripLocation>,
    sosPin: Pair<Double, Double>?,
    sosLabel: String,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    val activeVehicleMarkers = remember { HashMap<String, Marker>() }
    var routePolyline by remember { mutableStateOf<Polyline?>(null) }
    var originMarker by remember { mutableStateOf<Marker?>(null) }
    var destinationMarker by remember { mutableStateOf<Marker?>(null) }
    var sosMarker by remember { mutableStateOf<Marker?>(null) }
    var isFirstCameraMove by remember { mutableStateOf(true) }
    var isFollowingCamera by remember { mutableStateOf(true) }
    var hasFollowTarget by remember { mutableStateOf(false) }

    val cameraFollowController = remember(googleMap) {
        googleMap?.let { map ->
            CameraFollowController(
                googleMap = map,
                defaultZoom = 14.5f,
                onFollowStateChanged = { following, hasTarget ->
                    isFollowingCamera = following
                    hasFollowTarget = hasTarget
                }
            ).also { controller ->
                map.setOnMarkerClickListener { clickedMarker ->
                    if (clickedMarker in activeVehicleMarkers.values) {
                        controller.followMarker(clickedMarker, enableFollow = true)
                    }
                    clickedMarker.showInfoWindow()
                    true
                }
            }
        }
    }

    val mapView = remember(context) {
        runCatching {
            MapsInitializer.initialize(context.applicationContext)
            MapView(context).apply {
                onCreate(Bundle())
            }
        }.getOrNull()
    }

    if (mapView == null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = AppBackgroundWhite,
            border = BorderStroke(1.dp, AppOutline),
            modifier = modifier
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(R.string.live_map_corridor_preview),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppMutedGrey
                )
            }
        }
        return
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> mapView.onStart()
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    Lifecycle.Event.ON_STOP -> mapView.onStop()
                    Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activeVehicleMarkers.values.forEach { marker ->
                MarkerAnimator.cancelAnimation(marker)
            }
            activeVehicleMarkers.clear()
            runCatching { mapView.onDestroy() }
        }
    }

    // Update static corridor route & endpoint markers without recreating vehicle markers
    LaunchedEffect(googleMap, routeLine, origin, destination, sosPin, sosLabel) {
        val map = googleMap ?: return@LaunchedEffect
        runCatching {
            routePolyline?.remove()
            routePolyline = map.addPolyline(
                PolylineOptions()
                    .addAll(routeLine)
                    .color(AppCharcoal.toArgb())
                    .width(8f)
            )
            originMarker?.remove()
            originMarker = map.addMarker(
                MarkerOptions()
                    .position(origin.first)
                    .title(origin.second)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            )
            destinationMarker?.remove()
            destinationMarker = map.addMarker(
                MarkerOptions()
                    .position(destination.first)
                    .title(destination.second)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
            )

            sosMarker?.remove()
            sosMarker = if (sosPin != null) {
                val sosPos = LatLng(sosPin.first, sosPin.second)
                map.addMarker(
                    MarkerOptions()
                        .position(sosPos)
                        .title(sosLabel)
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                )
            } else {
                null
            }
        }
    }

    // Smoothly create, animate (SphericalUtil position + shortest-angle bearing rotation), and remove vehicle markers
    LaunchedEffect(googleMap, cameraFollowController, liveLocation, extraMarkers, sosPin, routeLine) {
        val map = googleMap ?: return@LaunchedEffect
        runCatching {
            val combinedLocations = buildMap {
                extraMarkers.filter { it.hasValidCoordinates() }.forEach { loc ->
                    val id = loc.bookingId.ifBlank { loc.driverId.ifBlank { "active" } }
                    put(id, loc)
                }
                if (liveLocation != null && liveLocation.hasValidCoordinates()) {
                    val id = liveLocation.bookingId.ifBlank { liveLocation.driverId.ifBlank { "primary" } }
                    put(id, liveLocation)
                }
            }

            // Remove markers no longer active & cancel any in-flight animations
            val staleKeys = activeVehicleMarkers.keys.filter { it !in combinedLocations.keys }
            staleKeys.forEach { key ->
                activeVehicleMarkers.remove(key)?.let { marker ->
                    cameraFollowController?.clearFollowedMarkerIfMatches(marker)
                    MarkerAnimator.cancelAnimation(marker)
                    marker.remove()
                }
            }

            // Smoothly animate existing markers or add new flat, bearing-rotated custom vector markers
            var firstAddedMarker: Marker? = null
            val customTaxiPin by lazy { vectorToBitmapDescriptor(context, R.drawable.ic_taxi_pin) }
            combinedLocations.forEach { (id, loc) ->
                val position = LatLng(loc.latitude, loc.longitude)
                val resolvedBearing = if (loc.bearing != 0f) {
                    loc.bearing
                } else {
                    CorridorCoordinates.headingTowardDestination(
                        routeCode = if (destination.first == CorridorCoordinates.KARACHI) {
                            RouteCode.QUETTA_TO_KARACHI
                        } else {
                            RouteCode.KARACHI_TO_QUETTA
                        },
                        point = position
                    )
                }
                val snippetText = buildString {
                    append("Status: ${loc.tripStatus.ifBlank { "active" }}")
                    if (loc.vehicleSummary.isNotBlank()) append(" • ${loc.vehicleSummary}")
                }
                val existingMarker = activeVehicleMarkers[id]
                if (existingMarker != null) {
                    existingMarker.snippet = snippetText
                    MarkerAnimator.animateMarker(
                        marker = existingMarker,
                        toPosition = position,
                        durationMs = 1500L,
                        toBearing = resolvedBearing,
                        onPositionStep = { interpolated ->
                            cameraFollowController?.onMarkerMoved(existingMarker, interpolated)
                        }
                    )
                } else {
                    val marker = map.addMarker(
                        MarkerOptions()
                            .position(position)
                            .title(loc.driverName.ifBlank { "Private Taxi" })
                            .snippet(snippetText)
                            .icon(customTaxiPin)
                            .anchor(0.5f, 0.5f)
                            .flat(true)
                            .rotation(resolvedBearing)
                    )
                    if (marker != null) {
                        activeVehicleMarkers[id] = marker
                        if (firstAddedMarker == null) {
                            firstAddedMarker = marker
                        }
                    }
                }
            }

            val followCandidate = firstAddedMarker
            if (followCandidate != null && cameraFollowController?.hasFollowedMarker() == false) {
                cameraFollowController.followMarker(
                    marker = followCandidate,
                    enableFollow = isFirstCameraMove
                )
                isFirstCameraMove = false
            } else if (isFirstCameraMove) {
                when {
                    sosPin != null -> {
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(LatLng(sosPin.first, sosPin.second), 14f)
                        )
                        isFirstCameraMove = false
                    }
                    routeLine.isNotEmpty() -> {
                        val boundsBuilder = LatLngBounds.Builder()
                        routeLine.forEach { boundsBuilder.include(it) }
                        map.moveCamera(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 64))
                        isFirstCameraMove = false
                    }
                }
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                mapView.apply {
                    runCatching {
                        getMapAsync { loadedMap ->
                            loadedMap.uiSettings.isZoomControlsEnabled = true
                            loadedMap.uiSettings.isCompassEnabled = true
                            googleMap = loadedMap
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!isFollowingCamera && hasFollowTarget) {
            Surface(
                onClick = { cameraFollowController?.recenter() },
                shape = RoundedCornerShape(20.dp),
                color = TaxiYellow,
                border = BorderStroke(1.dp, AppCharcoal),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .testTag("${testTagPrefix}_recenter_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = stringResource(R.string.live_map_recenter),
                        tint = AppCharcoal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.live_map_recenter),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = AppCharcoal
                    )
                }
            }
        }
    }
}
