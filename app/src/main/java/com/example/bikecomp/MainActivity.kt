package com.example.bikecomp

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Point
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.example.bikecomp.ui.theme.BikeCompTheme
import com.example.bikecomp.ui.theme.DuraAmber
import com.example.bikecomp.ui.theme.DuraBlack
import com.example.bikecomp.ui.theme.DuraBlue
import com.example.bikecomp.ui.theme.DuraCharcoal
import com.example.bikecomp.ui.theme.DuraGreen
import com.example.bikecomp.ui.theme.DuraOrange
import com.example.bikecomp.ui.theme.DuraText
import com.example.bikecomp.ui.theme.DuraTextMuted
import com.example.bikecomp.ui.theme.DuraTextSecondary
import com.example.bikecomp.ui.theme.DuraBorder
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.PI
import android.view.WindowManager

private data class WindConditions(
    val speedMps: Double,
    val directionDeg: Double
)

private val windDirections = arrayOf(
    "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
    "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
)

private val speedMeterColors = listOf(
    Color(0xFF182CFF), Color(0xFF244CFF), Color(0xFF287CFF),
    Color(0xFF24A9E8), Color(0xFF35B6C2), Color(0xFF535A60)
)
private val heartRateMeterColors = listOf(
    Color(0xFF183DFF), Color(0xFF167EDB), Color(0xFF15A89C),
    Color(0xFF34BB52), Color(0xFFE0C51B), Color(0xFFE87520), Color(0xFFE52E57)
)

internal fun windDirectionName(directionDeg: Double): String {
    val index = ((directionDeg.mod(360.0) + 11.25) / 22.5).toInt() % windDirections.size
    return windDirections[index]
}

class MainActivity : ComponentActivity() {
    private lateinit var locationClient: FusedLocationProviderClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        Configuration.getInstance().apply {
            userAgentValue = "SimpleBike/1.0 (com.example.simplebike)"
            load(this@MainActivity, getSharedPreferences("osmdroid", MODE_PRIVATE))
        }

        locationClient = LocationServices.getFusedLocationProviderClient(this)

        setContent {
            BikeCompTheme(darkTheme = true, dynamicColor = false) {
                SimpleBikeScreen(locationClient = locationClient)
            }
        }
    }
}

internal data class TelemetrySample(
    val elapsedSeconds: Long,
    val speedKmh: Float,
    val distanceKm: Float,
    val movingSeconds: Long,
    val watts: Int,
    val heartRateBpm: Int
)

private val cyclosmTileSource: OnlineTileSourceBase = object : XYTileSource(
    "CyclOSM",
    0,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/",
        "https://b.tile-cyclosm.openstreetmap.fr/cyclosm/",
        "https://c.tile-cyclosm.openstreetmap.fr/cyclosm/"
    ),
    "© CyclOSM contributors, © OpenStreetMap contributors"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val zoom = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl$zoom/$x/$y$mImageFilenameEnding"
    }
}

private class RiderLocationOverlay(
    private val pointProvider: () -> GeoPoint?
) : Overlay() {
    private val screenPoint = Point()
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#66FF5A36")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.FILL
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#FF5A36")
        style = Paint.Style.FILL
    }

    override fun draw(canvas: android.graphics.Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val pt = pointProvider() ?: return
        mapView.projection.toPixels(pt, screenPoint)
        val cx = screenPoint.x.toFloat()
        val cy = screenPoint.y.toFloat()
        canvas.drawCircle(cx, cy, 38f, ringPaint)
        canvas.drawCircle(cx, cy, 24f, borderPaint)
        canvas.drawCircle(cx, cy, 16f, corePaint)
    }
}

private fun createCircleDrawable(
    context: android.content.Context,
    sizePx: Int,
    fillColor: Int,
    strokeColor: Int,
    strokeWidthPx: Float
): BitmapDrawable {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val center = sizePx / 2f
    val radius = center - strokeWidthPx / 2f

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }

    canvas.drawCircle(center, center, radius, fillPaint)
    canvas.drawCircle(center, center, radius, strokePaint)

    return BitmapDrawable(context.resources, bmp).apply {
        setBounds(0, 0, sizePx, sizePx)
    }
}

