package com.example.prepaidlockapp

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class ConnectionTestActivity : AppCompatActivity() {

    private lateinit var resultText: TextView
    private lateinit var testButton: Button


    private val TEST_URL = "http://192.168.77.53:3000/api/devices"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        resultText = TextView(this).apply {
            text = "Click button to test connection"
            textSize = 16f
            setPadding(0, 20, 0, 20)
        }

        testButton = Button(this).apply {
            text = "Test Backend Connection"
            setOnClickListener { testConnection() }
        }

        layout.addView(testButton)
        layout.addView(resultText)
        setContentView(layout)
    }

    private fun testConnection() {
        CoroutineScope(Dispatchers.Main).launch {
            resultText.text = "Testing connection...\n\n"
            testButton.isEnabled = false

            val result = withContext(Dispatchers.IO) {
                testBackendConnection()
            }

            resultText.text = result
            testButton.isEnabled = true
        }
    }

    private fun testBackendConnection(): String {
        val results = StringBuilder()

        try {
            results.append("Testing: $TEST_URL\n\n")


            results.append("Test 1: Connecting...\n")
            val url = URL(TEST_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            val responseCode = connection.responseCode
            results.append("Connected!\n")
            results.append("Response Code: $responseCode\n\n")


            if (responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().readText()
                results.append("Test 2: Reading response...\n")
                results.append("Response received!\n")
                results.append("Data: ${response.take(100)}...\n\n")
                results.append("SUCCESS! Backend is accessible!\n\n")
                results.append("Your app should work now.\n")
                results.append("If not, check Logcat for errors.")
            } else {
                results.append("Unexpected response code: $responseCode\n")
            }

            connection.disconnect()

        } catch (e: java.net.ConnectException) {
            results.append("CONNECTION REFUSED\n\n")
            results.append("Possible causes:\n")
            results.append("1. Backend not running\n")
            results.append("   → Run: npm run dev\n\n")
            results.append("2. Wrong IP address\n")
            results.append("   → Current: $TEST_URL\n")
            results.append("   → Check: ipconfig (Windows) or ifconfig (Mac)\n\n")
            results.append("3. Phone and computer on different WiFi\n")

        } catch (e: java.net.SocketTimeoutException) {
            results.append("TIMEOUT\n\n")
            results.append("Backend is running but not responding.\n\n")
            results.append("Fixes:\n")
            results.append("1. Check firewall settings\n")
            results.append("2. Restart backend server\n")
            results.append("3. Try different port (e.g., 3001)\n")

        } catch (e: java.net.UnknownHostException) {
            results.append("UNKNOWN HOST\n\n")
            results.append("Cannot resolve: $TEST_URL\n\n")
            results.append("Fixes:\n")
            results.append("1. Check IP address is correct\n")
            results.append("2. Make sure phone has internet\n")
            results.append("3. Verify WiFi connection\n")

        } catch (e: Exception) {
            results.append("ERROR: ${e.javaClass.simpleName}\n")
            results.append("Message: ${e.message}\n\n")
            results.append("This is unexpected. Check Logcat for details.\n")
            Log.e("ConnectionTest", "Error", e)
        }

        return results.toString()
    }
}