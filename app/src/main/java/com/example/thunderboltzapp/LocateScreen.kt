package com.example.thunderboltzapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.google.android.gms.location.*
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocateScreen(bikeId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()

    // --- STATE ---
    var bikePos by remember { mutableStateOf<GeoPoint?>(null) }
    var myPos by remember { mutableStateOf<GeoPoint?>(null) }
    var myBearing by remember { mutableStateOf(0f) }
    var routePoints by remember { mutableStateOf<List<GeoPoint>>(emptyList()) }
    var distanceText by remember { mutableStateOf("Calculating Route...") }
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }

    // Color Definition: Deep Dark Blue
    val deepDarkBlue = Color(0xFF002366)
    val techCyan = Color(0xFF00D2FF)

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(context, context.getSharedPreferences("osm", 0))
        Configuration.getInstance().userAgentValue = context.packageName
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    // 1. Listen to Bike
    LaunchedEffect(bikeId) {
        db.collection("Bikes").document(bikeId).addSnapshotListener { snapshot, _ ->
            snapshot?.getGeoPoint("Locate")?.let {
                bikePos = GeoPoint(it.latitude, it.longitude)
            }
        }
    }

    // 2. Listen to My Location
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000).build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let {
                        myPos = GeoPoint(it.latitude, it.longitude)
                        myBearing = it.bearing
                    }
                }
            }
            fusedLocationClient.requestLocationUpdates(request, callback, null)
        }
    }

    // 3. Road Routing
    LaunchedEffect(myPos, bikePos) {
        if (myPos != null && bikePos != null) {
            withContext(Dispatchers.IO) {
                try {
                    val url = "https://router.project-osrm.org/route/v1/driving/" +
                            "${myPos!!.longitude},${myPos!!.latitude};" +
                            "${bikePos!!.longitude},${bikePos!!.latitude}?overview=full&geometries=geojson"
                    val response = URL(url).readText()
                    val json = JSONObject(response)
                    val routes = json.getJSONArray("routes")
                    if (routes.length() > 0) {
                        val route = routes.getJSONObject(0)
                        val distance = route.getDouble("distance")
                        val geometry = route.getJSONObject("geometry")
                        val coordinates = geometry.getJSONArray("coordinates")
                        val points = mutableListOf<GeoPoint>()
                        for (i in 0 until coordinates.length()) {
                            val coord = coordinates.getJSONArray(i)
                            points.add(GeoPoint(coord.getDouble(1), coord.getDouble(0)))
                        }
                        withContext(Dispatchers.Main) {
                            routePoints = points
                            distanceText = if (distance > 1000) String.format("%.2f km", distance / 1000) else "${distance.toInt()} m"
                        }
                    }
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("THUNDER TRACKER", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color(0xFF010208))
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                    }
                },
                update = { mapView ->
                    mapView.overlays.clear()

                    // --- MY MARKER (Much Darker Blue) ---
                    myPos?.let { mPos ->
                        val m = Marker(mapView)
                        m.position = mPos
                        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

                        val originalDrawable = ContextCompat.getDrawable(context, android.R.drawable.ic_menu_compass)
                        originalDrawable?.let {
                            val wrappedDrawable = DrawableCompat.wrap(it).mutate()
                            // Applied much darker blue tint here
                            DrawableCompat.setTint(wrappedDrawable, deepDarkBlue.toArgb())
                            m.icon = wrappedDrawable
                        }

                        m.rotation = -myBearing
                        m.title = "Your Position"
                        mapView.overlays.add(m)
                    }

                    // Bike Marker
                    bikePos?.let { bPos ->
                        val m = Marker(mapView)
                        m.position = bPos
                        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.logo)
                        val scaled = Bitmap.createScaledBitmap(bitmap, 115, 115, false)
                        m.icon = BitmapDrawable(context.resources, scaled)
                        m.title = "Bike"
                        mapView.overlays.add(m)
                    }

                    // Road Polyline
                    if (routePoints.isNotEmpty()) {
                        val line = Polyline(mapView)
                        line.setPoints(routePoints)
                        line.outlinePaint.color = techCyan.toArgb()
                        line.outlinePaint.strokeWidth = 14f
                        mapView.overlays.add(line)

                        val box = BoundingBox.fromGeoPoints(routePoints)
                        mapView.zoomToBoundingBox(box, true, 200)
                    }

                    mapView.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Info Card
            if (myPos != null && bikePos != null) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp),
                    color = Color(0xFF0B1221).copy(0.95f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, deepDarkBlue.copy(0.6f)) // Border matches dark icon
                ) {
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("ESTIMATED DISTANCE", color = Color.White.copy(0.6f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(distanceText, color = techCyan, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}