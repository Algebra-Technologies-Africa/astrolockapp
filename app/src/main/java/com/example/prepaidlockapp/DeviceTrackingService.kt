package com.example.prepaidlockapp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DeviceTrackingService : Service() {
    private val trackingScope = CoroutineScope(Dispatchers.IO)
    private var trackingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundService()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startTracking()
        return START_STICKY
    }

    private fun startForegroundService() {
        val notification = NotificationCompat.Builder(this, "device_tracking_channel")
            .setContentTitle("Device Tracking Active")
            .setContentTitle("Monitoring device location and status")
//            .setSmallIcon(R.drawable.ic_tracking)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(1, notification)
    }

    private fun startTracking() {
        trackingJob = trackingScope.launch {
            while (true) {
                try {
                    // Track device every 15 minutes
                    BackendApiService.trackDevice(this@DeviceTrackingService)

                    // Verify SIM card every 5 minutes
                    val simVerification = BackendApiService.verifySIMCard(this@DeviceTrackingService)
                    if (simVerification.getBoolean("device_blocked")) {
                        // Block device if SIM/IMEI changed
                        blockDevice()
                    }

                    delay(5 * 60 * 1000) // 5 minutes
                } catch (e: Exception) {
                    Log.e("TrackingService", "Tracking error: ${e.message}")
                    delay(30 * 1000) // Wait 30 seconds before retry
                }
            }
        }
    }

    private fun blockDevice() {
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("is_unlocked", false).apply()

        // Show lock screen or take other blocking actions
        val intent = Intent(this, LockActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        super.onDestroy()
    }
}