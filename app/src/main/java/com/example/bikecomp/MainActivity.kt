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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.example.bikecomp.ui.theme.PanelBlack
import com.example.bikecomp.ui.theme.PanelCharcoal
import com.example.bikecomp.ui.theme.PanelGreen
import com.example.bikecomp.ui.theme.PanelOrange
import com.example.bikecomp.ui.theme.PanelText
import com.example.bikecomp.ui.theme.PanelTextMuted
import com.example.bikecomp.ui.theme.PanelTextSecondary
import com.example.bikecomp.ui.theme.PanelBorder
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

    var speedKmh by remember { mutableStateOf(0.0) }
    var distanceKm by remember { mutableStateOf(0.0) }
    var movingSeconds by remember { mutableLongStateOf(0L) }
    var rideStartTimeMs by remember { mutableStateOf<Long?>(null) }
    var lastFixTimeMs by remember { mutableStateOf<Long?>(null) }
    var estimatedWatts by remember { mutableStateOf(0) }
    var powerMeterWatts by remember { mutableStateOf<Int?>(null) }
    var powerMeterState by remember { mutableStateOf(PowerMeterConnectionState.DISCONNECTED) }
    var totalEstimatedWatts by remember { mutableLongStateOf(0L) }
    var powerSampleCount by remember { mutableLongStateOf(0L) }
    var bearingDeg by remember { mutableFloatStateOf(0f) }
    var hasRidingDirection by remember { mutableStateOf(false) }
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
    val averageWatts = averageWatts(totalEstimatedWatts, powerSampleCount)
    val currentWatts = powerMeterWatts ?: estimatedWatts
    val completionPercent = routeCompletionPercent(trackPoints, closestIndex)
    val currentGradePercent = routeGradePercent(trackPoints, closestIndex)
    val relativeWindDirectionDeg = windConditions?.takeIf { hasRidingDirection }?.let {
        relativeWindDirection(it.directionDeg, bearingDeg.toDouble())
    }

    var autoFollow by remember { mutableStateOf(true) }
    var courseUp by remember { mutableStateOf(true) }
    var isProgrammaticMove by remember { mutableStateOf(false) }

    val resetRide: () -> Unit = {
        speedKmh = 0.0
        distanceKm = 0.0
        movingSeconds = 0L
        estimatedWatts = 0
        totalEstimatedWatts = 0L
        powerSampleCount = 0L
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

    val powerMeterManager = remember {
        BlePowerMeterManager(
            context = context,
            onWatts = { watts -> powerMeterWatts = watts },
            onStateChange = { state, _ ->
                powerMeterState = state
                if (state == PowerMeterConnectionState.DISCONNECTED) {
                    powerMeterWatts = null
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            hrManager.disconnect()
            powerMeterManager.disconnect()
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            hrManager.startScanAndConnect()
        }
    }

    val powerMeterPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            powerMeterManager.startScanAndConnect()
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

    val togglePowerMeterConnection: () -> Unit = {
        if (powerMeterState != PowerMeterConnectionState.DISCONNECTED) {
            powerMeterManager.disconnect()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needed = arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            val hasAll = needed.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            if (hasAll) {
                powerMeterManager.startScanAndConnect()
            } else {
                powerMeterPermissionLauncher.launch(needed)
            }
        } else {
            powerMeterManager.startScanAndConnect()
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
                hasRidingDirection = true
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
            val rideWatts = powerMeterWatts ?: estimatedWatts
            totalEstimatedWatts += rideWatts.toLong()
            powerSampleCount++

            val elapsedSec = ((nowMs - (rideStartTimeMs ?: nowMs)) / 1000L).coerceAtLeast(0L)
            val sample = TelemetrySample(
                elapsedSeconds = elapsedSec,
                speedKmh = smoothedSpeedKmh.toFloat(),
                distanceKm = distanceKm.toFloat(),
                movingSeconds = movingSeconds,
                watts = rideWatts,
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

    val pagerState = rememberPagerState(pageCount = { 2 })
    val elevation = trackPoints.getOrNull(closestIndex)?.elevationM
    val remainingKm = trackPoints.lastOrNull()?.let { last ->
        max(0.0, (last.distanceFromStartM -
                (trackPoints.getOrNull(closestIndex)?.distanceFromStartM ?: 0.0)) / 1000.0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelBlack)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1
        ) { page ->
            if (page == 0) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(4f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PanelCharcoal)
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
                                        val segmentLine = Polyline(map).apply {
                                            setPoints(trackPoints.subList(i, endIdx + 1).map { it.point })
                                            outlinePaint.color = interpolatedGradeColor(
                                                routeSegmentGrade(trackPoints, i, endIdx)
                                            )
                                            outlinePaint.strokeWidth = 12f
                                            outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                                            outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                                        }
                                        map.overlays.add(insertIdx++, segmentLine)
                                        i = endIdx
                                    }
                                    map.overlays.add(Marker(map).apply {
                                        position = trackPoints.first().point
                                        icon = startPinDrawable
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                        title = "Start"
                                    })
                                    map.overlays.add(Marker(map).apply {
                                        position = trackPoints.last().point
                                        icon = finishPinDrawable
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                        title = "Finish"
                                    })
                                }
                                if (riderOverlay !in map.overlays) map.overlays.add(riderOverlay)
                                currentLocation?.let { point ->
                                    if (autoFollow) {
                                        map.post {
                                            isProgrammaticMove = true
                                            map.mapOrientation =
                                                if (courseUp && speedKmh >= 8.0) -bearingDeg else 0f
                                            map.controller.setCenter(point)
                                            isProgrammaticMove = false
                                            map.invalidate()
                                        }
                                    }
                                }
                                if (!autoFollow && !courseUp) map.mapOrientation = 0f
                                map.invalidate()
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        val hrBadgeText = when (hrState) {
                            HrConnectionState.DISCONNECTED -> "HR: off"
                            HrConnectionState.SCANNING -> "HR: scanning..."
                            HrConnectionState.CONNECTING -> "HR: connecting..."
                            HrConnectionState.CONNECTED -> {
                                val label = hrDeviceName ?: "Heart rate"
                                if (heartRateBpm > 0) "$label: $heartRateBpm bpm" else "$label: -- bpm"
                            }
                        }
                        val powerMeterBadgeText = when (powerMeterState) {
                            PowerMeterConnectionState.DISCONNECTED -> "Power: estimated"
                            PowerMeterConnectionState.SCANNING -> "PM: scanning..."
                            PowerMeterConnectionState.CONNECTING -> "PM: connecting..."
                            PowerMeterConnectionState.CONNECTED -> "PM: ${powerMeterWatts ?: "--"} W"
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC0A0A0A))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "%.1f km/h".format(speedKmh),
                                color = PanelText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = hrBadgeText,
                                color = if (hrState == HrConnectionState.CONNECTED) PanelOrange else PanelTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = powerMeterBadgeText,
                                color = if (powerMeterState == PowerMeterConnectionState.CONNECTED) {
                                    PanelOrange
                                } else {
                                    PanelTextSecondary
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { mapView.controller.zoomIn() },
                                modifier = Modifier.size(44.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                            ) { Text("+", fontSize = 24.sp) }
                            OutlinedButton(
                                onClick = { mapView.controller.zoomOut() },
                                modifier = Modifier.size(44.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                            ) { Text("−", fontSize = 24.sp) }
                        }
                        if (!autoFollow && currentLocation != null) {
                            Button(
                                onClick = { autoFollow = true },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                            ) { Text("Recenter", fontSize = 12.sp) }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(3f)
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ELEVATION", fontSize = 11.sp, color = PanelTextMuted,
                                fontWeight = FontWeight.SemiBold)
                            if (elevation != null && remainingKm != null) {
                                Text("${elevation.toInt()} m  •  ${"%.1f".format(remainingKm)} km left",
                                    fontSize = 12.sp, color = PanelTextSecondary)
                            }
                        }
                        if (trackPoints.size < 2) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Load a GPX file to see the elevation profile",
                                    color = PanelTextMuted, fontSize = 13.sp)
                            }
                        } else {
                            ElevationChart(
                                points = trackPoints,
                                currentIndex = closestIndex,
                                minEle = trackPoints.minOf { it.elevationM },
                                maxEle = trackPoints.maxOf { it.elevationM },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(3f).fillMaxWidth(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PanelCharcoal)
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatCard("DISTANCE", "%.2f".format(distanceKm), "km", Modifier.weight(1f),
                                valueFontSize = 24.sp)
                            StatCard("GRADE", currentGradePercent?.let { "%.1f".format(it) } ?: "--",
                                "%", Modifier.weight(1f), valueFontSize = 24.sp)
                            StatCard("POWER", "$currentWatts", "W", Modifier.weight(1f),
                                valueFontSize = 24.sp)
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
                                onClick = togglePowerMeterConnection,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    when (powerMeterState) {
                                        PowerMeterConnectionState.DISCONNECTED -> "Pair PM"
                                        PowerMeterConnectionState.SCANNING -> "Scanning..."
                                        PowerMeterConnectionState.CONNECTING -> "Connecting..."
                                        PowerMeterConnectionState.CONNECTED -> "PM: $currentWatts W"
                                    }
                                )
                            }
                            OutlinedButton(onClick = toggleHrConnection, shape = RoundedCornerShape(8.dp)) {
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
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        "RIDE DATA",
                        color = PanelText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatCard("SPEED", "%.1f".format(speedKmh), "km/h", Modifier.weight(1f),
                            meterColors = speedMeterColors)
                        Box(Modifier.width(1.dp).height(54.dp).background(PanelBorder))
                        StatCard("HEART RATE", if (heartRateBpm > 0) "$heartRateBpm" else "--",
                            "bpm", Modifier.weight(1f), meterColors = heartRateMeterColors)
                    }
                    DashboardStatRow(
                        rowHeight = 76.dp,
                        left = { StatCard("DISTANCE", "%.2f".format(distanceKm), "km", it, cardHeight = 76.dp) },
                        right = { StatCard("ELEVATION", elevation?.toInt()?.toString() ?: "--",
                            "m", it, cardHeight = 76.dp) }
                    )
                    DashboardStatRow(
                        left = { StatCard("AVERAGE SPEED", "%.1f".format(averageSpeedKmh), "km/h", it,
                            valueFontSize = 22.sp) },
                        right = {
                            StatCard(
                                if (powerMeterWatts == null) "EST. POWER" else "METER POWER",
                                "$currentWatts",
                                "W",
                                it,
                                valueFontSize = 22.sp
                            )
                        }
                    )
                    DashboardStatRow(
                        left = { StatCard("MOVING TIME", formatPaneltion(movingSeconds), "", it, valueFontSize = 22.sp) },
                        right = { StatCard("AVERAGE POWER", "$averageWatts", "W", it, valueFontSize = 22.sp) }
                    )
                    DashboardStatRow(
                        left = {
                            StatCard("GRADIENT (LAST 10 M)",
                                currentGradePercent?.let { "%.1f".format(it) } ?: "--", "%",
                                it, valueFontSize = 22.sp)
                        },
                        right = { WindDirectionCard(relativeDirectionDeg = relativeWindDirectionDeg, modifier = it) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = windConditions?.let {
                                "Wind: %.1f m/s from %s".format(it.speedMps, windDirectionName(it.directionDeg))
                            } ?: "Wind: $windStatus",
                            color = if (windConditions == null) PanelTextMuted else PanelTextSecondary,
                            fontSize = 13.sp
                        )
                        completionPercent?.let {
                            Text("Route: %.0f%%".format(it), color = PanelTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (pagerState.currentPage == 0) "MAP" else "RIDE DATA",
                color = PanelText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(10.dp))
            repeat(2) { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (pagerState.currentPage == index) 9.dp else 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (pagerState.currentPage == index) PanelOrange else PanelTextMuted)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text("Swipe", color = PanelTextMuted, fontSize = 12.sp)
        }

    }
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
                .background(PanelBorder)
        )
        right(Modifier.weight(1f))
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
            color = PanelTextSecondary,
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
                color = PanelText,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                lineHeight = valueFontSize
            )
            Text(
                unit,
                fontSize = 11.sp,
                color = PanelTextSecondary,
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
private fun WindDirectionCard(relativeDirectionDeg: Double?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .height(58.dp)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "WIND DIRECTION",
            fontSize = 10.sp,
            color = PanelTextSecondary,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (relativeDirectionDeg != null) {
                WindDirectionArrow(relativeDirectionDeg)
                Text(
                    when {
                        relativeDirectionDeg < 22.5 || relativeDirectionDeg >= 337.5 -> "HEAD"
                        relativeDirectionDeg in 157.5..202.5 -> "TAIL"
                        else -> "CROSS"
                    },
                    fontSize = 18.sp,
                    color = PanelText,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp)
                )
            } else {
                Text("--", fontSize = 22.sp, color = PanelTextMuted, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WindDirectionArrow(relativeDirectionDeg: Double) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val arrowColor = PanelOrange
        rotate(relativeDirectionDeg.toFloat(), center) {
            drawLine(
                color = arrowColor,
                start = Offset(center.x, size.height * 0.82f),
                end = Offset(center.x, size.height * 0.18f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            val head = Path().apply {
                moveTo(center.x, size.height * 0.08f)
                lineTo(size.width * 0.22f, size.height * 0.38f)
                lineTo(center.x, size.height * 0.29f)
                lineTo(size.width * 0.78f, size.height * 0.38f)
                close()
            }
            drawPath(head, arrowColor)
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
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${maxEle.toInt()} m", fontSize = 10.sp, color = PanelTextMuted)
                Text("${minEle.toInt()} m", fontSize = 10.sp, color = PanelTextMuted)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(start = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val bucketCount = (w / 4.dp.toPx()).toInt().coerceIn(48, 160)
                var pointIndex = 0
                fun elevationAt(distanceM: Double): Double {
                    while (
                        pointIndex < points.lastIndex - 1 &&
                        points[pointIndex + 1].distanceFromStartM < distanceM
                    ) {
                        pointIndex++
                    }
                    val before = points[pointIndex]
                    val after = points[(pointIndex + 1).coerceAtMost(points.lastIndex)]
                    val distanceSpan = after.distanceFromStartM - before.distanceFromStartM
                    if (distanceSpan <= 0.0) return before.elevationM
                    val fraction = ((distanceM - before.distanceFromStartM) / distanceSpan).coerceIn(0.0, 1.0)
                    return before.elevationM + (after.elevationM - before.elevationM) * fraction
                }

                val activePt = points[safeIndex]
                val markerX = ((activePt.distanceFromStartM / totalDist) * w).toFloat()
                val markerY = (h - ((activePt.elevationM - minEle) / eleSpan) * h).toFloat()
                for (bucket in 0 until bucketCount) {
                    val startDistance = totalDist * bucket / bucketCount
                    val endDistance = totalDist * (bucket + 1) / bucketCount
                    val startElevation = elevationAt(startDistance)
                    val endElevation = elevationAt(endDistance)
                    val startX = (bucket.toFloat() / bucketCount) * w
                    val endX = ((bucket + 1f) / bucketCount) * w
                    val startY = (h - ((startElevation - minEle) / eleSpan) * h).toFloat()
                    val endY = (h - ((endElevation - minEle) / eleSpan) * h).toFloat()
                    val grade = routeProfileSegmentGrade(points, startDistance, endDistance)
                    val gradeColor = Color(interpolatedGradeColor(grade))
                    val areaPath = Path().apply {
                        moveTo(startX, startY)
                        lineTo(endX, endY)
                        lineTo(endX, h)
                        lineTo(startX, h)
                        close()
                    }
                    drawPath(path = areaPath, color = gradeColor.copy(alpha = 0.72f))
                    drawLine(
                        color = gradeColor,
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = 3.dp.toPx()
                    )
                }

                drawLine(
                    color = PanelTextMuted.copy(alpha = 0.6f),
                    start = Offset(0f, 0f),
                    end = Offset(0f, h),
                    strokeWidth = 1.dp.toPx()
                )

                drawLine(
                    color = PanelTextSecondary.copy(alpha = 0.6f),
                    start = Offset(markerX, markerY),
                    end = Offset(markerX, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = Offset(markerX, markerY)
                )
                drawCircle(
                    color = PanelOrange,
                    radius = 3.dp.toPx(),
                    center = Offset(markerX, markerY)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0 km", fontSize = 10.sp, color = PanelTextMuted)
            Text("${"%.1f".format(totalDist / 1000.0)} km", fontSize = 10.sp, color = PanelTextMuted)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 56.dp, top = 3.dp, end = 2.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
            ) {
                val gradeRange = gradeStops.last().grade - gradeStops.first().grade
                val colorStops = gradeStops.map { stop ->
                    ((stop.grade - gradeStops.first().grade) / gradeRange).toFloat() to
                            Color(stop.color)
                }.toTypedArray()
                drawRect(brush = Brush.horizontalGradient(*colorStops))
                drawLine(
                    color = Color.White.copy(alpha = 0.8f),
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("-12% downhill", fontSize = 9.sp, color = PanelTextMuted)
                Text("0% flat", fontSize = 9.sp, color = PanelTextMuted)
                Text("+12% uphill", fontSize = 9.sp, color = PanelTextMuted)
            }
        }
    }
}

private data class GradeStop(val grade: Double, val color: Int)

internal fun routeSegmentGrade(points: List<TrackPoint>, startIndex: Int, endIndex: Int): Double {
    val elevationChange =
        points[endIndex].elevationM - points[startIndex].elevationM
    val distanceChange = max(
        1.0,
        points[endIndex].distanceFromStartM - points[startIndex].distanceFromStartM
    )
    return elevationChange / distanceChange
}

internal fun routeProfileSegmentGrade(
    points: List<TrackPoint>,
    startDistanceM: Double,
    endDistanceM: Double
): Double {
    val elevationChange =
        elevationAtDistance(points, endDistanceM) - elevationAtDistance(points, startDistanceM)
    return elevationChange / max(1.0, endDistanceM - startDistanceM)
}

private fun elevationAtDistance(points: List<TrackPoint>, distanceM: Double): Double {
    if (distanceM <= points.first().distanceFromStartM) return points.first().elevationM
    if (distanceM >= points.last().distanceFromStartM) return points.last().elevationM

    var low = 0
    var high = points.lastIndex
    while (low < high) {
        val middle = (low + high) / 2
        if (points[middle].distanceFromStartM < distanceM) {
            low = middle + 1
        } else {
            high = middle
        }
    }
    var afterIndex = low
    while (
        afterIndex < points.lastIndex &&
        points[afterIndex].distanceFromStartM <= points[afterIndex - 1].distanceFromStartM
    ) {
        afterIndex++
    }

    val before = points[afterIndex - 1]
    val after = points[afterIndex]
    val span = after.distanceFromStartM - before.distanceFromStartM
    if (span <= 0.0) return after.elevationM
    val fraction = ((distanceM - before.distanceFromStartM) / span).coerceIn(0.0, 1.0)
    return before.elevationM + (after.elevationM - before.elevationM) * fraction
}

private val gradeStops = listOf(
    GradeStop(-0.12, android.graphics.Color.parseColor("#1B5E20")),
    GradeStop(-0.08, android.graphics.Color.parseColor("#2E7D32")),
    GradeStop(-0.04, android.graphics.Color.parseColor("#8BC34A")),
    GradeStop(-0.015, android.graphics.Color.parseColor("#66BB6A")),
    GradeStop(0.0, android.graphics.Color.parseColor("#29B6F6")),
    GradeStop(0.015, android.graphics.Color.parseColor("#29B6F6")),
    GradeStop(0.03, android.graphics.Color.parseColor("#FFEB3B")),
    GradeStop(0.05, android.graphics.Color.parseColor("#FFA726")),
    GradeStop(0.07, android.graphics.Color.parseColor("#F4511E")),
    GradeStop(0.09, android.graphics.Color.parseColor("#FF1744")),
    GradeStop(0.12, android.graphics.Color.parseColor("#AD1457"))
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

internal fun averageWatts(totalWatts: Long, sampleCount: Long): Int {
    if (sampleCount <= 0L) return 0
    return (totalWatts / sampleCount).toInt()
}

internal fun routeCompletionPercent(points: List<TrackPoint>, closestIndex: Int): Double? {
    if (points.size < 2) return null
    val totalMeters = points.last().distanceFromStartM
    if (totalMeters <= 0.0) return null
    val safeIndex = closestIndex.coerceIn(0, points.lastIndex)
    val completedMeters = points[safeIndex].distanceFromStartM
    return ((completedMeters / totalMeters) * 100.0).coerceIn(0.0, 100.0)
}

internal fun routeGradePercent(
    points: List<TrackPoint>,
    closestIndex: Int,
    windowM: Double = 10.0
): Double? {
    if (points.size < 2 || !windowM.isFinite() || windowM <= 0.0) return null

    val safeIndex = closestIndex.coerceIn(0, points.lastIndex)
    val endDistanceM = points[safeIndex].distanceFromStartM
    val startDistanceM = endDistanceM - windowM
    if (startDistanceM < points.first().distanceFromStartM) return null

    fun elevationAt(distanceM: Double): Double? {
        for (index in 1..points.lastIndex) {
            val before = points[index - 1]
            val after = points[index]
            if (distanceM > after.distanceFromStartM) continue
            val span = after.distanceFromStartM - before.distanceFromStartM
            if (span <= 0.0) continue
            val fraction = ((distanceM - before.distanceFromStartM) / span).coerceIn(0.0, 1.0)
            return before.elevationM + (after.elevationM - before.elevationM) * fraction
        }
        return points.last().elevationM.takeIf { distanceM <= points.last().distanceFromStartM }
    }

    val startElevationM = elevationAt(startDistanceM) ?: return null
    val endElevationM = elevationAt(endDistanceM) ?: return null
    return (endElevationM - startElevationM) / windowM * 100.0
}

internal fun relativeWindDirection(windDirectionDeg: Double, riderBearingDeg: Double): Double =
    (windDirectionDeg - riderBearingDeg).mod(360.0)

private fun formatPaneltion(totalSeconds: Long): String {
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
