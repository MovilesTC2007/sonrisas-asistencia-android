@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia

import android.os.Build
import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.local.AttendanceLocal
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// CP-36 (RNFP-01): la app instala, abre y completa los flujos base sin cierres en cada version de Android.
// T5 / EJ-36. Corre el MISMO test en cada emulador (API 26 y una reciente, p.ej. 34):
//   ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=mx.tec.sonrisas.asistencia.CP36InstrumentedTest
// Requiere backend local con seed (emulador usa http://10.0.2.2:8000/).
@RunWith(AndroidJUnit4::class)
class CP36InstrumentedTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun CP36_launchesWithoutCrash() {
        Log.i(TAG, "SDK_INT=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE} model=${Build.MODEL}")
        assertTrue("minSdk del proyecto es 26", Build.VERSION.SDK_INT >= 26)
        rule.waitForIdle()
        Thread.sleep(3_000)
        rule.waitForIdle()
        assertFalse("MainActivity se cerro sola (posible crash al arrancar)", rule.activity.isFinishing)
    }

    // Ejercita lo que mas depende de la version: almacenamiento cifrado de sesion (security-crypto),
    // Room, Retrofit/TLS y java.time. Si algo de esto revienta en API 26, falla aqui con la excepcion.
    @Test
    fun CP36_loginStorageRoomAndApiWork() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        UserPreferencesRepository.init(context)

        val login = AuthRepository.login("diego.hernandez@sonrisascristal.com", "Test1234!")
        assertTrue(
            "Login (Encargado) fallo en SDK ${Build.VERSION.SDK_INT}: ${login.exceptionOrNull()}",
            login.isSuccess,
        )
        val user = UserPreferencesRepository.currentUser()
        assertNotNull("La sesion no se guardo (almacenamiento cifrado)", user)

        val today = LocalDate.now().toString()
        val attendance = RetrofitClient.api.getUserAttendanceDetails(user!!.userId, today, today)
        Log.i(TAG, "asistencias hoy: ${attendance.size}")

        val shifts = RetrofitClient.api.getUserShifts(user.userId)
        Log.i(TAG, "turnos: ${shifts.size}")

        val pending = AttendanceLocal.dao.pending()
        Log.i(TAG, "pendientes en Room: ${pending.size}")
    }

    private companion object {
        const val TAG = "CP36"
    }
}
