package mx.tec.sonrisas.asistencia.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

// Endpoints del backend FastAPI. Agregar aqui los que se vayan necesitando.
interface SonrisasApiService {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): LoginResponseDto

    // Login pasa el token antes de guardarlo; en las demás llamadas lo agrega AuthInterceptor.
    @GET("roles/{roleId}")
    suspend fun getRole(
        @Path("roleId") roleId: String,
        @Header("Authorization") bearerToken: String? = null,
    ): RoleResponseDto

    @GET("positions/{positionId}")
    suspend fun getPosition(@Path("positionId") positionId: String): PositionResponseDto

    @GET("daycares/{daycareId}")
    suspend fun getDaycare(@Path("daycareId") daycareId: String): DaycareResponseDto

    @GET("daycares/{daycareId}/personnel")
    suspend fun getDaycarePersonnel(@Path("daycareId") daycareId: String): List<StaffIdDto>

    @GET("users/{userId}")
    suspend fun getUser(@Path("userId") userId: String): StaffDto

    @POST("invitations")
    suspend fun createInvitation(@Body body: InvitationRequestDto): InvitationResponseDto

    // AuthInterceptor agrega el Authorization header; el backend hace blacklist
    // del token (204 No Content).
    @POST("auth/logout")
    suspend fun logout()
}
