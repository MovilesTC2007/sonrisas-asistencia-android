package mx.tec.sonrisas.asistencia

import android.app.Application
import mx.tec.sonrisas.asistencia.data.local.AttendanceLocal
import mx.tec.sonrisas.asistencia.data.local.DeviceFlags
import mx.tec.sonrisas.asistencia.data.local.OfflineCache
import mx.tec.sonrisas.asistencia.data.local.TokenStore
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.network.NetworkMonitor

class SonrisasApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TokenStore.init(this)
        DeviceFlags.init(this)
        UserPreferencesRepository.init(this)
        AttendanceLocal.init(this)
        OfflineCache.init(this)
        NetworkMonitor.init(this)
    }
}
