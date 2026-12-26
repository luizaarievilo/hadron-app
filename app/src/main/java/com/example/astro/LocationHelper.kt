package com.example.astro

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): ObserverLocation? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location = suspendCancellableCoroutine<Location?> { cont ->
                cont.invokeOnCancellation { cts.cancel() }
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .addOnSuccessListener { loc -> cont.resume(loc) }
                    .addOnFailureListener { cont.resume(null) }
            } ?: return null

            val label = resolveCityName(context, location.latitude, location.longitude)
            ObserverLocation(
                latitudeDeg = location.latitude,
                longitudeDeg = location.longitude,
                label = label,
                isGps = true
            )
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCityName(context: Context, lat: Double, lon: Double): String =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext "GPS Ativo"
                val geocoder = Geocoder(context, Locale("pt", "BR"))
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<List<Address>?> { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { list -> cont.resume(list) }
                    }
                } else {
                    geocoder.getFromLocation(lat, lon, 1)
                }
                val addr = addresses?.firstOrNull()
                val city = addr?.subAdminArea ?: addr?.locality ?: addr?.adminArea
                val country = addr?.countryCode
                when {
                    !city.isNullOrBlank() && !country.isNullOrBlank() -> "$city, $country"
                    !city.isNullOrBlank() -> city
                    else -> "GPS Ativo"
                }
            } catch (_: Exception) {
                "GPS Ativo"
            }
        }
}
