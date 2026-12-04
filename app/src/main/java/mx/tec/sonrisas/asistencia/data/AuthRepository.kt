package mx.tec.sonrisas.asistencia.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.local.CachedUser
import mx.tec.sonrisas.asistencia.data.local.DeviceFlags
import mx.tec.sonrisas.asistencia.data.local.OfflineCache
import mx.tec.sonrisas.asistencia.data.local.TokenStore
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.LoginRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RedeemRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.UserDto
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.ui.navigation.UserRole

// Sesion: login, crear cuenta con codigo y logout.
object AuthRepository {
    private val api get() = RetrofitClient.api

    suspend fun login(email: String, password: String): Result<UserRole> = apiRequest {
        val login = api.login(LoginRequestDto(email, password))
        val role = api.getRole(login.user.roleId, "Bearer ${login.accessToken}")
        TokenStore.saveSession(login.accessToken, role.description)
        UserPreferencesRepository.save(login.user.toCachedUser())
        DeviceFlags.markSignedIn()
        roleFrom(role.description)
    }

    // Crea la cuenta con el codigo de invitacion (RF-19) y entra con ella. El nombre, la estancia
    // y el puesto salen de la invitacion; la cuenta queda activa y con el aviso aceptado.
    suspend fun redeemInvitation(code: String, email: String, password: String): Result<UserRole> {
        val normalizedEmail = email.trim().lowercase()
        val redeemed = apiRequest {
            api.redeemInvitation(
                RedeemRequestDto(code.trim().uppercase(), normalizedEmail, password, privacyAccepted = true),
            )
        }
        return redeemed.fold(onSuccess = { login(normalizedEmail, password) }, onFailure = { Result.failure(it) })
    }

    // El token se borra aunque el backend no responda: cerrar sesion no depende de la red.
    suspend fun logout() = withContext(Dispatchers.IO) {
        apiRequest { api.logout() }
        TokenStore.clear()
        TokenStore.consumeSessionExpired()
        UserPreferencesRepository.clear()
        OfflineCache.clear()
    }

    fun hasSession(): Boolean = TokenStore.hasSession()
    fun cachedRole(): UserRole? = TokenStore.getRoleDescription()?.let(::roleFrom)

    private fun roleFrom(roleDescription: String): UserRole = when (roleDescription.trim().lowercase()) {
        "director" -> UserRole.Direccion
        "encargado" -> UserRole.Responsable
        else -> UserRole.Empleado
    }

    private fun UserDto.toCachedUser() = CachedUser(
        userId = userId,
        daycareId = daycareId,
        name = name,
        lastname = lastname,
        email = email,
        roleId = roleId,
        positionId = positionId,
        isActive = isActive,
    )
}
