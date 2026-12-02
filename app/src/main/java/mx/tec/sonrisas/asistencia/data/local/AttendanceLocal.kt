package mx.tec.sonrisas.asistencia.data.local

import android.content.Context

object AttendanceLocal {
    private lateinit var appContext: Context

    val dao: AttendanceDao by lazy { AttendanceDatabase.get(appContext).attendanceDao() }

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}
