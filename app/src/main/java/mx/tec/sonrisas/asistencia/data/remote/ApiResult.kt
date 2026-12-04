package mx.tec.sonrisas.asistencia.data.remote

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.DateTimeException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response

// Por que fallo una llamada: el backend respondio con error, no hay internet o se agoto el tiempo.
sealed interface ApiError {
    data class Server(val message: String) : ApiError
    data object NoConnection : ApiError
    data object Timeout : ApiError
}

// Fallo con un mensaje en español listo para mostrarse en pantalla.
class ApiException(val error: ApiError, cause: Throwable? = null) : Exception(messageOf(error), cause) {
    constructor(message: String) : this(ApiError.Server(message))
}

private fun messageOf(error: ApiError): String = when (error) {
    is ApiError.Server -> error.message
    ApiError.NoConnection -> "Sin conexión"
    ApiError.Timeout -> "La solicitud tardó demasiado"
}

// "detail" de FastAPI: texto en los errores propios, lista en las validaciones (422).
fun errorDetail(raw: String?): String? = raw?.let {
    runCatching {
        val detail = JsonParser.parseString(it).asJsonObject.get("detail") ?: return@runCatching null
        when {
            detail.isJsonPrimitive -> detail.asString
            detail.isJsonArray && detail.asJsonArray.size() > 0 ->
                detail.asJsonArray[0].asJsonObject.get("msg")?.asString
            else -> null
        }
    }.getOrNull()
}

fun Response<*>.errorDetail(): String? = errorDetail(errorBody()?.string())

// Traduce los fallos de Retrofit/OkHttp a ApiException. SocketTimeoutException es un
// IOException, por eso se atrapa antes.
suspend fun <T> apiCall(call: suspend () -> T): T = try {
    call()
} catch (e: HttpException) {
    val detail = errorDetail(e.response()?.errorBody()?.string())
    throw ApiException(ApiError.Server(detail ?: "Error del servidor (${e.code()})"), e)
} catch (e: SocketTimeoutException) {
    throw ApiException(ApiError.Timeout, e)
} catch (e: IOException) {
    throw ApiException(ApiError.NoConnection, e)
}

// Corre la llamada en IO y la regresa como Result. Los mensajes de require()/error() del
// bloque llegan tal cual a la pantalla. CancellationException se relanza: si se envolviera,
// salir de la pantalla no cancelaria la llamada y la conexion de OkHttp quedaria abierta.
suspend fun <T> apiRequest(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
    try {
        Result.success(apiCall(block))
    } catch (e: CancellationException) {
        throw e
    } catch (e: ApiException) {
        Result.failure(e)
    } catch (e: JsonParseException) {
        Result.failure(ApiException(ApiError.Server("Respuesta inesperada del servidor"), e))
    } catch (e: DateTimeException) {
        Result.failure(e)
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    } catch (e: IllegalStateException) {
        Result.failure(e)
    }
}

// Igual que apiRequest, para operaciones cuyo resultado no importa.
suspend fun apiAction(block: suspend () -> Any?): Result<Unit> = apiRequest(block).map { }
