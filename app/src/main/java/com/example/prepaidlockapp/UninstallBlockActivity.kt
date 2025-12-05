package com.example.prepaidlockapp

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText



class UninstallBlockActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val balance = prefs.getFloat("balance", 0f)
        val deviceId = prefs.getString("device_id", "Unknown")
        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)

        if (!isPermanentUnlock && balance > 0) {
            showUninstallWarning(balance, deviceId ?: "Unknown")
        } else {
            finish()
        }
    }

    private fun showUninstallWarning(balance: Float, deviceId: String) {
        AlertDialog.Builder(this)
            .setTitle("⚠️ Outstanding Balance Warning")
            .setMessage("""
                You have an outstanding balance of $$${String.format("%.2f", balance)}
                
                Device ID: $deviceId
                
                Uninstalling this app does not cancel your payment obligation.
                
                Your device information has been registered with our system. Attempting to avoid payment may result in:
                • Legal action for debt recovery
                • Device blacklisting
                • Credit reporting
                
                Please contact support to arrange payment: support@example.com
            """.trimIndent())
            .setPositiveButton("Contact Support") { _, _ ->
                // Open email or support contact
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_EMAIL, arrayOf("support@example.com"))
                    putExtra(Intent.EXTRA_SUBJECT, "Payment Inquiry - Device $deviceId")
                }
                startActivity(Intent.createChooser(intent, "Contact Support"))
                finish()
            }
            .setNegativeButton("Cancel Uninstall") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }
}






//
//class UninstallBlockActivity : AppCompatActivity() {
//
//    private val adminPassword = "ADMIN2024"
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//
//        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
//        val isPermanentUnlock = prefs.getBoolean("is_permanent_unlock", false)
//        val balance = prefs.getFloat("balance", 500f)
//
//        if (!isPermanentUnlock && balance > 0) {
//            // Block uninstall - show password dialog
//            showPasswordDialog()
//        } else {
//            // Allow uninstall
//            finish()
//        }
//    }
//
//    private fun showPasswordDialog() {
//        val input = TextInputEditText(this)
//        input.hint = "Enter admin password"
//
//        AlertDialog.Builder(this)
//            .setTitle("⚠️ Admin Password Required")
//            .setMessage("Enter admin password to uninstall this app")
//            .setView(input)
//            .setPositiveButton("Verify") { _, _ ->
//                val enteredPassword = input.text.toString()
//                if (enteredPassword == adminPassword) {
//                    Toast.makeText(this, "✅ Admin access granted - You can now uninstall", Toast.LENGTH_LONG).show()
//                    finish()
//                } else {
//                    Toast.makeText(this, "❌ Incorrect password - Cannot uninstall", Toast.LENGTH_LONG).show()
//                    finish()
//                }
//            }
//            .setNegativeButton("Cancel") { dialog, _ ->
//                dialog.dismiss()
//                Toast.makeText(this, "Uninstall cancelled", Toast.LENGTH_SHORT).show()
//                finish()
//            }
//            .setCancelable(false)
//            .show()
//    }
//}