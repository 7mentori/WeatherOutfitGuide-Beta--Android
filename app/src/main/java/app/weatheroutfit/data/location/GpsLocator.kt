package app.weatheroutfit.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface GpsResult {
    data class Fix(val lat: Double, val lon: Double) : GpsResult
    data object PermissionDenied : GpsResult
    data object ServicesOff : GpsResult
    data object Unavailable : GpsResult
}

/** User-triggered, single coarse fix. Only ACCESS_COARSE_LOCATION is requested; no background location. */
class GpsLocator(private val context: Context) {
    private val executor = Executors.newSingleThreadExecutor()

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun currentFix(): GpsResult {
        if (!hasPermission()) return GpsResult.PermissionDenied
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!LocationManagerCompat.isLocationEnabled(lm)) return GpsResult.ServicesOff

        val active = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        for (p in active) {
            val loc = runCatching { withTimeoutOrNull(8_000L) { requestOnce(lm, p) } }.getOrNull()
            if (loc != null) return GpsResult.Fix(loc.latitude, loc.longitude)
        }
        val last = (active + LocationManager.PASSIVE_PROVIDER)
            .firstNotNullOfOrNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        return last?.let { GpsResult.Fix(it.latitude, it.longitude) } ?: GpsResult.Unavailable
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestOnce(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            LocationManagerCompat.getCurrentLocation(lm, provider, signal, executor) {
                if (cont.isActive) cont.resume(it)
            }
        }

    /** Best-effort reverse geocoding (platform Geocoder may be unavailable offline). Returns name + country code. */
    @Suppress("DEPRECATION")
    suspend fun reverse(lat: Double, lon: Double, locale: Locale): Pair<String?, String?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Geocoder.isPresent()) return@runCatching null to null
            val a = Geocoder(context, locale).getFromLocation(lat, lon, 1)?.firstOrNull()
            (a?.locality ?: a?.subAdminArea ?: a?.adminArea) to a?.countryCode
        }.getOrDefault(null to null)
    }
}
