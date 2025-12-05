package com.example.prepaidlockapp

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object BackendApiService {


    private const val BASE_URL = "http://192.168.0.183:3000/api/devices"
    private const val TAG = "BackendAPI"

    suspend fun registerDevice(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                Log.d(TAG, "Starting device registration...")
                Log.d(TAG, "Target URL: $BASE_URL")

                val deviceInfo = DeviceInfoHelper.collectDeviceInfo(context)
                val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)


                val jsonData = JSONObject().apply {
                    put("android_id", deviceInfo.androidId)
                    put("device_model", deviceInfo.modelName)
                    put("manufacturer", deviceInfo.manufacturer)
                    put("android_version", deviceInfo.androidVersion)
                    put("imei1", deviceInfo.imei1 ?: "N/A")
                    put("serial_number", deviceInfo.serialNumber ?: "N/A")
                    put("phone_number_1", deviceInfo.phoneNumber1 ?: "N/A")
                    put("sim_serial_1", deviceInfo.simSerial1 ?: "N/A")
                    put("network_operator", deviceInfo.networkOperator ?: "N/A")
                    put("ip_address", deviceInfo.ipAddress ?: "N/A")
                    put("battery_level", deviceInfo.batteryLevel)
                    put("is_locked", false)
                    put("is_online", true)
                    put("registered", true)
                    put("balance", 0.0)

                    // Location if available
                    deviceInfo.latitude?.let { put("last_latitude", it) }
                    deviceInfo.longitude?.let { put("last_longitude", it) }
                }

                Log.d(TAG, "Registration data:")
                Log.d(TAG, jsonData.toString(2))

                // Send POST request
                val url = URL(BASE_URL)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                connection.doOutput = true
                connection.doInput = true
                connection.connectTimeout = 15000
                connection.readTimeout = 15000


                val writer = OutputStreamWriter(connection.outputStream, "UTF-8")
                writer.write(jsonData.toString())
                writer.flush()
                writer.close()


                val responseCode = connection.responseCode
                Log.d(TAG, "Response code: $responseCode")

                val isSuccess = responseCode == HttpURLConnection.HTTP_OK ||
                        responseCode == HttpURLConnection.HTTP_CREATED

                if (isSuccess) {

                    val reader = BufferedReader(InputStreamReader(connection.inputStream))
                    val response = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        response.append(line)
                    }
                    reader.close()

                    Log.d(TAG, "Response: $response")


                    prefs.edit().apply {
                        putBoolean("device_registered", true)
                        putString("device_id", deviceInfo.androidId)
                        putLong("registration_time", System.currentTimeMillis())
                        apply()
                    }

                    Log.d(TAG, "DEVICE REGISTERED SUCCESSFULLY!")
                    true
                } else {

                    val errorStream = connection.errorStream
                    if (errorStream != null) {
                        val reader = BufferedReader(InputStreamReader(errorStream))
                        val error = StringBuilder()
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            error.append(line)
                        }
                        reader.close()
                        Log.e(TAG, "Error response: $error")
                    }

                    Log.e(TAG, "Registration failed with code: $responseCode")
                    false
                }

            } catch (e: java.net.ConnectException) {
                Log.e(TAG, "CONNECTION REFUSED - Backend not reachable")
                Log.e(TAG, "   → Check: 1) Backend running? 2) Correct IP? 3) Same WiFi?")
                false
            } catch (e: java.net.SocketTimeoutException) {
                Log.e(TAG, "TIMEOUT - Backend not responding")
                false
            } catch (e: Exception) {
                Log.e(TAG, "Registration error: ${e.javaClass.simpleName}")
                Log.e(TAG, "   Message: ${e.message}")
                e.printStackTrace()
                false
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun getDeviceByAndroidId(context: Context, androidId: String): JSONObject? {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val getUrl = "$BASE_URL/android/$androidId"
                Log.d(TAG, "Getting device: $getUrl")

                val url = URL(getUrl)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "application/json")
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                val responseCode = connection.responseCode
                Log.d(TAG, "GET Response: $responseCode")

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val reader = BufferedReader(InputStreamReader(connection.inputStream))
                    val response = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        response.append(line)
                    }
                    reader.close()

                    val jsonResponse = JSONObject(response.toString())
                    if (jsonResponse.has("data")) {
                        jsonResponse.optJSONObject("data")
                    } else {
                        jsonResponse
                    }
                } else {
                    Log.w(TAG, "Device not found or error: $responseCode")
                    null
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error getting device: ${e.message}")
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun updateDeviceStatus(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val deviceInfo = DeviceInfoHelper.collectDeviceInfo(context)
                val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)

                val jsonData = JSONObject().apply {
                    put("is_online", true)
                    put("is_locked", prefs.getBoolean("is_locked", false))
                    put("battery_level", deviceInfo.batteryLevel)
                    put("last_seen", System.currentTimeMillis())

                    deviceInfo.latitude?.let { put("last_latitude", it) }
                    deviceInfo.longitude?.let { put("last_longitude", it) }
                }

                val updateUrl = "$BASE_URL/${deviceInfo.androidId}/status"
                Log.d(TAG, "Updating status: $updateUrl")

                val url = URL(updateUrl)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "PATCH"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                connection.doOutput = true
                connection.connectTimeout = 15000
                connection.readTimeout = 15000

                val writer = OutputStreamWriter(connection.outputStream, "UTF-8")
                writer.write(jsonData.toString())
                writer.flush()
                writer.close()

                val responseCode = connection.responseCode
                Log.d(TAG, "Update response: $responseCode")

                responseCode == HttpURLConnection.HTTP_OK
            } catch (e: Exception) {
                Log.e(TAG, "Error updating status: ${e.message}")
                false
            } finally {
                connection?.disconnect()
            }
        }
    }


    suspend fun trackDevice(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val deviceInfo = DeviceInfoHelper.collectDeviceInfo(context)
                val prefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)

                val jsonData = JSONObject().apply {
                    put("is_online", true)
                    put("battery_level", deviceInfo.batteryLevel)
                    put("last_seen", System.currentTimeMillis())


                    deviceInfo.latitude?.let { put("last_latitude", it) }
                    deviceInfo.longitude?.let { put("last_longitude", it) }
                    deviceInfo.locationAccuracy.let { put("location_accuracy", it) }


                    put("network_type", deviceInfo.networkType ?: "UNKNOWN")
                    put("ip_address", deviceInfo.ipAddress ?: "UNKNOWN")
                }

                val trackUrl = "$BASE_URL/${deviceInfo.androidId}/status"
                Log.d(TAG, "Tracking device: $trackUrl")

                sendPatchRequest(trackUrl, jsonData)
            } catch (e: Exception) {
                Log.e(TAG, "Error tracking device: ${e.message}")
                false
            }
        }
    }


    suspend fun verifySIMCard(context: Context): JSONObject {
        return withContext(Dispatchers.IO) {
            try {
                val currentSim = DeviceInfoHelper.getSimSerial(context)
                val currentImei = DeviceInfoHelper.getImei(context)
                val androidId = DeviceInfoHelper.getAndroidId(context)

                Log.d(TAG, "Verifying SIM card...")
                Log.d(TAG, "   Current SIM: $currentSim")
                Log.d(TAG, "   Current IMEI: $currentImei")


                val deviceData = getDeviceByAndroidId(context, androidId)

                if (deviceData != null) {
                    val registeredSim = deviceData.optString("sim_serial_1", "N/A")
                    val registeredImei = deviceData.optString("imei1", "N/A")

                    val simMatches = currentSim == registeredSim
                    val imeiMatches = currentImei == registeredImei

                    Log.d(TAG, "   Registered SIM: $registeredSim")
                    Log.d(TAG, "   SIM Matches: $simMatches")
                    Log.d(TAG, "   IMEI Matches: $imeiMatches")

                    JSONObject().apply {
                        put("success", true)
                        put("sim_serial", currentSim ?: "N/A")
                        put("imei", currentImei ?: "N/A")
                        put("sim_matches", simMatches)
                        put("imei_matches", imeiMatches)
                        put("is_verified", simMatches && imeiMatches)
                        put("registered_sim", registeredSim)
                        put("registered_imei", registeredImei)
                    }
                } else {
                    Log.w(TAG, "Device not found in backend")
                    JSONObject().apply {
                        put("success", false)
                        put("error", "Device not registered")
                        put("sim_serial", currentSim ?: "N/A")
                        put("imei", currentImei ?: "N/A")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error verifying SIM: ${e.message}")
                JSONObject().apply {
                    put("success", false)
                    put("error", e.message ?: "Unknown error")
                }
            }
        }
    }


    private fun sendPatchRequest(endpoint: String, jsonData: JSONObject): Boolean {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "PATCH"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            val writer = OutputStreamWriter(connection.outputStream, "UTF-8")
            writer.write(jsonData.toString())
            writer.flush()
            writer.close()

            val responseCode = connection.responseCode
            Log.d(TAG, "PATCH Response: $responseCode")

            return responseCode == HttpURLConnection.HTTP_OK
        } catch (e: Exception) {
            Log.e(TAG, "PATCH Error: ${e.message}")
            return false
        } finally {
            connection?.disconnect()
        }
    }


    private fun sendPostRequest(endpoint: String, jsonData: JSONObject): Boolean {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            val writer = OutputStreamWriter(connection.outputStream, "UTF-8")
            writer.write(jsonData.toString())
            writer.flush()
            writer.close()

            val responseCode = connection.responseCode
            Log.d(TAG, "POST Response: $responseCode")

            return responseCode == HttpURLConnection.HTTP_OK ||
                    responseCode == HttpURLConnection.HTTP_CREATED
        } catch (e: Exception) {
            Log.e(TAG, "POST Error: ${e.message}")
            return false
        } finally {
            connection?.disconnect()
        }
    }
}





