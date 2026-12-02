package mx.tec.sonrisas.asistencia.data.remote

import com.google.gson.Gson
import java.io.IOException
import java.net.SocketTimeoutException
import retrofit2.HttpException

// Clasificacion de los fallos de red para el issue #30. A partir de la excepcion
// que lanza Retrofit/OkHttp distinguimos tres estados que las pantallas pintan
// distinto:
//   - Server       -> el backend respondio 4xx/5xx (hay conexion, pero error).
//   - NoConnection -> no hay internet (sin conexion).
//   - Timeout      -> la solicitud tardo mas que el timeout de 10s (retardo).
sealed interface ApiError {
    data class Server(val message: String) : ApiError
    data object NoConnection : ApiError
    data object Timeout : ApiError
}

// cause guarda la excepcion original de Retrofit/OkHttp para no perderla.
class ApiException(val error: ApiError, cause: Throwable? = null) : Exception(
    when (error) {
        is ApiError.Server -> error.message
        ApiError.NoConnection -> "Sin conexión"
        ApiError.Timeout -> "La solicitud tardó demasiado"
    },
    cause,
)

// Envuelve una llamada al API: si truena, traduce la excepcion a un ApiException
// con su ApiError. El orden importa: SocketTimeoutException es un IOException, asi
// que se atrapa antes.
suspend fun <T> apiCall(call: suspend () -> T): T = try {
    call()
} catch (e: HttpException) {
    val detail = e.response()?.errorBody()?.string()
        ?.let { runCatching { Gson().fromJson(it, ErrorResponseDto::class.java).detail }.getOrNull() }
    throw ApiException(ApiError.Server(detail ?: "Error del servidor (${e.code()})"), e)
} catch (e: SocketTimeoutException) {
    throw ApiException(ApiError.Timeout, e)
} catch (e: IOException) {
    throw ApiException(ApiError.NoConnection, e)
}
