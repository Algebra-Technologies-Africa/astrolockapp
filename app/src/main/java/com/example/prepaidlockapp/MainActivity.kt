package com.example.prepaidlockapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val TAG = "MainActivity"
    private val PERMISSION_REQUEST_CODE = 1003

    // ✅ All permissions we need
    private val REQUIRED_PERMISSIONS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_PHONE_NUMBERS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
        )
    } else {
        arrayOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_PHONE_NUMBERS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        Log.d(TAG, "🚀 MainActivity started")

        createNotificationChannel()

        // ✅ Check permissions FIRST
        if (!hasAllPermissions()) {
            Log.d(TAG, "❌ Missing permissions, requesting...")
            requestAllPermissions()
            return
        }

        // ✅ Permissions granted, continue with setup
        Log.d(TAG, "✅ All permissions granted!")
        continueSetup()
    }

    private fun continueSetup() {
        ensureUninstallBlocked()
        checkRegistrationStatus()

        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isUnlocked = prefs.getBoolean("is_unlocked", false)
        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)
        val hasRequestedAdmin = prefs.getBoolean("has_requested_admin", false)

        val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, PrepaymentDeviceAdminReceiver::class.java)
        val isAdminActive = devicePolicyManager.isAdminActive(adminComponent)

        if (!isAdminActive && !hasRequestedAdmin) {
            prefs.edit().putBoolean("has_requested_admin", true).apply()

            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            intent.putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "This app requires device admin to manage prepaid lock features."
            )
            startActivityForResult(intent, 1001)
            return
        }

        if (!isUnlocked && !isPermanentUnlock) {
            startLockMonitorService()
            showLockedScreen()
        } else {
            if (!isPermanentUnlock) {
                startService(Intent(this, ExpiryMonitorService::class.java))
            }
            finish()
        }
    }

    // ✅ Check if we have all permissions
    private fun hasAllPermissions(): Boolean {
        val missingPermissions = REQUIRED_PERMISSIONS.filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (missingPermissions.isNotEmpty()) {
            Log.d(TAG, "❌ Missing permissions: ${missingPermissions.joinToString()}")
            return false
        }

        return true
    }

    // ✅ Request all permissions at once
    private fun requestAllPermissions() {
        Log.d(TAG, "📱 Requesting permissions...")

        AlertDialog.Builder(this)
            .setTitle("⚠️ Permissions Required")
            .setMessage(
                "This app needs the following permissions:\n\n" +
                        "✓ Phone State (IMEI, SIM tracking)\n" +
                        "✓ Phone Numbers (device identification)\n" +
                        "✓ Location (lost device recovery)\n" +
                        "✓ Notifications (payment alerts)\n\n" +
                        "These are REQUIRED for prepaid device management and tracking."
            )
            .setPositiveButton("Grant Permissions") { _, _ ->
                ActivityCompat.requestPermissions(
                    this,
                    REQUIRED_PERMISSIONS,
                    PERMISSION_REQUEST_CODE
                )
            }
            .setCancelable(false)
            .show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            PERMISSION_REQUEST_CODE -> {
                val allGranted = grantResults.isNotEmpty() &&
                        grantResults.all { it == PackageManager.PERMISSION_GRANTED }

                if (allGranted) {
                    Log.d(TAG, "✅ All permissions granted!")
                    Toast.makeText(this, "✅ Permissions granted! Setting up...", Toast.LENGTH_SHORT).show()

                    // ✅ Small delay to ensure permissions are registered
                    lifecycleScope.launch {
                        delay(500)
                        continueSetup()
                    }

                } else {
                    Log.w(TAG, "⚠️ Some permissions denied")

                    // Show which permissions were denied
                    val deniedPermissions = permissions.filterIndexed { index, _ ->
                        grantResults[index] != PackageManager.PERMISSION_GRANTED
                    }

                    Log.w(TAG, "❌ Denied: ${deniedPermissions.joinToString()}")

                    AlertDialog.Builder(this)
                        .setTitle("⚠️ Critical Permissions Denied")
                        .setMessage(
                            "The following permissions were denied:\n\n" +
                                    deniedPermissions.joinToString("\n• ", prefix = "• ") +
                                    "\n\nWITHOUT these permissions:\n" +
                                    "❌ Cannot track IMEI/SIM\n" +
                                    "❌ Cannot locate lost device\n" +
                                    "❌ Cannot verify device identity\n\n" +
                                    "The app will NOT work correctly!"
                        )
                        .setPositiveButton("Grant Again") { _, _ ->
                            requestAllPermissions()
                        }
                        .setNegativeButton("Continue (Not Recommended)") { _, _ ->
                            continueSetup()
                        }
                        .setCancelable(false)
                        .show()
                }
            }

            1002 -> {
                if (grantResults.isNotEmpty() && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "⚠️ Notification permission denied!", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun checkRegistrationStatus() {
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isRegistered = prefs.getBoolean("device_registered", false)
        val registrationTime = prefs.getLong("registration_time", 0)

        if (isRegistered && registrationTime > 0) {
            val timeAgo = (System.currentTimeMillis() - registrationTime) / 1000 / 60

            Log.d(TAG, "✅ Device already registered $timeAgo minutes ago")
            Toast.makeText(this, "✅ Device registered $timeAgo min ago", Toast.LENGTH_SHORT).show()

            schedulePeriodicUpdates()
        } else {
            Log.d(TAG, "📝 Device NOT registered, registering now...")
            registerDeviceWithBackend()
        }
    }

    private fun registerDeviceWithBackend() {
        lifecycleScope.launch {
            try {
                Log.d(TAG, "📱 Starting device registration...")

                // ✅ Verify permissions before registering
                if (!hasAllPermissions()) {
                    Log.w(TAG, "⚠️ Missing permissions during registration!")
                    Toast.makeText(
                        this@MainActivity,
                        "⚠️ Missing permissions! Please grant all permissions.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                Toast.makeText(this@MainActivity, "📡 Registering device...", Toast.LENGTH_SHORT).show()

                val success = withContext(Dispatchers.IO) {
                    BackendApiService.registerDevice(this@MainActivity)
                }

                if (success) {
                    val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
                    val deviceId = prefs.getString("device_id", "Unknown")

                    Log.d(TAG, "✅ REGISTRATION SUCCESSFUL!")
                    Log.d(TAG, "📋 Device ID: $deviceId")

                    Toast.makeText(
                        this@MainActivity,
                        "✅ Device registered!\n🔥 Check Postman now! 🔥",
                        Toast.LENGTH_LONG
                    ).show()

                    schedulePeriodicUpdates()

                } else {
                    Log.e(TAG, "❌ REGISTRATION FAILED!")
                    Toast.makeText(
                        this@MainActivity,
                        "❌ Registration failed - check backend",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } catch (e: Exception) {
                Log.e(TAG, "❌ Error: ${e.javaClass.simpleName} - ${e.message}")
                e.printStackTrace()
                Toast.makeText(
                    this@MainActivity,
                    "❌ Error: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun schedulePeriodicUpdates() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            // ✅ Update every 15 minutes
            val updateWork = PeriodicWorkRequestBuilder<DeviceStatusUpdateWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.LINEAR,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "device_status_update",
                ExistingPeriodicWorkPolicy.KEEP,
                updateWork
            )

            Log.d(TAG, "⏰ Scheduled periodic updates every 15 minutes")
            Log.d(TAG, "📍 Device will auto-track: Battery, Location, Status")
            Toast.makeText(this, "⏰ Auto-tracking enabled!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to schedule updates: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "payment_channel",
                "Payment Notifications",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical payment codes and device status notifications"
                setShowBadge(true)
                enableVibration(true)
                enableLights(true)
                setSound(
                    android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .build()
                )
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            1001 -> {
                val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
                val isUnlocked = prefs.getBoolean("is_unlocked", false)

                if (!isUnlocked) {
                    startLockMonitorService()
                    showLockedScreen()
                } else {
                    finish()
                }
            }
        }
    }

    private fun startLockMonitorService() {
        val serviceIntent = Intent(this, LockMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun ensureUninstallBlocked() {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, PrepaymentDeviceAdminReceiver::class.java)

        if (dpm.isDeviceOwnerApp(packageName)) {
            dpm.setUninstallBlocked(adminComponent, packageName, true)
            Toast.makeText(this, "✓ App protected", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showLockedScreen() {
        val intent = Intent(this, LockActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}




