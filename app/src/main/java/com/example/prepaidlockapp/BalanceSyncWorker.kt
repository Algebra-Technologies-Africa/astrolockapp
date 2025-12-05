package com.example.prepaidlockapp

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.runBlocking

class BalanceSyncWorker(private val ctx: Context, workerParams: WorkerParameters) :
    Worker(ctx, workerParams) {

    override fun doWork(): Result {
        return runBlocking {
            try {
                Log.d("BalanceSyncWorker", "Syncing balance from backend...")

                val deviceId = android.provider.Settings.Secure.getString(
                    ctx.contentResolver,
                    android.provider.Settings.Secure.ANDROID_ID
                )


                val deviceJson = BackendApiService.getDeviceByAndroidId(ctx, deviceId)

                if (deviceJson != null) {
                    val balance = deviceJson.optDouble("balance", 0.0)
                    Log.d("BalanceSyncWorker", "Balance synced: $balance")

                    val prefs = ctx.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)
                    prefs.edit().putFloat("balance", balance.toFloat()).apply()

                    if (balance <= 0.0) {
                        Log.w("BalanceSyncWorker", "Balance depleted! Locking device...")
                        prefs.edit().putBoolean("is_unlocked", false).apply()
                        lockDevice()
                    }

                    Result.success()
                } else {
                    Log.e("BalanceSyncWorker", "Failed to get device info from backend")
                    Result.retry()
                }
            } catch (e: Exception) {
                Log.e("BalanceSyncWorker", "Error syncing: ${e.message}")
                e.printStackTrace()
                Result.retry()
            }
        }
    }

    private fun lockDevice() {
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(ctx, PrepaymentDeviceAdminReceiver::class.java)
        if (dpm.isAdminActive(admin)) {
            dpm.lockNow()
            val intent = Intent(ctx, LockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            ctx.startActivity(intent)
        }
    }
}


