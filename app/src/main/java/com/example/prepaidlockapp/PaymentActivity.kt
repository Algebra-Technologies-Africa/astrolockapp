package com.example.prepaidlockapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.util.UUID

class PaymentActivity : AppCompatActivity() {

    private val deviceCost = 500.0
    private val dollarsPerDay = 5.0

    private lateinit var paymentMethodGroup: RadioGroup
    private lateinit var dynamicFormContainer: LinearLayout
    private lateinit var payButton: MaterialButton

    private lateinit var ecocashFields: LinearLayout
    private lateinit var onemoneyFields: LinearLayout
    private lateinit var visaFields: LinearLayout
    private lateinit var mastercardFields: LinearLayout
    private lateinit var bankTransferFields: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_payment)

        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val currentBalance = prefs.getFloat("balance", deviceCost.toFloat()).toDouble()

        // Check if SIM changed - prevent payment if not original SIM and balance > 0
        checkSIMRestriction(currentBalance)

        Toast.makeText(this, "Remaining balance: $$currentBalance", Toast.LENGTH_LONG).show()

        paymentMethodGroup = findViewById(R.id.paymentMethodGroup)
        dynamicFormContainer = findViewById(R.id.dynamicFormContainer)
        payButton = findViewById(R.id.payButton)

        ecocashFields = findViewById(R.id.ecocashFields)
        onemoneyFields = findViewById(R.id.onemoneyFields)
        visaFields = findViewById(R.id.visaFields)
        mastercardFields = findViewById(R.id.mastercardFields)
        bankTransferFields = findViewById(R.id.bankTransferFields)

        paymentMethodGroup.setOnCheckedChangeListener { _, checkedId ->
            showRelevantFields(checkedId)
        }

        payButton.setOnClickListener {
            when (paymentMethodGroup.checkedRadioButtonId) {
                R.id.radioEcocash -> processEcocashPayment(currentBalance)
                R.id.radioOneMoney -> processOnemoneyPayment(currentBalance)
                R.id.radioVisa -> processVisaPayment(currentBalance)
                R.id.radioMasterCard -> processMastercardPayment(currentBalance)
                R.id.radioBankTransfer -> processBankTransferPayment(currentBalance)
                else -> Toast.makeText(this, "Please select a payment method", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkSIMRestriction(currentBalance: Double) {
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val isSimLocked = prefs.getBoolean("sim_locked", false)
        val originalSim = prefs.getString("original_sim_serial", null)
        val currentSim = DeviceInfoHelper.getSimSerial(this)

        if (isSimLocked && currentBalance > 0 && originalSim != null && currentSim != originalSim) {
            // SIM changed and device not fully paid - restrict device usage
            AlertDialog.Builder(this)
                .setTitle("⚠️ Unauthorized SIM Card")
                .setMessage("This device is registered to a different SIM card. You must pay the full remaining balance of $$currentBalance to unlock this device with a new SIM.\n\nOriginal SIM: $originalSim\nCurrent SIM: $currentSim")
                .setCancelable(false)
                .setPositiveButton("Pay Full Balance") { _, _ ->
                    // Force full payment
                    Toast.makeText(this, "You must pay the full balance to use this device", Toast.LENGTH_LONG).show()
                }
                .setNegativeButton("Cancel") { _, _ ->
                    finish()
                }
                .show()

            // Report SIM change to backend
            lifecycleScope.launch {
                BackendApiService.verifySIMCard(this@PaymentActivity)
            }
        }
    }

    private fun showRelevantFields(checkedId: Int) {
        ecocashFields.visibility = View.GONE
        onemoneyFields.visibility = View.GONE
        visaFields.visibility = View.GONE
        mastercardFields.visibility = View.GONE
        bankTransferFields.visibility = View.GONE

        dynamicFormContainer.visibility = View.VISIBLE

        when (checkedId) {
            R.id.radioEcocash -> ecocashFields.visibility = View.VISIBLE
            R.id.radioOneMoney -> onemoneyFields.visibility = View.VISIBLE
            R.id.radioVisa -> visaFields.visibility = View.VISIBLE
            R.id.radioMasterCard -> mastercardFields.visibility = View.VISIBLE
            R.id.radioBankTransfer -> bankTransferFields.visibility = View.VISIBLE
        }

        payButton.isEnabled = true
    }

    private fun processEcocashPayment(currentBalance: Double) {
        val phone = findViewById<TextInputEditText>(R.id.ecocashPhone).text.toString()
        val amount = findViewById<TextInputEditText>(R.id.ecocashAmount).text.toString()

        if (phone.isEmpty() || amount.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        val amountValue = amount.toDoubleOrNull()
        if (amountValue == null || amountValue <= 0) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
            return
        }

        confirmPayment(amountValue, "EcoCash", currentBalance, mapOf(
            "Phone" to phone,
            "Amount" to "ZWG $amount"
        ))
    }

    private fun processOnemoneyPayment(currentBalance: Double) {
        val phone = findViewById<TextInputEditText>(R.id.onemoneyPhone).text.toString()
        val amount = findViewById<TextInputEditText>(R.id.onemoneyAmount).text.toString()

        if (phone.isEmpty() || amount.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        val amountValue = amount.toDoubleOrNull()
        if (amountValue == null || amountValue <= 0) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
            return
        }

        confirmPayment(amountValue, "OneMoney", currentBalance, mapOf(
            "Phone" to phone,
            "Amount" to "ZWG $amount"
        ))
    }

    private fun processVisaPayment(currentBalance: Double) {
        val cardNumber = findViewById<TextInputEditText>(R.id.visaCardNumber).text.toString()
        val cardName = findViewById<TextInputEditText>(R.id.visaCardName).text.toString()
        val expiry = findViewById<TextInputEditText>(R.id.visaExpiry).text.toString()
        val cvv = findViewById<TextInputEditText>(R.id.visaCvv).text.toString()
        val amount = findViewById<TextInputEditText>(R.id.visaAmount).text.toString()

        if (cardNumber.isEmpty() || cardName.isEmpty() || expiry.isEmpty() || cvv.isEmpty() || amount.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (cardNumber.length != 16) {
            Toast.makeText(this, "Card number must be 16 digits", Toast.LENGTH_SHORT).show()
            return
        }

        if (cvv.length != 3) {
            Toast.makeText(this, "CVV must be 3 digits", Toast.LENGTH_SHORT).show()
            return
        }

        val amountValue = amount.toDoubleOrNull()
        if (amountValue == null || amountValue <= 0) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
            return
        }

        val maskedCard = "**** **** **** ${cardNumber.takeLast(4)}"
        confirmPayment(amountValue, "Visa", currentBalance, mapOf(
            "Card" to maskedCard,
            "Name" to cardName,
            "Amount" to "$$amount USD"
        ))
    }

    private fun processMastercardPayment(currentBalance: Double) {
        val cardNumber = findViewById<TextInputEditText>(R.id.mastercardCardNumber).text.toString()
        val cardName = findViewById<TextInputEditText>(R.id.mastercardCardName).text.toString()
        val expiry = findViewById<TextInputEditText>(R.id.mastercardExpiry).text.toString()
        val cvv = findViewById<TextInputEditText>(R.id.mastercardCvv).text.toString()
        val amount = findViewById<TextInputEditText>(R.id.mastercardAmount).text.toString()

        if (cardNumber.isEmpty() || cardName.isEmpty() || expiry.isEmpty() || cvv.isEmpty() || amount.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (cardNumber.length != 16) {
            Toast.makeText(this, "Card number must be 16 digits", Toast.LENGTH_SHORT).show()
            return
        }

        if (cvv.length != 3) {
            Toast.makeText(this, "CVV must be 3 digits", Toast.LENGTH_SHORT).show()
            return
        }

        val amountValue = amount.toDoubleOrNull()
        if (amountValue == null || amountValue <= 0) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
            return
        }

        val maskedCard = "**** **** **** ${cardNumber.takeLast(4)}"
        confirmPayment(amountValue, "MasterCard", currentBalance, mapOf(
            "Card" to maskedCard,
            "Name" to cardName,
            "Amount" to "$$amount USD"
        ))
    }

    private fun processBankTransferPayment(currentBalance: Double) {
        val bankName = findViewById<TextInputEditText>(R.id.bankName).text.toString()
        val accountNumber = findViewById<TextInputEditText>(R.id.accountNumber).text.toString()
        val accountHolder = findViewById<TextInputEditText>(R.id.accountHolderName).text.toString()
        val reference = findViewById<TextInputEditText>(R.id.transferReference).text.toString()
        val amount = findViewById<TextInputEditText>(R.id.bankTransferAmount).text.toString()

        if (bankName.isEmpty() || accountNumber.isEmpty() || accountHolder.isEmpty() ||
            reference.isEmpty() || amount.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        val amountValue = amount.toDoubleOrNull()
        if (amountValue == null || amountValue <= 0) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
            return
        }

        confirmPayment(amountValue, "Bank Transfer", currentBalance, mapOf(
            "Bank" to bankName,
            "Account" to accountNumber,
            "Holder" to accountHolder,
            "Reference" to reference,
            "Amount" to "$$amount USD"
        ))
    }

    private fun confirmPayment(amount: Double, method: String, currentBalance: Double, details: Map<String, String>) {
        val detailsText = details.entries.joinToString("\n") { "${it.key}: ${it.value}" }

        AlertDialog.Builder(this)
            .setTitle("Confirm Payment")
            .setMessage("Payment Method: $method\n\n$detailsText\n\nProceed with payment?")
            .setPositiveButton("Confirm") { _, _ ->
                finalizePayment(amount, method, currentBalance)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun finalizePayment(amount: Double, method: String, currentBalance: Double) {
        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
        val newBalance = currentBalance - amount
        val daysGranted = (amount / dollarsPerDay).toInt()

        val activationCode = generateActivationCode()

        if (newBalance <= 0) {
            // Fully paid - permanent unlock
            prefs.edit().apply {
                putFloat("balance", 0f)
                putString("pending_activation_code", activationCode)
                putBoolean("is_permanent_unlock_pending", true)
                putBoolean("sim_locked", false) // Unlock SIM restriction
                apply()
            }

            showActivationNotification(
                activationCode,
                "Device Fully Paid!",
                "Enter this code to unlock permanently. You can now sell or transfer this device."
            )

            Toast.makeText(this, "✅ Payment successful! Device can now be transferred to new owner", Toast.LENGTH_LONG).show()

            // Update backend
            lifecycleScope.launch {
                BackendApiService.updateDeviceStatus(this@PaymentActivity)
            }

        } else {
            // Partial payment - temporary unlock (SIM still locked)
            val currentDays = prefs.getInt("days_remaining", 0)
            val totalDays = currentDays + daysGranted

            prefs.edit().apply {
                putFloat("balance", newBalance.toFloat())
                putInt("days_pending", totalDays)
                putString("pending_activation_code", activationCode)
                putBoolean("is_permanent_unlock_pending", false)
                apply()
            }

            showActivationNotification(
                activationCode,
                "Payment Successful!",
                "$daysGranted days purchased. Balance: $${"%.2f".format(newBalance)}. Device still locked to original SIM."
            )

            Toast.makeText(this, "✅ Payment successful! Balance: $${"%.2f".format(newBalance)}", Toast.LENGTH_LONG).show()

            // Update backend
            lifecycleScope.launch {
                BackendApiService.updateDeviceStatus(this@PaymentActivity)
            }
        }

        finish()
    }

    private fun generateActivationCode(): String {
        return UUID.randomUUID().toString().substring(0, 8).uppercase()
    }

    private fun showActivationNotification(code: String, title: String, message: String) {
        createNotificationChannel()

        val copyIntent = Intent(this, NotificationActionReceiver::class.java).apply {
            action = "COPY_CODE"
            putExtra("code", code)
        }
        val copyPendingIntent = PendingIntent.getBroadcast(
            this, 0, copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "activation_channel")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("$message\n\n🔑 Activation Code: $code\n\nTap 'Copy Code' then enter it on the lock screen"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_save, "Copy Code", copyPendingIntent)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(1234, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "activation_channel",
                "Activation Codes",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Payment activation codes"
                enableVibration(true)
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBackPressed() {
        super.onBackPressed()
        finish()
    }
}










//package com.example.prepaidlockapp
//
//import android.app.NotificationChannel
//import android.app.NotificationManager
//import android.app.PendingIntent
//import android.content.Context
//import android.content.Intent
//import android.os.Build
//import android.os.Bundle
//import android.view.View
//import android.widget.LinearLayout
//import android.widget.RadioGroup
//import android.widget.Toast
//import androidx.appcompat.app.AlertDialog
//import androidx.appcompat.app.AppCompatActivity
//import androidx.core.app.NotificationCompat
//import com.google.android.material.button.MaterialButton
//import com.google.android.material.textfield.TextInputEditText
//import java.util.UUID
//
//class PaymentActivity : AppCompatActivity() {
//
//    private val deviceCost = 500.0
//    private val dollarsPerDay = 5.0
//
//    private lateinit var paymentMethodGroup: RadioGroup
//    private lateinit var dynamicFormContainer: LinearLayout
//    private lateinit var payButton: MaterialButton
//
//    // Field containers
//    private lateinit var ecocashFields: LinearLayout
//    private lateinit var onemoneyFields: LinearLayout
//    private lateinit var visaFields: LinearLayout
//    private lateinit var mastercardFields: LinearLayout
//    private lateinit var bankTransferFields: LinearLayout
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        setContentView(R.layout.activity_payment)
//
//        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
//        val currentBalance = prefs.getFloat("balance", deviceCost.toFloat()).toDouble()
//
//        Toast.makeText(this, "Remaining balance: $$currentBalance", Toast.LENGTH_LONG).show()
//
//        // Initialize views
//        paymentMethodGroup = findViewById(R.id.paymentMethodGroup)
//        dynamicFormContainer = findViewById(R.id.dynamicFormContainer)
//        payButton = findViewById(R.id.payButton)
//
//        // Initialize field containers
//        ecocashFields = findViewById(R.id.ecocashFields)
//        onemoneyFields = findViewById(R.id.onemoneyFields)
//        visaFields = findViewById(R.id.visaFields)
//        mastercardFields = findViewById(R.id.mastercardFields)
//        bankTransferFields = findViewById(R.id.bankTransferFields)
//
//        // Set up radio button listener
//        paymentMethodGroup.setOnCheckedChangeListener { _, checkedId ->
//            showRelevantFields(checkedId)
//        }
//
//        // Pay button click
//        payButton.setOnClickListener {
//            when (paymentMethodGroup.checkedRadioButtonId) {
//                R.id.radioEcocash -> processEcocashPayment(currentBalance)
//                R.id.radioOneMoney -> processOnemoneyPayment(currentBalance)
//                R.id.radioVisa -> processVisaPayment(currentBalance)
//                R.id.radioMasterCard -> processMastercardPayment(currentBalance)
//                R.id.radioBankTransfer -> processBankTransferPayment(currentBalance)
//                else -> Toast.makeText(this, "Please select a payment method", Toast.LENGTH_SHORT).show()
//            }
//        }
//    }
//
//    private fun showRelevantFields(checkedId: Int) {
//        // Hide all fields first
//        ecocashFields.visibility = View.GONE
//        onemoneyFields.visibility = View.GONE
//        visaFields.visibility = View.GONE
//        mastercardFields.visibility = View.GONE
//        bankTransferFields.visibility = View.GONE
//
//        // Show the container
//        dynamicFormContainer.visibility = View.VISIBLE
//
//        // Show relevant fields based on selection
//        when (checkedId) {
//            R.id.radioEcocash -> ecocashFields.visibility = View.VISIBLE
//            R.id.radioOneMoney -> onemoneyFields.visibility = View.VISIBLE
//            R.id.radioVisa -> visaFields.visibility = View.VISIBLE
//            R.id.radioMasterCard -> mastercardFields.visibility = View.VISIBLE
//            R.id.radioBankTransfer -> bankTransferFields.visibility = View.VISIBLE
//        }
//
//        // Enable pay button
//        payButton.isEnabled = true
//    }
//
//    // ECOCASH PAYMENT
//    private fun processEcocashPayment(currentBalance: Double) {
//        val phone = findViewById<TextInputEditText>(R.id.ecocashPhone).text.toString()
//        val amount = findViewById<TextInputEditText>(R.id.ecocashAmount).text.toString()
//
//        if (phone.isEmpty() || amount.isEmpty()) {
//            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val amountValue = amount.toDoubleOrNull()
//        if (amountValue == null || amountValue <= 0) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        confirmPayment(amountValue, "EcoCash", currentBalance, mapOf(
//            "Phone" to phone,
//            "Amount" to "ZWG $amount"
//        ))
//    }
//
//    // ONEMONEY PAYMENT
//    private fun processOnemoneyPayment(currentBalance: Double) {
//        val phone = findViewById<TextInputEditText>(R.id.onemoneyPhone).text.toString()
//        val amount = findViewById<TextInputEditText>(R.id.onemoneyAmount).text.toString()
//
//        if (phone.isEmpty() || amount.isEmpty()) {
//            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val amountValue = amount.toDoubleOrNull()
//        if (amountValue == null || amountValue <= 0) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        confirmPayment(amountValue, "OneMoney", currentBalance, mapOf(
//            "Phone" to phone,
//            "Amount" to "ZWG $amount"
//        ))
//    }
//
//    // VISA PAYMENT
//    private fun processVisaPayment(currentBalance: Double) {
//        val cardNumber = findViewById<TextInputEditText>(R.id.visaCardNumber).text.toString()
//        val cardName = findViewById<TextInputEditText>(R.id.visaCardName).text.toString()
//        val expiry = findViewById<TextInputEditText>(R.id.visaExpiry).text.toString()
//        val cvv = findViewById<TextInputEditText>(R.id.visaCvv).text.toString()
//        val amount = findViewById<TextInputEditText>(R.id.visaAmount).text.toString()
//
//        if (cardNumber.isEmpty() || cardName.isEmpty() || expiry.isEmpty() || cvv.isEmpty() || amount.isEmpty()) {
//            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        if (cardNumber.length != 16) {
//            Toast.makeText(this, "Card number must be 16 digits", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        if (cvv.length != 3) {
//            Toast.makeText(this, "CVV must be 3 digits", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val amountValue = amount.toDoubleOrNull()
//        if (amountValue == null || amountValue <= 0) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val maskedCard = "**** **** **** ${cardNumber.takeLast(4)}"
//        confirmPayment(amountValue, "Visa", currentBalance, mapOf(
//            "Card" to maskedCard,
//            "Name" to cardName,
//            "Amount" to "$$amount USD"
//        ))
//    }
//
//    // MASTERCARD PAYMENT
//    private fun processMastercardPayment(currentBalance: Double) {
//        val cardNumber = findViewById<TextInputEditText>(R.id.mastercardCardNumber).text.toString()
//        val cardName = findViewById<TextInputEditText>(R.id.mastercardCardName).text.toString()
//        val expiry = findViewById<TextInputEditText>(R.id.mastercardExpiry).text.toString()
//        val cvv = findViewById<TextInputEditText>(R.id.mastercardCvv).text.toString()
//        val amount = findViewById<TextInputEditText>(R.id.mastercardAmount).text.toString()
//
//        if (cardNumber.isEmpty() || cardName.isEmpty() || expiry.isEmpty() || cvv.isEmpty() || amount.isEmpty()) {
//            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        if (cardNumber.length != 16) {
//            Toast.makeText(this, "Card number must be 16 digits", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        if (cvv.length != 3) {
//            Toast.makeText(this, "CVV must be 3 digits", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val amountValue = amount.toDoubleOrNull()
//        if (amountValue == null || amountValue <= 0) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val maskedCard = "**** **** **** ${cardNumber.takeLast(4)}"
//        confirmPayment(amountValue, "MasterCard", currentBalance, mapOf(
//            "Card" to maskedCard,
//            "Name" to cardName,
//            "Amount" to "$$amount USD"
//        ))
//    }
//
//    // BANK TRANSFER PAYMENT
//    private fun processBankTransferPayment(currentBalance: Double) {
//        val bankName = findViewById<TextInputEditText>(R.id.bankName).text.toString()
//        val accountNumber = findViewById<TextInputEditText>(R.id.accountNumber).text.toString()
//        val accountHolder = findViewById<TextInputEditText>(R.id.accountHolderName).text.toString()
//        val reference = findViewById<TextInputEditText>(R.id.transferReference).text.toString()
//        val amount = findViewById<TextInputEditText>(R.id.bankTransferAmount).text.toString()
//
//        if (bankName.isEmpty() || accountNumber.isEmpty() || accountHolder.isEmpty() ||
//            reference.isEmpty() || amount.isEmpty()) {
//            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        val amountValue = amount.toDoubleOrNull()
//        if (amountValue == null || amountValue <= 0) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        confirmPayment(amountValue, "Bank Transfer", currentBalance, mapOf(
//            "Bank" to bankName,
//            "Account" to accountNumber,
//            "Holder" to accountHolder,
//            "Reference" to reference,
//            "Amount" to "$$amount USD"
//        ))
//    }
//
//    private fun confirmPayment(amount: Double, method: String, currentBalance: Double, details: Map<String, String>) {
//        val detailsText = details.entries.joinToString("\n") { "${it.key}: ${it.value}" }
//
//        AlertDialog.Builder(this)
//            .setTitle("Confirm Payment")
//            .setMessage("Payment Method: $method\n\n$detailsText\n\nProceed with payment?")
//            .setPositiveButton("Confirm") { _, _ ->
//                finalizePayment(amount, method, currentBalance)
//            }
//            .setNegativeButton("Cancel", null)
//            .show()
//    }
//
//    private fun finalizePayment(amount: Double, method: String, currentBalance: Double) {
//        val prefs = getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
//        val newBalance = currentBalance - amount
//        val daysGranted = (amount / dollarsPerDay).toInt()
//
//        // Generate activation code
//        val activationCode = generateActivationCode()
//
//        if (newBalance <= 0) {
//            // Fully paid - permanent unlock
//            prefs.edit().apply {
//                putFloat("balance", 0f)
//                putString("pending_activation_code", activationCode)
//                putBoolean("is_permanent_unlock_pending", true)
//                apply()
//            }
//
//            showActivationNotification(
//                activationCode,
//                "Device Fully Paid!",
//                "Enter this code to unlock permanently"
//            )
//
//            Toast.makeText(this, "✅ Payment successful! Check notification for activation code", Toast.LENGTH_LONG).show()
//
//        } else {
//            // Partial payment - temporary unlock
//            val currentDays = prefs.getInt("days_remaining", 0)
//            val totalDays = currentDays + daysGranted
//
//            prefs.edit().apply {
//                putFloat("balance", newBalance.toFloat())
//                putInt("days_pending", totalDays)
//                putString("pending_activation_code", activationCode)
//                putBoolean("is_permanent_unlock_pending", false)
//                apply()
//            }
//
//            showActivationNotification(
//                activationCode,
//                "Payment Successful!",
//                "$daysGranted days purchased. Balance: $${"%.2f".format(newBalance)}"
//            )
//
//            Toast.makeText(this, "✅ Payment successful! Check notification for activation code", Toast.LENGTH_LONG).show()
//        }
//
//        finish()
//    }
//
//    private fun generateActivationCode(): String {
//        return UUID.randomUUID().toString().substring(0, 8).uppercase()
//    }
//
//    private fun showActivationNotification(code: String, title: String, message: String) {
//        createNotificationChannel()
//
//        val copyIntent = Intent(this, NotificationActionReceiver::class.java).apply {
//            action = "COPY_CODE"
//            putExtra("code", code)
//        }
//        val copyPendingIntent = PendingIntent.getBroadcast(
//            this, 0, copyIntent,
//            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
//        )
//
//        val notification = NotificationCompat.Builder(this, "activation_channel")
//            .setSmallIcon(android.R.drawable.ic_lock_lock)
//            .setContentTitle(title)
//            .setContentText(message)
//            .setStyle(NotificationCompat.BigTextStyle()
//                .bigText("$message\n\n🔑 Activation Code: $code\n\nTap 'Copy Code' then enter it on the lock screen"))
//            .setPriority(NotificationCompat.PRIORITY_HIGH)
//            .setAutoCancel(false)
//            .setOngoing(true)
//            .addAction(android.R.drawable.ic_menu_save, "Copy Code", copyPendingIntent)
//            .build()
//
//        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
//        notificationManager.notify(1234, notification)
//    }
//
//    private fun createNotificationChannel() {
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
//            val channel = NotificationChannel(
//                "activation_channel",
//                "Activation Codes",
//                NotificationManager.IMPORTANCE_HIGH
//            ).apply {
//                description = "Payment activation codes"
//                enableVibration(true)
//            }
//
//            val manager = getSystemService(NotificationManager::class.java)
//            manager.createNotificationChannel(channel)
//        }
//    }
//
//    override fun onBackPressed() {
//        super.onBackPressed()
//        finish()
//    }
//}
//
//
//
//
