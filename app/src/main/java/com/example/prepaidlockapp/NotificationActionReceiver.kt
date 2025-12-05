package com.example.prepaidlockapp

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return

        when (intent.action) {
            "COPY_CODE" -> {
                val code = intent.getStringExtra("code") ?: return
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Activation Code", code)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(context, "✅ Code copied: $code", Toast.LENGTH_LONG).show()
            }

            "EMERGENCY_REMOVE_OWNER" -> {
                // Secret action to remove device owner
                emergencyRemoveDeviceOwner(context)
            }
        }
    }

    private fun emergencyRemoveDeviceOwner(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(context, PrepaymentDeviceAdminReceiver::class.java)

        try {
            // Clear device owner
            if (dpm.isDeviceOwnerApp(context.packageName)) {
                dpm.clearDeviceOwnerApp(context.packageName)
                Toast.makeText(context, "✓ Device owner removed", Toast.LENGTH_SHORT).show()
            }

            // Remove admin
            if (dpm.isAdminActive(adminComponent)) {
                dpm.removeActiveAdmin(adminComponent)
                Toast.makeText(context, "✓ Admin removed", Toast.LENGTH_SHORT).show()
            }

            // Clear prefs
            context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE).edit().clear().apply()

            Toast.makeText(context, "✅ SUCCESS! You can now uninstall the app", Toast.LENGTH_LONG).show()

            // Open app settings
            val settingsIntent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)

        } catch (e: Exception) {
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}




//package com.example.prepaidlockapp
//
//import android.content.BroadcastReceiver
//import android.content.ClipData
//import android.content.ClipboardManager
//import android.content.Context
//import android.content.Intent
//import android.widget.Toast
//
//class NotificationActionReceiver : BroadcastReceiver() {
//    override fun onReceive(context: Context?, intent: Intent?) {
//        if (intent?.action == "COPY_CODE" && context != null) {
//            val code = intent.getStringExtra("code") ?: return
//
//            // Copy code to clipboard
//            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
//            val clip = ClipData.newPlainText("Activation Code", code)
//            clipboard.setPrimaryClip(clip)
//
//            Toast.makeText(context, "✅ Code copied: $code", Toast.LENGTH_LONG).show()
//        }
//    }
//}