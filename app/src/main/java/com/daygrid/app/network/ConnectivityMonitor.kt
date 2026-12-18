package com.daygrid.app.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Validated-internet connectivity state (2.0 automatic offline mode).
 *
 * "Online" requires the default network to have both INTERNET and VALIDATED
 * capabilities — being associated with Wi-Fi/mobile without upstream internet
 * still counts as offline. Updates arrive via ConnectivityManager callbacks
 * only (no polling, no broadcasts UI code must manage).
 *
 * Requires ACCESS_NETWORK_STATE (a normal permission; it grants no network
 * access and no data leaves the device because of it).
 */
object ConnectivityMonitor {

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    @Volatile private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        _isOnline.value = currentIsOnline(appContext)
        val manager =
            appContext.getSystemService(ConnectivityManager::class.java) ?: return
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateFromCapabilities(appContext)
            }

            override fun onLost(network: Network) {
                updateFromCapabilities(appContext)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                _isOnline.value = hasValidatedInternet(networkCapabilities)
            }
        })
    }

    fun currentIsOnline(context: Context): Boolean {
        val manager =
            context.applicationContext.getSystemService(ConnectivityManager::class.java)
                ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return hasValidatedInternet(capabilities)
    }

    private fun updateFromCapabilities(context: Context) {
        _isOnline.value = currentIsOnline(context)
    }

    private fun hasValidatedInternet(capabilities: NetworkCapabilities): Boolean =
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
