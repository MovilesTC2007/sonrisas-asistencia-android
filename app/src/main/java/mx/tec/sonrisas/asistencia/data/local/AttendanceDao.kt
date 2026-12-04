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

    @Query(
        "SELECT COUNT(*) FROM attendance " +
            "WHERE syncState = 'Pending' AND userId = :userId AND attendanceDate = :date",
    )
    suspend fun pendingEntryCount(userId: String, date: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckOut(entity: CheckOutEntity)

    @Query("SELECT * FROM checkout WHERE syncState = 'Pending'")
    suspend fun pendingCheckOuts(): List<CheckOutEntity>

    @Query(
        "SELECT COUNT(*) FROM checkout " +
            "WHERE syncState = 'Pending' AND userId = :userId AND attendanceDate = :date",
    )
    suspend fun pendingCheckOutCount(userId: String, date: String): Int

    // Entradas y salidas que siguen sin confirmarse con el servidor (sin internet).
    @Query(
        "SELECT (SELECT COUNT(*) FROM attendance WHERE syncState = 'Pending') + " +
            "(SELECT COUNT(*) FROM checkout WHERE syncState = 'Pending')",
    )
    suspend fun pendingCount(): Int
}
