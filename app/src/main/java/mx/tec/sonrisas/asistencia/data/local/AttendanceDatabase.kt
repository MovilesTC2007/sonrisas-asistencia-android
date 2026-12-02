package mx.tec.sonrisas.asistencia.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [AttendanceEntity::class], version = 1, exportSchema = false)
abstract class AttendanceDatabase : RoomDatabase() {
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        @Volatile
        private var instance: AttendanceDatabase? = null

        fun get(context: Context): AttendanceDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AttendanceDatabase::class.java,
                "attendance.db",
            ).build().also { instance = it }
        }
    }
}
