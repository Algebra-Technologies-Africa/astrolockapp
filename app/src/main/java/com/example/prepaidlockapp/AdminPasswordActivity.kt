package com.example.prepaidlockapp

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AdminPasswordActivity : AppCompatActivity() {

    private val adminPassword = "ADMIN2024"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Create simple layout programmatically
        val layout = android.widget.LinearLayout(this)
        layout.orientation = android.widget.LinearLayout.VERTICAL
        layout.setPadding(50, 50, 50, 50)

        val title = TextView(this)
        title.text = "⚠️ Admin Password Required"
        title.textSize = 20f
        title.setPadding(0, 20, 0, 20)

        val message = TextView(this)
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val balance = prefs.getFloat("balance", 500f)
        message.text = "Outstanding balance: $$balance\n\nEnter admin password to disable device protection:"
        message.setPadding(0, 10, 0, 30)

        val passwordInput = EditText(this)
        passwordInput.hint = "Enter password"
        passwordInput.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        passwordInput.setPadding(20, 20, 20, 20)

        val verifyButton = Button(this)
        verifyButton.text = "Verify"
        verifyButton.setPadding(0, 20, 0, 0)

        val cancelButton = Button(this)
        cancelButton.text = "Cancel"

        layout.addView(title)
        layout.addView(message)
        layout.addView(passwordInput)
        layout.addView(verifyButton)
        layout.addView(cancelButton)

        setContentView(layout)

        verifyButton.setOnClickListener {
            val enteredPassword = passwordInput.text.toString()

            if (enteredPassword == adminPassword) {
                Toast.makeText(this, "✅ Admin access granted", Toast.LENGTH_SHORT).show()

                // Allow device admin to be disabled
                val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val adminComponent = ComponentName(this, PrepaymentDeviceAdminReceiver::class.java)

                if (devicePolicyManager.isAdminActive(adminComponent)) {
                    devicePolicyManager.removeActiveAdmin(adminComponent)
                    Toast.makeText(this, "Device protection disabled - You can now uninstall", Toast.LENGTH_LONG).show()
                }

                finish()
            } else {
                Toast.makeText(this, "❌ Incorrect password", Toast.LENGTH_SHORT).show()
                passwordInput.text.clear()
            }
        }

        cancelButton.setOnClickListener {
            Toast.makeText(this, "Operation cancelled", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onBackPressed() {
        Toast.makeText(this, "Use Cancel button", Toast.LENGTH_SHORT).show()
    }
}