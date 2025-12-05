package com.example.prepaidlockapp

import android.accounts.AccountManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import org.json.JSONArray

object UserInfoHelper {

    data class UserInfo(
        val gender: String = "UNKNOWN",
        val age: Int = 0,
        val userAccounts: JSONArray = JSONArray(),
        val installedApps: JSONArray = JSONArray()
    )

    fun collectUserInfo(context: Context): UserInfo {
        return UserInfo(
            gender = "UNKNOWN",
            age = 0,
            userAccounts = getUserAccounts(context),
            installedApps = getInstalledApps(context)
        )
    }

    private fun getUserAccounts(context: Context): JSONArray {
        val accountsArray = JSONArray()
        return try {
            // FIXED: Added proper ContextCompat import and usage
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.GET_ACCOUNTS) == PackageManager.PERMISSION_GRANTED) {
                val accountManager = AccountManager.get(context)
                val accounts = accountManager.accounts
                for (account in accounts) {
                    accountsArray.put(account.name)
                }
            }
            accountsArray
        } catch (e: Exception) {
            accountsArray
        }
    }

    private fun getInstalledApps(context: Context): JSONArray {
        val appsArray = JSONArray()
        return try {
            val packageManager = context.packageManager
            val packages = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)

            for (appInfo in packages) {
                if (appInfo.packageName != context.packageName) { // Exclude self
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    appsArray.put("$appName (${appInfo.packageName})")
                }
            }
            appsArray
        } catch (e: Exception) {
            appsArray
        }
    }
}








//package com.example.prepaidlockapp
//
//import android.accounts.AccountManager
//import android.content.Context
//import android.content.pm.PackageManager
//import org.json.JSONArray
//
//object UserInfoHelper {
//
//    data class UserInfo(
//        val gender: String = "UNKNOWN",
//        val age: Int = 0,
//        val userAccounts: JSONArray = JSONArray(),
//        val installedApps: JSONArray = JSONArray()
//    )
//
//    fun collectUserInfo(context: Context): UserInfo {
//        return UserInfo(
//            gender = "UNKNOWN",
//            age = 0,
//            userAccounts = getUserAccounts(context),
//            installedApps = getInstalledApps(context)
//        )
//    }
//
//    private fun getUserAccounts(context: Context): JSONArray {
//        val accountsArray = JSONArray()
//        return try {
//            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.GET_ACCOUNTS) == PackageManager.PERMISSION_GRANTED) {
//                val accountManager = AccountManager.get(context)
//                val accounts = accountManager.accounts
//                for (account in accounts) {
//                    accountsArray.put(account.name)
//                }
//            }
//            accountsArray
//        } catch (e: Exception) {
//            accountsArray
//        }
//    }
//
//    private fun getInstalledApps(context: Context): JSONArray {
//        val appsArray = JSONArray()
//        return try {
//            val packageManager = context.packageManager
//            val packages = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
//
//            for (appInfo in packages) {
//                if (appInfo.packageName != context.packageName) { // Exclude self
//                    val appName = packageManager.getApplicationLabel(appInfo).toString()
//                    appsArray.put("$appName (${appInfo.packageName})")
//                }
//            }
//            appsArray
//        } catch (e: Exception) {
//            appsArray
//        }
//    }
//}