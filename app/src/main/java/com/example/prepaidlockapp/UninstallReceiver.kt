package com.example.prepaidlockapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class UninstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_PACKAGE_REMOVED ||
            intent?.action == Intent.ACTION_PACKAGE_FULLY_REMOVED) {

            val packageName = intent.data?.schemeSpecificPart

            if (packageName == context?.packageName) {
                // App is being uninstalled
                Toast.makeText(context, "⚠️ App cannot be uninstalled while balance remains", Toast.LENGTH_LONG).show()
            }
        }
    }
}
