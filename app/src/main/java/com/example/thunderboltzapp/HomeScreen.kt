package com.example.thunderboltzapp

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun HomeScreen(
    bikeId: String,
    onNavigateToDashboard: () -> Unit,
    onLocateClick: () -> Unit // Link to the new Map screen
) {
    val db = FirebaseFirestore.getInstance()
    var batteryLevel by remember { mutableDoubleStateOf(0.0) }
    val bikeRef = db.collection("Bikes").document(bikeId)

    LaunchedEffect(bikeId) {
        bikeRef.addSnapshotListener { snap, _ ->
            if (snap != null && snap.exists()) {
                batteryLevel = snap.getDouble("Battry") ?: 0.0
            }
        }
    }

    // Breathing animation for the logo
    val infiniteTransition = rememberInfiniteTransition(label = "logo_breath")
    val logoScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = ""
    )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF010208))) {

        // --- ENHANCED DENSE CIRCUIT BACKGROUND ---
        CircuitBackground()

        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- HEADER ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("THUNDERBOLTZ", color = Color.White, fontWeight = FontWeight.Black, letterSpacing = 6.sp, fontSize = 14.sp)
                    Text("ACTIVE ID: $bikeId", color = Color(0xFF00D2FF).copy(0.6f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                Surface(
                    color = Color.White.copy(0.05f),
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(0.5.dp, Color.White.copy(0.2f))
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ModernBatteryIcon(level = batteryLevel.toInt())
                        Spacer(Modifier.width(10.dp))
                        Text("${batteryLevel.toInt()}%", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }

            // --- LARGE BIKE LOGO ---
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1.8f)) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth(0.95f * logoScale) // Applied breathing animation
                        .aspectRatio(1f),
                    contentScale = ContentScale.Fit
                )
            }

            // --- NAVIGATION TILES ---
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TechTile(
                    label = "LOCATE",
                    icon = Icons.Default.LocationOn,
                    modifier = Modifier.weight(1f),
                    onClick = onLocateClick // Connected the navigation logic
                )

                TechTile(
                    label = "DRIVE",
                    icon = null,
                    isPrimary = true,
                    modifier = Modifier.weight(1.2f),
                    onClick = onNavigateToDashboard
                )
            }
        }
    }
}

@Composable
fun CircuitBackground() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cyan = Color(0xFF00D2FF)

        fun drawTrace(start: Offset, points: List<Offset>, alpha: Float = 0.12f, weight: Float = 1.2f) {
            val path = Path().apply {
                moveTo(start.x, start.y)
                points.forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, cyan, alpha = alpha, style = Stroke(weight.dp.toPx()))
            drawCircle(cyan, radius = 2.dp.toPx(), center = start, alpha = alpha * 2)
            drawCircle(cyan, radius = 2.dp.toPx(), center = points.last(), alpha = alpha * 2)
        }

        // 1. TOP-LEVEL CIRCUITRY
        drawTrace(Offset(0f, 100f), listOf(Offset(100f, 100f), Offset(150f, 50f)))
        drawTrace(Offset(size.width, 130f), listOf(Offset(size.width - 120f, 130f), Offset(size.width - 180f, 190f)))

        // 2. CENTRAL UNDER-IMAGE BUS (DENSE VERTICALS)
        val center = size.width / 2
        for (i in -2..2) {
            val xOffset = i * 25f
            drawTrace(
                Offset(center + xOffset, size.height * 0.45f),
                listOf(Offset(center + xOffset, size.height * 0.75f)),
                alpha = 0.06f
            )
        }

        // 3. HORIZONTAL DATA RAILS (BELOW IMAGE)
        drawTrace(Offset(size.width * 0.15f, size.height * 0.72f), listOf(Offset(size.width * 0.85f, size.height * 0.72f)), alpha = 0.08f)
        drawTrace(Offset(size.width * 0.25f, size.height * 0.74f), listOf(Offset(size.width * 0.75f, size.height * 0.74f)), alpha = 0.08f)

        // 4. BRANCHING TRACES FOR TILES
        // Left Tile Support
        drawTrace(
            Offset(center - 100f, size.height * 0.74f),
            listOf(Offset(center - 150f, size.height * 0.85f), Offset(100f, size.height * 0.85f)),
            alpha = 0.1f
        )
        // Right Tile Support
        drawTrace(
            Offset(center + 100f, size.height * 0.74f),
            listOf(Offset(center + 150f, size.height * 0.85f), Offset(size.width - 100f, size.height * 0.85f)),
            alpha = 0.1f
        )

        // 5. BOTTOM EDGE CONNECTORS
        for (i in 0..10) {
            val x = (size.width / 11) * i
            drawLine(cyan, Offset(x, size.height), Offset(x, size.height - 30f), strokeWidth = 1.dp.toPx(), alpha = 0.07f)
        }

        // 6. SIDE FLANK TRACES
        drawTrace(Offset(0f, size.height * 0.6f), listOf(Offset(60f, size.height * 0.6f), Offset(100f, size.height * 0.65f)))
        drawTrace(Offset(size.width, size.height * 0.6f), listOf(Offset(size.width - 60f, size.height * 0.6f), Offset(size.width - 100f, size.height * 0.65f)))
    }
}

@Composable
fun ModernBatteryIcon(level: Int) {
    val infiniteTransition = rememberInfiniteTransition(label = "")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = ""
    )

    Canvas(modifier = Modifier.size(width = 28.dp, height = 14.dp)) {
        val color = when {
            level > 50 -> Color(0xFF00FF66)
            level > 20 -> Color(0xFFFFD600)
            else -> Color(0xFFFF3B30)
        }

        drawRoundRect(
            color = Color.White.copy(alpha = 0.3f),
            size = Size(size.width - 4.dp.toPx(), size.height),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(1.5.dp.toPx())
        )

        val activeSegments = (level / 33.3f).toInt().coerceAtMost(3)
        for (i in 0 until activeSegments) {
            drawRoundRect(
                color = color,
                alpha = if (level <= 20) pulse else 1f,
                topLeft = Offset(2.dp.toPx() + (i * 7.5.dp.toPx()), 2.5.dp.toPx()),
                size = Size(6.dp.toPx(), size.height - 5.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx())
            )
        }
    }
}

@Composable
fun TechTile(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, modifier: Modifier, isPrimary: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(75.dp),
        color = if (isPrimary) Color(0xFF00D2FF).copy(0.12f) else Color.White.copy(0.04f),
        border = BorderStroke(1.dp, if (isPrimary) Color(0xFF00D2FF).copy(0.4f) else Color.White.copy(0.1f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPrimary) DashboardIcon(Color(0xFF00D2FF))
            else icon?.let { Icon(it, null, tint = Color.White, modifier = Modifier.size(20.dp)) }

            Spacer(Modifier.width(12.dp))
            Text(label, color = if (isPrimary) Color(0xFF00D2FF) else Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 13.sp)
        }
    }
}

@Composable
fun DashboardIcon(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        drawArc(color, 160f, 220f, false, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        drawLine(color, center, Offset(center.x + 6.dp.toPx(), center.y - 4.dp.toPx()), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    }
}