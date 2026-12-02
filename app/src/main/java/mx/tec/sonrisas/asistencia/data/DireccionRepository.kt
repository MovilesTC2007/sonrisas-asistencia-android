package mx.tec.sonrisas.asistencia.data

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.remote.DaycareListDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.ErrorResponseDto
import mx.tec.sonrisas.asistencia.data.remote.HistoryDto
import mx.tec.sonrisas.asistencia.data.remote.OverviewDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.StatisticsDto
import mx.tec.sonrisas.asistencia.data.remote.UserSummaryDto
import retrofit2.HttpException

// llamada de datos de los endpoints y traduccion de errores
// implementacion realizada para no trabajar con try cath para el manejo de errores. se reuitliza el authException
object DireccionRepository {
    private val api get() = RetrofitClient.api

    suspend fun overview(): Result<OverviewDto> = request { api.getOverview() }

    suspend fun daycares(): Result<DaycareListDto> = request { api.getDaycares() }

    suspend fun daycareSummary(id: String): Result<DaycareSummaryDto> = request { api.getDaycareSummary(id) }

    // month = "YYYY-MM"; null = mes actual
    suspend fun userSummary(id: String, month: String? = null): Result<UserSummaryDto> =
        request { api.getUserSummary(id, month) }

    // period = "today" | "week" | "month"
    suspend fun statistics(period: String): Result<StatisticsDto> = request { api.getStatistics(period) }

    suspend fun history(period: String): Result<HistoryDto> = request { api.getHistory(period) }

    private suspend fun <T> request(call: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            try {
                call()
            } catch (e: HttpException) {
                val raw = e.response()?.errorBody()?.string()
                val detail = raw?.let {
                    runCatching { Gson().fromJson(it, ErrorResponseDto::class.java).detail }.getOrNull()
                }
                throw AuthException(detail ?: "Error del servidor (${e.code()})", cause = e)
            }
        }
    }
}
