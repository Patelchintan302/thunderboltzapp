package com.example.thunderboltzapppackage

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun DashboardScreen(bikeId: String) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val view = LocalView.current
    val bikeRef = db.collection("Bikes").document(bikeId)

    DisposableEffect(Unit) {
        val activity = context as? Activity
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    var headlightOn by remember { mutableStateOf(false) }
    var engineStarted by remember { mutableStateOf(false) }
    var leftOn by remember { mutableStateOf(false) }
    var rightOn by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(bikeId) {
        bikeRef.addSnapshotListener { snapshot, _ ->
            if (snapshot != null && snapshot.exists()) {
                headlightOn = snapshot.getBoolean("Headlight") ?: false
                engineStarted = snapshot.getBoolean("EngineOnOff") ?: false
                leftOn = snapshot.getBoolean("LeftIndicator") ?: false
                rightOn = snapshot.getBoolean("RightIndicator") ?: false
            }
        }
    }

    val targetBgColor = if (headlightOn) Color(0xFF1E293B).copy(alpha = 0.8f) else Color(0xFF020617)
    val animatedBgColor by animateColorAsState(targetValue = targetBgColor, animationSpec = tween(1000), label = "")
    val bgGradient = Brush.verticalGradient(
        colors = if (headlightOn) listOf(animatedBgColor, Color(0xFF333311)) else listOf(Color(0xFF020617), Color(0xFF0F172A))
    )

    if (showConfirmDialog) {
        EngineConfirmDialog(isTurningOn = !engineStarted, onConfirm = {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            bikeRef.update("EngineOnOff", !engineStarted)
            showConfirmDialog = false
        }, onDismiss = { showConfirmDialog = false })
    }

    Box(modifier = Modifier.fillMaxSize().background(bgGradient)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 30.dp).graphicsLayer(alpha = if (engineStarted) 1f else 0.4f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Box(modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)).padding(16.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        HeadlightIcon(isOn = headlightOn) {
                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            bikeRef.update("Headlight", !headlightOn)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            IndicatorIcon("◀", "LEFT", leftOn) {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                bikeRef.update("LeftIndicator", !leftOn)
                            }
                            IndicatorIcon("▶", "RIGHT", rightOn) {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                bikeRef.update("RightIndicator", !rightOn)
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    StartStopButton(isStarted = engineStarted) { showConfirmDialog = true }
                    Text("ENGINE ON/OFF", fontSize = 10.sp, color = Color.White.copy(alpha = 0.3f), fontWeight = FontWeight.Bold)
                }
            }

            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                SpeedDisplay(size = 320.dp, isEngineOn = engineStarted, bikeId = bikeId)
            }

            Column(modifier = Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                StatusCard(label = "BATTERY STATUS", width = 200.dp) { BatteryModule(bikeId) }
                StatusCard(label = "SMOKE SENSOR", width = 120.dp) { SmokeModule(bikeId) }
            }
        }
    }
}

