package mx.tec.sonrisas.asistencia.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

// Da el estado de conexion real del telefono para los banners "sin conexion"
// de las pantallas de asistencia (antes era un valor fijo en MockData).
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
