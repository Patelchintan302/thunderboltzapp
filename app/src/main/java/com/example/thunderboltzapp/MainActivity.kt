package com.example.thunderboltzapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.thunderboltzapp.ui.theme.ThunderboltzappTheme
import com.example.thunderboltzapppackage.DashboardScreen
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Start the Alert Service immediately
        val serviceIntent = Intent(this, AlertService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        enableEdgeToEdge()
        setContent {
            ThunderboltzappTheme {
                val context = androidx.compose.ui.platform.LocalContext.current
                val auth = FirebaseAuth.getInstance()

                val sharedPref = context.getSharedPreferences("BikePrefs", Context.MODE_PRIVATE)
                val savedBikeId = remember { mutableStateOf(sharedPref.getString("last_bike_id", null)) }

                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                // --- DOUBLE BACK TO EXIT LOGIC ---
                var backPressedTime by remember { mutableLongStateOf(0L) }

                if (currentRoute?.startsWith("home") == true) {
                    BackHandler {
                        if (backPressedTime + 2000 > System.currentTimeMillis()) {
                            finish()
                        } else {
                            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
                            backPressedTime = System.currentTimeMillis()
                        }
                    }
                }

                val startDestination = if (auth.currentUser != null && savedBikeId.value != null) {
                    "home/${savedBikeId.value}"
                } else {
                    "pairing"
                }

                // --- CRITICAL FIX: Add Coarse Location for Android 12+ ---
                val permissionsToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    arrayOf(
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.POST_NOTIFICATIONS,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                } else {
                    arrayOf(
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                }

                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { _ -> }

                LaunchedEffect(Unit) {
                    launcher.launch(permissionsToRequest)
                }

                Scaffold(
                    topBar = {
                        // Immersive feel for map and dashboard
                        if (currentRoute != null &&
                            !currentRoute.startsWith("pairing") &&
                            !currentRoute.startsWith("dashboard") &&
                            !currentRoute.startsWith("locate")) {
                            AppTopBar(currentRoute)
                        }
                    },
                    containerColor = Color(0xFF010208),
                    bottomBar = {
                        if (currentRoute != null &&
                            !currentRoute.startsWith("pairing") &&
                            !currentRoute.startsWith("dashboard") &&
                            !currentRoute.startsWith("locate")) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CyberNavigationBar(navController, savedBikeId.value ?: "")
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("pairing") {
                            PairingScreen { bikeId ->
                                sharedPref.edit().putString("last_bike_id", bikeId).apply()
                                savedBikeId.value = bikeId
                                navController.navigate("home/$bikeId") {
                                    popUpTo("pairing") { inclusive = true }
                                }
                            }
                        }

                        composable(
                            "home/{bikeId}",
                            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val bikeId = backStackEntry.arguments?.getString("bikeId") ?: ""
                            HomeScreen(
                                bikeId = bikeId,
                                onNavigateToDashboard = { navController.navigate("dashboard/$bikeId") },
                                onLocateClick = { navController.navigate("locate/$bikeId") }
                            )
                        }

                        composable(
                            "status/{bikeId}",
                            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val bikeId = backStackEntry.arguments?.getString("bikeId") ?: ""
                            StatusScreen(bikeId = bikeId) {
                                savedBikeId.value = null
                                navController.navigate("pairing") {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }

                        composable(
                            "dashboard/{bikeId}",
                            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val bikeId = backStackEntry.arguments?.getString("bikeId") ?: ""
                            DashboardScreen(bikeId)
                        }

                        composable(
                            "locate/{bikeId}",
                            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val bikeId = backStackEntry.arguments?.getString("bikeId") ?: ""
                            LocateScreen(bikeId = bikeId, onBack = {
                                navController.popBackStack()
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CyberNavigationBar(navController: NavHostController, bikeId: String) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val activeGlow = Color(0xFF00D2FF)
    val dimGlow = Color.White.copy(alpha = 0.05f)

    val borderBrush = if (currentRoute?.startsWith("home") == true) {
        Brush.linearGradient(colors = listOf(activeGlow, dimGlow, dimGlow), start = Offset(0f, 0f), end = Offset(800f, 0f))
    } else {
        Brush.linearGradient(colors = listOf(dimGlow, dimGlow, activeGlow), start = Offset(0f, 0f), end = Offset(800f, 0f))
    }

    Box(contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.width(280.dp).height(70.dp).blur(20.dp).background(Brush.radialGradient(colors = listOf(activeGlow.copy(alpha = 0.2f), Color.Transparent), center = Offset(if (currentRoute?.startsWith("home") == true) 0f else 800f, 100f), radius = 400f), shape = RoundedCornerShape(35.dp)))
        Surface(modifier = Modifier.width(280.dp).height(70.dp), shape = RoundedCornerShape(35.dp), color = Color(0xFF0B1221).copy(alpha = 0.95f), border = BorderStroke(width = 2.dp, brush = borderBrush)) {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {

                CyberNavItem(
                    label = "HOME",
                    icon = Icons.Default.Home,
                    selected = currentRoute?.startsWith("home") == true,
                    onClick = {
                        if (currentRoute?.startsWith("home") == false) {
                            navController.popBackStack("home/$bikeId", inclusive = false)
                        }
                    }
                )

                Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color.White.copy(0.1f)))

                CyberNavItem(
                    label = "STATUS",
                    icon = Icons.Default.Info,
                    selected = currentRoute?.startsWith("status") == true,
                    onClick = {
                        if (currentRoute?.startsWith("status") == false) {
                            navController.navigate("status/$bikeId") {
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(currentRoute: String?) {
    Column {
        CenterAlignedTopAppBar(
            title = {
                Text(
                    text = when {
                        currentRoute?.startsWith("home") == true -> "HOME"
                        currentRoute?.startsWith("status") == true -> "VEHICLE STATUS"
                        else -> "THUNDERBOLTZ"
                    },
                    style = TextStyle(color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp, letterSpacing = 4.sp)
                )
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color(0xFF010208), titleContentColor = Color.White),
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
        )
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(brush = Brush.horizontalGradient(colors = listOf(Color.Transparent, Color(0xFF00D2FF).copy(alpha = 0.5f), Color.Transparent))))
        Box(modifier = Modifier.fillMaxWidth().height(10.dp).blur(15.dp).background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF00D2FF).copy(alpha = 0.1f), Color.Transparent))))
    }
}

@Composable
fun CyberNavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "nav_glow")
    val alphaPulse by infiniteTransition.animateFloat(initialValue = 0.7f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "")
    val tint = if (selected) Color(0xFF00D2FF).copy(alpha = alphaPulse) else Color.White.copy(0.3f)
    Column(modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(if (selected) 26.dp else 22.dp))
        Text(text = label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}