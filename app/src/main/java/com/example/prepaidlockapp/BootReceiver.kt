package com.example.prepaidlockapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        Log.d("BootReceiver", "Boot event received: ${intent?.action}")

        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_REBOOT -> {

                val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)


                val isFirstBoot = prefs.getBoolean("is_first_boot", true)

                if (isFirstBoot) {


                    Log.w("BootReceiver", " FACTORY RESET DETECTED OR FIRST BOOT")


                    prefs.edit().apply {
                        putBoolean("is_first_boot", false)
                        putBoolean("is_unlocked", false)
                        putBoolean("is_permanent_unlock", false)
                        putFloat("balance", 500.0f)
                        putInt("days_remaining", 0)
                        putBoolean("device_registered", false)
                        putBoolean("sim_locked", true)
                        remove("expiry_timestamp")
                        remove("pending_activation_code")
                        remove("days_pending")
                        remove("original_sim_serial")
                        apply()
                    }


                    val currentSim = DeviceInfoHelper.getSimSerial(context)
                    if (currentSim != null) {
                        prefs.edit().putString("original_sim_serial", currentSim).apply()
                    }

                    Log.d("BootReceiver", "Device reset to LOCKED state with full balance")
                }

                val isUnlocked = prefs.getBoolean("is_unlocked", false)
                val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)

                Log.d("BootReceiver", "Device status - Unlocked: $isUnlocked, Permanent: $isPermanentUnlock")


                if (!isUnlocked || !isPermanentUnlock) {


                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val isRegistered = prefs.getBoolean("device_registered", false)
                            if (!isRegistered) {
                                BackendApiService.registerDevice(context)
                            } else {
                                BackendApiService.updateDeviceStatus(context)
                            }
                        } catch (e: Exception) {
                            Log.e("BootReceiver", "Failed to contact backend: ${e.message}")
                        }
                    }


                    val isSimLocked = prefs.getBoolean("sim_locked", false)
                    if (isSimLocked) {
                        val originalSim = prefs.getString("original_sim_serial", null)
                        val currentSim = DeviceInfoHelper.getSimSerial(context)

                        if (originalSim != null && currentSim != null && currentSim != originalSim) {
                            Log.w("BootReceiver", "SIM CARD CHANGED! Device locked.")

                            prefs.edit().putBoolean("is_unlocked", false).apply()

                            CoroutineScope(Dispatchers.IO).launch {
                                try {
                                    BackendApiService.verifySIMCard(context)
                                } catch (e: Exception) {
                                    Log.e("BootReceiver", "Failed to report SIM change: ${e.message}")
                                }
                            }
                        }
                    }


                    val serviceIntent = Intent(context, LockMonitorService::class.java)

                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(serviceIntent)
                        } else {
                            context.startService(serviceIntent)
                        }
                        Log.d("BootReceiver", "LockMonitorService started")
                    } catch (e: Exception) {
                        Log.e("BootReceiver", "Failed to start service: ${e.message}")
                    }


                    try {
                        val lockIntent = Intent(context, LockActivity::class.java)
                        lockIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                        context.startActivity(lockIntent)
                        Log.d("BootReceiver", "Lock screen launched immediately")
                    } catch (e: Exception) {
                        Log.e("BootReceiver", "Failed to launch lock screen: ${e.message}")
                    }

                    Log.d("BootReceiver", "Device re-locked after boot")

                } else {
                    Log.d("BootReceiver", "Device permanently unlocked - no action taken")


                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            BackendApiService.updateDeviceStatus(context)
                        } catch (e: Exception) {
                            Log.e("BootReceiver", "Failed to update backend: ${e.message}")
                        }
                    }
                }
            }
        }
    }
}





















//package com.example.prepaidlockapp
//
//import android.content.BroadcastReceiver
//import android.content.Context
//import android.content.Intent
//import android.os.Build
//import android.util.Log
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.launch
//
//class BootReceiver : BroadcastReceiver() {
//
//    override fun onReceive(context: Context, intent: Intent?) {
//        Log.d("BootReceiver", "Boot event received: ${intent?.action}")
//
//        when (intent?.action) {
//            Intent.ACTION_BOOT_COMPLETED,
//            Intent.ACTION_LOCKED_BOOT_COMPLETED,
//            "android.intent.action.QUICKBOOT_POWERON",
//            Intent.ACTION_REBOOT -> {
//
//                val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
//                val isUnlocked = prefs.getBoolean("is_unlocked", false)
//                val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)
//
//                Log.d("BootReceiver", "Device status - Unlocked: $isUnlocked, Permanent: $isPermanentUnlock")
//
//                // Check if device should be locked
//                if (!isUnlocked || !isPermanentUnlock) {
//
//                    // Register device with backend on boot
//                    CoroutineScope(Dispatchers.IO).launch {
//                        try {
//                            val isRegistered = prefs.getBoolean("device_registered", false)
//                            if (!isRegistered) {
//                                BackendApiService.registerDevice(context)
//                            } else {
//                                BackendApiService.updateDeviceStatus(context)
//                            }
//                        } catch (e: Exception) {
//                            Log.e("BootReceiver", "Failed to contact backend: ${e.message}")
//                        }
//                    }
//
//                    // Verify SIM card hasn't changed
//                    val isSimLocked = prefs.getBoolean("sim_locked", false)
//                    if (isSimLocked) {
//                        val originalSim = prefs.getString("original_sim_serial", null)
//                        val currentSim = DeviceInfoHelper.getSimSerial(context)
//
//                        if (originalSim != null && currentSim != originalSim) {
//                            Log.w("BootReceiver", "SIM card changed! Device locked.")
//                            // Force lock even if was temporarily unlocked
//                            prefs.edit().putBoolean("is_unlocked", false).apply()
//                        }
//                    }
//
//                    // Start foreground lock monitor service
//                    val serviceIntent = Intent(context, LockMonitorService::class.java)
//
//                    try {
//                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
//                            context.startForegroundService(serviceIntent)
//                        } else {
//                            context.startService(serviceIntent)
//                        }
//                        Log.d("BootReceiver", "LockMonitorService started")
//                    } catch (e: Exception) {
//                        Log.e("BootReceiver", "Failed to start service: ${e.message}")
//                    }
//
//                    // Show lock screen immediately - CRITICAL FOR BOOT LOCK
//                    try {
//                        val lockIntent = Intent(context, LockActivity::class.java)
//                        lockIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
//                                Intent.FLAG_ACTIVITY_CLEAR_TASK or
//                                Intent.FLAG_ACTIVITY_NO_ANIMATION
//                        context.startActivity(lockIntent)
//                        Log.d("BootReceiver", "Lock screen launched")
//                    } catch (e: Exception) {
//                        Log.e("BootReceiver", "Failed to launch lock screen: ${e.message}")
//                    }
//
//                    Log.d("BootReceiver", "Device re-locked after boot")
//
//                } else {
//                    Log.d("BootReceiver", "Device permanently unlocked - no action taken")
//
//                    // Still update backend even if unlocked
//                    CoroutineScope(Dispatchers.IO).launch {
//                        try {
//                            BackendApiService.updateDeviceStatus(context)
//                        } catch (e: Exception) {
//                            Log.e("BootReceiver", "Failed to update backend: ${e.message}")
//                        }
//                    }
//                }
//            }
//        }
//    }
//}
//
//
//
//
