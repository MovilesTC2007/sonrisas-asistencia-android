package mx.tec.sonrisas.asistencia.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException
import org.json.JSONObject

// Guarda el access_token cifrado con una llave del Android Keystore (nunca sale
// del dispositivo). role_description viaja aqui tambien, no en DataStore, porque
// MainActivity necesita leerla de forma sincrona al arrancar la app para decidir
// la pantalla inicial, y SharedPreferences es sincrono mientras que DataStore no.
object TokenStore {
    private const val PREFS_NAME = "auth_secure_prefs"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_ROLE_DESCRIPTION = "role_description"
    private const val JWT_PARTS_COUNT = 3

    private lateinit var prefs: SharedPreferences

    // Avisa a la UI que debe regresar a login:
    // sesion vencida detectada localmente (exp del JWT) o rechazada por el
    // backend (401, ver AuthInterceptor). false = nada que reportar.
    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    fun init(context: Context) {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        prefs = EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun saveSession(accessToken: String, roleDescription: String) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_ROLE_DESCRIPTION, roleDescription)
            .apply()
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    fun getRoleDescription(): String? = prefs.getString(KEY_ROLE_DESCRIPTION, null)

    // Considera "sin sesion" un token ausente o ya vencido (el access token
    // dura 30 min); evita saltar directo al home con un token inservible.
    fun hasSession(): Boolean {
        val token = getAccessToken() ?: return false
        if (isExpired(token)) {
            clear()
            return false
        }
        return true
    }

    // Logout explicito pedido por el usuario: no es una sesion "expirada", por
    // lo que no dispara el aviso de sessionExpired.
    fun clear() {
        prefs.edit().clear().apply()
    }

    // Token vencido (detectado localmente) o rechazado por el backend con 401
    // (AuthInterceptor). A diferencia de clear(), esto si avisa a la UI.
    fun expire() {
        clear()
        _sessionExpired.value = true
    }

    // Llamar una vez que SonrisasApp ya regreso a login en reaccion al aviso.
    fun consumeSessionExpired() {
        _sessionExpired.value = false
    }

    // Lee el claim "exp" del JWT sin verificar la firma (eso ya lo hizo el
    // backend al emitirlo); es solo una revision local para no mostrar UI con
    // un token que sabemos inservible, no un control de seguridad.
    private fun isExpired(token: String): Boolean {
        val payload = token.split(".").takeIf { it.size == JWT_PARTS_COUNT }?.get(1) ?: return true
        return try {
            val decoded = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            val exp = JSONObject(String(decoded, Charsets.UTF_8)).optLong("exp", 0L)
            exp == 0L || exp < System.currentTimeMillis() / 1000
        } catch (expected: IllegalArgumentException) {
            true // token mal formado -> tratar como vencido
        } catch (expected: JSONException) {
            true
        }
    }
}