@Composable
fun SpeedDisplay(size: Dp, isEngineOn: Boolean, bikeId: String) {
    val db = FirebaseFirestore.getInstance()
    val bikeRef = db.collection("Bikes").document(bikeId)
    var speedValue by remember { mutableDoubleStateOf(0.0) }
    var maxSpeedAchieved by remember { mutableDoubleStateOf(0.0) }
    var distanceValue by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(isEngineOn, bikeId) {
        if (!isEngineOn) {
            speedValue = 0.0
            distanceValue = 0.0
            maxSpeedAchieved = 0.0
            bikeRef.update("Distance", 0.0)
        } else {
            bikeRef.addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val currentRawSpeed = (snapshot.get("Speed") as? Number)?.toDouble() ?: 0.0
                    speedValue = currentRawSpeed
                    if (currentRawSpeed > maxSpeedAchieved) maxSpeedAchieved = currentRawSpeed
                    distanceValue = (snapshot.get("Distance") as? Number)?.toDouble() ?: 0.0
                }
            }
        }
    }

    Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.size(size)) {
        SemiCircleSpeedGauge(speedValue, 150.0, size)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.offset(y = (-size.value / 12).dp)) {
            Text(text = if (isEngineOn) speedValue.toInt().toString() else "OFF", fontSize = (size.value / 3).sp, fontWeight = FontWeight.Black, color = if (isEngineOn) Color.White else Color.Gray)
            Text(text = "KM/H", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.background(Color.Black.copy(0.5f), RoundedCornerShape(16.dp)).border(1.5.dp, Color.White.copy(0.2f), RoundedCornerShape(16.dp)).padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("DISTANCE", fontSize = 10.sp, color = Color(0xFF00D2FF), fontWeight = FontWeight.Bold)
                    Text(text = String.format("%.1f km", distanceValue), fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
                Box(modifier = Modifier.width(1.5.dp).height(35.dp).background(Color.White.copy(0.2f)))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TOP SPEED", fontSize = 10.sp, color = Color(0xFF00FF66), fontWeight = FontWeight.Bold)
                    Text(text = "${maxSpeedAchieved.toInt()} km/h", fontSize = 20.sp, color = Color(0xFF00FF66), fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun BatteryModule(bikeId: String) {
    val db = FirebaseFirestore.getInstance()
    val bikeRef = db.collection("Bikes").document(bikeId)
    var batteryVal by remember { mutableDoubleStateOf(0.0) }
    var tempVal by remember { mutableDoubleStateOf(0.0) }
    val calculatedRange = (batteryVal / 100.0) * 80.0

    LaunchedEffect(bikeId) {
        bikeRef.addSnapshotListener { snapshot, _ ->
            if (snapshot != null && snapshot.exists()) {
                batteryVal = (snapshot.get("Battry") as? Number)?.toDouble() ?: 0.0
                tempVal = (snapshot.get("BattryTemp") as? Number)?.toDouble() ?: 0.0
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(contentAlignment = Alignment.Center) {
            val color = when { batteryVal <= 15 -> Color(0xFFF56662); batteryVal <= 30 -> Color(0xFFE7DA69); else -> Color(0xFF00FF66) }
            CircleBattryGauge(batteryVal, 65.dp, color)
            Text("${batteryVal.toInt()}%", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Thermostat, null, tint = if (tempVal > 55) Color.Red else Color.Cyan, modifier = Modifier.size(16.dp))
                Text("${tempVal.toInt()}°C", color = Color.White, fontSize = 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.EvStation, null, tint = Color(0xFF00FF66), modifier = Modifier.size(16.dp))
                Text("${String.format("%.1f", calculatedRange)} km", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun SmokeModule(bikeId: String) {
    val db = FirebaseFirestore.getInstance()
    val bikeRef = db.collection("Bikes").document(bikeId)
    var smokeAlert by remember { mutableStateOf(false) }
    val infiniteTransition = rememberInfiniteTransition(label = "")
    val alpha by infiniteTransition.animateFloat(1f, 0.3f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "")

    LaunchedEffect(bikeId) {
        bikeRef.addSnapshotListener { snapshot, _ ->
            if (snapshot != null && snapshot.exists()) {
                smokeAlert = snapshot.getBoolean("SmokeAlert") ?: false
            }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Air, null, tint = if (smokeAlert) Color.Red else Color.White.copy(0.4f), modifier = Modifier.size(35.dp).graphicsLayer(alpha = if (smokeAlert) alpha else 1f))
        Text(text = if (smokeAlert) "DANGER" else "NORMAL", fontSize = 12.sp, color = if (smokeAlert) Color.Red else Color(0xFF00FF66), fontWeight = FontWeight.Black)
    }
}

// ... All remaining Helper Drawing functions (SemiCircleSpeedGauge, CircleBattryGauge, etc.) remain identical to your UI design.
@Composable
fun StatusCard(label: String, width: Dp, content: @Composable () -> Unit) {
    Box(modifier = Modifier.size(width = width, height = 135.dp).background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(24.dp)).border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.3f), letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 10.dp))
            content()
        }
    }
}

@Composable
fun HeadlightIcon(isOn: Boolean, onClick: () -> Unit) {
    val color = if (isOn) Color(0xFF00D2FF) else Color.White.copy(alpha = 0.2f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Canvas(modifier = Modifier.size(40.dp)) {
            val strokeWidth = 2.5.dp.toPx()
            val housingPath = Path().apply {
                moveTo(size.width * 0.45f, size.height * 0.25f)
                quadraticBezierTo(size.width * 0.85f, size.height * 0.25f, size.width * 0.85f, size.height * 0.5f)
                quadraticBezierTo(size.width * 0.85f, size.height * 0.75f, size.width * 0.45f, size.height * 0.75f)
                lineTo(size.width * 0.45f, size.height * 0.25f)
                close()
            }
            drawPath(housingPath, color, style = Stroke(strokeWidth, cap = StrokeCap.Round))
            listOf(0.35f to 0.42f, 0.50f to 0.50f, 0.65f to 0.58f).forEach { (yS, yE) ->
                drawLine(color, Offset(size.width * 0.1f, size.height * yS), Offset(size.width * 0.35f, size.height * yE), strokeWidth, StrokeCap.Round)
            }
        }
        Text("LIGHTS", fontSize = 8.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun IndicatorIcon(arrow: String, label: String, isActive: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "")
    val alpha by transition.animateFloat(1f, 0.2f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "")
    val color = if (isActive) Color(0xFF00FF66) else Color.White.copy(alpha = 0.15f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Text(text = arrow, fontSize = 42.sp, style = androidx.compose.ui.text.TextStyle(color = color, shadow = if (isActive) Shadow(Color(0xFF00FF66), blurRadius = 25f) else null), modifier = Modifier.graphicsLayer(alpha = if (isActive) alpha else 1f))
        Text(label, fontSize = 8.sp, color = color, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun StartStopButton(isStarted: Boolean, onToggle: () -> Unit) {
    val color = if (isStarted) Color(0xFFF56662) else Color(0xFF00FF66)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(65.dp).background(color.copy(alpha = 0.1f), CircleShape).border(2.dp, color, CircleShape).clip(CircleShape).clickable { onToggle() }) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val stroke = 3.dp.toPx()
            drawArc(color, 300f, 300f, false, style = Stroke(stroke, cap = StrokeCap.Round), topLeft = Offset(0f, 0f), size = Size(size.width, size.height))
            drawLine(color, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height / 2.2f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun SemiCircleSpeedGauge(speed: Double, maxSpeed: Double, size: Dp) {
    val sweep = ((speed / maxSpeed).coerceIn(0.0, 1.0) * 180).toFloat()
    val animatedSweep by animateFloatAsState(sweep, tween(800), label = "")
    Canvas(modifier = Modifier.size(size)) {
        val stroke = 10.dp.toPx()
        val radius = size.toPx() / 2 - stroke
        val arcSize = Size(size.toPx() - stroke, size.toPx() - stroke)
        drawArc(Color.White.copy(alpha = 0.05f), 180f, 180f, false, style = Stroke(stroke, cap = StrokeCap.Round), size = arcSize, topLeft = Offset(stroke/2, stroke/2))
        drawArc(Brush.horizontalGradient(listOf(Color(0xFF00D2FF), Color(0xFF00FF66), Color.Red)), 180f, animatedSweep, false, style = Stroke(stroke, cap = StrokeCap.Round), size = arcSize, topLeft = Offset(stroke/2, stroke/2))
        for (i in 0..40) {
            val deg = 180f + (i.toFloat() / 40 * 180f)
            val rad = Math.toRadians(deg.toDouble())
            val isMajor = i % 5 == 0
            val isRed = deg >= 180f + (120f / 150f * 180f)
            val len = if (isMajor) 18.dp.toPx() else 10.dp.toPx()
            val tColor = when {
                (deg - 180f) <= animatedSweep && isRed -> Color.Red
                (deg - 180f) <= animatedSweep -> Color(0xFF00FF66)
                isRed -> Color.Red.copy(0.2f)
                else -> Color.White.copy(0.2f)
            }
            drawLine(tColor, Offset((size.toPx()/2 + (radius-10.dp.toPx()) * Math.cos(rad)).toFloat(), (size.toPx()/2 + (radius-10.dp.toPx()) * Math.sin(rad)).toFloat()), Offset((size.toPx()/2 + (radius-10.dp.toPx()-len) * Math.cos(rad)).toFloat(), (size.toPx()/2 + (radius-10.dp.toPx()-len) * Math.sin(rad)).toFloat()), if (isMajor) 3.5.dp.toPx() else 1.5.dp.toPx())
        }
    }
}

@Composable
fun CircleBattryGauge(battry: Double, size: Dp, color: Color) {
    val sweep = ((battry / 100.0).coerceIn(0.0, 1.0) * 360).toFloat()
    val animatedSweep by animateFloatAsState(sweep, tween(800), label = "")
    Canvas(modifier = Modifier.size(size)) {
        val stroke = 6.dp.toPx()
        drawArc(Color.White.copy(alpha = 0.05f), 270f, 360f, false, style = Stroke(stroke))
        drawArc(color, 270f, animatedSweep, false, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

@Composable
fun EngineConfirmDialog(isTurningOn: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)), modifier = Modifier.padding(16.dp)) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isTurningOn) "Start Engine?" else "Stop Engine?", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("Cancel") }
                    Button(onClick = onConfirm, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (isTurningOn) Color(0xFF00FF66) else Color(0xFFF56662))) { Text("Confirm", color = Color.Black) }
                }
            }
        }
    }
}