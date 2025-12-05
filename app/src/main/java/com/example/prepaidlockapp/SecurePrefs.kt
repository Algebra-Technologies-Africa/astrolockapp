package com.example.prepaidlockapp.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object SecurePrefs {
    private const val PREF_NAME = "secure_prefs"
    private const val DEVICE_PROTECTED_PREF_NAME = "device_protected_prefs"
    private const val KEY_BALANCE = "balance"

    private fun getUserProtectedPrefs(context: Context): SharedPreferences =
        EncryptedSharedPreferences.create(
            context,
            PREF_NAME,
            MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )

    private fun getDeviceProtectedPrefs(context: Context): SharedPreferences {
        val dpc = context.createDeviceProtectedStorageContext()
        val mk = MasterKey.Builder(dpc).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            dpc,
            DEVICE_PROTECTED_PREF_NAME,
            mk,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // Write a balance accessible pre-boot (device-protected); call this when redeeming/updating
    fun storeDeviceProtectedBalance(context: Context, balance: Double) {
        try {
            val prefs = getDeviceProtectedPrefs(context)
            prefs.edit().putFloat(KEY_BALANCE, balance.toFloat()).apply()
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun setBalance(context: Context, balance: Double) {
        try {
            getUserProtectedPrefs(context).edit().putFloat(KEY_BALANCE, balance.toFloat()).apply()
            storeDeviceProtectedBalance(context, balance)
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun getBalance(context: Context): Double {
        try {
            val dp = getDeviceProtectedPrefs(context)
            if (dp.contains(KEY_BALANCE)) {
                return dp.getFloat(KEY_BALANCE, 0f).toDouble()
            }
        } catch (e: Exception) { /* fallback */ }
        try {
            val up = getUserProtectedPrefs(context)
            return up.getFloat(KEY_BALANCE, 0f).toDouble()
        } catch (e: Exception) { e.printStackTrace() }
        return 0.0
    }
}