package com.example.prepaidlockapp

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast

class PrepaymentDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.d("DeviceAdmin", "✅ Device Admin ENABLED")
        Toast.makeText(context, "Device Admin Enabled", Toast.LENGTH_SHORT).show()

        // As Device Owner, we can now:
        // 1. Prevent factory reset
        // 2. Prevent uninstallation
        // 3. Lock device immediately on boot
        enableFactoryResetProtection(context)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        Log.w("DeviceAdmin", "⚠️ Someone tried to disable Device Admin")

        val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)
        val balance = prefs.getFloat("balance", 500.0f)

        return if (!isPermanentUnlock && balance > 0) {
            // Device not fully paid - PREVENT DISABLING
            "⛔ Cannot disable: Device has unpaid balance of $$balance.\n\nPay full balance to unlock."
        } else {
            // Fully paid - allow disabling
            "Device is fully paid. You may proceed."
        }
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.w("DeviceAdmin", "❌ Device Admin DISABLED")
        Toast.makeText(context, "Device Admin Disabled", Toast.LENGTH_SHORT).show()
    }

    private fun enableFactoryResetProtection(context: Context) {
        try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val adminComponent = ComponentName(context, PrepaymentDeviceAdminReceiver::class.java)

            if (dpm.isDeviceOwnerApp(context.packageName)) {
                Log.d("DeviceAdmin", "✅ This app IS Device Owner")

                // Set user restrictions to prevent factory reset
                dpm.addUserRestriction(adminComponent, android.os.UserManager.DISALLOW_FACTORY_RESET)
                Log.d("DeviceAdmin", "✅ Factory Reset BLOCKED")

                // Also prevent uninstallation of this app
                dpm.setUninstallBlocked(adminComponent, context.packageName, true)
                Log.d("DeviceAdmin", "✅ Uninstallation BLOCKED")

            } else {
                Log.w("DeviceAdmin", "⚠️ NOT Device Owner - limited protection")
            }

        } catch (e: Exception) {
            Log.e("DeviceAdmin", "Error setting protections: ${e.message}")
        }
    }

    companion object {
        fun isDeviceOwner(context: Context): Boolean {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            return dpm.isDeviceOwnerApp(context.packageName)
        }

        fun blockFactoryReset(context: Context): Boolean {
            return try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val adminComponent = ComponentName(context, PrepaymentDeviceAdminReceiver::class.java)

                if (dpm.isDeviceOwnerApp(context.packageName)) {
                    dpm.addUserRestriction(adminComponent, android.os.UserManager.DISALLOW_FACTORY_RESET)
                    dpm.setUninstallBlocked(adminComponent, context.packageName, true)
                    true
                } else {
                    false
                }
            } catch (e: Exception) {
                Log.e("DeviceAdmin", "Failed to block factory reset: ${e.message}")
                false
            }
        }
    }
}











