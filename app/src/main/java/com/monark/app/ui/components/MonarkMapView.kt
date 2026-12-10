package com.monark.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.location.LocationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.monark.app.data.model.DeliveryType
import com.monark.app.data.model.StoreLocation
import com.monark.app.ui.theme.MonarkGold
import com.monark.app.ui.theme.MonarkNavy
import com.monark.app.ui.theme.MonarkRuby
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.IRegisterReceiver
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.NetworkAvailabliltyCheck
import org.osmdroid.tileprovider.modules.TileWriter
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val MAP_LOG_TAG = "MonarkMapView"
private const val MAP_USER_AGENT = "MonarkApp/1.0 (Android; contact@monark.bo)"
private val GpsBlueColor = Color(0xFF1A73E8)

data class LiveGpsFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 20f
)

private val CartoVoyagerTileSource = object : OnlineTileSourceBase(
    "CartoVoyager",
    0,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://d.basemaps.cartocdn.com/rastertiles/voyager/"
    ),
    "© OpenStreetMap · © CARTO"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl$z/$x/$y$mImageFilenameEnding"
    }
}

private val EsriSatelliteTileSource = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    0,
    18,
    256,
    "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
    "© Esri"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        return "$baseUrl$z/$y/$x"
    }
}

/**
 * Safe Android 14+ (API 34+) BroadcastReceiver wrapper for osmdroid.
 * Avoids SecurityException thrown by osmdroid's default SimpleRegisterReceiver when targetSdk >= 34.
 */
private class SafeRegisterReceiver(private val context: Context) : IRegisterReceiver {
    private val receivers = mutableSetOf<BroadcastReceiver>()

    override fun registerReceiver(aReceiver: BroadcastReceiver?, aFilter: IntentFilter?): Intent? {
        if (aReceiver == null || aFilter == null) return null
        return runCatching {
            val intent = ContextCompat.registerReceiver(
                context,
                aReceiver,
                aFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receivers.add(aReceiver)
            intent
        }.onFailure {
            Log.w(MAP_LOG_TAG, "Skipping receiver registration: ${it.message}")
        }.getOrNull()
    }

    override fun unregisterReceiver(aReceiver: BroadcastReceiver?) {
        if (aReceiver == null) return
        if (receivers.remove(aReceiver)) {
            runCatching { context.unregisterReceiver(aReceiver) }
        }
    }

    override fun destroy() {
        receivers.toList().forEach { unregisterReceiver(it) }
        receivers.clear()
    }
}

private fun ensureOsmdroidConfigured(context: Context) {
    runCatching {
        val appCtx = context.applicationContext
        val cfg = Configuration.getInstance()
        cfg.userAgentValue = "${appCtx.packageName}/1.0 (Android)"
        val basePath = File(appCtx.cacheDir, "osmdroid")
        val tileCache = File(basePath, "tiles")
        if (!tileCache.exists()) {
            tileCache.mkdirs()
        }
        cfg.osmdroidBasePath = basePath
        cfg.osmdroidTileCache = tileCache
    }.onFailure {
        Log.e(MAP_LOG_TAG, "Error configuring osmdroid", it)
    }
}

fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

fun isDeviceLocationEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(defaultValue = false)
}

fun openDeviceLocationSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
        (cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2))
    return 2 * r * asin(sqrt(a))
}

fun calculateDeliveryFeeBs(distanceKm: Double, subtotalBs: Double, isVip: Boolean): Double {
    if (subtotalBs >= 500.0 && isVip) return 0.0
    val base = 10.0
    val extraKm = (distanceKm - 3.0).coerceAtLeast(0.0)
    return ((base + extraKm * 3.0) * 2).roundToInt() / 2.0
}

fun calculateEstimatedDeliveryTime(deliveryType: DeliveryType, distanceKm: Double): String {
    return if (deliveryType == DeliveryType.ENVIO_DOMICILIO) {
        val baseMin = 20
        val travelMin = (distanceKm * 4.5).toInt().coerceAtLeast(10)
        val minEst = baseMin + travelMin
        val maxEst = minEst + 15
        "$minEst - $maxEst min (~${String.format(Locale.US, "%.1f", distanceKm)} km)"
    } else {
        "15 - 20 min (Listo para recojo)"
    }
}

fun openExternalMapDirections(context: Context, lat: Double, lng: Double, label: String) {
    val encodedLabel = Uri.encode(label)
    val geoUri = "geo:$lat,$lng?q=$lat,$lng($encodedLabel)".toUri()
    val intent = Intent(Intent.ACTION_VIEW, geoUri)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val webUri = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lng#map=16/$lat/$lng".toUri()
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }
}

@SuppressLint("MissingPermission")
fun getLastKnownGpsLocation(context: Context): Pair<Double, Double>? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
        }
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
    }
    val candidates = mutableListOf<Location>()
    for (p in providers) {
        try {
            if (lm.isProviderEnabled(p)) {
                lm.getLastKnownLocation(p)?.let { candidates.add(it) }
            }
        } catch (_: SecurityException) {
            return null
        } catch (_: Exception) {
            // Provider unavailable on this device
        }
    }
    val best = candidates.maxByOrNull { it.time } ?: return null
    return best.latitude to best.longitude
}

/**
 * Obtiene una lectura rápida y precisa de GPS fusionado (GPS + Wi-Fi + Red móvil)
 * usando Google Play Services FusedLocationProviderClient con respaldo automático
 * a LocationManager (NETWORK + GPS en paralelo) si Play Services no responde.
 */