private fun computeBoundingBox(points: List<TrackPoint>): BoundingBox? {
    if (points.isEmpty()) return null
    var minLat = Double.MAX_VALUE
    var maxLat = -Double.MAX_VALUE
    var minLon = Double.MAX_VALUE
    var maxLon = -Double.MAX_VALUE
    for (tp in points) {
        val lat = tp.point.latitude
        val lon = tp.point.longitude
        if (lat < minLat) minLat = lat
        if (lat > maxLat) maxLat = lat
        if (lon < minLon) minLon = lon
        if (lon > maxLon) maxLon = lon
    }
    return BoundingBox(maxLat, maxLon, minLat, minLon)
}

@SuppressLint("MissingPermission")
@Composable
fun SimpleBikeScreen(locationClient: FusedLocationProviderClient) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { 2 })

    var speedKmh by remember { mutableStateOf(0.0) }
    var distanceKm by remember { mutableStateOf(0.0) }
    var movingSeconds by remember { mutableLongStateOf(0L) }
    var rideStartTimeMs by remember { mutableStateOf<Long?>(null) }
    var lastFixTimeMs by remember { mutableStateOf<Long?>(null) }
    var estimatedWatts by remember { mutableStateOf(0) }
    var bearingDeg by remember { mutableFloatStateOf(0f) }
    var smoothedSpeedKmh by remember { mutableStateOf(0.0) }
    var previousSmoothedSpeedKmh by remember { mutableStateOf<Double?>(null) }
    var previousSpeedUpdateTimeMs by remember { mutableStateOf<Long?>(null) }
    var windConditions by remember { mutableStateOf<WindConditions?>(null) }
    var windStatus by remember { mutableStateOf("Waiting for GPS") }

    var heartRateBpm by remember { mutableStateOf(0) }
    var hrState by remember { mutableStateOf(HrConnectionState.DISCONNECTED) }
    var hrDeviceName by remember { mutableStateOf<String?>(null) }

    var telemetryHistory by remember { mutableStateOf<List<TelemetrySample>>(emptyList()) }

    val defaultCenter = remember { GeoPoint(51.892, 5.898) }
    var currentLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    var trackPoints by remember { mutableStateOf<List<TrackPoint>>(emptyList()) }
    var closestIndex by remember { mutableStateOf(0) }
    var hasPermission by remember { mutableStateOf(false) }

    val averageSpeedKmh = averageSpeedKmh(distanceKm, movingSeconds)
    val averageWatts = averageWatts(telemetryHistory)
    val completionPercent = routeCompletionPercent(trackPoints, closestIndex)

    var autoFollow by remember { mutableStateOf(true) }
    var courseUp by remember { mutableStateOf(true) }
    var isProgrammaticMove by remember { mutableStateOf(false) }

    val resetRide: () -> Unit = {
        speedKmh = 0.0
        distanceKm = 0.0
        movingSeconds = 0L
        estimatedWatts = 0
        smoothedSpeedKmh = 0.0
        previousSmoothedSpeedKmh = null
        previousSpeedUpdateTimeMs = null
        rideStartTimeMs = null
        lastFixTimeMs = null
        lastLocation = null
        closestIndex = 0
        telemetryHistory = emptyList()
    }

    val hrManager = remember {
        BleHeartRateManager(
            context = context,
            onBpm = { bpm -> heartRateBpm = bpm },
            onStateChange = { state, name ->
                hrState = state
                hrDeviceName = name
                if (state == HrConnectionState.DISCONNECTED) {
                    heartRateBpm = 0
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            hrManager.disconnect()
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            hrManager.startScanAndConnect()
        }
    }

    val toggleHrConnection: () -> Unit = {
        if (hrState != HrConnectionState.DISCONNECTED) {
            hrManager.disconnect()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needed = arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            val hasAll = needed.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            if (hasAll) {
                hrManager.startScanAndConnect()
            } else {
                blePermissionLauncher.launch(needed)
            }
        } else {
            hrManager.startScanAndConnect()
        }
    }

    val startPinDrawable = remember {
        createCircleDrawable(
            context = context,
            sizePx = 44,
            fillColor = android.graphics.Color.parseColor("#2E7D32"),
            strokeColor = android.graphics.Color.WHITE,
            strokeWidthPx = 5f
        )
    }

    val finishPinDrawable = remember {
        createCircleDrawable(
            context = context,
            sizePx = 44,
            fillColor = android.graphics.Color.parseColor("#D32F2F"),
            strokeColor = android.graphics.Color.WHITE,
            strokeWidthPx = 5f
        )
    }

    val riderOverlay = remember {
        RiderLocationOverlay { currentLocation }
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(cyclosmTileSource)
            setMultiTouchControls(true)
            minZoomLevel = 4.0
            maxZoomLevel = 18.0
            controller.setZoom(15.0)
            controller.setCenter(defaultCenter)
            overlays.add(riderOverlay)
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    if (!isProgrammaticMove && event != null && (event.x != 0 || event.y != 0)) {
                        autoFollow = false
                    }
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean = false
            })
        }
    }

    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapView.onDetach()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasPermission = fineGranted || coarseGranted
    }

    val gpxPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            context.contentResolver.openInputStream(it)?.use { stream ->
                val parsed = GpxParser.parse(stream)
                trackPoints = parsed
                closestIndex = 0
                if (parsed.isNotEmpty()) {
                    val box = computeBoundingBox(parsed)
                    mapView.post {
                        isProgrammaticMove = true
                        if (box != null && box.latitudeSpan > 0.0001 && box.longitudeSpan > 0.0001) {
                            mapView.zoomToBoundingBox(box, false, 80)
                        } else {
                            mapView.controller.setCenter(parsed.first().point)
                        }
                        isProgrammaticMove = false
                        mapView.invalidate()
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            hasPermission = true
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    DisposableEffect(hasPermission, trackPoints) {
        val applyLocation: (Location) -> Unit = { loc ->
            val currentSpeedKmh = loc.speed * 3.6
            speedKmh = currentSpeedKmh

            val nowMs = System.currentTimeMillis()
            val previousUpdateMs = previousSpeedUpdateTimeMs
            val deltaSpeedMs = if (previousUpdateMs == null) {
                0.0
            } else {
                ((nowMs - previousUpdateMs).coerceIn(100L, 5000L) / 1000.0)
            }
            val speedFilterTauSeconds = 1.5
            val smoothingAlpha = if (deltaSpeedMs > 0.0) {
                (deltaSpeedMs / (speedFilterTauSeconds + deltaSpeedMs)).coerceIn(0.05, 1.0)
            } else {
                1.0
            }
            smoothedSpeedKmh = if (previousSmoothedSpeedKmh == null) {
                currentSpeedKmh
            } else {
                previousSmoothedSpeedKmh!! +
                    smoothingAlpha * (currentSpeedKmh - previousSmoothedSpeedKmh!!)
            }

            val accelerationMps2 = if (previousSmoothedSpeedKmh == null || deltaSpeedMs <= 0.0) {
                0.0
            } else {
                ((smoothedSpeedKmh - previousSmoothedSpeedKmh!!) / 3.6) / deltaSpeedMs
            }
            previousSmoothedSpeedKmh = smoothedSpeedKmh
            previousSpeedUpdateTimeMs = nowMs

            if (loc.hasBearing() && loc.speed > 1.4f) {
                bearingDeg = loc.bearing
            }

            lastLocation?.let { prev ->
                if (loc.speed > 0.5f) {
                    distanceKm += prev.distanceTo(loc) / 1000.0
                }
            }
            lastLocation = loc

            if (rideStartTimeMs == null) rideStartTimeMs = nowMs

            lastFixTimeMs?.let { prevMs ->
                val deltaMs = (nowMs - prevMs).coerceIn(0L, 5000L)
                if (smoothedSpeedKmh >= 8.0) {
                    movingSeconds += deltaMs / 1000L
                }
            }
            lastFixTimeMs = nowMs

            val pt = GeoPoint(loc.latitude, loc.longitude)
            currentLocation = pt

            if (trackPoints.isNotEmpty()) {
                var bestIdx = 0
                var minDist = Double.MAX_VALUE
                trackPoints.forEachIndexed { idx, tp ->
                    val d = pt.distanceToAsDouble(tp.point)
                    if (d < minDist) {
                        minDist = d
                        bestIdx = idx
                    }
                }
                closestIndex = bestIdx
            }

            val grade = estimateRouteGrade(trackPoints, closestIndex)
            estimatedWatts = if (smoothedSpeedKmh >= 1.0) {
                estimatePowerWatts(
                    speedKmh = smoothedSpeedKmh,
                    grade = grade,
                    accelerationMps2 = accelerationMps2,
                    windSpeedMps = windConditions?.speedMps ?: 0.0,
                    windDirectionDeg = windConditions?.directionDeg ?: 0.0,
                    riderBearingDeg = bearingDeg.toDouble()
                )
            } else {
                0
            }

            val elapsedSec = ((nowMs - (rideStartTimeMs ?: nowMs)) / 1000L).coerceAtLeast(0L)
            val sample = TelemetrySample(
                elapsedSeconds = elapsedSec,
                speedKmh = smoothedSpeedKmh.toFloat(),
                distanceKm = distanceKm.toFloat(),
                movingSeconds = movingSeconds,
                watts = estimatedWatts,
                heartRateBpm = heartRateBpm
            )
            telemetryHistory = (telemetryHistory + sample).takeLast(900)
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let(applyLocation)
            }
        }

        if (hasPermission) {
            locationClient.lastLocation.addOnSuccessListener { lastLoc ->
                lastLoc?.let(applyLocation)
            }
            locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { freshLoc ->
                    freshLoc?.let(applyLocation)
                }

            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                .setMinUpdateIntervalMillis(500L)
                .build()
            locationClient.requestLocationUpdates(req, callback, Looper.getMainLooper())
        }

        onDispose { locationClient.removeLocationUpdates(callback) }
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) {
            windStatus = "Location permission required"
            return@LaunchedEffect
        }

        while (true) {
            val location = currentLocation
            if (location == null) {
                windStatus = "Waiting for GPS"
                delay(5_000L)
                continue
            }

            windStatus = "Updating..."
            try {
                windConditions = withContext(Dispatchers.IO) {
                    fetchWindConditions(location.latitude, location.longitude)
                }
                windStatus = ""
                delay(10 * 60 * 1000L)
            } catch (error: IOException) {
                Log.w("BikeComp", "Unable to fetch wind conditions", error)
                windStatus = "Unavailable; retrying"
                delay(60_000L)
            } catch (error: JSONException) {
                Log.w("BikeComp", "Invalid wind conditions response", error)
                windStatus = "Unavailable; retrying"
                delay(60_000L)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DuraBlack)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(DuraCharcoal)
                        ) {
                            AndroidView(
                                factory = { mapView },
                                update = { map ->
                                    if (map.tileProvider.tileSource.name() != cyclosmTileSource.name()) {
                                        map.setTileSource(cyclosmTileSource)
                                    }

                                    map.overlays.removeAll { it !== riderOverlay }

                                    if (trackPoints.size >= 2) {
                                        val backingLine = Polyline(map).apply {
                                            setPoints(trackPoints.map { it.point })
                                            outlinePaint.color = android.graphics.Color.parseColor("#CC000000")
                                            outlinePaint.strokeWidth = 18f
                                            outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                                            outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                                        }
                                        map.overlays.add(0, backingLine)

                                        val step = 2
                                        var i = 0
                                        var insertIdx = 1
                                        while (i < trackPoints.lastIndex) {
                                            val endIdx = (i + step).coerceAtMost(trackPoints.lastIndex)
                                            val smoothStartIdx = (i - 1).coerceAtLeast(0)
                                            val smoothEndIdx = (endIdx + 1).coerceAtMost(trackPoints.lastIndex)

                                            val dEle = trackPoints[smoothEndIdx].elevationM - trackPoints[smoothStartIdx].elevationM
                                            val dDist = max(
                                                1.0,
                                                trackPoints[smoothEndIdx].distanceFromStartM - trackPoints[smoothStartIdx].distanceFromStartM
                                            )
                                            val segmentGrade = dEle / dDist

                                            val segmentLine = Polyline(map).apply {
                                                setPoints(trackPoints.subList(i, endIdx + 1).map { it.point })
                                                outlinePaint.color = interpolatedGradeColor(segmentGrade)
                                                outlinePaint.strokeWidth = 12f
                                                outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                                                outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                                            }
                                            map.overlays.add(insertIdx++, segmentLine)

                                            i = endIdx
                                        }

                                        val startMarker = Marker(map).apply {
                                            position = trackPoints.first().point
                                            icon = startPinDrawable
                                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                            title = "Start"
                                        }
                                        val finishMarker = Marker(map).apply {
                                            position = trackPoints.last().point
                                            icon = finishPinDrawable
                                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                            title = "Finish"
                                        }
                                        map.overlays.add(startMarker)
                                        map.overlays.add(finishMarker)
                                    }

                                    if (riderOverlay !in map.overlays) {
                                        map.overlays.add(riderOverlay)
                                    }

                                    currentLocation?.let { pt ->
                                        if (autoFollow) {
                                            map.post {
                                                isProgrammaticMove = true
                                                map.mapOrientation = if (courseUp && speedKmh >= 8.0) -bearingDeg else 0f
                                                map.controller.setCenter(pt)
                                                isProgrammaticMove = false
                                                map.invalidate()
                                            }
                                        }
                                    }

                                    if (!autoFollow && !courseUp) {
                                        map.mapOrientation = 0f
                                    }
                                    map.invalidate()
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xCC0A0A0A))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    val hrBadgeText = when (hrState) {
                                        HrConnectionState.DISCONNECTED -> "HR: off"
                                        HrConnectionState.SCANNING -> "HR: scanning..."
                                        HrConnectionState.CONNECTING -> "HR: connecting..."
                                        HrConnectionState.CONNECTED -> {
                                            val label = hrDeviceName ?: "Coros HR"
                                            if (heartRateBpm > 0) "$label: $heartRateBpm bpm" else "$label: -- bpm"
                                        }
                                    }
                                    Text(
                                        text = hrBadgeText,
                                        color = if (hrState == HrConnectionState.CONNECTED) DuraOrange else DuraTextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            if (!autoFollow && currentLocation != null) {
                                Button(
                                    onClick = { autoFollow = true },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Text("Recenter", fontSize = 12.sp)
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatCard(
                                    "SPEED", "%.1f".format(speedKmh), "km/h", Modifier.weight(1f),
                                    meterColors = speedMeterColors
                                )
                                Box(Modifier.width(1.dp).height(54.dp).background(DuraBorder))
                                StatCard(
                                    "HEART RATE", if (heartRateBpm > 0) "$heartRateBpm" else "--", "bpm",
                                    Modifier.weight(1f), meterColors = heartRateMeterColors
                                )
                            }
                            DashboardDivider()
                            DashboardStatRow(
                                rowHeight = 76.dp,
                                left = {
                                    StatCard(
                                        "DISTANCE", "%.2f".format(distanceKm), "km", it,
                                        cardHeight = 76.dp
                                    )
                                },
                                right = {
                                    val elevation = trackPoints.getOrNull(closestIndex)?.elevationM
                                    StatCard(
                                        "ELEVATION", elevation?.toInt()?.toString() ?: "--", "m", it,
                                        cardHeight = 76.dp
                                    )
                                }
                            )
                            DashboardDivider()
                            DashboardStatRow(
                                left = {
                                    StatCard(
                                        "AVERAGE SPEED", "%.1f".format(averageSpeedKmh), "km/h", it,
                                        valueFontSize = 22.sp
                                    )
                                },
                                right = {
                                    StatCard(
                                        "EST. POWER", "$estimatedWatts", "W", it,
                                        valueFontSize = 22.sp
                                    )
                                }
                            )
                            DashboardDivider()
                            DashboardStatRow(
                                left = {
                                    StatCard(
                                        "MOVING TIME", formatDuration(movingSeconds), "", it,
                                        valueFontSize = 22.sp
                                    )
                                },
                                right = {
                                    StatCard(
                                        "AVERAGE POWER", "$averageWatts", "W",
                                        it, valueFontSize = 22.sp
                                    )
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = windConditions?.let {
                                        "Wind: %.1f m/s from %s".format(
                                            it.speedMps,
                                            windDirectionName(it.directionDeg)
                                        )
                                    } ?: "Wind: $windStatus",
                                    color = if (windConditions == null) DuraTextMuted else DuraTextSecondary,
                                    fontSize = 13.sp
                                )
                                completionPercent?.let {
                                    Text(
                                        "Route: %.0f%%".format(it),
                                        color = DuraTextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .padding(vertical = 8.dp)
                        ) {
                            if (trackPoints.size < 2) {
                                Text(
                                    text = "Load a GPX file to see the elevation profile",
                                    color = DuraTextMuted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            } else {
                                val currentEle = trackPoints.getOrNull(closestIndex)?.elevationM ?: 0.0
                                val totalMeters = trackPoints.last().distanceFromStartM
                                val currentTrackMeters = trackPoints.getOrNull(closestIndex)?.distanceFromStartM ?: 0.0
                                val remainingKm = max(0.0, (totalMeters - currentTrackMeters) / 1000.0)
                                val minEle = trackPoints.minOf { it.elevationM }
                                val maxEle = trackPoints.maxOf { it.elevationM }

                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "ELEVATION",
                                            fontSize = 11.sp,
                                            color = DuraTextMuted,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "${currentEle.toInt()} m  •  ${"%.1f".format(remainingKm)} km left",
                                            fontSize = 12.sp,
                                            color = DuraTextSecondary
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    ElevationChart(
                                        points = trackPoints,
                                        currentIndex = closestIndex,
                                        minEle = minEle,
                                        maxEle = maxEle,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { gpxPicker.launch("*/*") },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (trackPoints.isEmpty()) "Load GPX" else "Change GPX")
                            }
                            OutlinedButton(
                                onClick = toggleHrConnection,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    when (hrState) {
                                        HrConnectionState.DISCONNECTED -> "Pair HR"
                                        HrConnectionState.SCANNING -> "Scanning..."
                                        HrConnectionState.CONNECTING -> "Connecting..."
                                        HrConnectionState.CONNECTED -> "HR: $heartRateBpm"
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiveGraphCard(
                                label = "SPEED",
                                value = "%.1f".format(speedKmh),
                                unit = "km/h",
                                values = telemetryHistory.map { it.speedKmh },
                                lineColor = DuraBlue,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                            LiveGraphCard(
                                label = "HEART RATE",
                                value = if (heartRateBpm > 0) "$heartRateBpm" else "--",
                                unit = "bpm",
                                values = telemetryHistory.map { it.heartRateBpm.toFloat() },
                                lineColor = DuraOrange,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                            LiveGraphCard(
                                label = "POWER",
                                value = "$estimatedWatts",
                                unit = "W est.",
                                values = telemetryHistory.map { it.watts.toFloat() },
                                lineColor = DuraGreen,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Dist: ${"%.2f".format(distanceKm)} km  •  Move: ${formatDuration(movingSeconds)}",
                                fontSize = 12.sp,
                                color = DuraTextSecondary
                            )
                            OutlinedButton(
                                onClick = resetRide,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Reset Ride")
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pagerState.pageCount) { index ->
                val isSelected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (isSelected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) DuraOrange else DuraTextMuted.copy(alpha = 0.5f))
                )
            }
        }
    }
}

@Composable
private fun DashboardDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DuraBorder.copy(alpha = 0.75f))
    )
}

@Composable
private fun DashboardStatRow(
    rowHeight: androidx.compose.ui.unit.Dp = 58.dp,
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        left(Modifier.weight(1f))
        Box(
            Modifier
                .width(1.dp)
                .height(rowHeight - 10.dp)
                .background(DuraBorder)
        )
        right(Modifier.weight(1f))
    }
}

@Composable
fun LiveGraphCard(
    label: String,
    value: String,
    unit: String,
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, fontSize = 12.sp, color = DuraTextMuted, fontWeight = FontWeight.SemiBold)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, fontSize = 26.sp, color = DuraText, fontWeight = FontWeight.Bold)
            Text(
                unit,
                fontSize = 12.sp,
                color = DuraTextSecondary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }

        val minVal = values.minOrNull() ?: 0f
        val maxVal = values.maxOrNull() ?: 0f
        val span = (maxVal - minVal).coerceAtLeast(1f)
        val effectiveMax = minVal + span
        val effectiveMid = (minVal + effectiveMax) / 2f

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (values.size < 2) {
                Text(
                    text = "Waiting for data...",
                    fontSize = 12.sp,
                    color = DuraTextMuted,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "%.1f".format(effectiveMax),
                            fontSize = 10.sp,
                            color = DuraTextMuted
                        )
                        Text(
                            text = "%.1f".format(effectiveMid),
                            fontSize = 10.sp,
                            color = DuraTextMuted
                        )
                        Text(
                            text = "%.1f".format(minVal),
                            fontSize = 10.sp,
                            color = DuraTextMuted
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Spacer(modifier = Modifier.width(34.dp))
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@Canvas

                        val path = Path()
                        values.forEachIndexed { idx, v ->
                            val x = (idx.toFloat() / (values.lastIndex.coerceAtLeast(1))) * w
                            val y = h - ((v - minVal) / span) * h
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }

                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(width = 5f, cap = StrokeCap.Round)
                        )

                        val lastX = w
                        val lastY = h - ((values.last() - minVal) / span) * h
                        drawCircle(
                            color = DuraText,
                            radius = 6f,
                            center = Offset(lastX, lastY)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    valueFontSize: androidx.compose.ui.unit.TextUnit = 26.sp,
    meterColors: List<Color> = emptyList(),
    cardHeight: androidx.compose.ui.unit.Dp = if (meterColors.isEmpty()) 58.dp else 68.dp
) {
    Column(
        modifier = modifier
            .height(cardHeight)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            label,
            fontSize = 10.sp,
            color = DuraTextSecondary,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                value,
                fontSize = valueFontSize,
                color = DuraText,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                lineHeight = valueFontSize
            )
            Text(
                unit,
                fontSize = 11.sp,
                color = DuraTextSecondary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        if (meterColors.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                meterColors.forEach { color ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
fun ElevationChart(
    points: List<TrackPoint>,
    currentIndex: Int,
    minEle: Double,
    maxEle: Double,
    modifier: Modifier = Modifier
) {
    val totalDist = max(1.0, points.last().distanceFromStartM)
    val eleSpan = max(1.0, maxEle - minEle)
    val safeIndex = currentIndex.coerceIn(0, points.lastIndex)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val linePath = Path()
            points.forEachIndexed { idx, tp ->
                val x = ((tp.distanceFromStartM / totalDist) * w).toFloat()
                val y = (h - ((tp.elevationM - minEle) / eleSpan) * h).toFloat()
                if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
            }

            drawPath(
                path = linePath,
                color = DuraBlue,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )

            val activePt = points[safeIndex]
            val markerX = ((activePt.distanceFromStartM / totalDist) * w).toFloat()
            val markerY = (h - ((activePt.elevationM - minEle) / eleSpan) * h).toFloat()
            drawCircle(
                color = DuraAmber,
                radius = 7f,
                center = Offset(markerX, markerY)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0 km", fontSize = 10.sp, color = DuraTextMuted)
            Text("${"%.1f".format(totalDist / 1000.0)} km", fontSize = 10.sp, color = DuraTextMuted)
        }
    }
}

private data class GradeStop(val grade: Double, val color: Int)

private val gradeStops = listOf(
    GradeStop(-0.08, android.graphics.Color.parseColor("#2E7D32")),
    GradeStop(-0.015, android.graphics.Color.parseColor("#66BB6A")),
    GradeStop(0.0, android.graphics.Color.parseColor("#29B6F6")),
    GradeStop(0.015, android.graphics.Color.parseColor("#29B6F6")),
    GradeStop(0.05, android.graphics.Color.parseColor("#FFA726")),
    GradeStop(0.09, android.graphics.Color.parseColor("#FF1744"))
)

private fun interpolatedGradeColor(grade: Double): Int {
    val clamped = grade.coerceIn(gradeStops.first().grade, gradeStops.last().grade)

    for (i in 0 until gradeStops.lastIndex) {
        val start = gradeStops[i]
        val end = gradeStops[i + 1]
        if (clamped <= end.grade) {
            val span = (end.grade - start.grade).coerceAtLeast(1e-6)
            val t = ((clamped - start.grade) / span).toFloat().coerceIn(0f, 1f)
            return ColorUtils.blendARGB(start.color, end.color, t)
        }
    }
    return gradeStops.last().color
}

internal fun averageSpeedKmh(distanceKm: Double, movingSeconds: Long): Double {
    if (distanceKm <= 0.0 || movingSeconds <= 0L) return 0.0
    return distanceKm * 3600.0 / movingSeconds.toDouble()
}

internal fun averageWatts(samples: List<TelemetrySample>): Int {
    if (samples.isEmpty()) return 0
    return samples.sumOf { it.watts } / samples.size
}

internal fun routeCompletionPercent(points: List<TrackPoint>, closestIndex: Int): Double? {
    if (points.size < 2) return null
    val totalMeters = points.last().distanceFromStartM
    if (totalMeters <= 0.0) return null
    val safeIndex = closestIndex.coerceIn(0, points.lastIndex)
    val completedMeters = points[safeIndex].distanceFromStartM
    return ((completedMeters / totalMeters) * 100.0).coerceIn(0.0, 100.0)
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun fetchWindConditions(latitude: Double, longitude: Double): WindConditions {
    val url = URL(
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$latitude&longitude=$longitude" +
            "&current=wind_speed_10m,wind_direction_10m&wind_speed_unit=ms"
    )
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.requestMethod = "GET"
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw IOException("Wind service returned HTTP ${connection.responseCode}")
        }

        val current = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            .getJSONObject("current")
        val speed = current.getDouble("wind_speed_10m")
        val direction = current.getDouble("wind_direction_10m")
        if (!speed.isFinite() || speed < 0.0 || !direction.isFinite()) {
            throw JSONException("Wind service returned invalid wind values")
        }
        return WindConditions(speedMps = speed, directionDeg = direction.mod(360.0))
    } finally {
        connection.disconnect()
    }
}

private fun estimateRouteGrade(
    trackPoints: List<TrackPoint>,
    closestIndex: Int,
    halfWindowM: Double = 25.0
): Double {
    if (trackPoints.size < 2) return 0.0

    val safeIndex = closestIndex.coerceIn(0, trackPoints.lastIndex)
    val centerDistanceM = trackPoints[safeIndex].distanceFromStartM
    val startDistanceM = centerDistanceM - halfWindowM
    val endDistanceM = centerDistanceM + halfWindowM

    var startIndex = safeIndex
    while (startIndex > 0 &&
        trackPoints[startIndex].distanceFromStartM > startDistanceM
    ) {
        startIndex--
    }

    var endIndex = safeIndex
    while (endIndex < trackPoints.lastIndex &&
        trackPoints[endIndex].distanceFromStartM < endDistanceM
    ) {
        endIndex++
    }

    val distanceDeltaM =
        trackPoints[endIndex].distanceFromStartM -
            trackPoints[startIndex].distanceFromStartM
    if (distanceDeltaM < 10.0) return 0.0

    val elevationDeltaM =
        trackPoints[endIndex].elevationM -
            trackPoints[startIndex].elevationM
    return (elevationDeltaM / distanceDeltaM).coerceIn(-0.25, 0.25)
}

private fun estimatePowerWatts(
    speedKmh: Double,
    grade: Double = 0.0,
    totalMassKg: Double = 70.0,
    cda: Double = 0.40,
    crr: Double = 0.005,
    drivetrainEfficiency: Double = 0.97,
    accelerationMps2: Double = 0.0,
    windSpeedMps: Double = 0.0,
    windDirectionDeg: Double = 0.0,
    riderBearingDeg: Double = 0.0
): Int {
    if (speedKmh < 1.0) return 0
    val v = speedKmh / 3.6
    val g = 9.80665
    val rho = 1.225
    val theta = atan(grade.coerceIn(-0.25, 0.25))

    val windFromRad = windDirectionDeg * PI / 180.0
    val headingRad = riderBearingDeg * PI / 180.0
    val headwindMps = windSpeedMps * cos(windFromRad - headingRad)
    val crosswindMps = windSpeedMps * sin(windFromRad - headingRad)
    val relativeAirSpeedMps = hypot(v + headwindMps, crosswindMps)

    val pRolling = crr * totalMassKg * g * cos(theta) * v
    val pAero = 0.5 * rho * cda * relativeAirSpeedMps.pow(2) * v
    val pGravity = totalMassKg * g * sin(theta) * v
    val pAcceleration = totalMassKg * accelerationMps2.coerceIn(-3.0, 3.0) * v

    val efficiency = drivetrainEfficiency.coerceIn(0.50, 1.0)
    val totalWatts =
        max(0.0, (pRolling + pAero + pGravity + pAcceleration) / efficiency)
    return totalWatts.toInt()
}
