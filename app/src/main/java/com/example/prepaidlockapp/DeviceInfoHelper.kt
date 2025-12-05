package com.example.prepaidlockapp

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.net.NetworkInterface
import java.util.*

object DeviceInfoHelper {

    private const val TAG = "DeviceInfoHelper"

    data class DeviceInfo(
        val imei1: String? = null,
        val imei2: String? = null,
        val androidId: String = "",
        val serialNumber: String? = null,
        val simSerial1: String? = null,
        val simSerial2: String? = null,
        val phoneNumber1: String? = null,
        val phoneNumber2: String? = null,
        val simSlotCount: Int = 1,
        val modelName: String = "",
        val modelNumber: String = "",
        val manufacturer: String = "",
        val androidVersion: String = "",
        val batteryLevel: Int = 0,
        val batteryCapacity: Long = 0,
        val batteryStatus: String = "",
        val batteryHealth: String = "",
        val ipAddress: String? = null,
        val macAddress: String? = null,
        val networkOperator: String? = null,
        val networkType: String? = null,
        val latitude: Double? = null,
        val longitude: Double? = null,
        val address: String? = null,
        val locationAccuracy: Float = 0f,
        val isOnline: Boolean = false,
        val uptime: Long = 0
    )

    @SuppressLint("HardwareIds", "MissingPermission")
    fun collectDeviceInfo(context: Context): DeviceInfo {
        return try {
            Log.d(TAG, "Collecting device info...")
            Log.d(TAG, "Android Version: ${Build.VERSION.SDK_INT}")
            Log.d(TAG, "Device: ${Build.MANUFACTURER} ${Build.MODEL}")


            val androidId = getAndroidId(context)
            Log.d(TAG, "Android ID: $androidId")

            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager


            val hasPhoneState = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED

            val hasPhoneNumbers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_PHONE_NUMBERS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

            Log.d(TAG, "READ_PHONE_STATE permission: $hasPhoneState")
            Log.d(TAG, "READ_PHONE_NUMBERS permission: $hasPhoneNumbers")


            val imei1 = getImeiDetailed(context, telephonyManager)
            Log.d(TAG, "IMEI1 result: $imei1")

            val imei2 = if (hasMultipleSimSlots(context)) {
                getImei2Detailed(context, telephonyManager)
            } else null


            val simSerial1 = getSimSerialDetailed(context, telephonyManager)
            Log.d(TAG, "SIM Serial result: $simSerial1")

            val simSerial2 = if (hasMultipleSimSlots(context)) getSimSerial2(context) else null


            val phoneNumber1 = try {
                if (hasPhoneNumbers) {
                    val number = telephonyManager.line1Number
                    Log.d(TAG, "Phone number from API: ${number ?: "NULL"}")
                    number ?: "N/A"
                } else {
                    Log.w(TAG, "Phone number permission denied")
                    "PERMISSION_DENIED"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error getting phone number: ${e.message}")
                "N/A"
            }

            val phoneNumber2 = if (hasMultipleSimSlots(context)) "N/A" else null


            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val batteryLevel = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            Log.d(TAG, "Battery: $batteryLevel%")


            val isOnline = isNetworkConnected(connectivityManager)
            Log.d(TAG, "Online: $isOnline")


            val location = getLastKnownLocation(context)
            if (location != null) {
                Log.d(TAG, "Location: ${location.latitude}, ${location.longitude}")
            } else {
                Log.d(TAG, "Location: Not available")
            }


            val serialNumber = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (Build.getSerial() != Build.UNKNOWN) {
                        Build.getSerial()
                    } else {
                        Build.SERIAL
                    }
                } else {
                    Build.SERIAL
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error getting serial: ${e.message}")
                "unknown"
            }

            Log.d(TAG, "Serial Number: $serialNumber")

            val deviceInfo = DeviceInfo(
                imei1 = imei1,
                imei2 = imei2,
                androidId = androidId,
                serialNumber = serialNumber,
                simSerial1 = simSerial1,
                simSerial2 = simSerial2,
                phoneNumber1 = phoneNumber1,
                phoneNumber2 = phoneNumber2,
                simSlotCount = if (hasMultipleSimSlots(context)) 2 else 1,
                modelName = Build.MODEL,
                modelNumber = Build.DEVICE,
                manufacturer = Build.MANUFACTURER,
                androidVersion = Build.VERSION.RELEASE,
                batteryLevel = batteryLevel,
                batteryCapacity = 0L,
                batteryStatus = "UNKNOWN",
                batteryHealth = "UNKNOWN",
                ipAddress = getIPAddress(),
                macAddress = getMACAddress(),
                networkOperator = telephonyManager.networkOperatorName,
                networkType = getNetworkType(connectivityManager),
                latitude = location?.latitude,
                longitude = location?.longitude,
                address = null,
                locationAccuracy = location?.accuracy ?: 0f,
                isOnline = isOnline,
                uptime = android.os.SystemClock.elapsedRealtime()
            )

//            Commenting out pending...
            Log.d(TAG, "Device info collected!")
            Log.d(TAG, "   Summary:")
            Log.d(TAG, "   - IMEI: ${deviceInfo.imei1}")
            Log.d(TAG, "   - SIM: ${deviceInfo.simSerial1}")
            Log.d(TAG, "   - Phone: ${deviceInfo.phoneNumber1}")
            Log.d(TAG, "   - Serial: ${deviceInfo.serialNumber}")

            deviceInfo

        } catch (e: Exception) {
            Log.e(TAG, "Error collecting device info: ${e.message}")
            e.printStackTrace()
            DeviceInfo(
                androidId = getAndroidId(context),
                modelName = Build.MODEL,
                manufacturer = Build.MANUFACTURER,
                androidVersion = Build.VERSION.RELEASE
            )
        }
    }

