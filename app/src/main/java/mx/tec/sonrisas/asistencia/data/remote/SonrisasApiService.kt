package mx.tec.sonrisas.asistencia.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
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

    @GET("positions")
    suspend fun getPositions(): List<PositionCatalogDto>

    @GET("daycares")
    suspend fun getDaycares(): List<DaycareOptionDto>

    @GET("daycares/{daycareId}")
    suspend fun getDaycare(@Path("daycareId") daycareId: String): DaycareResponseDto

    @GET("daycares/{daycareId}/areas")
    suspend fun getDaycareAreas(@Path("daycareId") daycareId: String): List<AreaDto>

    @GET("daycares/{daycareId}/personnel")
    suspend fun getDaycarePersonnel(@Path("daycareId") daycareId: String): List<StaffIdDto>

    @GET("users/{userId}")
    suspend fun getUser(@Path("userId") userId: String): StaffDto

    @PUT("users/{userId}")
    suspend fun updateUser(
        @Path("userId") userId: String,
        @Body body: UserProfileUpdateDto,
    ): Map<String, String>

    @POST("transfers")
    suspend fun transferPersonnel(@Body body: TransferRequestDto): TransferResponseDto

    @GET("users/{userId}/shifts")
    suspend fun getUserShifts(@Path("userId") userId: String): List<ShiftIdDto>

    @GET("shifts/{shiftId}")
    suspend fun getShift(@Path("shiftId") shiftId: String): ShiftDto

    @POST("shifts")
    suspend fun createShift(@Body body: ShiftRequestDto): Map<String, String>

    @PUT("shifts/{shiftId}")
    suspend fun updateShift(
        @Path("shiftId") shiftId: String,
        @Body body: ShiftRequestDto,
    ): Map<String, String>

    @GET("users/{userId}/attendance")
    suspend fun getUserAttendance(@Path("userId") userId: String): List<AttendanceIdDto>

    @GET("attendance/{attendanceId}")
    suspend fun getAttendance(@Path("attendanceId") attendanceId: String): AttendanceDto

    @PUT("attendance/{attendanceId}")
    suspend fun updateAttendance(
        @Path("attendanceId") attendanceId: String,
        @Body body: AttendanceUpdateDto,
    ): Map<String, String>

    @POST("personnel-history")
    suspend fun createPersonnelHistory(@Body body: PersonnelHistoryRequestDto): Map<String, String>

    @POST("invitations")
    suspend fun createInvitation(@Body body: InvitationRequestDto): InvitationResponseDto

    // AuthInterceptor agrega el Authorization header; el backend hace blacklist
    // del token (204 No Content).
    @POST("auth/logout")
    suspend fun logout()
}
