@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia

import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// CP-15 (RF-15): permisos de la app y aviso de privacidad. T2 / EJ-15.
// La parte de API (no crear cuenta sin aceptar el aviso) esta en CP15Test.CP15_api_*.
//
// AJUSTA: CREATE_ACCOUNT_TEXT es el texto del boton/enlace de la pantalla de inicio de sesion que
// abre "Crear cuenta". Si la app abre directo en una sesion guardada, cierra sesion antes de correrlo.
@RunWith(AndroidJUnit4::class)
class CP15InstrumentedTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String, timeoutMs: Long = 8_000): Boolean = try {
        rule.waitUntil(timeoutMs) {
            rule.onAllNodesWithText(text, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }
        true
    } catch (ignored: androidx.compose.ui.test.ComposeTimeoutException) {
        false
    }

    @Test
    fun CP15_manifestDeclaresLocationPermission() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext

        @Suppress("DEPRECATION")
        val perms = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.toList().orEmpty()
        println("CP-15 permisos declarados: $perms")
        assertTrue(
            "La app tiene pantalla de aviso de ubicacion pero el manifest no declara ACCESS_FINE/COARSE_LOCATION: $perms",
            perms.any { it.endsWith("ACCESS_FINE_LOCATION") || it.endsWith("ACCESS_COARSE_LOCATION") },
        )
    }

    @Test
    fun CP15_privacyNoticeReachableFromCreateAccount() {
        rule.waitForIdle()
        // Instalacion limpia: la app abre en Bienvenida; ir a Login, donde esta "Código de invitación".
        val enLogin = waitForText(CREATE_ACCOUNT_TEXT, timeoutMs = 2_000)
        if (!enLogin) {
            rule.onAllNodesWithText("Iniciar sesión", substring = true, ignoreCase = true)[0].performClick()
        }
        assertTrue(
            "No encontre '$CREATE_ACCOUNT_TEXT' en la pantalla inicial; ajusta la constante",
            waitForText(CREATE_ACCOUNT_TEXT),
        )
        rule.onAllNodesWithText(CREATE_ACCOUNT_TEXT, substring = true, ignoreCase = true)[0].performClick()
        assertTrue(
            "Crear cuenta no muestra 'Acepto el aviso de privacidad'",
            waitForText("Acepto el aviso de privacidad"),
        )
        assertTrue(
            "Crear cuenta no muestra el enlace 'Leer aviso de privacidad'",
            waitForText("Leer aviso de privacidad"),
        )
        rule.onAllNodesWithText("Leer aviso de privacidad", substring = true, ignoreCase = true)[0].performClick()
        assertTrue("El aviso de privacidad no abre su pantalla", waitForText("Desliza para leer todo el aviso"))
        assertTrue(
            "La pantalla del aviso debe ser de solo lectura (sin casilla de aceptacion)",
            rule.onAllNodesWithText("Leí y acepto el aviso de privacidad", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isEmpty(),
        )
    }

    private companion object {
        const val CREATE_ACCOUNT_TEXT = "Código de invitación"
    }
}
