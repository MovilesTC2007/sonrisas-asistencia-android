package mx.tec.sonrisas.asistencia.data

import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.remote.DaycareListDto
import mx.tec.sonrisas.asistencia.data.remote.DireccionDaycareSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.HistoryDto
import mx.tec.sonrisas.asistencia.data.remote.HistoryItemDto
import mx.tec.sonrisas.asistencia.data.remote.OverviewDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.StatisticsDto
import mx.tec.sonrisas.asistencia.data.remote.UserSummaryDto
import retrofit2.HttpException

// Archivo de reporte tal como lo entrega el backend.
data class ExportedReport(val bytes: ByteArray, val fileName: String, val mimeType: String)

// llamada de datos de los endpoints y traduccion de errores
// implementacion realizada para no trabajar con try cath para el manejo de errores. se reuitliza el authException
@Suppress("TooManyFunctions")
object DireccionRepository {
    private val api get() = RetrofitClient.api

    // Último historial descargado: el detalle de un cambio se toma de aquí (el backend no tiene GET por id).
    @Volatile
    private var lastHistory: List<HistoryItemDto> = emptyList()

    private val FILE_NAME = Regex("filename=\"([^\"]+)\"")

    suspend fun overview(): Result<OverviewDto> = request { api.getOverview() }

    suspend fun daycares(): Result<DaycareListDto> = request { api.getDireccionDaycares() }

    suspend fun daycareSummary(id: String): Result<DireccionDaycareSummaryDto> = request { api.getDaycareSummary(id) }

    // month = "YYYY-MM"; null = mes actual
    suspend fun userSummary(id: String, month: String? = null): Result<UserSummaryDto> =
        request { api.getUserSummary(id, month) }

    // period = "today" | "week" | "month"; ref = "yyyy-MM-dd" dentro del periodo (null = hoy)
    suspend fun statistics(period: String, ref: String? = null): Result<StatisticsDto> =
        request { api.getStatistics(period, ref) }

    suspend fun history(period: String): Result<HistoryDto> =
        request { api.getHistory(period) }.onSuccess { lastHistory = it.items }

    suspend fun historyItem(id: String): Result<HistoryItemDto> {
        lastHistory.firstOrNull { it.id == id }?.let { return Result.success(it) }
        return history("month").mapCatching { dto ->
            dto.items.firstOrNull { it.id == id } ?: throw AuthException("No se encontró el cambio")
        }
    }

    // type = attendance | incidents | turnover | movements | coverage; format = pdf | xlsx
    suspend fun exportReport(
        type: String,
        format: String,
        from: String,
        to: String,
        daycareId: String?,
    ): Result<ExportedReport> = request {
        val response = api.exportReport(type, format, from, to, daycareId)
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw AuthException(
                errorDetail(response.errorBody()?.string()) ?: "Error del servidor (${response.code()})",
            )
        }
        val fileName = response.headers()["Content-Disposition"]
            ?.let { FILE_NAME.find(it)?.groupValues?.get(1) }
            ?: "reporte.${if (format == "pdf") "pdf" else "xlsx"}"
        ExportedReport(
            bytes = body.bytes(),
            fileName = fileName,
            mimeType = body.contentType()?.let { "${it.type}/${it.subtype}" } ?: "application/octet-stream",
        )
    }

    // CancellationException se relanza en vez de envolverse en Result.failure (runCatching la
    // atrapa igual que cualquier otra excepcion): si no, al salir de la pantalla (cambiar de
    // tab, navegar) la cancelacion nunca cancela la llamada de verdad y la conexion de OkHttp
    // se queda a medias. Suficientes de estas (ej. Inicio -> Reportes -> Estancias -> detalle
    // -> Estancias) saturan el limite de conexiones por host y la siguiente pantalla se queda
    // cargando para siempre.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun <T> request(call: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(call())
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            val detail = errorDetail(e.response()?.errorBody()?.string())
            Result.failure(AuthException(detail ?: "Error del servidor (${e.code()})", cause = e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // FastAPI manda "detail" como texto (errores propios) o como lista (validación 422): se aceptan ambos.
    private fun errorDetail(raw: String?): String? = raw?.let {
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
}
