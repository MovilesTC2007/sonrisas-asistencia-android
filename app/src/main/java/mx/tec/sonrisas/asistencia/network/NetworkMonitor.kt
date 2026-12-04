package mx.tec.sonrisas.asistencia.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

// Estado de conexion del telefono para los banners "sin conexion" de las pantallas de asistencia.
object NetworkMonitor {
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun isOnline(): Boolean {
        val connectivityManager =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
