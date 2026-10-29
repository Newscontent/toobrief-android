package com.prod.contentnews.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Composable
actual fun rememberCoarseLocationRequester(
    onResult: (city: String?, state: String?) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val callback = rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            callback.value(null, null)
            return@rememberLauncherForActivityResult
        }
        resolveCoarseCity(context, callback.value)
    }
    return remember(launcher) {
        {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                resolveCoarseCity(context, callback.value)
            } else {
                launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }
}

private fun resolveCoarseCity(
    context: Context,
    onResult: (city: String?, state: String?) -> Unit,
) {
    if (!Geocoder.isPresent()) {
        onResult(null, null)
        return
    }
    CoroutineScope(Dispatchers.Main).launch {
        val pair = withContext(Dispatchers.IO) {
            runCatching {
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val cached = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                    .mapNotNull { provider ->
                        runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
                    }
                    .maxByOrNull { it.time }
                val freshCached = cached?.takeIf { System.currentTimeMillis() - it.time < 60 * 60 * 1000L }
                val location = freshCached ?: currentNetworkLocation(context, locationManager) ?: cached
                if (location == null) return@runCatching null
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val results = geocoder.getFromLocation(location.latitude, location.longitude, 1).orEmpty()
                val address = results.firstOrNull()
                val city = address?.locality?.trim()?.takeIf { it.isNotEmpty() }
                    ?: address?.subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
                val state = address?.adminArea?.trim()?.takeIf { it.isNotEmpty() }
                city to state
            }.getOrNull()
        }
        if (pair != null) {
            onResult(pair.first, pair.second)
        } else {
            onResult(null, null)
        }
    }
}

private suspend fun currentNetworkLocation(context: Context, manager: LocationManager): Location? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
        !runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
    ) return null
    return withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            runCatching {
                manager.getCurrentLocation(
                    LocationManager.NETWORK_PROVIDER,
                    cancellation,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
}
