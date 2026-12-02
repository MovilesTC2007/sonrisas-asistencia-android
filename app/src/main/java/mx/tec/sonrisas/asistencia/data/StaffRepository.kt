package mx.tec.sonrisas.asistencia.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.InvitationRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.StaffDto

data class StaffPositionOption(val id: String, val description: String)

data class NewStaffOptions(
    val daycareId: String,
    val daycareName: String,
    val staffRoleId: String,
    val positions: List<StaffPositionOption>,
)

data class StaffDirectoryEntry(
    val userId: String,
    val name: String,
    val position: String,
)

data class StaffDetails(
    val name: String,
    val role: String,
    val position: String,
    val isActive: Boolean,
    val email: String,
    val daycareName: String,
)

object StaffRepository {
    private val api get() = RetrofitClient.api

    suspend fun getNewStaffOptions(): Result<NewStaffOptions> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            require(currentUser.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }

            val people = loadPersonnel(currentUser.daycareId)
            val roleIds = people.mapNotNull { it.person.roleId }.distinct()
            var staffRoleId: String? = null
            for (roleId in roleIds) {
                val roleDescription = AuthRepository.apiCall { api.getRole(roleId).description }
                if (roleDescription.equals("staff", ignoreCase = true)){
                    staffRoleId = roleId
                    break
                }
            }
            val resolvedStaffRoleId = staffRoleId
                ?: error("No se encontró el rol de personal en esta estancia.")

            val positionIds = people
                .filter { it.person.roleId == resolvedStaffRoleId }
                .mapNotNull { it.person.positionId }
                .distinct()
            val positions = mutableListOf<StaffPositionOption>()
            for (positionId in positionIds) {
                val description = AuthRepository.apiCall { api.getPosition(positionId).description }
                positions += StaffPositionOption(positionId, description)
            }
            positions.sortBy { it.description }
            require(positions.isNotEmpty()) { "No hay puestos disponibles para el personal de esta estancia." }

            val daycare = AuthRepository.apiCall { api.getDaycare(currentUser.daycareId) }
            NewStaffOptions(
                daycareId = currentUser.daycareId,
                daycareName = daycare.name,
                staffRoleId = resolvedStaffRoleId,
                positions = positions,
            )
        }
    }

    suspend fun createInvitation(
        options: NewStaffOptions,
        fullName: String,
        positionId: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        request {
            val nameParts = fullName.trim().split(Regex("\\s+"), limit = 2)
            require(nameParts.size == 2 && nameParts.all(String::isNotBlank)) {
                "Escribe nombre y apellido."
            }
            require(options.positions.any { it.id == positionId }) { "Selecciona un puesto válido." }

            AuthRepository.apiCall {
                api.createInvitation(
                    InvitationRequestDto(
                        daycareId = options.daycareId,
                        roleId = options.staffRoleId,
                        positionId = positionId,
                        name = nameParts[0],
                        lastname = nameParts[1],
                        isActive = false,
                    ),
                )
            }.code
        }
    }

    suspend fun getDirectory(): Result<List<StaffDirectoryEntry>> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            require(currentUser.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }

            val people = loadPersonnel(currentUser.daycareId)
            val positions = mutableMapOf<String, String>()
            people.mapNotNull { it.person.positionId?.takeIf(String::isNotBlank) }
                .distinct()
                .forEach { positionId ->
                    positions[positionId] = AuthRepository.apiCall {
                        api.getPosition(positionId)
                    }.description
                }

            people.filterNot { person ->
                    person.person.positionId
                        ?.let(positions::get)
                        ?.trim()
                        ?.equals("director", ignoreCase = true) == true
                }
                .map { person ->
                    StaffDirectoryEntry(
                        userId = person.userId,
                        name = "${person.person.name} ${person.person.lastname}".trim(),
                        position = person.person.positionId
                            ?.let(positions::get)
                            ?: "Puesto no asignado",
                    )
                }
                .sortedBy { it.name }
        }
    }

    suspend fun getDetails(userId: String): Result<StaffDetails> = withContext(Dispatchers.IO) {
        request {
            require(userId.isNotBlank()) { "No se recibió el identificador del personal." }
            val person = AuthRepository.apiCall { api.getUser(userId) }
            val role = person.roleId?.let {
                AuthRepository.apiCall { api.getRole(it).description }
            } ?: "Rol no asignado"
            val position = person.positionId?.let {
                AuthRepository.apiCall { api.getPosition(it).description }
            } ?: "Puesto no asignado"
            val daycare = AuthRepository.apiCall { api.getDaycare(person.daycareId) }

            StaffDetails(
                name = "${person.name} ${person.lastname}".trim(),
                role = role,
                position = position,
                isActive = person.isActive,
                email = person.email,
                daycareName = daycare.name,
            )
        }
    }

    private suspend fun loadPersonnel(daycareId: String): List<StaffRecord> {
        val ids = AuthRepository.apiCall { api.getDaycarePersonnel(daycareId) }
        val people = mutableListOf<StaffRecord>()
        for (person in ids) {
            val details = AuthRepository.apiCall { api.getUser(person.userId) }
            people += StaffRecord(person.userId, details)
        }
        return people
    }

    private suspend fun <T> request(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: java.io.IOException) {
        Result.failure(e)
    } catch (e: retrofit2.HttpException) {
        Result.failure(e)
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    } catch (e: IllegalStateException) {
        Result.failure(e)
    }

    private data class StaffRecord(val userId: String, val person: StaffDto)
}
