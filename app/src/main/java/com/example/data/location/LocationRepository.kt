package com.example.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.example.domain.model.LocationSource
import com.example.domain.model.UserLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume

sealed class GpsLocationResult {
    data class Success(val location: UserLocation) : GpsLocationResult()
    data class Error(val message: String) : GpsLocationResult()
}

class LocationRepository(private val context: Context) {

    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentGpsLocation(): GpsLocationResult = withContext(Dispatchers.IO) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val isLocationEnabled = locationManager?.let {
            it.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                it.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } ?: true

        val androidLocation = runCatching {
            withTimeoutOrNull(10_000L) {
                fetchFusedLocation()
            }
        }.getOrNull() ?: getLastKnownPlatformLocation(locationManager)

        if (androidLocation == null) {
            val msg = if (!isLocationEnabled) {
                "Device location services appear to be turned off. Please enable Location Services or search for your city manually."
            } else {
                "Unable to acquire a GPS fix right now. You can retry or select your city manually."
            }
            return@withContext GpsLocationResult.Error(msg)
        }

        val resolved = reverseGeocode(androidLocation.latitude, androidLocation.longitude)
        GpsLocationResult.Success(resolved)
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchFusedLocation(): Location? = suspendCancellableCoroutine { cont ->
        try {
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }

            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        if (cont.isActive) cont.resume(loc)
                    } else {
                        runCatching {
                            fusedClient.lastLocation
                                .addOnSuccessListener { lastLoc ->
                                    if (cont.isActive) cont.resume(lastLoc)
                                }
                                .addOnFailureListener {
                                    if (cont.isActive) cont.resume(null)
                                }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                .addOnFailureListener {
                    runCatching {
                        fusedClient.lastLocation
                            .addOnSuccessListener { lastLoc ->
                                if (cont.isActive) cont.resume(lastLoc)
                            }
                            .addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
        } catch (_: Throwable) {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownPlatformLocation(locationManager: LocationManager?): Location? {
        if (locationManager == null) return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): UserLocation {
        val address = fetchGeocoderAddress(lat, lon)
        if (address != null) {
            val city = address.locality
                ?: address.subAdminArea
                ?: address.adminArea
                ?: CityGazetteer.findNearestCity(lat, lon).city
            val country = address.countryName ?: ""
            val countryCode = address.countryCode ?: ""
            val nearest = CityGazetteer.findNearestCity(lat, lon)
            val resolvedZone = if (CityGazetteer.haversineKm(lat, lon, nearest.latitude, nearest.longitude) < 150.0) {
                nearest.timeZoneId
            } else if (countryCode.isNotBlank()) {
                CityGazetteer.resolveTimeZoneId(countryCode, lat, lon)
            } else {
                TimeZone.getDefault().id
            }

            return UserLocation(
                city = city,
                country = country.ifBlank { nearest.country },
                countryCode = countryCode.ifBlank { nearest.countryCode },
                latitude = lat,
                longitude = lon,
                timeZoneId = resolvedZone,
                source = LocationSource.GPS
            )
        }

        val nearest = CityGazetteer.findNearestCity(lat, lon)
        val distanceKm = CityGazetteer.haversineKm(lat, lon, nearest.latitude, nearest.longitude)
        return if (distanceKm < 80.0) {
            UserLocation(
                city = nearest.city,
                country = nearest.country,
                countryCode = nearest.countryCode,
                latitude = lat,
                longitude = lon,
                timeZoneId = nearest.timeZoneId,
                source = LocationSource.GPS
            )
        } else {
            UserLocation(
                city = String.format(Locale.US, "%.2f°, %.2f°", lat, lon),
                country = "Near ${nearest.city}, ${nearest.country}",
                countryCode = nearest.countryCode,
                latitude = lat,
                longitude = lon,
                timeZoneId = CityGazetteer.resolveTimeZoneId(nearest.countryCode, lat, lon),
                source = LocationSource.GPS
            )
        }
    }

    suspend fun searchCities(query: String): List<UserLocation> = withContext(Dispatchers.IO) {
        val localMatches = CityGazetteer.search(query).map { it.toUserLocation(LocationSource.MANUAL) }
        val trimmed = query.trim()
        if (trimmed.length < 3 || !Geocoder.isPresent()) {
            return@withContext localMatches
        }

        val geocoderResults = withTimeoutOrNull(3_000L) {
            searchGeocoderByName(trimmed)
        }.orEmpty().mapNotNull { addr ->
            val city = addr.locality ?: addr.subAdminArea ?: addr.featureName ?: addr.adminArea ?: return@mapNotNull null
            val country = addr.countryName ?: return@mapNotNull null
            val code = addr.countryCode ?: ""
            val tz = CityGazetteer.resolveTimeZoneId(code, addr.latitude, addr.longitude)
            UserLocation(
                city = city,
                country = country,
                countryCode = code,
                latitude = addr.latitude,
                longitude = addr.longitude,
                timeZoneId = tz,
                source = LocationSource.MANUAL
            )
        }

        val combined = LinkedHashMap<String, UserLocation>()
        localMatches.forEach { loc ->
            combined["${loc.city.lowercase()}|${loc.country.lowercase()}"] = loc
        }
        geocoderResults.forEach { loc ->
            val key = "${loc.city.lowercase()}|${loc.country.lowercase()}"
            if (!combined.containsKey(key)) {
                combined[key] = loc
            }
        }
        combined.values.toList()
    }

    @Suppress("DEPRECATION")
    private suspend fun fetchGeocoderAddress(lat: Double, lon: Double): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(lat, lon, 1) { list ->
                        if (cont.isActive) cont.resume(list.firstOrNull())
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } else {
            runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun searchGeocoderByName(query: String): List<Address> {
        val geocoder = Geocoder(context, Locale.ENGLISH)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocationName(query, 8) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } else {
            runCatching { geocoder.getFromLocationName(query, 8).orEmpty() }.getOrElse { emptyList() }
        }
    }
}
