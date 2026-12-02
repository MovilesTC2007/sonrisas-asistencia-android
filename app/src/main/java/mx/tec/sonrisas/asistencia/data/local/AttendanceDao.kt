package mx.tec.sonrisas.asistencia.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AttendanceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AttendanceEntity)

    // Solo Pending: los Failed los rechazo el servidor y reintentarlos no cambiaria nada.
    @Query("SELECT * FROM attendance WHERE syncState = 'Pending'")
    suspend fun pending(): List<AttendanceEntity>

    // Cuantos registros locales siguen sin confirmarse con el servidor (sin internet).
    @Query("SELECT COUNT(*) FROM attendance WHERE syncState = 'Pending'")
    suspend fun pendingCount(): Int

    // Ultimo turno conocido del usuario, para poder registrar sin internet.
    @Query("SELECT shiftId FROM attendance WHERE userId = :userId ORDER BY attendanceDate DESC LIMIT 1")
    suspend fun lastShiftId(userId: String): String?
}
