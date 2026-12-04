package mx.tec.sonrisas.asistencia.data.local

import android.content.Context
import android.content.SharedPreferences

// Datos del telefono que sobreviven al cerrar sesion (TokenStore se borra completo al salir).
// Se leen de forma sincrona porque MainActivity decide con ellos la primera pantalla.
object DeviceFlags {
    private const val PREFS_NAME = "device_prefs"
    private const val KEY_HAS_SIGNED_IN = "has_signed_in"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // true si alguien ya inicio sesion en este telefono: la app abre en Login en vez de Bienvenida.
    fun hasSignedIn(): Boolean = prefs.getBoolean(KEY_HAS_SIGNED_IN, false)

    fun markSignedIn() {
        prefs.edit().putBoolean(KEY_HAS_SIGNED_IN, true).apply()
    }
}
