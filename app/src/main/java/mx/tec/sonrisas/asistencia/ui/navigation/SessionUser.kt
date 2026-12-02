package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import mx.tec.sonrisas.asistencia.data.local.CachedUser
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository

// Usuario con sesion iniciada; es null mientras carga o si no hay sesion.
@Composable
internal fun rememberSessionUser(): CachedUser? {
    val user by UserPreferencesRepository.user.collectAsState(initial = null)
    return user
}

internal fun CachedUser?.displayName(): String =
    this?.let { "${it.name} ${it.lastname}".trim() }.orEmpty()
