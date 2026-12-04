package mx.tec.sonrisas.asistencia.data.local

import android.content.Context
import android.content.SharedPreferences

// Datos del telefono que sobreviven al cerrar sesion (TokenStore se borra completo al salir).
// Se leen de forma sincrona porque MainActivity decide con ellos la primera pantalla.
object DeviceFlags {
    private const val PREFS_NAME = "device_prefs"
    private const val KEY_HAS_SIGNED_IN = "has_signed_in"
    private const val KEY_FAILED_LOGINS = "failed_logins"
    private const val KEY_LOGIN_LOCKED_UNTIL = "login_locked_until"
    private const val MAX_FAILED_LOGINS = 5
    private const val LOGIN_LOCK_MILLIS = 60_000L

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // true si alguien ya inicio sesion en este telefono: la app abre en Login en vez de Bienvenida.
    fun hasSignedIn(): Boolean = prefs.getBoolean(KEY_HAS_SIGNED_IN, false)

    fun markSignedIn() {
        prefs.edit().putBoolean(KEY_HAS_SIGNED_IN, true).apply()
    }

    // Bloqueo de 1 minuto tras 5 intentos fallidos (el servidor permite 5 por minuto).
    fun loginLockedUntil(): Long = prefs.getLong(KEY_LOGIN_LOCKED_UNTIL, 0L)

    fun loginAttemptsLeft(): Int = MAX_FAILED_LOGINS - prefs.getInt(KEY_FAILED_LOGINS, 0)

    // Regresa hasta cuando queda bloqueado, o 0 si aun quedan intentos.
    fun registerFailedLogin(serverLimited: Boolean): Long {
        val failures = prefs.getInt(KEY_FAILED_LOGINS, 0) + 1
        if (failures < MAX_FAILED_LOGINS && !serverLimited) {
            prefs.edit().putInt(KEY_FAILED_LOGINS, failures).apply()
            return 0L
        }
        val until = System.currentTimeMillis() + LOGIN_LOCK_MILLIS
        prefs.edit().putInt(KEY_FAILED_LOGINS, 0).putLong(KEY_LOGIN_LOCKED_UNTIL, until).apply()
        return until
    }

    fun resetFailedLogins() {
        prefs.edit().remove(KEY_FAILED_LOGINS).remove(KEY_LOGIN_LOCKED_UNTIL).apply()
    }
}
