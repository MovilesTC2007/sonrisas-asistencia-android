package mx.tec.sonrisas.asistencia.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import java.lang.reflect.Type
import kotlinx.coroutines.flow.first
import mx.tec.sonrisas.asistencia.data.remote.AttendanceDetailDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareDto
import mx.tec.sonrisas.asistencia.data.remote.ShiftDto

private val Context.offlineDataStore by preferencesDataStore(name = "offline_cache")

// Ultima copia de la estancia, los turnos y los registros recientes del usuario, para usar la app
// sin internet aunque se haya cerrado. Sin la estancia no hay contra que comparar la ubicacion.
// No hay datos sensibles (coordenadas de la estancia, no del usuario). Se borra al cerrar sesion.
object OfflineCache {
    enum class Entry { Daycare, Shifts, Attendance }

    private val gson = Gson()
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    suspend fun save(entry: Entry, value: Any) {
        appContext.offlineDataStore.edit { it[stringPreferencesKey(entry.name)] = gson.toJson(value) }
    }

    suspend fun daycare(): DaycareDto? = read(Entry.Daycare, DaycareDto::class.java)

    suspend fun shifts(): List<ShiftDto>? = read(Entry.Shifts, object : TypeToken<List<ShiftDto>>() {}.type)

    suspend fun attendance(): List<AttendanceDetailDto>? =
        read(Entry.Attendance, object : TypeToken<List<AttendanceDetailDto>>() {}.type)

    suspend fun clear() {
        appContext.offlineDataStore.edit { it.clear() }
    }

    private suspend fun <T> read(entry: Entry, type: Type): T? {
        val json = appContext.offlineDataStore.data.first()[stringPreferencesKey(entry.name)] ?: return null
        return try {
            gson.fromJson<T>(json, type)
        } catch (expected: JsonParseException) {
            null
        }
    }
}
