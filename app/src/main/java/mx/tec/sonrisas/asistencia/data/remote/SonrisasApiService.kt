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
interface SonrisasApiService {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): LoginResponseDto

    // Se llama justo despues de login(), antes de guardar la sesion, por eso
    // el token va explicito en vez de dejarselo al AuthInterceptor.
    @GET("roles/{roleId}")
    suspend fun getRole(
        @Path("roleId") roleId: String,
        @Header("Authorization") bearerToken: String,
    ): RoleResponseDto

    // AuthInterceptor agrega el Authorization header; el backend hace blacklist
    // del token (204 No Content).
    @POST("auth/logout")
    suspend fun logout()

    // Direccion endpoints
    @GET("reports/overview")
    suspend fun getOverview(): OverviewDto

    @GET("daycares")
    suspend fun getDaycares(): DaycareListDto

    @GET("daycares/{id}/summary")
    suspend fun getDaycareSummary(@Path("id") id: String): DaycareSummaryDto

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
