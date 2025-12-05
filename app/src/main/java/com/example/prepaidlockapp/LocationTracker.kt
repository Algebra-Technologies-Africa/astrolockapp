package com.example.prepaidlockapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log  // ✅ ADDED
import androidx.core.content.ContextCompat

object LocationTracker {

    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null

    fun startLocationTracking(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            return
        }

        locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                Log.d("LocationTracker", "Location updated: ${location.latitude}, ${location.longitude}") // ✅ FIXED
            }

            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        try {
            locationManager?.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                60000, // 1 minute
                100f, // 100 meters
                locationListener!!
            )

            locationManager?.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                60000, // 1 minute
                100f, // 100 meters
                locationListener!!
            )
        } catch (e: SecurityException) {
            Log.e("LocationTracker", "Location permission denied") // ✅ FIXED
        } catch (e: Exception) {
            Log.e("LocationTracker", "Location tracking error: ${e.message}") // ✅ FIXED
        }
    }

    fun stopLocationTracking() {
        locationListener?.let {
            locationManager?.removeUpdates(it)
        }
    }
}
