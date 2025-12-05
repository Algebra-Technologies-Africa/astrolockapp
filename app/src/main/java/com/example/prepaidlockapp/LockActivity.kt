package com.example.prepaidlockapp

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class LockActivity : AppCompatActivity() {

    private lateinit var codeInput: TextInputEditText
    private lateinit var verifyButton: MaterialButton
    private lateinit var buyButton: MaterialButton

    private val handler = Handler(Looper.getMainLooper())
    private var isUnlocking = false

    private val homeButtonReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!isUnlocking && intent?.action == Intent.ACTION_CLOSE_SYSTEM_DIALOGS) {
                val reason = intent.getStringExtra("reason")
                if (reason == "homekey" || reason == "recentapps") {
                    handler.postDelayed({
                        bringAppToFront()
                    }, 50)
                }
            }
        }
    }

    private val validCodes = setOf(
        "PREPAID2024",
        "UNLOCK123",
        "ACTIVATE"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        setContentView(R.layout.activity_lock)

        codeInput = findViewById(R.id.codeInput)
        verifyButton = findViewById(R.id.verifyButton)
        buyButton = findViewById(R.id.buyButton)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@LockActivity, "Device is locked", Toast.LENGTH_SHORT).show()
            }
        })

        val filter = IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(homeButtonReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(homeButtonReceiver, filter)
        }

        verifyButton.setOnClickListener {
            val code = codeInput.text.toString().trim().uppercase()

            if (code.isEmpty()) {
                Toast.makeText(this, "Please enter activation code", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
            val pendingCode = prefs.getString("pending_activation_code", null)
            val isPermanentUnlockPending = prefs.getBoolean("is_permanent_unlock_pending", false)

            val isValidCode = validCodes.contains(code) || code == pendingCode

            if (isValidCode) {
                isUnlocking = true

                if (isPermanentUnlockPending || validCodes.contains(code)) {
                    Toast.makeText(this, "✅ Device Unlocked Forever!", Toast.LENGTH_LONG).show()

                    prefs.edit().apply {
                        putBoolean("is_unlocked", true)
                        putBoolean("is_permanent_unlock", true)
                        putFloat("balance", 0f)
                        putInt("days_remaining", 999999)
                        remove("pending_activation_code")
                        remove("is_permanent_unlock_pending")
                        apply()
                    }

                } else {
                    val daysPending = prefs.getInt("days_pending", 0)
                    val expiryTime = System.currentTimeMillis() + (daysPending * 24 * 60 * 60 * 1000L)

                    Toast.makeText(this, "✅ Device Unlocked for $daysPending days!", Toast.LENGTH_LONG).show()

                    prefs.edit().apply {
                        putBoolean("is_unlocked", true)
                        putInt("days_remaining", daysPending)
                        putLong("expiry_timestamp", expiryTime)
                        remove("pending_activation_code")
                        remove("days_pending")
                        apply()
                    }

                    startService(Intent(this, ExpiryMonitorService::class.java))
                }

                val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                notificationManager.cancel(1234)

                stopService(Intent(this, LockMonitorService::class.java))

                try {
                    unregisterReceiver(homeButtonReceiver)
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                finish()

            } else {
                Toast.makeText(this, "❌ Invalid activation code", Toast.LENGTH_LONG).show()
                codeInput.error = "Invalid code"
            }
        }

        buyButton.setOnClickListener {
            val intent = Intent(this, PaymentActivity::class.java)
            startActivity(intent)
        }
    }

    private fun bringAppToFront() {
        if (!isUnlocking) {
            val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val appTasks = activityManager.appTasks

            if (appTasks.isNotEmpty()) {
                val topActivity = appTasks[0].taskInfo.topActivity?.className

                if (topActivity == "com.example.prepaidlockapp.PaymentActivity") {
                    return
                }
            }

            val intent = Intent(this, LockActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Block HOME button at hardware level
        return if (keyCode == KeyEvent.KEYCODE_HOME) {
            true
        } else {
            super.onKeyDown(keyCode, event)
        }
    }

    override fun onPause() {
        super.onPause()
        if (!isUnlocking) {
            handler.postDelayed({
                bringAppToFront()
            }, 100)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isUnlocking) {
            handler.postDelayed({
                bringAppToFront()
            }, 150)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isUnlocking) {
            handler.postDelayed({
                bringAppToFront()
            }, 50)
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(homeButtonReceiver)
        } catch (e: Exception) {}
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}






