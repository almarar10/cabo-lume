package com.pixelweather.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.pixelweather.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

sealed interface LocationResult {
    data class Found(val city: City) : LocationResult

    /** Location is off in the phone. */
    data object Disabled : LocationResult
    data object Failed : LocationResult
}

interface LocationSource {
    /** Where the phone is now, as a city. Asks once; it does not follow the phone. */
    suspend fun locate(): LocationResult
}

/** Approximate location of the system, without Google Play services. Needs the permission granted before. */
class DeviceLocation(context: Context) : LocationSource {
    private val context = context.applicationContext

    override suspend fun locate(): LocationResult {
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = context.getSystemService(LocationManager::class.java)
        if (permission != PackageManager.PERMISSION_GRANTED || manager == null) return LocationResult.Failed
        if (!LocationManagerCompat.isLocationEnabled(manager)) return LocationResult.Disabled
        val location = find(manager) ?: return LocationResult.Failed
        val (latitude, longitude) = location.latitude.toHundredths() to location.longitude.toHundredths()
        val address = addressOf(latitude / 100.0, longitude / 100.0)
        return LocationResult.Found(
            cityAt(
                latitude,
                longitude,
                name = address?.run { locality ?: subAdminArea ?: adminArea } ?: context.inAppLanguage().getString(R.string.my_location),
                region = address?.adminArea,
                country = address?.countryName,
            ),
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun find(manager: LocationManager): Location? {
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { it in manager.allProviders && manager.isProviderEnabled(it) }
        val known = providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.elapsedRealtimeNanos }
        val age = known?.let { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos }
        return recentOrNew(known, age ?: Long.MAX_VALUE, providers) { provider ->
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(manager, provider, signal, Runnable::run) {
                    if (continuation.isActive) continuation.resume(it)
                }
            }
        }
    }

    /** Null without network or in phones without this service: the place is then left without a name. */
    private suspend fun addressOf(latitude: Double, longitude: Double): Address? {
        if (!Geocoder.isPresent()) return null
        return withTimeoutOrNull(ADDRESS_MILLIS) {
            runInterruptible(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION") // The replacement needs API 33.
                    Geocoder(context, Locale.forLanguageTag(context.inAppLanguage().getString(R.string.language))).getFromLocation(latitude, longitude, 1)?.firstOrNull()
                } catch (_: IOException) {
                    null
                }
            }
        }
    }

    companion object {
        private const val RECENT_NANOS = 10 * 60 * 1_000_000_000L
        private const val LOCATION_MILLIS = 10_000L
        private const val ADDRESS_MILLIS = 5_000L

        /**
         * For the weather, the place [known] some minutes ago is as good as a new one, and it is there at once.
         * If it is older, the phone may be far from it: the first of the [providers] that answers says where.
         */
        internal suspend fun <P, L : Any> recentOrNew(known: L?, ageNanos: Long, providers: List<P>, ask: suspend (P) -> L?): L? {
            if (known != null && ageNanos < RECENT_NANOS) return known
            return providers.firstNotNullOfOrNull { withTimeoutOrNull(LOCATION_MILLIS) { ask(it) } }
        }

        /** About a kilometre: enough for the weather, and all that is sent and saved. */
        private fun Double.toHundredths(): Int = (this * 100).roundToInt()

        /** The id is negative, so that it is never one of the search, and the same for the same place. */
        internal fun cityAt(latitude: Int, longitude: Int, name: String, region: String?, country: String?) = City(
            id = -((latitude + 9_000L) * 36_001 + (longitude + 18_000L) + 1),
            name = name,
            latitude = latitude / 100.0,
            longitude = longitude / 100.0,
            country = country,
            region = region.takeIf { it != name },
        )
    }
}