@SuppressLint("MissingPermission")
fun requestCurrentGpsLocation(
    context: Context,
    onResult: (Pair<Double, Double>?) -> Unit
) {
    if (!hasLocationPermission(context)) {
        onResult(null)
        return
    }
    val appCtx = context.applicationContext
    val mainHandler = Handler(Looper.getMainLooper())
    val delivered = AtomicBoolean(false)

    fun finish(coords: Pair<Double, Double>?) {
        if (delivered.compareAndSet(false, true)) {
            mainHandler.post { onResult(coords) }
        }
    }

    fun fallbackWithLocationManager() {
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val lastKnown = getLastKnownGpsLocation(appCtx)
        if (lm == null) {
            finish(lastKnown)
            return
        }
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { p -> runCatching { lm.isProviderEnabled(p) }.getOrDefault(defaultValue = false) }

        if (providers.isEmpty()) {
            finish(lastKnown)
            return
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                runCatching { lm.removeUpdates(this) }
                finish(location.latitude to location.longitude)
            }
        }

        var registeredAny = false
        for (p in providers) {
            runCatching {
                lm.requestLocationUpdates(p, 500L, 0f, listener, Looper.getMainLooper())
                registeredAny = true
            }
        }

        if (!registeredAny) {
            finish(lastKnown)
            return
        }

        mainHandler.postDelayed({
            runCatching { lm.removeUpdates(listener) }
            finish(getLastKnownGpsLocation(appCtx) ?: lastKnown)
        }, 5500L)
    }

    try {
        val fused: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(appCtx)
        val cts = CancellationTokenSource()

        // Timeout de seguridad para no quedar colgado si el dispositivo está sin señal satelital
        mainHandler.postDelayed({
            if (!delivered.get()) {
                cts.cancel()
                fused.lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) finish(loc.latitude to loc.longitude)
                        else fallbackWithLocationManager()
                    }
                    .addOnFailureListener { fallbackWithLocationManager() }
            }
        }, 5000L)

        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    finish(loc.latitude to loc.longitude)
                } else {
                    fused.lastLocation
                        .addOnSuccessListener { cached ->
                            if (cached != null) finish(cached.latitude to cached.longitude)
                            else fallbackWithLocationManager()
                        }
                        .addOnFailureListener { fallbackWithLocationManager() }
                }
            }
            .addOnFailureListener {
                fallbackWithLocationManager()
            }
    } catch (_: Throwable) {
        fallbackWithLocationManager()
    }
}

/**
 * Sesión de GPS en tiempo real (streaming continuo con FusedLocationProviderClient + respaldo LocationManager).
 */
private class LiveGpsTracker(
    context: Context,
    private val onFix: (LiveGpsFix) -> Unit
) {
    private val appCtx = context.applicationContext
    private var fusedClient: FusedLocationProviderClient? = null
    private var fusedCallback: LocationCallback? = null
    private var locationManager: LocationManager? = null
    private var lmListener: LocationListener? = null
    private var started = false

    @SuppressLint("MissingPermission")
    fun start() {
        if (started || !hasLocationPermission(appCtx)) return
        started = true

        // Emitir última ubicación conocida inmediatamente si existe
        getLastKnownGpsLocation(appCtx)?.let { (lat, lng) ->
            onFix(LiveGpsFix(lat, lng, 35f))
        }

        // 1. Intentar streaming continuo con Google Play Services FusedLocationProviderClient
        try {
            val client = LocationServices.getFusedLocationProviderClient(appCtx)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
                .setMinUpdateIntervalMillis(1200L)
                .setMinUpdateDistanceMeters(1.5f)
                .setWaitForAccurateLocation(false)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    onFix(LiveGpsFix(loc.latitude, loc.longitude, loc.accuracy.coerceAtLeast(5f)))
                }
            }

            fusedClient = client
            fusedCallback = callback

            client.lastLocation.addOnSuccessListener { loc ->
                if (started && loc != null) {
                    onFix(LiveGpsFix(loc.latitude, loc.longitude, loc.accuracy.coerceAtLeast(8f)))
                }
            }

            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener {
                    Log.w(MAP_LOG_TAG, "Fused live updates failed, using LocationManager fallback: ${it.message}")
                    startLocationManagerFallback()
                }
        } catch (t: Throwable) {
            Log.w(MAP_LOG_TAG, "Play Services unavailable, using LocationManager fallback: ${t.message}")
            startLocationManagerFallback()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationManagerFallback() {
        if (!started || lmListener != null) return
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (!started) return
                onFix(LiveGpsFix(location.latitude, location.longitude, location.accuracy.coerceAtLeast(8f)))
            }
        }
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
        var any = false
        for (p in providers) {
            runCatching {
                if (lm.isProviderEnabled(p)) {
                    lm.requestLocationUpdates(p, 2500L, 1.5f, listener, Looper.getMainLooper())
                    any = true
                }
            }
        }
        if (any) {
            locationManager = lm
            lmListener = listener
        }
    }

    fun stop() {
        if (!started) return
        started = false
        fusedCallback?.let { cb ->
            runCatching { fusedClient?.removeLocationUpdates(cb) }
        }
        fusedCallback = null
        fusedClient = null
        lmListener?.let { l ->
            runCatching { locationManager?.removeUpdates(l) }
        }
        lmListener = null
        locationManager = null
    }
}

