package mx.tec.sonrisas.asistencia.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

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

    @GET("roles")
    suspend fun getRoles(): List<RoleDto>

    @GET("positions/{positionId}")
    suspend fun getPosition(@Path("positionId") positionId: String): PositionResponseDto

    @GET("positions")
    suspend fun getPositions(): List<PositionCatalogDto>

    // GET /daycares visto por un encargado: catalogo liviano para elegir destino de traslado.
    @GET("daycares")
    suspend fun getDaycareOptions(): List<DaycareOptionDto>

    @GET("daycares/{daycareId}/areas")
    suspend fun getDaycareAreas(@Path("daycareId") daycareId: String): List<AreaDto>

    @GET("daycares/{daycareId}/dashboard")
    suspend fun getDaycareDashboard(
        @Path("daycareId") daycareId: String,
        @Query("date") date: String,
    ): List<DaycareDashboardRowDto>

    @POST("areas")
    suspend fun createArea(@Body body: AreaCreateDto): Map<String, String>

    @PUT("areas/{areaId}")
    suspend fun updateArea(
        @Path("areaId") areaId: String,
        @Body body: AreaUpdateDto,
    ): Map<String, String>

    @GET("daycares/{daycareId}/personnel")
    suspend fun getDaycarePersonnel(@Path("daycareId") daycareId: String): List<StaffIdDto>

    @GET("users/{userId}")
    suspend fun getUser(@Path("userId") userId: String): StaffDto

    @GET("users/me")
    suspend fun getCurrentUser(): UserDto

    @PUT("users/{userId}")
    suspend fun updateUser(
        @Path("userId") userId: String,
        @Body body: UserProfileUpdateDto,
    ): Map<String, String>

    @POST("transfers")
    suspend fun transferPersonnel(@Body body: TransferRequestDto): TransferResponseDto

    @GET("shifts/{shiftId}")
    suspend fun getShift(@Path("shiftId") shiftId: String): ShiftDetailDto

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

    @GET("users/{userId}/requests")
    suspend fun getUserRequests(@Path("userId") userId: String): List<RequestIdDto>

    @GET("requests/{requestId}")
    suspend fun getRequest(@Path("requestId") requestId: String): RequestDto

    @POST("requests")
    suspend fun createRequest(@Body body: RequestInDto): Map<String, String>

    @PUT("requests/{requestId}")
    suspend fun resolveRequest(
        @Path("requestId") requestId: String,
        @Body body: RequestResolveDto,
    ): Map<String, String>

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

    // Response<> por lo mismo: un 400 puede venir de una entrada que aun no se sincroniza.
    @POST("attendance/checkout")
    suspend fun checkOut(@Body body: CheckOutRequestDto): Response<ResponseBody>

    @POST("attendance/incidence")
    suspend fun registerIncidence(@Body body: IncidenceRequestDto): Map<String, String>

    @POST("users/{userId}/deactivate")
    suspend fun deactivateUser(
        @Path("userId") userId: String,
        @Body body: DeactivateRequestDto,
    ): Map<String, String>

    // Sin token: la persona aun no tiene cuenta.
    @POST("invitations/redeem")
    suspend fun redeemInvitation(@Body body: RedeemRequestDto): Map<String, String>

    @PUT("daycares/{id}")
    suspend fun updateDaycare(
        @Path("id") daycareId: String,
        @Body body: DaycareUpdateDto,
    ): Map<String, String>

    @GET("users/{userId}/shifts")
    suspend fun getUserShifts(@Path("userId") userId: String): List<ShiftDto>

    @GET("users/{userId}/attendance/details")
    suspend fun getUserAttendanceDetails(
        @Path("userId") userId: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): List<AttendanceDetailDto>

    @GET("users/{userId}/history")
    suspend fun getUserHistory(@Path("userId") userId: String): List<PersonnelHistoryIdDto>

    @GET("personnel-history/{historyId}")
    suspend fun getPersonnelHistory(@Path("historyId") historyId: String): PersonnelHistoryDto

    @GET("daycares/{daycareId}/attendance/details")
    suspend fun getDaycareAttendanceDetails(
        @Path("daycareId") daycareId: String,
        @Query("date") date: String,
    ): List<DaycareAttendanceDto>

    @GET("daycares/{id}")
    suspend fun getDaycare(@Path("id") daycareId: String): DaycareDto

    // Direccion endpoints.
    @GET("reports/overview")
    suspend fun getOverview(): OverviewDto

    // Cobertura y nivel por estancia para Direccion (report_daycares).
    @GET("reports/daycares")
    suspend fun getDireccionDaycares(): DaycareListDto

    @GET("daycares/{id}/summary")
    suspend fun getDaycareSummary(@Path("id") id: String): DireccionDaycareSummaryDto

    @GET("users/{id}/summary")
    suspend fun getUserSummary(@Path("id") id: String, @Query("month") month: String?): UserSummaryDto

    // ref = cualquier fecha (yyyy-MM-dd) dentro de la semana o mes a consultar; null = hoy.
    @GET("reports/statistics")
    suspend fun getStatistics(@Query("period") period: String, @Query("ref") ref: String?): StatisticsDto

    @GET("reports/history")
    suspend fun getHistory(@Query("period") period: String): HistoryDto

    // Devuelve el archivo (PDF o Excel) ya armado por el backend. @Streaming evita cargarlo
    // en memoria antes de tiempo; Response da acceso al nombre en Content-Disposition.
    @Streaming
    @GET("reports/export")
    suspend fun exportReport(
        @Query("type") type: String,
        @Query("format") format: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("daycare_id") daycareId: String?,
    ): Response<ResponseBody>
}
