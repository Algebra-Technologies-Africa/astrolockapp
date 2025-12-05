package com.example.prepaidlockapp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class ExpiryMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val checkInterval = 60000L // Check every 1 minute

    private val checkRunnable = object : Runnable {
        override fun run() {
            checkExpiry()
            handler.postDelayed(this, checkInterval)
        }
    }

    override fun onCreate() {
        super.onCreate()
        handler.post(checkRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun checkExpiry() {
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)

        if (isPermanentUnlock) {
            // Permanently unlocked, stop monitoring
            stopSelf()
            return
        }

        val expiryTimestamp = prefs.getLong("expiry_timestamp", 0)
        val currentTime = System.currentTimeMillis()

        if (currentTime >= expiryTimestamp && expiryTimestamp > 0) {
            // Time expired! Lock the device
            prefs.edit().apply {
                putBoolean("is_unlocked", false)
                putInt("days_remaining", 0)
                apply()
            }

            // Start lock service
            val lockServiceIntent = Intent(this, LockMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(lockServiceIntent)
            } else {
                startService(lockServiceIntent)
            }

            // Show lock screen
            val lockIntent = Intent(this, LockActivity::class.java)
            lockIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(lockIntent)

            stopSelf()
        }
    }
}