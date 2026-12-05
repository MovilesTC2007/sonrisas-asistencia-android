package mx.tec.sonrisas.asistencia

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.sonrisas.asistencia.data.local.DeviceFlags
import mx.tec.sonrisas.asistencia.data.local.TokenStore
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Credenciales de docker/postgre/seed.sql, una por rol.
private const val DIRECTOR_EMAIL = "laura.gomez@sonrisascristal.com"
private const val ENCARGADO_EMAIL = "diego.hernandez@sonrisascristal.com"
private const val STAFF_EMAIL = "marta.perez@sonrisascristal.com"

// Cuenta aparte: aquí se agotan a propósito los intentos, no debe compartirse con otra prueba.
private const val RETRY_EMAIL = "sofia.ramirez@sonrisascristal.com"
private const val VALID_PASSWORD = "Test1234!"
private const val WRONG_PASSWORD = "incorrecta123"

// El backend acepta 5 solicitudes de login por minuto; este temporizador espacia
// las llamadas de todas las pruebas para no disparar su propio 429.
private object LoginPacer {
    private const val MIN_GAP_MILLIS = 15_000L
    private var lastCallAt = 0L

    @Synchronized
    fun awaitTurn() {
        val wait = MIN_GAP_MILLIS - (System.currentTimeMillis() - lastCallAt)
        if (wait > 0) Thread.sleep(wait)
        lastCallAt = System.currentTimeMillis()
    }
}

@RunWith(AndroidJUnit4::class)
class LoginInstrumentedTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launchAtLoginScreen() {
        TokenStore.clear()
        DeviceFlags.markSignedIn()
        DeviceFlags.resetFailedLogins()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.waitForIdle()
    }

    @After
    fun closeActivity() {
        scenario.close()
    }

    @Test
    fun loginFailsWithWrongPassword() {
        LoginPacer.awaitTurn()
        submitLogin(STAFF_EMAIL, WRONG_PASSWORD)

        composeRule.onNodeWithText("Credenciales inválidas").assertExists()
    }

    @Test
    fun loginSucceedsAsDirector() {
        LoginPacer.awaitTurn()
        submitLogin(DIRECTOR_EMAIL, VALID_PASSWORD)

        composeRule.onAllNodesWithText("Correo electrónico").assertCountEquals(0)
    }

    @Test
    fun loginSucceedsAsEncargado() {
        LoginPacer.awaitTurn()
        submitLogin(ENCARGADO_EMAIL, VALID_PASSWORD)

        composeRule.onAllNodesWithText("Correo electrónico").assertCountEquals(0)
    }

    @Test
    fun loginSucceedsAsStaff() {
        LoginPacer.awaitTurn()
        submitLogin(STAFF_EMAIL, VALID_PASSWORD)

        composeRule.onAllNodesWithText("Correo electrónico").assertCountEquals(0)
    }

    @Test
    fun loginLocksAfterFiveFailedAttempts() {
        repeat(5) {
            LoginPacer.awaitTurn()
            submitLogin(RETRY_EMAIL, WRONG_PASSWORD)
        }

        composeRule.onNodeWithText("Demasiados intentos").assertExists()
    }

    @Test
    fun loginShowsNoConnectionMessageWithoutNetwork() {
        setConnectivityEnabled(false)
        try {
            submitLogin(STAFF_EMAIL, VALID_PASSWORD)
            composeRule.onNodeWithText("Sin conexión").assertExists()
        } finally {
            setConnectivityEnabled(true)
        }
    }

    // Llena correo y contraseña, toca "Entrar" y espera a que la llamada termine.
    private fun submitLogin(email: String, password: String) {
        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextClearance()
        fields[0].performTextInput(email)
        fields[1].performTextClearance()
        fields[1].performTextInput(password)
        composeRule.onNodeWithText("Entrar").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Entrando...").fetchSemanticsNodes().isEmpty()
        }
    }

    private fun setConnectivityEnabled(enabled: Boolean) {
        val state = if (enabled) "enable" else "disable"
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.executeShellCommand("svc wifi $state").close()
        automation.executeShellCommand("svc data $state").close()
        Thread.sleep(2_000)
    }
}
