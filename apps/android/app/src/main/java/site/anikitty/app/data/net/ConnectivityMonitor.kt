// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import site.anikitty.app.data.diagnostics.AppLog
import site.anikitty.app.data.diagnostics.LogCategory

/**
 * One answer to "does this phone have internet right now?" for the whole app.
 * Screens use it to show saved data honestly instead of failing with raw
 * `UnknownHostException` text.
 */
object ConnectivityMonitor {
    private val _online = MutableStateFlow(true)
    val online: StateFlow<Boolean> = _online.asStateFlow()

    @Volatile
    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val manager = context.applicationContext
            .getSystemService(ConnectivityManager::class.java)
            ?: return
        _online.value = currentlyOnline(manager)
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            manager.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        setOnline(true)
                    }

                    override fun onLost(network: Network) {
                        setOnline(currentlyOnline(manager))
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) {
                        setOnline(
                            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                        )
                    }
                },
            )
        }.onFailure { AppLog.warn(LogCategory.APP, "Network monitor unavailable", it) }
    }

    private fun setOnline(value: Boolean) {
        if (_online.value == value) return
        _online.value = value
        if (value) {
            AppLog.info(LogCategory.APP, "Back online")
        } else {
            AppLog.warn(LogCategory.APP, "Offline — showing saved data")
        }
    }

    private fun currentlyOnline(manager: ConnectivityManager): Boolean {
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
