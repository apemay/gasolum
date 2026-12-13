/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import io.github.apemay.gasolum.core.domain.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Location via the native `LocationManager` (no Play Services).
 *
 * Order: last known GPS/NETWORK position and, if there is none, a one-shot
 * request with `getCurrentLocation` (API 30+) with a timeout.
 */
class AndroidLocationProvider(private val context: Context) {

    fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    suspend fun currentLocation(): GeoPoint? {
        if (!hasPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        lastKnown(manager)?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return withTimeoutOrNull(TIMEOUT_MS) { requestCurrent(manager) }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(manager: LocationManager): GeoPoint? {
        val candidates = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        ).mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }
        val best = candidates.maxByOrNull(Location::getTime) ?: return null
        return GeoPoint(best.latitude, best.longitude)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @SuppressLint("MissingPermission")
    private suspend fun requestCurrent(manager: LocationManager): GeoPoint? = suspendCancellableCoroutine { continuation ->
        val provider = when {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        var settled = false
        runCatching {
            manager.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(context)) { location ->
                if (!settled) {
                    settled = true
                    continuation.resume(location?.let { GeoPoint(it.latitude, it.longitude) })
                }
            }
        }.onFailure {
            if (!settled) {
                settled = true
                continuation.resume(null)
            }
        }
        continuation.invokeOnCancellation { if (!settled) settled = true }
    }

    private companion object {
        const val TIMEOUT_MS = 8_000L
    }
}
