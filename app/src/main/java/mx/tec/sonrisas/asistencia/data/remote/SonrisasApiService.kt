package mx.tec.sonrisas.asistencia.data.remote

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

    @GET("reports/statistics")
    suspend fun getStatistics(@Query("period") period: String): StatisticsDto

    @GET("reports/history")
    suspend fun getHistory(@Query("period") period: String): HistoryDto
}