//package com.example.prepaidlockapp
//
//import android.app.admin.DeviceAdminReceiver
//import android.app.admin.DevicePolicyManager
//import android.content.ComponentName
//import android.content.Context
//import android.content.Intent
//import android.os.UserManager
//import android.widget.Toast
//
//class PrepaymentDeviceAdminReceiver : DeviceAdminReceiver() {
//
//    override fun onEnabled(context: Context, intent: Intent) {
//        super.onEnabled(context, intent)
//
//        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
//        val adminComponent = ComponentName(context, PrepaymentDeviceAdminReceiver::class.java)
//
//        // Check if we're Device Owner
//        val isDeviceOwner = dpm.isDeviceOwnerApp(context.packageName)
//
//        if (isDeviceOwner) {
//            try {
//                // 🔒 PREVENT FACTORY RESET
//                dpm.addUserRestriction(adminComponent, UserManager.DISALLOW_FACTORY_RESET)
//
//                // 🔒 PREVENT SAFE MODE
//                dpm.addUserRestriction(adminComponent, UserManager.DISALLOW_SAFE_BOOT)
//
//                // 🔒 PREVENT APP UNINSTALL
//                dpm.addUserRestriction(adminComponent, UserManager.DISALLOW_APPS_CONTROL)
//
//                // 🔒 BLOCK THIS APP FROM BEING UNINSTALLED
//                dpm.setUninstallBlocked(adminComponent, context.packageName, true)
//
//                Toast.makeText(context, "✅ 设备所有者已启用 - 最大保护\n✅ Device Owner Enabled - Maximum Protection", Toast.LENGTH_LONG).show()
//            } catch (e: SecurityException) {
//                Toast.makeText(context, "⚠️ 仅限设备管理员 - 有限保护\n⚠️ Device Admin Only - Limited Protection", Toast.LENGTH_LONG).show()
//            }
//        } else {
//            Toast.makeText(context, "✅ 设备保护已启用\n✅ Device Protection Enabled", Toast.LENGTH_SHORT).show()
//        }
//    }
//
//    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
//        val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
//        val balance = prefs.getFloat("balance", 0f)
//        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)
//        val deviceId = prefs.getString("device_id", "Unknown")
//
//        // Log tampering attempt
//        logTamperAttempt(context, deviceId ?: "Unknown")
//
//        return if (!isPermanentUnlock && balance > 0) {
//            """
//            🚨 严重警告 / CRITICAL WARNING 🚨
//
//            未付余额 Outstanding Balance: $$${String.format("%.2f", balance)}
//            设备编号 Device ID: $deviceId
//
//            禁用此功能将导致:
//            Disabling this will cause:
//
//            ❌ 设备立即永久锁定
//               Device permanently locked immediately
//
//            ❌ IMEI被列入黑名单
//               IMEI blacklisted - no network access
//
//            ❌ 向公安机关报告
//               Reported to authorities
//
//            ❌ 法律追讨债务
//               Legal debt collection initiated
//
//            ❌ 征信记录受损
//               Credit score permanently affected
//
//            此设备已在系统中注册
//            This device is registered in our system
//
//            联系客服 Contact Support:
//            📧 support@example.com
//            📞 +86-XXX-XXXX-XXXX (中国)
//            📞 +1-XXX-XXX-XXXX (International)
//
//            除非已付清余额，否则请勿继续
//            DO NOT PROCEED unless balance is paid in full
//            """.trimIndent()
//        } else {
//            "您可以禁用设备管理器\nYou can disable device admin"
//        }
//    }
//
//    override fun onDisabled(context: Context, intent: Intent) {
//        super.onDisabled(context, intent)
//
//        val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
//        val balance = prefs.getFloat("balance", 0f)
//        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)
//
//        if (!isPermanentUnlock && balance > 0) {
//            // 🚨 TAMPERING DETECTED
//            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
//
//            // Mark as tampered
//            prefs.edit().apply {
//                putBoolean("tampered", true)
//                putLong("tamper_time", System.currentTimeMillis())
//                putInt("tamper_count", prefs.getInt("tamper_count", 0) + 1)
//                apply()
//            }
//
//            // Try to lock immediately
//            try {
//                dpm.lockNow()
//            } catch (e: Exception) {
//                // Can't lock anymore
//            }
//
//            // Report to server
//            reportTampering(context)
//
//            // Launch lock screen
//            val lockIntent = Intent(context, LockActivity::class.java).apply {
//                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
//                putExtra("reason", "TAMPER_DETECTED")
//                putExtra("severity", "CRITICAL")
//            }
//            context.startActivity(lockIntent)
//
//            Toast.makeText(context, "🚨 篡改检测 - 设备已锁定\n🚨 TAMPERING DETECTED - Device Locked", Toast.LENGTH_LONG).show()
//        }
//    }
//
//    private fun logTamperAttempt(context: Context, deviceId: String) {
//        // TODO: Send to your server
//        // Include: deviceId, timestamp, location, IMEI
//    }
//
//    private fun reportTampering(context: Context) {
//        // TODO: Send critical alert to your server
//        // Server should: blacklist IMEI, flag account, alert legal team
//    }
//}
//
//
//
//
//
//
//
//
//
//
