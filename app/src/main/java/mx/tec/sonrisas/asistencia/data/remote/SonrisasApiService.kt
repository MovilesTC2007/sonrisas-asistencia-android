package mx.tec.sonrisas.asistencia.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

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

    // Response<> en vez del tipo directo para poder leer el 409 (UUID repetido = ya sincronizado)
    // sin que Retrofit lance excepcion. AuthInterceptor agrega el token.
    @POST("attendance")
    suspend fun createAttendance(@Body body: AttendanceRequestDto): Response<ResponseBody>

    @GET("users/{userId}/shifts")
    suspend fun getUserShifts(@Path("userId") userId: String): List<ShiftDto>
}