    @SuppressLint("HardwareIds")
    fun getAndroidId(context: Context): String {
        return try {
            val id = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            )
            id ?: "UNKNOWN_${System.currentTimeMillis()}"
        } catch (e: Exception) {
            Log.e(TAG, "Error getting Android ID: ${e.message}")
            "UNKNOWN_${System.currentTimeMillis()}"
        }
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun getImeiDetailed(context: Context, telephonyManager: TelephonyManager): String? {
        return try {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                Log.w(TAG, "READ_PHONE_STATE permission not granted")
                return "PERMISSION_DENIED"
            }

            Log.d(TAG, "READ_PHONE_STATE permission granted, attempting to get IMEI...")

            val imei = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    Log.d(TAG, "Using getImei() for Android O+")
                    try {
                        val result = telephonyManager.imei
                        Log.d(TAG, "getImei() returned: ${result ?: "NULL"}")
                        result ?: telephonyManager.deviceId
                    } catch (e: SecurityException) {
                        Log.e(TAG, "SecurityException getting IMEI: ${e.message}")
                        null
                    }
                }
                else -> {
                    Log.d(TAG, "📱 Using getDeviceId() for Android < O")
                    try {
                        val result = telephonyManager.deviceId
                        Log.d(TAG, "📱 getDeviceId() returned: ${result ?: "NULL"}")
                        result
                    } catch (e: SecurityException) {
                        Log.e(TAG, "❌ SecurityException getting DeviceId: ${e.message}")
                        null
                    }
                }
            }

            when {
                imei.isNullOrBlank() -> {
                    Log.w(TAG, "⚠️ IMEI is null or blank - device may not support IMEI")
                    "NOT_AVAILABLE"
                }
                else -> {
                    Log.d(TAG, "✅ IMEI retrieved: ${imei.take(8)}***")
                    imei
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting IMEI: ${e.javaClass.simpleName} - ${e.message}")
            e.printStackTrace()
            "N/A"
        }
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun getSimSerialDetailed(context: Context, telephonyManager: TelephonyManager): String? {
        return try {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                Log.w(TAG, "❌ READ_PHONE_STATE permission not granted for SIM")
                return "PERMISSION_DENIED"
            }

            Log.d(TAG, "✅ READ_PHONE_STATE permission granted, attempting to get SIM...")

            val simSerial = try {
                val result = telephonyManager.simSerialNumber
                Log.d(TAG, "📱 getSimSerialNumber() returned: ${result ?: "NULL"}")
                result
            } catch (e: SecurityException) {
                Log.e(TAG, "❌ SecurityException getting SIM: ${e.message}")
                null
            }

            when {
                simSerial.isNullOrBlank() -> {
                    Log.w(TAG, "⚠️ SIM Serial is null or blank - SIM may not be present")
                    "NO_SIM"
                }
                else -> {
                    Log.d(TAG, "✅ SIM Serial retrieved: ${simSerial.take(8)}***")
                    simSerial
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting SIM serial: ${e.javaClass.simpleName} - ${e.message}")
            e.printStackTrace()
            "N/A"
        }
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    fun getImei(context: Context): String? {
        return try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            getImeiDetailed(context, telephonyManager)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in getImei: ${e.message}")
            "N/A"
        }
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    fun getSimSerial(context: Context): String? {
        return try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            getSimSerialDetailed(context, telephonyManager)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in getSimSerial: ${e.message}")
            "N/A"
        }
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun getImei2Detailed(context: Context, telephonyManager: TelephonyManager): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val imei = telephonyManager.getImei(1)
                Log.d(TAG, "📱 IMEI2: ${imei ?: "NULL"}")
                imei ?: "N/A"
            } else {
                "N/A"
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting IMEI2: ${e.message}")
            "N/A"
        }
    }

    @SuppressLint("HardwareIds")
    private fun getSimSerial2(context: Context): String? {
        return "N/A" // Simplified for now
    }

    private fun hasMultipleSimSlots(context: Context): Boolean {
        return try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val phoneCount = telephonyManager.phoneCount
                Log.d(TAG, "📱 Phone Count (SIM slots): $phoneCount")
                phoneCount > 1
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownLocation(context: Context): Location? {
        return try {
            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            } else {
                Log.w(TAG, "⚠️ Location permission not granted")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting location: ${e.message}")
            null
        }
    }

    private fun getIPAddress(): String {
        return try {
            val networkInterfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (networkInterface in networkInterfaces) {
                val addresses = Collections.list(networkInterface.inetAddresses)
                for (address in addresses) {
                    if (!address.isLoopbackAddress && address.hostAddress.contains(".")) {
                        return address.hostAddress
                    }
                }
            }
            "UNKNOWN"
        } catch (e: Exception) {
            "UNKNOWN"
        }
    }

    private fun getMACAddress(): String {
        return try {
            val networkInterfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (networkInterface in networkInterfaces) {
                if (networkInterface.name.equals("wlan0", ignoreCase = true)) {
                    val macBytes = networkInterface.hardwareAddress
                    if (macBytes != null) {
                        val sb = StringBuilder()
                        for (b in macBytes) {
                            sb.append(String.format("%02X:", b))
                        }
                        if (sb.isNotEmpty()) {
                            sb.deleteCharAt(sb.length - 1)
                        }
                        return sb.toString()
                    }
                }
            }
            "UNKNOWN"
        } catch (e: Exception) {
            "UNKNOWN"
        }
    }

    private fun getNetworkType(connectivityManager: ConnectivityManager): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = connectivityManager.activeNetwork
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                when {
                    capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "WIFI"
                    capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "MOBILE"
                    capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ETHERNET"
                    else -> "UNKNOWN"
                }
            } else {
                val networkInfo = connectivityManager.activeNetworkInfo
                networkInfo?.typeName ?: "UNKNOWN"
            }
        } catch (e: Exception) {
            "UNKNOWN"
        }
    }

    private fun isNetworkConnected(connectivityManager: ConnectivityManager): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = connectivityManager.activeNetwork
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                capabilities != null && (
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                        )
            } else {
                val networkInfo = connectivityManager.activeNetworkInfo
                networkInfo?.isConnected == true
            }
        } catch (e: Exception) {
            false
        }
    }
}



