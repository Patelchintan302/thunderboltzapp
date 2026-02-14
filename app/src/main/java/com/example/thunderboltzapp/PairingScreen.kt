package com.example.thunderboltzapp

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun PairingScreen(onPairSuccess: (String) -> Unit) {
    val context = LocalContext.current
    var serialCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()

    Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .background(Color.White.copy(0.05f), RoundedCornerShape(24.dp))
                .border(1.dp, Color.Cyan.copy(0.2f), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("VEHICLE ACTIVATION", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = serialCode,
                onValueChange = { serialCode = it.uppercase().trim() },
                label = { Text("Serial Code", color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.Cyan)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it.trim() },
                label = { Text("Password", color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.Cyan)
            )

            errorMsg?.let { Text(it, color = Color.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    if (serialCode.isBlank() || password.isBlank()) {
                        errorMsg = "Fields cannot be empty"
                        return@Button
                    }
                    isLoading = true
                    errorMsg = null

                    auth.signInAnonymously().addOnSuccessListener { authResult ->
                        val bikeRef = db.collection("Bikes").document(serialCode)
                        bikeRef.get().addOnSuccessListener { doc ->
                            if (doc.exists()) {
                                val dbPassword = doc.getString("password")
                                if (dbPassword == password) {
                                    // SUCCESS: Save ID and Start Service
                                    completePairing(context, serialCode, onPairSuccess)
                                } else {
                                    errorMsg = "Incorrect password."
                                    isLoading = false
                                }
                            } else {
                                // AUTO-CREATE for new bike
                                val data = hashMapOf(
                                    "password" to password,
                                    "ownerUid" to authResult.user?.uid,
                                    "Alert" to false,
                                    "EngineOnOff" to false,
                                    "Speed" to 0
                                )
                                bikeRef.set(data).addOnSuccessListener {
                                    completePairing(context, serialCode, onPairSuccess)
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D2FF)),
                enabled = !isLoading
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(24.dp))
                else Text("ACTIVATE & DRIVE", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun completePairing(context: Context, bikeId: String, onPairSuccess: (String) -> Unit) {
    val sharedPref = context.getSharedPreferences("BikePrefs", Context.MODE_PRIVATE)
    sharedPref.edit().putString("last_bike_id", bikeId).apply()

    val intent = Intent(context, AlertService::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
    } else {
        context.startService(intent)
    }
    onPairSuccess(bikeId)
}