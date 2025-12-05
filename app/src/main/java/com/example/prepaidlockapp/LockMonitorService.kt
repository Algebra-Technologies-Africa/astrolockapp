package com.example.prepaidlockapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class LockMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val checkInterval = 500L

    private val checkRunnable = object : Runnable {
        override fun run() {
            checkAndLock()
            handler.postDelayed(this, checkInterval)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1001, createNotification())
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

    private fun checkAndLock() {
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isUnlocked = prefs.getBoolean("is_unlocked", false)

        if (!isUnlocked) {
            val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val appTasks = activityManager.appTasks

            if (appTasks.isNotEmpty()) {
                val topActivity = appTasks[0].taskInfo.topActivity?.className

                // Allow PaymentActivity to stay open - DON'T lock it
                if (topActivity == "com.example.prepaidlockapp.PaymentActivity") {
                    return // Don't interfere with payment screen
                }

                // If any other activity is on top, bring lock screen back
                if (topActivity != "com.example.prepaidlockapp.LockActivity") {
                    val lockIntent = Intent(this, LockActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(lockIntent)
                }
            }
        } else {
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "prepaid_lock_channel",
                "Device Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitoring device lock status"
                setShowBadge(false)
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val notificationIntent = Intent(this, LockActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "prepaid_lock_channel")
        } else {
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("Prepaid Lock Active")
            .setContentText("Device monitoring enabled")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isUnlocked = prefs.getBoolean("is_unlocked", false)

        if (!isUnlocked) {
            val restartIntent = Intent(this, LockActivity::class.java)
            restartIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(restartIntent)
        }
    }
}




