package com.prod.contentnews.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    val location = providers.firstNotNullOfOrNull { provider ->
        runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
    }
    if (location == null) {
        onResult(null, null)
        return
    }
    CoroutineScope(Dispatchers.Main).launch {
        val pair = withContext(Dispatchers.IO) {
            runCatching {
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
