package mx.tec.sonrisas.asistencia.data

import mx.tec.sonrisas.asistencia.data.remote.ApiException
import mx.tec.sonrisas.asistencia.data.remote.DaycareListDto
import mx.tec.sonrisas.asistencia.data.remote.DireccionDaycareSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.HistoryDto
import mx.tec.sonrisas.asistencia.data.remote.HistoryItemDto
import mx.tec.sonrisas.asistencia.data.remote.InvitationRequestDto
import mx.tec.sonrisas.asistencia.data.remote.OverviewDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.StatisticsDto
import mx.tec.sonrisas.asistencia.data.remote.UserSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.data.remote.errorDetail

// Archivo de reporte tal como lo entrega el backend.
data class ExportedReport(val bytes: ByteArray, val fileName: String, val mimeType: String)

// Datos de las pantallas de Direccion: tablero, estancias, estadisticas, historial y exportaciones.
object DireccionRepository {
    private val api get() = RetrofitClient.api

    // Último historial descargado: el detalle de un cambio se toma de aquí (el backend no tiene GET por id).
    @Volatile
    private var lastHistory: List<HistoryItemDto> = emptyList()

    private val FILE_NAME = Regex("filename=\"([^\"]+)\"")
    private const val RESPONSABLE_ROLE = "encargado"

    suspend fun overview(): Result<OverviewDto> = apiRequest { api.getOverview() }

    suspend fun daycares(): Result<DaycareListDto> = apiRequest { api.getDireccionDaycares() }

    suspend fun daycareSummary(id: String): Result<DireccionDaycareSummaryDto> = apiRequest {
        api.getDaycareSummary(id)
    }

    // month = "YYYY-MM"; null = mes actual
    suspend fun userSummary(id: String, month: String? = null): Result<UserSummaryDto> =
        apiRequest { api.getUserSummary(id, month) }

    // period = "today" | "week" | "month"; ref = "yyyy-MM-dd" dentro del periodo (null = hoy)
    suspend fun statistics(period: String, ref: String? = null): Result<StatisticsDto> =
        apiRequest { api.getStatistics(period, ref) }

    suspend fun history(period: String): Result<HistoryDto> =
        apiRequest { api.getHistory(period) }.onSuccess { lastHistory = it.items }

    suspend fun historyItem(id: String): Result<HistoryItemDto> {
        lastHistory.firstOrNull { it.id == id }?.let { return Result.success(it) }
        return history("month").mapCatching { dto ->
            dto.items.firstOrNull { it.id == id } ?: throw ApiException("No se encontró el cambio")
        }
    }

    // Invitacion para quien sera responsable de una estancia; devuelve el codigo (vigencia 3 dias).
    suspend fun inviteResponsable(daycareId: String, fullName: String): Result<String> = apiRequest {
        val parts = fullName.trim().split(Regex("\\s+"), limit = 2)
        if (parts.size < 2) throw ApiException("Escribe nombre y apellido.")
        val roleId = api.getRoles().firstOrNull { it.description.equals(RESPONSABLE_ROLE, ignoreCase = true) }
            ?.roleId ?: throw ApiException("No se encontró el rol de responsable.")
        val positionId = api.getPositions()
            .firstOrNull { it.description.equals(RESPONSABLE_ROLE, ignoreCase = true) }?.positionId
        api.createInvitation(InvitationRequestDto(daycareId, roleId, positionId, parts[0], parts[1])).code
    }

    // type = attendance | incidents | turnover | movements | coverage; format = pdf | xlsx
    suspend fun exportReport(
        type: String,
        format: String,
        from: String,
        to: String,
        daycareId: String?,
    ): Result<ExportedReport> = apiRequest {
        val response = api.exportReport(type, format, from, to, daycareId)
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw ApiException(response.errorDetail() ?: "Error del servidor (${response.code()})")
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
}
