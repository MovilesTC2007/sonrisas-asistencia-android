package mx.tec.sonrisas.asistencia

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.local.AttendanceLocal
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.data.repository.ClockResult
import mx.tec.sonrisas.asistencia.data.repository.todayWorkday
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException

// CP-30 (RNFR-02): una entrada registrada sin internet se conserva al reiniciar la app,
// se sincroniza al reconectar y no se duplica.
//
// Requiere el backend local con el seed cargado y un emulador. Usa la cuenta de Marta Pérez
// (turno lunes a viernes). Si Marta ya tiene entrada hoy, o es fin de semana, la prueba se omite.
@RunWith(AndroidJUnit4::class)
class CP30InstrumentedTest {

    private val api = RetrofitClient.api
    private val today = LocalDate.now(ZoneId.of("America/Monterrey")).toString()

    @After
    fun restoreNetwork() {
        setAirplaneMode(enabled = false)
    }

    @Test
    fun offlineClockInSurvivesRestartAndSyncsOnce() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        UserPreferencesRepository.init(context)
        assumeTrue("Fin de semana: Marta no tiene turno hoy", todayWorkday() in 1..5)

        // 1. Sesion en linea como Marta
        val login = AuthRepository.login("marta.perez@sonrisascristal.com", "Test1234!")
        assertTrue("No se pudo iniciar sesion: ${login.exceptionOrNull()}", login.isSuccess)
        val user = UserPreferencesRepository.currentUser()
        assertNotNull("Sin usuario en sesion", user)
        val userId = user!!.userId

        // Si ya hay entrada hoy, el backend responde 409 y la prueba no tiene sentido
        val existing = api.getUserAttendanceDetails(userId, today, today)
        assumeTrue("Marta ya tiene entrada hoy; reinicia su registro y repite", existing.isEmpty())

        // 2. Modo avion y registro de entrada: debe quedar en cola en el telefono
        val dao = AttendanceLocal.dao
        setAirplaneMode(enabled = true)
        waitUntilOnline(expected = false)
        val result = AttendanceRepository().clockIn(locationReview = false)
        assertTrue("Sin internet la entrada debe quedar en cola, pero fue: $result", result is ClockResult.Queued)
        val queued = dao.pending().filter { it.userId == userId && it.attendanceDate == today }
        assertEquals("Entradas pendientes de hoy en Room", 1, queued.size)
        val uuid = queued.single().uuid

        // 3. "Reinicio": un repositorio nuevo debe seguir viendo el registro pendiente en Room
        val afterRestart = AttendanceRepository()
        assertTrue("Tras reiniciar, la entrada pendiente debe seguir ahi", afterRestart.pendingToday().entry)
        assertEquals(1, dao.pending().count { it.uuid == uuid })

        // 4. Reconectar y sincronizar dos veces (la segunda no debe duplicar nada)
        setAirplaneMode(enabled = false)
        waitUntilOnline(expected = true)
        afterRestart.syncPending()
        afterRestart.syncPending()

        // 5. Ya no queda pendiente y el servidor tiene exactamente una entrada de hoy
        assertEquals(0, dao.pending().count { it.uuid == uuid })
        val onServer = api.getUserAttendanceDetails(userId, today, today)
        assertEquals("Entradas de hoy en el servidor", 1, onServer.size)
    }

    private fun setAirplaneMode(enabled: Boolean) {
        val state = if (enabled) "enable" else "disable"
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("cmd connectivity airplane-mode $state")
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }

    private suspend fun waitUntilOnline(expected: Boolean) {
        withTimeout(NETWORK_TIMEOUT_MS) {
            while (isOnline() != expected) delay(POLL_MS)
        }
    }

    private suspend fun isOnline(): Boolean = try {
        api.getUserShifts(UserPreferencesRepository.currentUser()!!.userId)
        true
    } catch (ignored: HttpException) {
        true
    } catch (ignored: IOException) {
        false
    }

    private companion object {
        const val NETWORK_TIMEOUT_MS = 30_000L
        const val POLL_MS = 500L
    }
}
