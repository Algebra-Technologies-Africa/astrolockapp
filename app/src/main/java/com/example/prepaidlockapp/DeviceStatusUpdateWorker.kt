package com.example.prepaidlockapp

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.runBlocking

/**
 * This worker automatically sends device updates to backend every 15 minutes
 */
class DeviceStatusUpdateWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    private val TAG = "DeviceStatusWorker"

    override fun doWork(): Result {
        return runBlocking {
            try {
                Log.d(TAG, "🔄 Starting automatic device update...")

                // Get current device info and send to backend
                val success = BackendApiService.updateDeviceStatus(context)

                if (success) {
                    Log.d(TAG, "✅ Device status updated successfully!")

                    // Also sync balance from backend
                    val androidId = android.provider.Settings.Secure.getString(
                        context.contentResolver,
                        android.provider.Settings.Secure.ANDROID_ID
                    )

                    val deviceJson = BackendApiService.getDeviceByAndroidId(context, androidId)
                    if (deviceJson != null) {
                        val balance = deviceJson.optDouble("balance", 0.0)
                        val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
                        prefs.edit().putFloat("balance", balance.toFloat()).apply()
                        Log.d(TAG, "💰 Balance synced: $balance")
                    }

                    Result.success()
                } else {
                    Log.w(TAG, "⚠️ Update failed, will retry...")
                    Result.retry()
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error updating device: ${e.message}")
                e.printStackTrace()
                Result.retry()
            }
        }
    }
}