@Composable
fun MonarkOsmMapView(
    branches: List<StoreLocation>,
    focusedBranch: StoreLocation? = null,
    deliveryLat: Double? = null,
    deliveryLng: Double? = null,
    allowPinSelection: Boolean = false,
    onPinSelected: (Double, Double) -> Unit = { _, _ -> },
    height: Dp = 260.dp,
    modifier: Modifier = Modifier,
    onAddressResolved: (String) -> Unit = {}
) {
    var showFullScreen by remember { mutableStateOf(false) }

    MonarkMapContent(
        branches = branches,
        focusedBranch = focusedBranch,
        deliveryLat = deliveryLat,
        deliveryLng = deliveryLng,
        allowPinSelection = allowPinSelection,
        onPinSelected = onPinSelected,
        onAddressResolved = onAddressResolved,
        showExpandButton = true,
        onExpandClick = { showFullScreen = true },
        height = height,
        fillMaxHeight = false,
        modifier = modifier
    )

    if (showFullScreen) {
        Dialog(
            onDismissRequest = { showFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(color = MonarkNavy, shadowElevation = 4.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MonarkGold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (allowPinSelection) "Selecciona ubicación de entrega" else "Mapa de rutas y sucursales",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            IconButton(onClick = { showFullScreen = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar mapa", tint = Color.White)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(10.dp)
                    ) {
                        MonarkMapContent(
                            branches = branches,
                            focusedBranch = focusedBranch,
                            deliveryLat = deliveryLat,
                            deliveryLng = deliveryLng,
                            allowPinSelection = allowPinSelection,
                            onPinSelected = onPinSelected,
                            onAddressResolved = onAddressResolved,
                            showExpandButton = false,
                            onExpandClick = {},
                            height = height,
                            fillMaxHeight = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

private data class OsrmRouteResult(
    val points: List<GeoPoint>,
    val distanceKm: Double,
    val durationMin: Int
)

private data class GeocodedPlace(
    val lat: Double,
    val lng: Double,
    val label: String
)

/**
 * Custom Canvas overlay for drawing branch markers, live GPS blue dot + accuracy ring,
 * and draggable red delivery pin. Avoids osmdroid's Marker/BasicInfoWindow XML crashes.
 */
private class MonarkPinsOverlay(
    context: Context,
    private val onBranchTap: (StoreLocation) -> Unit,
    private val onDeliveryPinChanged: (Double, Double) -> Unit
) : Overlay() {

    private val density = context.resources.displayMetrics.density
    private val branchBitmap = createBranchMarkerBitmap(density, isFocused = false)
    private val focusedBranchBitmap = createBranchMarkerBitmap(density, isFocused = true)
    private val deliveryPinBitmap = createDeliveryPinBitmap(density)
    private val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val gpsRingFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(38, 26, 115, 232)
        style = Paint.Style.FILL
    }
    private val gpsRingStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(120, 26, 115, 232)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val gpsDotHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    private val gpsDotShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(70, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val gpsDotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#1A73E8".toColorInt()
        style = Paint.Style.FILL
    }
    private val reusePoint = Point()

    var branches: List<StoreLocation> = emptyList()
    var focusedBranchId: String? = null
    var deliveryPoint: GeoPoint? = null
    var liveGpsFix: LiveGpsFix? = null
    var allowPinSelection: Boolean = false

    private var isDraggingPin = false
    private var draggingGeoPoint: GeoPoint? = null

    override fun draw(pCanvas: Canvas, pProjection: Projection) {
        // 1. Dibujar punto azul GPS en tiempo real + halo de precisión
        liveGpsFix?.let { fix ->
            val pt = pProjection.toPixels(GeoPoint(fix.latitude, fix.longitude), reusePoint)
            val accPx = pProjection.metersToEquatorPixels(fix.accuracyMeters)
                .coerceIn(14f * density, 75f * density)
            pCanvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), accPx, gpsRingFillPaint)
            pCanvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), accPx, gpsRingStrokePaint)
            pCanvas.drawCircle(pt.x.toFloat(), pt.y + density, 9.5f * density, gpsDotShadowPaint)
            pCanvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 9f * density, gpsDotHaloPaint)
            pCanvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 6.3f * density, gpsDotFillPaint)
        }

        // 2. Dibujar sucursales
        for (branch in branches) {
            val pt = pProjection.toPixels(GeoPoint(branch.latitude, branch.longitude), reusePoint)
            val bmp = if (branch.id == focusedBranchId) focusedBranchBitmap else branchBitmap
            pCanvas.drawBitmap(bmp, pt.x - bmp.width / 2f, pt.y - bmp.height / 2f, drawPaint)
        }

        // 3. Dibujar pin rojo de entrega (anclado en la punta inferior)
        val activePin = draggingGeoPoint ?: deliveryPoint
        if (activePin != null) {
            val pt = pProjection.toPixels(activePin, reusePoint)
            pCanvas.drawBitmap(
                deliveryPinBitmap,
                pt.x - deliveryPinBitmap.width / 2f,
                pt.y - deliveryPinBitmap.height.toFloat(),
                drawPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent, mapView: MapView): Boolean {
        if (!allowPinSelection) return false
        val currentPin = draggingGeoPoint ?: deliveryPoint ?: return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val pt = mapView.projection.toPixels(currentPin, reusePoint)
                val pinCenterX = pt.x.toFloat()
                val pinCenterY = pt.y - deliveryPinBitmap.height * 0.45f
                val hitRadius = 34f * density
                if (hypot(event.x - pinCenterX, event.y - pinCenterY) <= hitRadius) {
                    isDraggingPin = true
                    draggingGeoPoint = currentPin
                    mapView.parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDraggingPin) {
                    val geo = mapView.projection.fromPixels(event.x.toInt(), event.y.toInt())
                    draggingGeoPoint = GeoPoint(geo.latitude, geo.longitude)
                    mapView.invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDraggingPin) {
                    isDraggingPin = false
                    val finalGeo = draggingGeoPoint
                    draggingGeoPoint = null
                    if (finalGeo != null) {
                        deliveryPoint = finalGeo
                        onDeliveryPinChanged(finalGeo.latitude, finalGeo.longitude)
                    }
                    mapView.invalidate()
                    return true
                }
            }
        }
        return false
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        val hitRadius = 26f * density
        for (branch in branches) {
            val pt = mapView.projection.toPixels(GeoPoint(branch.latitude, branch.longitude), reusePoint)
            if (hypot(e.x - pt.x, e.y - pt.y) <= hitRadius) {
                onBranchTap(branch)
                return true
            }
        }
        if (allowPinSelection) {
            val geo = mapView.projection.fromPixels(e.x.toInt(), e.y.toInt())
            deliveryPoint = GeoPoint(geo.latitude, geo.longitude)
            onDeliveryPinChanged(geo.latitude, geo.longitude)
            mapView.invalidate()
            return true
        }
        return false
    }

    override fun onLongPress(e: MotionEvent, mapView: MapView): Boolean {
        if (!allowPinSelection) return false
        val geo = mapView.projection.fromPixels(e.x.toInt(), e.y.toInt())
        deliveryPoint = GeoPoint(geo.latitude, geo.longitude)
        onDeliveryPinChanged(geo.latitude, geo.longitude)
        mapView.invalidate()
        return true
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun MonarkMapContent(
    branches: List<StoreLocation>,
    focusedBranch: StoreLocation?,
    deliveryLat: Double?,
    deliveryLng: Double?,
    allowPinSelection: Boolean,
    onPinSelected: (Double, Double) -> Unit,
    onAddressResolved: (String) -> Unit,
    showExpandButton: Boolean,
    onExpandClick: () -> Unit,
    height: Dp,
    fillMaxHeight: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val currentAllowPinSelection by rememberUpdatedState(allowPinSelection)
    val currentOnPinSelected by rememberUpdatedState(onPinSelected)
    val currentOnAddressResolved by rememberUpdatedState(onAddressResolved)

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var isDetached by remember { mutableStateOf(false) }
    var mapInitError by remember { mutableStateOf<String?>(null) }
    var isSatellite by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchStatus by remember { mutableStateOf<String?>(null) }
    var routeResult by remember { mutableStateOf<OsrmRouteResult?>(null) }
    var routeInfo by remember { mutableStateOf<String?>(null) }
    var resolvedAddress by remember { mutableStateOf<String?>(null) }
    var tappedBranch by remember { mutableStateOf<StoreLocation?>(null) }
    var hasFramedInitial by remember { mutableStateOf(false) }
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var lastInternalPin by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    // Estado de GPS en tiempo real
    var hasGpsPermission by remember { mutableStateOf(hasLocationPermission(context)) }
    var liveGpsFix by remember { mutableStateOf<LiveGpsFix?>(null) }
    var isFollowingGps by remember { mutableStateOf(false) }
    var gpsDisabledPrompt by remember { mutableStateOf(false) }
    val currentIsFollowingGps by rememberUpdatedState(isFollowingGps)

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasGpsPermission = granted
        if (granted) {
            if (!isDeviceLocationEnabled(context)) {
                gpsDisabledPrompt = true
            } else {
                gpsDisabledPrompt = false
                isFollowingGps = true
                requestCurrentGpsLocation(context) { coords ->
                    if (coords != null) {
                        val fix = LiveGpsFix(coords.first, coords.second, 15f)
                        liveGpsFix = fix
                        if (currentAllowPinSelection) {
                            lastInternalPin = coords
                            currentOnPinSelected(coords.first, coords.second)
                        }
                        mapViewRef?.post {
                            runCatching {
                                mapViewRef?.controller?.animateTo(GeoPoint(fix.latitude, fix.longitude), 16.5, 450L)
                            }
                        }
                    }
                }
            }
        }
    }

    val routePolyline = remember { Polyline() }
    val pinsOverlay = remember(context) {
        MonarkPinsOverlay(
            context = context,
            onBranchTap = { branch -> tappedBranch = branch },
            onDeliveryPinChanged = { lat, lng ->
                // Si el usuario mueve manualmente el pin, desactivar seguimiento automático sin apagar el punto azul
                isFollowingGps = false
                tappedBranch = null
                searchStatus = null
                lastInternalPin = lat to lng
                currentOnPinSelected(lat, lng)
            }
        )
    }

    val defaultCenter = remember(branches, focusedBranch, deliveryLat, deliveryLng) {
        val lat = deliveryLat ?: focusedBranch?.latitude ?: branches.firstOrNull()?.latitude ?: -16.5000
        val lng = deliveryLng ?: focusedBranch?.longitude ?: branches.firstOrNull()?.longitude ?: -68.1335
        GeoPoint(lat, lng)
    }

    remember(context) {
        ensureOsmdroidConfigured(context)
        true
    }

    // Streaming GPS en tiempo real mientras exista permiso y la pantalla esté activa
    DisposableEffect(lifecycleOwner, hasGpsPermission) {
        val tracker = if (hasGpsPermission) {
            LiveGpsTracker(context) { fix ->
                gpsDisabledPrompt = false
                liveGpsFix = fix
                if (currentIsFollowingGps) {
                    if (currentAllowPinSelection) {
                        lastInternalPin = fix.latitude to fix.longitude
                        currentOnPinSelected(fix.latitude, fix.longitude)
                    }
                    mapViewRef?.post {
                        runCatching {
                            mapViewRef?.controller?.animateTo(GeoPoint(fix.latitude, fix.longitude))
                        }
                    }
                }
            }
        } else {
            null
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasGpsPermission = hasLocationPermission(context)
                    if (hasGpsPermission && isDeviceLocationEnabled(context)) {
                        gpsDisabledPrompt = false
                        tracker?.start()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> tracker?.stop()
                else -> Unit
            }
        }

        if (tracker != null) {
            lifecycleOwner.lifecycle.addObserver(observer)
            if (isDeviceLocationEnabled(context)) {
                tracker.start()
            }
        }

        onDispose {
            if (tracker != null) {
                lifecycleOwner.lifecycle.removeObserver(observer)
                tracker.stop()
            }
        }
    }

    // Ciclo de vida seguro de MapView
    DisposableEffect(lifecycleOwner, mapViewRef) {
        val mv = mapViewRef
        val observer = LifecycleEventObserver { _, event ->
            if (isDetached) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { mv?.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { mv?.onPause() }
                else -> Unit
            }
        }
        if (mv != null && !isDetached) {
            lifecycleOwner.lifecycle.addObserver(observer)
            runCatching { mv.onResume() }
        }
        onDispose {
            if (mv != null) {
                lifecycleOwner.lifecycle.removeObserver(observer)
                if (!isDetached) {
                    isDetached = true
                    runCatching { mv.onPause() }
                    runCatching { mv.onDetach() }
                }
            }
        }
    }

    // Calcular ruta real por calles vía OSRM
    LaunchedEffect(focusedBranch?.id, focusedBranch?.latitude, focusedBranch?.longitude, deliveryLat, deliveryLng) {
        if (focusedBranch != null && deliveryLat != null && deliveryLng != null) {
            val distDirect = haversineKm(focusedBranch.latitude, focusedBranch.longitude, deliveryLat, deliveryLng)
            if (distDirect < 0.03) {
                routeResult = null
                routeInfo = "Ruta: <0.1 km · ~2 min"
            } else {
                val fetched = withContext(Dispatchers.IO) {
                    fetchOsrmRoute(focusedBranch.latitude, focusedBranch.longitude, deliveryLat, deliveryLng)
                }
                if (fetched != null) {
                    routeResult = fetched
                    val kmStr = String.format(Locale.US, "%.1f", fetched.distanceKm)
                    routeInfo = "Ruta real: $kmStr km · ~${fetched.durationMin} min"
                } else {
                    routeResult = null
                    val estMin = maxOf(5, (distDirect * 4.5).roundToInt())
                    routeInfo = "Distancia directa: ${String.format(Locale.US, "%.1f", distDirect)} km · ~$estMin min"
                }
            }
        } else {
            routeResult = null
            routeInfo = null
        }
    }

    // Geocodificación inversa (Nominatim + fallback Geocoder nativo)
    LaunchedEffect(deliveryLat, deliveryLng) {
        if (deliveryLat != null && deliveryLng != null) {
            val address = withContext(Dispatchers.IO) {
                reverseGeocodeLocation(context, deliveryLat, deliveryLng)
            }
            if (!address.isNullOrBlank()) {
                resolvedAddress = address
                currentOnAddressResolved(address)
            }
        } else {
            resolvedAddress = null
        }
    }

    // Cambiar fuente de tiles (Mapa / Satélite)
    LaunchedEffect(mapViewRef, isSatellite) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (isDetached) return@LaunchedEffect
        runCatching {
            val targetSource = if (isSatellite) EsriSatelliteTileSource else CartoVoyagerTileSource
            if (mv.tileProvider.tileSource.name() != targetSource.name()) {
                mv.setTileSource(targetSource)
                mv.invalidate()
            }
        }
    }

    // Actualizar ruta, pines y punto azul GPS en tiempo real
    LaunchedEffect(
        mapViewRef,
        branches,
        focusedBranch?.id,
        deliveryLat,
        deliveryLng,
        liveGpsFix,
        allowPinSelection,
        routeResult
    ) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (isDetached) return@LaunchedEffect

        runCatching {
            val density = mv.resources.displayMetrics.density
            pinsOverlay.branches = branches
            pinsOverlay.focusedBranchId = focusedBranch?.id
            pinsOverlay.deliveryPoint = if (deliveryLat != null && deliveryLng != null) {
                GeoPoint(deliveryLat, deliveryLng)
            } else {
                null
            }
            pinsOverlay.liveGpsFix = liveGpsFix
            pinsOverlay.allowPinSelection = allowPinSelection

            if (focusedBranch != null && deliveryLat != null && deliveryLng != null) {
                val pts = routeResult?.points ?: listOf(
                    GeoPoint(focusedBranch.latitude, focusedBranch.longitude),
                    GeoPoint(deliveryLat, deliveryLng)
                )
                routePolyline.setPoints(pts)
                routePolyline.outlinePaint.color = "#8B1E32".toColorInt()
                routePolyline.outlinePaint.strokeWidth = (if (routeResult != null) 4.5f else 3.2f) * density
                routePolyline.outlinePaint.strokeCap = Paint.Cap.ROUND
                routePolyline.outlinePaint.strokeJoin = Paint.Join.ROUND
                routePolyline.outlinePaint.isAntiAlias = true
                routePolyline.outlinePaint.pathEffect = if (routeResult == null) {
                    DashPathEffect(floatArrayOf(16f * density, 10f * density), 0f)
                } else {
                    null
                }
                if (!mv.overlays.contains(routePolyline)) {
                    mv.overlays.add(0, routePolyline)
                }
            } else {
                mv.overlays.remove(routePolyline)
            }

            if (!mv.overlays.contains(pinsOverlay)) {
                mv.overlays.add(pinsOverlay)
            }
            mv.invalidate()
        }.onFailure {
            Log.e(MAP_LOG_TAG, "Error updating map overlays", it)
        }
    }

    // Encuadre inicial, cambio de sucursal o botón Centrar
    LaunchedEffect(mapViewRef, focusedBranch?.id, recenterTrigger) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (isDetached) return@LaunchedEffect
        frameMapCamera(
            mapView = mv,
            branches = branches,
            focusedBranch = focusedBranch,
            deliveryLat = deliveryLat,
            deliveryLng = deliveryLng,
            routePoints = routeResult?.points,
            allowPinSelection = allowPinSelection,
            animate = hasFramedInitial || recenterTrigger > 0,
        )
        hasFramedInitial = true
    }

    // Reencuadrar ruta completa al recibir OSRM en modo solo-lectura
    LaunchedEffect(mapViewRef, routeResult, allowPinSelection) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (isDetached) return@LaunchedEffect
        if (!allowPinSelection && routeResult != null) {
            frameMapCamera(
                mapView = mv,
                branches = branches,
                focusedBranch = focusedBranch,
                deliveryLat = deliveryLat,
                deliveryLng = deliveryLng,
                routePoints = routeResult?.points,
                allowPinSelection = false,
                animate = hasFramedInitial,
            )
            hasFramedInitial = true
        }
    }

    // Reencuadrar cuando cambian las coordenadas desde afuera (botón "Usar mi GPS" o cambio de pedido)
    LaunchedEffect(mapViewRef, deliveryLat, deliveryLng, allowPinSelection) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (isDetached || deliveryLat == null || deliveryLng == null) return@LaunchedEffect
        if (!allowPinSelection) {
            frameMapCamera(
                mapView = mv,
                branches = branches,
                focusedBranch = focusedBranch,
                deliveryLat = deliveryLat,
                deliveryLng = deliveryLng,
                routePoints = routeResult?.points,
                allowPinSelection = false,
                animate = hasFramedInitial,
            )
            hasFramedInitial = true
        } else {
            val isInternal = lastInternalPin?.let { (lat, lng) ->
                abs(lat - deliveryLat) < 1e-5 && abs(lng - deliveryLng) < 1e-5
            } == true
            if (!isInternal && hasFramedInitial) {
                mv.post {
                    runCatching {
                        mv.controller.animateTo(GeoPoint(deliveryLat, deliveryLng), 16.5, 450L)
                    }
                }
            }
        }
    }

    fun activateLiveGps() {
        if (!hasLocationPermission(context)) {
            gpsPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        hasGpsPermission = true
        if (!isDeviceLocationEnabled(context)) {
            gpsDisabledPrompt = true
            return
        }
        gpsDisabledPrompt = false
        isFollowingGps = true
        val existing = liveGpsFix
        if (existing != null) {
            if (allowPinSelection) {
                lastInternalPin = existing.latitude to existing.longitude
                currentOnPinSelected(existing.latitude, existing.longitude)
            }
            mapViewRef?.post {
                runCatching {
                    mapViewRef?.controller?.animateTo(GeoPoint(existing.latitude, existing.longitude), 16.5, 400L)
                }
            }
        }
        requestCurrentGpsLocation(context) { coords ->
            if (coords != null) {
                val fix = LiveGpsFix(coords.first, coords.second, 12f)
                liveGpsFix = fix
                if (currentAllowPinSelection && currentIsFollowingGps) {
                    lastInternalPin = coords
                    currentOnPinSelected(coords.first, coords.second)
                }
                mapViewRef?.post {
                    runCatching {
                        mapViewRef?.controller?.animateTo(GeoPoint(fix.latitude, fix.longitude), 16.5, 400L)
                    }
                }
            }
        }
    }

    fun triggerSearch() {
        val clean = searchQuery.trim()
        if (clean.isEmpty() || isSearching) return
        isSearching = true
        isFollowingGps = false
        searchStatus = "Buscando dirección..."
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                forwardGeocodeQuery(context, clean)
            }
            isSearching = false
            if (found != null) {
                searchStatus = null
                resolvedAddress = found.label
                lastInternalPin = found.lat to found.lng
                currentOnPinSelected(found.lat, found.lng)
                currentOnAddressResolved(found.label)
                mapViewRef?.post {
                    runCatching {
                        mapViewRef?.controller?.animateTo(GeoPoint(found.lat, found.lng), 16.5, 450L)
                    }
                }
            } else {
                searchStatus = "No se encontró esa dirección en Bolivia."
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (allowPinSelection) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Buscar calle o zona (ej. Sopocachi, Calacoto)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { triggerSearch() },
                    enabled = searchQuery.isNotBlank() && !isSearching
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Ir")
                    }
                }
            }
            searchStatus?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MonarkNavy)
            }
        }

        val mapContainerModifier = if (fillMaxHeight) {
            Modifier
                .fillMaxWidth()
                .weight(1f)
        } else {
            Modifier
                .fillMaxWidth()
                .height(height)
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 2.dp,
            shadowElevation = 3.dp,
            modifier = mapContainerModifier.clip(RoundedCornerShape(16.dp))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (mapInitError != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MonarkRuby,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No se pudo iniciar el mapa",
                            fontWeight = FontWeight.Bold,
                            color = MonarkNavy
                        )
                        Text(
                            text = mapInitError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.DarkGray
                        )
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            try {
                                ensureOsmdroidConfigured(ctx)
                                val appCtx = ctx.applicationContext
                                val initialSource = if (isSatellite) EsriSatelliteTileSource else CartoVoyagerTileSource
                                val tileProvider = MapTileProviderBasic(
                                    SafeRegisterReceiver(appCtx),
                                    NetworkAvailabliltyCheck(appCtx),
                                    initialSource,
                                    appCtx,
                                    TileWriter()
                                )
                                MapView(ctx, tileProvider).apply {
                                    setDestroyMode(false)
                                    setMultiTouchControls(true)
                                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                                    minZoomLevel = 4.0
                                    maxZoomLevel = 19.0
                                    isHorizontalMapRepetitionEnabled = false
                                    isVerticalMapRepetitionEnabled = false
                                    controller.setZoom(14.5)
                                    controller.setCenter(defaultCenter)
                                    overlays.add(pinsOverlay)
                                    setOnTouchListener { v, event ->
                                        when (event.actionMasked) {
                                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                                v.parent?.requestDisallowInterceptTouchEvent(false)
                                        }
                                        false
                                    }
                                    mapViewRef = this
                                }
                            } catch (t: Throwable) {
                                Log.e(MAP_LOG_TAG, "Failed to create MapView", t)
                                mapInitError = t.message ?: t.javaClass.simpleName
                                View(ctx)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Indicador superior izquierdo: alerta GPS apagado, sucursal tocada o estado GPS en vivo
                when {
                    gpsDisabledPrompt -> {
                        Surface(
                            onClick = { openDeviceLocationSettings(context) },
                            shape = RoundedCornerShape(10.dp),
                            color = MonarkRuby.copy(alpha = 0.95f),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 8.dp, top = 8.dp, end = 148.dp)
                        ) {
                            Text(
                                text = "GPS apagado · Toca para activar",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    tappedBranch != null -> {
                        val branch = tappedBranch!!
                        Surface(
                            onClick = { tappedBranch = null },
                            shape = RoundedCornerShape(10.dp),
                            color = MonarkNavy.copy(alpha = 0.94f),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 8.dp, top = 8.dp, end = 148.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = branch.name,
                                    color = MonarkGold,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = branch.address,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    liveGpsFix != null -> {
                        val acc = liveGpsFix!!.accuracyMeters.roundToInt()
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isFollowingGps) GpsBlueColor.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.94f),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 8.dp, top = 8.dp)
                        ) {
                            Text(
                                text = if (isFollowingGps) "● GPS en vivo · ±${acc}m" else "● GPS listo",
                                color = if (isFollowingGps) Color.White else GpsBlueColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Controles superiores: Vista Satélite y Ampliar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { isSatellite = !isSatellite },
                        shape = RoundedCornerShape(50),
                        color = if (isSatellite) MonarkNavy else Color.White.copy(alpha = 0.94f),
                        shadowElevation = 4.dp
                    ) {
                        Text(
                            text = if (isSatellite) "Mapa" else "Satélite",
                            color = if (isSatellite) Color.White else MonarkNavy,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (showExpandButton) {
                        Surface(
                            onClick = onExpandClick,
                            shape = RoundedCornerShape(50),
                            color = MonarkNavy.copy(alpha = 0.94f),
                            shadowElevation = 4.dp
                        ) {
                            Text(
                                text = "Ampliar",
                                color = MonarkGold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Controles laterales derechos: GPS en vivo, Zoom + / - y Centrar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        onClick = { activateLiveGps() },
                        shape = CircleShape,
                        color = if (isFollowingGps) GpsBlueColor else Color.White.copy(alpha = 0.96f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Mi GPS en tiempo real",
                                tint = if (isFollowingGps) Color.White else GpsBlueColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { runCatching { mapViewRef?.controller?.zoomIn() } },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Acercar",
                                tint = MonarkNavy,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { runCatching { mapViewRef?.controller?.zoomOut() } },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "−",
                                color = MonarkNavy,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            isFollowingGps = false
                            recenterTrigger++
                        },
                        shape = CircleShape,
                        color = MonarkNavy.copy(alpha = 0.94f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = "Centrar ruta y sucursales",
                                tint = MonarkGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Badge inferior izquierdo con ruta real y/o dirección detectada
                if (routeInfo != null || resolvedAddress != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.95f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 8.dp, end = 54.dp)
                            .widthIn(max = 260.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            routeInfo?.let {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Place,
                                        contentDescription = null,
                                        tint = MonarkRuby,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MonarkNavy
                                    )
                                }
                            }
                            resolvedAddress?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.DarkGray,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun frameMapCamera(
    mapView: MapView,
    branches: List<StoreLocation>,
    focusedBranch: StoreLocation?,
    deliveryLat: Double?,
    deliveryLng: Double?,
    routePoints: List<GeoPoint>?,
    allowPinSelection: Boolean,
    animate: Boolean
) {
    mapView.post {
        runCatching {
            val deliveryPoint = if (deliveryLat != null && deliveryLng != null) {
                GeoPoint(deliveryLat, deliveryLng)
            } else {
                null
            }
            val branchPoint = focusedBranch?.let { GeoPoint(it.latitude, it.longitude) }

            val canZoomBounds = mapView.width > 0 && mapView.height > 0
            val padPx = (48 * mapView.resources.displayMetrics.density).roundToInt()

            when {
                deliveryPoint != null && branchPoint != null && !allowPinSelection -> {
                    val points = if (!routePoints.isNullOrEmpty()) routePoints else listOf(branchPoint, deliveryPoint)
                    val distKm = haversineKm(branchPoint.latitude, branchPoint.longitude, deliveryPoint.latitude, deliveryPoint.longitude)
                    if (canZoomBounds && distKm >= 0.08) {
                        val bbox = BoundingBox.fromGeoPointsSafe(points)
                        mapView.zoomToBoundingBox(bbox, animate, padPx, 17.5, 400L)
                    } else {
                        if (animate) mapView.controller.animateTo(deliveryPoint, 16.0, 400L)
                        else {
                            mapView.controller.setZoom(16.0)
                            mapView.controller.setCenter(deliveryPoint)
                        }
                    }
                }
                deliveryPoint != null -> {
                    if (animate) mapView.controller.animateTo(deliveryPoint, 15.8, 400L)
                    else {
                        mapView.controller.setZoom(15.8)
                        mapView.controller.setCenter(deliveryPoint)
                    }
                }
                branchPoint != null -> {
                    if (animate) mapView.controller.animateTo(branchPoint, 15.5, 400L)
                    else {
                        mapView.controller.setZoom(15.5)
                        mapView.controller.setCenter(branchPoint)
                    }
                }
                branches.size > 1 && canZoomBounds -> {
                    val geoPoints = branches.map { GeoPoint(it.latitude, it.longitude) }
                    val bbox = BoundingBox.fromGeoPointsSafe(geoPoints)
                    mapView.zoomToBoundingBox(bbox, animate, padPx, 15.5, 400L)
                }
                branches.size == 1 -> {
                    val pt = GeoPoint(branches.first().latitude, branches.first().longitude)
                    if (animate) mapView.controller.animateTo(pt, 15.0, 400L)
                    else {
                        mapView.controller.setZoom(15.0)
                        mapView.controller.setCenter(pt)
                    }
                }
            }
        }.onFailure {
            Log.w(MAP_LOG_TAG, "Error framing map camera: ${it.message}")
        }
    }
}

private fun createBranchMarkerBitmap(density: Float, isFocused: Boolean): Bitmap {
    val sizeDp = if (isFocused) 26f else 22f
    val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(24)
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = (sizePx / 2f) - (2.5f * density)

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(65, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + density, radius + density * 0.5f, shadowPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#1A2238".toColorInt()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = (if (isFocused) "#E0C088" else "#C5A880").toColorInt()
        style = Paint.Style.STROKE
        strokeWidth = (if (isFocused) 3.0f else 2.2f) * density
    }
    canvas.drawCircle(cx, cy, radius, strokePaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#C5A880".toColorInt()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius * 0.34f, dotPaint)

    return bitmap
}

private fun createDeliveryPinBitmap(density: Float): Bitmap {
    val widthPx = (32f * density).roundToInt().coerceAtLeast(32)
    val heightPx = (42f * density).roundToInt().coerceAtLeast(42)
    val bitmap = createBitmap(widthPx, heightPx)
    val canvas = Canvas(bitmap)

    val cx = widthPx / 2f
    val headCy = widthPx * 0.44f
    val headRadius = widthPx * 0.36f
    val tipY = heightPx - (2f * density)

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(70, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawOval(
        cx - headRadius * 0.55f,
        tipY - 2.5f * density,
        cx + headRadius * 0.55f,
        tipY + 1.5f * density,
        shadowPaint
    )

    val pinPath = Path().apply {
        moveTo(cx, tipY)
        cubicTo(
            cx - headRadius * 1.15f, headCy + headRadius * 0.75f,
            cx - headRadius * 1.15f, headCy - headRadius * 0.25f,
            cx - headRadius, headCy
        )
        arcTo(
            cx - headRadius,
            headCy - headRadius,
            cx + headRadius,
            headCy + headRadius,
            180f,
            180f,
            false
        )
        cubicTo(
            cx + headRadius * 1.15f, headCy - headRadius * 0.25f,
            cx + headRadius * 1.15f, headCy + headRadius * 0.75f,
            cx, tipY
        )
        close()
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#C62828".toColorInt()
        style = Paint.Style.FILL
    }
    canvas.drawPath(pinPath, fillPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    canvas.drawPath(pinPath, strokePaint)

    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, headCy, headRadius * 0.36f, innerDotPaint)

    return bitmap
}

private fun httpGetString(urlString: String, timeoutMs: Int = 5500): String? {
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", MAP_USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        if ((conn.responseCode) in 200..299) {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private fun fetchOsrmRoute(
    fromLat: Double,
    fromLng: Double,
    toLat: Double,
    toLng: Double
): OsrmRouteResult? {
    val url = String.format(
        Locale.US,
        "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
        fromLng, fromLat, toLng, toLat
    )
    val body = httpGetString(url) ?: return null
    return runCatching {
        val root = JSONObject(body)
        val routes = root.optJSONArray("routes") ?: return null
        if (routes.length() == 0) return null
        val route = routes.getJSONObject(0)
        val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
        val points = ArrayList<GeoPoint>(coords.length())
        for (i in 0 until coords.length()) {
            val pair = coords.getJSONArray(i)
            val lng = pair.getDouble(0)
            val lat = pair.getDouble(1)
            points.add(GeoPoint(lat, lng))
        }
        if (points.size < 2) return null
        val distanceKm = route.getDouble("distance") / 1000.0
        val durationMin = maxOf(1, (route.getDouble("duration") / 60.0).roundToInt())
        OsrmRouteResult(points, distanceKm, durationMin)
    }.getOrNull()
}

private fun reverseGeocodeLocation(context: Context, lat: Double, lng: Double): String? {
    val nominatimUrl = String.format(
        Locale.US,
        "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&accept-language=es",
        lat, lng
    )
    val body = httpGetString(nominatimUrl)
    if (!body.isNullOrBlank()) {
        val parsed = runCatching {
            val json = JSONObject(body)
            val addr = json.optJSONObject("address")
            val road = addr?.optString("road").orEmpty().ifBlank { addr?.optString("pedestrian").orEmpty() }
            val house = addr?.optString("house_number").orEmpty()
            val zone = addr?.optString("neighbourhood").orEmpty()
                .ifBlank { addr?.optString("suburb").orEmpty() }
                .ifBlank { addr?.optString("city_district").orEmpty() }
            val city = addr?.optString("city").orEmpty()
                .ifBlank { addr?.optString("town").orEmpty() }
            val street = sequenceOf(road, house).filter { it.isNotBlank() }.joinToString(" ")
            val composed = sequenceOf(street, zone, city).filter { it.isNotBlank() }.distinct().joinToString(", ")
            composed.ifBlank {
                json.optString("display_name")
                    .split(",")
                    .take(3)
                    .joinToString(",")
                    .trim()
            }
        }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed
    }

    @Suppress("DEPRECATION")
    return runCatching {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale("es", "BO"))
        val list = geocoder.getFromLocation(lat, lng, 1)
        val first = list?.firstOrNull() ?: return null
        first.getAddressLine(0)
            ?.split(",")
            ?.take(3)
            ?.joinToString(",")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

private fun forwardGeocodeQuery(context: Context, query: String): GeocodedPlace? {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&countrycodes=bo&limit=1&accept-language=es&q=$encoded"
    val body = httpGetString(url)
    if (!body.isNullOrBlank()) {
        val parsed = runCatching {
            val arr = JSONArray(body)
            if (arr.length() == 0) return@runCatching null
            val item = arr.getJSONObject(0)
            val lat = item.getString("lat").toDouble()
            val lng = item.getString("lon").toDouble()
            val label = item.optString("display_name", query)
                .split(",")
                .take(3)
                .joinToString(",")
                .trim()
                .ifBlank { query }
            GeocodedPlace(lat, lng, label)
        }.getOrNull()
        return parsed ?: fallbackForwardGeocode(context, query)
    }
    return fallbackForwardGeocode(context, query)
}

@Suppress("DEPRECATION")
private fun fallbackForwardGeocode(context: Context, query: String): GeocodedPlace? {
    return runCatching {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale("es", "BO"))
        val list = geocoder.getFromLocationName("$query, Bolivia", 1)
        val first = list?.firstOrNull() ?: return null
        val label = first.getAddressLine(0)
            ?.split(",")
            ?.take(3)
            ?.joinToString(",")
            ?.trim()
            ?.ifBlank { query }
            ?: query
        GeocodedPlace(first.latitude, first.longitude, label)
    }.getOrNull()
}
