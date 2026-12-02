package mx.tec.sonrisas.asistencia.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

// Endpoints del backend FastAPI. Agregar aqui los que se vayan necesitando.
@Suppress("TooManyFunctions")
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

    // Direccion endpoints.
    @GET("reports/overview")
    suspend fun getOverview(): OverviewDto

    // El dashboard de Direccion necesita cobertura/nivel por estancia (report_daycares);
    // la pantalla de Estancias (feature/30, arriba) necesita geolocalizacion (get_all_daycares).
    // Mismo recurso, formas distintas -> el backend expone el resumen de Direccion en
    // /reports/daycares en vez de pisar GET /daycares.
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
