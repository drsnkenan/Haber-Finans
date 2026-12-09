package com.haberfinans.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkState @Inject constructor(@ApplicationContext context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    private fun caps() = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }

    val isOnline: Boolean get() = caps()?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    /** Wi-Fi or another network the system does not bill per byte. */
    val isUnmetered: Boolean get() = caps()?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true

    /** Android "Data Saver" is on for this app (background data restricted). */
    val dataSaverOn: Boolean get() = cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
        cm.isActiveNetworkMetered && cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
}
