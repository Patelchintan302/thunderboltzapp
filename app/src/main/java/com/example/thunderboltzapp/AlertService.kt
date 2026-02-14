package com.example.thunderboltzapp

import android.app.*
import android.content.*
import android.net.Uri
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class AlertService : Service() {
    private var snapshotListener: ListenerRegistration? = null
    private val db = FirebaseFirestore.getInstance()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()

        val notification = NotificationCompat.Builder(this, "VEHICLE_ALERTS")
            .setContentTitle("ThunderBoltz Security Active")
            .setContentText("Monitoring your EV for alerts...")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        startForeground(1, notification)

        setupBikeListener()

        return START_STICKY
    }

    private fun setupBikeListener() {
        snapshotListener?.remove()

        // 1. Get the Serial Code directly from SharedPreferences
        val sharedPref = getSharedPreferences("BikePrefs", Context.MODE_PRIVATE)
        val bikeId = sharedPref.getString("last_bike_id", null)

        if (bikeId == null) {
            Log.d("AlertService", "No Bike ID found. Waiting for pairing...")
            return
        }

        Log.d("AlertService", "Multi-device listening active for: $bikeId")

        // 2. Listen to the specific document (Direct Access)
        // This allows multiple phones to watch the same bike simultaneously
        snapshotListener = db.collection("Bikes").document(bikeId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("AlertService", "Firestore Error: ${error.message}")
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val isAlertActive = snapshot.getBoolean("Alert") ?: false

                    if (isAlertActive) {
                        Log.d("AlertService", "🚨 ALERT DETECTED for $bikeId")
                        makeEmergencyCall()
                        // Reset flag so it doesn't loop
                        snapshot.reference.update("Alert", false)
                    }
                }
            }
    }

    private fun makeEmergencyCall() {
        try {
            val sharedPref = getSharedPreferences("BikePrefs", Context.MODE_PRIVATE)
            val number = sharedPref.getString("emergency_contact", "108") ?: "108"

            val intent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$number")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e("AlertService", "Call failed. Check permissions: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "VEHICLE_ALERTS",
                "Vehicle Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        snapshotListener?.remove()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}