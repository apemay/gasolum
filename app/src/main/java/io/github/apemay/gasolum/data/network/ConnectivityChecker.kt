// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Minimal connectivity checks used by the refresh policy. */
class ConnectivityChecker(private val context: Context) {

    private val manager: ConnectivityManager?
        get() = context.getSystemService(ConnectivityManager::class.java)

    fun isOnline(): Boolean {
        val cm = manager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isOnWifi(): Boolean {
        val cm = manager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
