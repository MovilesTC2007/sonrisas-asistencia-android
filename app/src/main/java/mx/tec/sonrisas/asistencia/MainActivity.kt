package mx.tec.sonrisas.asistencia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.local.DeviceFlags
import mx.tec.sonrisas.asistencia.ui.navigation.SonrisasApp
import mx.tec.sonrisas.asistencia.ui.navigation.UserRole
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Con sesion guardada se entra directo al inicio. Sin sesion: Bienvenida si nadie ha
        // iniciado sesion en este telefono, Login si ya.
        val hasSession = AuthRepository.hasSession()
        if (hasSession) DeviceFlags.markSignedIn()
        val initialRole = AuthRepository.cachedRole() ?: UserRole.Empleado
        val startAtWelcome = !hasSession && !DeviceFlags.hasSignedIn()

        setContent {
            SonrisasAsistenciasTheme {
                var role by rememberSaveable { mutableStateOf(initialRole) }
                SonrisasApp(
                    role = role,
                    startAtLogin = !hasSession,
                    startAtWelcome = startAtWelcome,
                    onRoleResolved = { role = it },
                )
            }
        }
    }
}
