package com.example.thunderboltzapp

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun StatusScreen(bikeId: String, onLogout: () -> Unit) {
    val db = FirebaseFirestore.getInstance()
    val docRef = db.collection("Bikes").document(bikeId)
    val context = LocalContext.current
    val cyanColor = Color(0xFF00E5FF)

    // --- PERSISTENCE & FOCUS ---
    val sharedPref = remember { context.getSharedPreferences("BikePrefs", Context.MODE_PRIVATE) }
    var emergencyNumber by remember {
        mutableStateOf(sharedPref.getString("emergency_contact", "108") ?: "108")
    }
    var isEditing by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // --- FIRESTORE STATE ---
    var batteryLevel by remember { mutableDoubleStateOf(0.0) }
    val batteryHealthHistory = remember { mutableStateListOf<Float>() }

    // Fixed values as per your requirement
    val volt = 72.0
    val current = 30.0

    var temp by remember { mutableDoubleStateOf(0.0) }
    var distance by remember { mutableDoubleStateOf(0.0) }
    var engineOn by remember { mutableStateOf(false) }
    var headlight by remember { mutableStateOf(false) }
    var leftIndicator by remember { mutableStateOf(false) }
    var rightIndicator by remember { mutableStateOf(false) }
    var smokeAlert by remember { mutableStateOf(false) }

    val calculatedRange = (batteryLevel / 100.0) * 80.0
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    // --- KEYBOARD CONTROL ---
    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    // --- ANIMATIONS ---
    val animatedBattery by animateFloatAsState(
        targetValue = batteryLevel.toFloat(),
        animationSpec = tween(1500, easing = FastOutSlowInEasing), label = ""
    )
    val infinitePulse = rememberInfiniteTransition(label = "")
    val pulseAlpha by infinitePulse.animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000), RepeatMode.Reverse), label = ""
    )

    // --- FIRESTORE LISTENER ---
    LaunchedEffect(bikeId) {
        docRef.addSnapshotListener { snap, _ ->
            snap?.let {
                batteryLevel = it.getDouble("Battry") ?: 0.0
                temp = it.getDouble("BattryTemp") ?: 0.0
                smokeAlert = it.getBoolean("SmokeAlert") ?: false
                distance = it.getDouble("Distance") ?: 0.0
                engineOn = it.getBoolean("EngineOnOff") ?: false
                headlight = it.getBoolean("Headlight") ?: false
                leftIndicator = it.getBoolean("LeftIndicator") ?: false
                rightIndicator = it.getBoolean("RightIndicator") ?: false

                val healthData = it.get("BattryHealth") as? List<*>
                healthData?.let { list ->
                    batteryHealthHistory.clear()
                    batteryHealthHistory.addAll(list.map { item -> (item as? Number)?.toFloat() ?: 0f })
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF010208))) {
        // Warning Glow for Smoke
        if (smokeAlert) {
            Box(modifier = Modifier.fillMaxWidth().height(200.dp).blur(60.dp).background(Brush.verticalGradient(listOf(Color.Red.copy(0.3f), Color.Transparent))))
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // HEADER
            Row(modifier = Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column {
                    Text("CONNECTED VEHICLE", color = Color.White.copy(0.4f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(bikeId, color = cyanColor, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Icon(Icons.Default.Verified, null, tint = cyanColor, modifier = Modifier.size(24.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 1. BATTERY STATUS
            AnimatedVisibility(visible = visible, enter = slideInVertically { 50 } + fadeIn()) {
                Column {
                    Text("BATTERY STATUS", color = Color.White.copy(0.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${animatedBattery.toInt()}", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black)
                        Text("%", color = cyanColor, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp, start = 4.dp))
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(0.05f), CircleShape)) {
                        Box(Modifier.fillMaxWidth(fraction = (animatedBattery / 100f).coerceIn(0f, 1f)).fillMaxHeight().background(cyanColor, CircleShape))
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 2. HEALTH GRAPH
            AnimatedVisibility(visible = visible, enter = slideInVertically { 50 } + fadeIn(tween(600, 200))) {
                Column {
                    Text("BATTERY HEALTH ANALYSIS", color = Color.White.copy(0.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(modifier = Modifier.graphicsLayer { alpha = pulseAlpha }) {
                        CyanPointyGraph(data = batteryHealthHistory, accentColor = cyanColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 3. EMERGENCY CONFIGURATION
            AnimatedVisibility(visible = visible, enter = slideInVertically { 50 } + fadeIn(tween(600, 300))) {
                Column {
                    Text("EMERGENCY SETTINGS", color = Color.White.copy(0.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = Color.White.copy(0.03f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(0.08f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PhoneCallback, contentDescription = null, tint = cyanColor, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text("Emergency Contact", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                TextButton(
                                    onClick = {
                                        if (isEditing) {
                                            sharedPref.edit().putString("emergency_contact", emergencyNumber).apply()
                                            keyboardController?.hide()
                                            triggerVibration(context)
                                        }
                                        isEditing = !isEditing
                                    }
                                ) {
                                    Text(
                                        text = if (isEditing) "SAVE" else "EDIT",
                                        color = if (isEditing) Color.Green else cyanColor,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = emergencyNumber,
                                onValueChange = { if (isEditing) emergencyNumber = it },
                                enabled = isEditing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                                placeholder = { Text("Enter number (e.g. 108)", color = Color.Gray) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    disabledTextColor = Color.White.copy(0.7f),
                                    focusedBorderColor = cyanColor,
                                    unfocusedBorderColor = Color.White.copy(0.1f),
                                    disabledBorderColor = Color.White.copy(0.05f),
                                    cursorColor = cyanColor
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 4. TELEMETRY
            AnimatedVisibility(visible = visible, enter = slideInVertically { 50 } + fadeIn(tween(600, 400))) {
                Column {
                    Text("CORE TELEMETRY", color = Color.White.copy(0.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Smoke alert (System Alert removed)
                    AlertMetricRow("Smoke Sensor", smokeAlert, Icons.Default.Air)

                    MetricRow("Estimated Range", "${String.format("%.1f", calculatedRange)} km", Color(0xFF00D2FF), Icons.Default.Explore)
                    MetricRow("Battery Temp", "$temp °C", if (temp > 50) Color.Red else Color(0xFFFFB800), Icons.Default.DeviceThermostat)
                    MetricRow("Odometer", "$distance km", Color.White, Icons.Default.Route)

                    // Fixed Values for Voltage and Current
                    MetricRow("Voltage", "72.0 V", Color.White, Icons.Default.ElectricMeter)
                    MetricRow("Current", "30.0 A", cyanColor, Icons.Default.FlashOn)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 5. CONTROLS
            AnimatedVisibility(visible = visible, enter = slideInVertically { 50 } + fadeIn(tween(600, 600))) {
                Column {
                    Text("SYSTEM CONTROLS", color = Color.White.copy(0.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    ControlTile("ENGINE POWER", engineOn, Modifier.fillMaxWidth(), Icons.Default.PowerSettingsNew, Icons.Default.Settings, true, false, cyanColor) { triggerVibration(context); docRef.update("EngineOnOff", !engineOn) }
                    Spacer(modifier = Modifier.height(16.dp))
                    ControlTile("HEADLIGHT", headlight, Modifier.fillMaxWidth(), Icons.Default.Lightbulb, Icons.Default.FlashlightOn, false, false, cyanColor) { triggerVibration(context); docRef.update("Headlight", !headlight) }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
                        ControlTile("LEFT TURN", leftIndicator, Modifier.weight(1f), Icons.Default.ArrowBack, Icons.Default.ChevronLeft, false, true, cyanColor) { triggerVibration(context); docRef.update("LeftIndicator", !leftIndicator) }
                        ControlTile("RIGHT TURN", rightIndicator, Modifier.weight(1f), Icons.Default.ArrowForward, Icons.Default.ChevronRight, false, true, cyanColor) { triggerVibration(context); docRef.update("RightIndicator", !rightIndicator) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // LOGOUT
            Button(
                onClick = {
                    triggerVibration(context)
                    sharedPref.edit().remove("last_bike_id").apply()
                    FirebaseAuth.getInstance().signOut()
                    onLogout()
                },
                modifier = Modifier.fillMaxWidth().height(55.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(0.1f)),
                border = BorderStroke(1.dp, Color.Red.copy(0.5f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Logout, null, tint = Color.Red, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("UNPAIR & LOGOUT", color = Color.Red, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(140.dp))
        }
    }
}

// --- HELPER COMPOSABLES ---

@Composable
fun ControlTile(
    label: String, active: Boolean, modifier: Modifier,
    iconOff: ImageVector, iconOn: ImageVector,
    isEngine: Boolean = false, isBlinker: Boolean = false,
    cyanColor: Color, onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "tile_anim")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "rotation"
    )
    val blinkAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "blink"
    )

    Box(
        modifier = modifier.height(90.dp).clip(RoundedCornerShape(12.dp))
            .background(if (active) cyanColor.copy(0.12f) else Color(0xFF121416))
            .border(width = if (active) 2.dp else 1.dp, color = if (active) cyanColor else Color.White.copy(0.15f), shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(modifier = Modifier.width(24.dp).height(4.dp).background(if (active) cyanColor else Color.White.copy(0.1f), CircleShape).then(if (active) Modifier.blur(6.dp) else Modifier))
                Icon(
                    imageVector = if (active) iconOn else iconOff,
                    contentDescription = null,
                    tint = if (active) cyanColor else Color.White.copy(0.4f),
                    modifier = Modifier.size(24.dp).graphicsLayer {
                        if (isEngine && active) rotationZ = rotation
                        if (isBlinker && active) alpha = blinkAlpha
                    }
                )
            }
            Column {
                Text(text = label, color = if (active) Color.White else Color.White.copy(0.6f), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Text(text = if (active) "ON" else "OFF", color = if (active) cyanColor else Color.White.copy(0.2f), fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun AlertMetricRow(label: String, isTriggered: Boolean, icon: ImageVector) {
    val infiniteTransition = rememberInfiniteTransition(label = "alert_anim")
    val flashAlpha by infiniteTransition.animateFloat(
        initialValue = 0.1f, targetValue = 0.5f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "flash"
    )
    val backgroundColor = if (isTriggered) Color.Red.copy(flashAlpha) else Color(0xFF111827).copy(0.3f)
    Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), color = backgroundColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, if (isTriggered) Color.Red else Color.White.copy(0.04f))) {
        Row(Modifier.padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = if (isTriggered) Color.Red else Color.Gray, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(label, color = if (isTriggered) Color.Red else Color.Gray, fontSize = 13.sp)
            }
            Text(text = if (isTriggered) "DANGER" else "NORMAL", color = if (isTriggered) Color.Red else Color(0xFF00E5FF), fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun MetricRow(label: String, value: String, accent: Color, icon: ImageVector) {
    Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), color = Color(0xFF111827).copy(0.3f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Color.White.copy(0.04f))) {
        Row(Modifier.padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = accent.copy(0.7f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(label, color = Color.Gray, fontSize = 13.sp)
            }
            Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CyanPointyGraph(data: List<Float>, accentColor: Color) {
    Box(modifier = Modifier.fillMaxWidth().height(100.dp).background(Color.White.copy(0.01f), RoundedCornerShape(8.dp)).border(0.5.dp, Color.White.copy(0.1f), RoundedCornerShape(8.dp)).padding(12.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (data.size < 2) return@Canvas
            val spacing = size.width / (data.size - 1)
            val points = data.mapIndexed { i, v -> Offset(i * spacing, size.height - (v / 100f * size.height)) }
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
            drawPath(path, accentColor.copy(0.1f), style = Stroke(4.dp.toPx()))
            drawPath(path, accentColor, style = Stroke(2.dp.toPx()))
            points.forEach { drawCircle(accentColor, radius = 2.dp.toPx(), center = it) }
        }
    }
}

fun triggerVibration(context: Context) {
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    if (vibrator.hasVibrator()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        } else { @Suppress("DEPRECATION") vibrator.vibrate(40) }
    }
}