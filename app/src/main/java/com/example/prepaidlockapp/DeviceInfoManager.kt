package com.example.prepaidlockapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.core.app.ActivityCompat
import java.net.NetworkInterface
import java.util.Collections

data class DeviceInfo(
    val serialNumber: String,
    val imei1: String?,
    val imei2: String?,
    val model: String,
    val modelName: String,
    val manufacturer: String,
    val androidVersion: String,
    val batteryLevel: Int,
    val batteryCapacity: Int,
    val batteryStatus: String,
    val location: LocationData?,
    val ipAddress: String,
    val macAddress: String,
    val networkOperator: String,
    val networkType: String
)

data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float
)

class DeviceInfoManager(private val context: Context) {

    fun getDeviceInfo(): DeviceInfo {
        return DeviceInfo(
            serialNumber = getSerialNumber(),
            imei1 = getIMEI(0),
            imei2 = getIMEI(1),
            model = Build.MODEL,
            modelName = Build.DEVICE,
            manufacturer = Build.MANUFACTURER,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            batteryLevel = getBatteryLevel(),
            batteryCapacity = getBatteryCapacity(),
            batteryStatus = getBatteryStatus(),
            location = getLocation(),
            ipAddress = getIPAddress(),
            macAddress = getMacAddress(),
            networkOperator = getNetworkOperator(),
            networkType = getNetworkType()
        )
    }

    private fun getSerialNumber(): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                    Build.getSerial()
                } else {
                    "Permission Required"
                }
            } else {
                @Suppress("DEPRECATION")
                Build.SERIAL
            }
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun getIMEI(slotIndex: Int): String? {
        return try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                return "Permission Required"
            }

            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    telephonyManager.getImei(slotIndex)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    @Suppress("DEPRECATION")
                    telephonyManager.getDeviceId(slotIndex)
                }
                else -> {
                    @Suppress("DEPRECATION")
                    telephonyManager.deviceId
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun getBatteryLevel(): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun getBatteryCapacity(): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) / 1000
    }

    private fun getBatteryStatus(): String {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return when (batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }
    }

    private fun getLocation(): LocationData? {
        return try {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return null
            }

            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val location: Location? = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

            location?.let {
                LocationData(it.latitude, it.longitude, it.accuracy)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun getIPAddress(): String {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress) {
                        val sAddr = addr.hostAddress
                        val isIPv4 = sAddr?.indexOf(':') ?: -1 < 0
                        if (isIPv4) {
                            return sAddr ?: "Unknown"
                        }
                    }
                }
            }
            "Unknown"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun getMacAddress(): String {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val wifiInfo = wifiManager.connectionInfo
            wifiInfo.macAddress ?: "Unknown"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun getNetworkOperator(): String {
        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        return telephonyManager.networkOperatorName ?: "Unknown"
    }

    private fun getNetworkType(): String {
        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        return when (telephonyManager.networkType) {
            TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
            TelephonyManager.NETWORK_TYPE_HSPAP -> "3G HSPA+"
            TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
            TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
            TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
            TelephonyManager.NETWORK_TYPE_NR -> "5G"
            else -> "Unknown"
        }
    }
}