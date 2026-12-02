package mx.tec.sonrisas.asistencia.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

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

    // Response<> en vez del tipo directo para poder leer el 409 sin que Retrofit lance excepcion.
    // AuthInterceptor agrega el token.
    @POST("attendance")
    suspend fun createAttendance(@Body body: AttendanceRequestDto): Response<ResponseBody>

    @GET("users/{userId}/shifts")
    suspend fun getUserShifts(@Path("userId") userId: String): List<ShiftDto>

    @GET("users/{userId}/attendance/details")
    suspend fun getUserAttendanceDetails(
        @Path("userId") userId: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): List<AttendanceDetailDto>

    @GET("daycares/{daycareId}/attendance/details")
    suspend fun getDaycareAttendanceDetails(
        @Path("daycareId") daycareId: String,
        @Query("date") date: String,
    ): List<DaycareAttendanceDto>

    // Estancias (issue #30). El AuthInterceptor ya mete el token, por eso aqui
    // no se pasa el header a mano.
    @GET("daycares")
    suspend fun getDaycares(): List<DaycareSummaryDto>

    @GET("daycares/{id}")
    suspend fun getDaycare(@Path("id") daycareId: String): DaycareDto
}
