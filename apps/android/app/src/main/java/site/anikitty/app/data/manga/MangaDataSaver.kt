// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.data.manga

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper

/**
 * The reader's data saver.
 *
 * A manga page is a large image, and a chapter is thirty or more of them, so a
 * chapter read on mobile data costs far more than the same chapter on Wi-Fi.
 * While the phone is on mobile data the reader asks the source for a smaller
 * copy of each page; on Wi-Fi it loads the full size.
 *
 * Nothing is guessed: a page only shrinks when the source itself offers a
 * smaller image (see [MangaSource.smallerPage]). A source that offers none
 * loads its full page on both networks, which is the honest answer rather than
 * a url rewritten into a 404.
 */
object MangaDataSaver {

    /** True when the active network is mobile data rather than Wi-Fi or Ethernet. */
    fun onMobileData(context: Context): Boolean {
        val manager = context.applicationContext
            .getSystemService(ConnectivityManager::class.java)
            ?: return false
        return isMobileData(manager)
    }

    /**
     * Reports whether the phone is on mobile data now, and again every time the
     * active network changes, so a reader that moves from Wi-Fi to mobile data
     * mid-chapter switches page size without being reopened.
     *
     * [onChange] is always called on the main thread. Call the returned
     * function to stop watching.
     */
    fun observe(context: Context, onChange: (Boolean) -> Unit): () -> Unit {
        val manager = context.applicationContext
            .getSystemService(ConnectivityManager::class.java)
            ?: return { }
        val main = Handler(Looper.getMainLooper())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                report()
            }

            override fun onLost(network: Network) {
                report()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                report()
            }

            private fun report() {
                val value = isMobileData(manager)
                main.post { onChange(value) }
            }
        }
        val registered = runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
        return {
            if (registered) runCatching { manager.unregisterNetworkCallback(callback) }
        }
    }

    /**
     * The page to load for [page].
     *
     * A chapter saved on the device is already a local file with nothing
     * smaller to fetch, so a saved chapter always reads at full size.
     */
    fun page(page: MangaPage, source: MangaSource?, dataSaver: Boolean): MangaPage {
        if (!dataSaver) return page
        if (page.url.startsWith("file://")) return page
        return source?.smallerPage(page) ?: page
    }

    private fun isMobileData(manager: ConnectivityManager): Boolean {
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        // Wi-Fi and Ethernet are never mobile data, even when the hotspot
        // behind them is metered.
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return false
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            manager.isActiveNetworkMetered
    }
}
