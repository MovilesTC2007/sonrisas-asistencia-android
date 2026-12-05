package mx.tec.sonrisas.asistencia.data

import java.time.LocalDate
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.ui.navigation.displayName

object WorkedDaysRepository {
    private val api get() = RetrofitClient.api

    // Dias trabajados por estancia en el ultimo año (RF-22). Se reparten con las fechas de los
    // traslados; la nota es "Traslado de {origen} a {destino} (área ...)" y se lee del ultimo
    // (destino = estancia actual) hacia atras.
    suspend fun byDaycare(userId: String): Result<List<DaycareWorkedDays>> = apiRequest {
        val today = today()
        val person = apiCall { api.getUser(userId) }
        var currentName = apiCall { api.getDaycare(person.daycareId) }.name
        val workedDays = apiCall {
            api.getUserAttendanceDetails(userId, today.minusDays(WORKED_DAYS_WINDOW).toString(), today.toString())
        }
            .filter { it.checkIn != null && !it.status.equals("Absent", ignoreCase = true) }
            .map { LocalDate.parse(it.attendanceDate.substringBefore('T')) }
        val transfers = apiCall { api.getUserHistory(userId) }
            .map { apiCall { api.getPersonnelHistory(it.historyId) } }
            .filter { it.action == TRANSFER_ACTION }
            .sortedByDescending { it.actionDate }

        // Tramos de la mas reciente a la mas antigua: (estancia, desde que fecha).
        val segments = mutableListOf<Pair<String, LocalDate?>>()
        transfers.forEach { transfer ->
            val date = LocalDate.parse(transfer.actionDate.substringBefore('T'))
            segments += currentName to date
            currentName = transfer.notes.orEmpty().transferOrigin(currentName) ?: return@forEach
        }
        segments += currentName to null
        segments.mapIndexed { index, (name, since) ->
            val until = segments.getOrNull(index - 1)?.second
            val days = workedDays.count { day ->
                (since == null || !day.isBefore(since)) &&
                    (until == null || day.isBefore(until))
            }
            DaycareWorkedDays(name.displayName(), days)
        }
            .reversed()
            .groupBy { it.daycareName }
            .map { (name, rows) -> DaycareWorkedDays(name, rows.sumOf { it.days }) }
    }
}

private const val WORKED_DAYS_WINDOW = 365L
private const val TRANSFER_ACTION = "Transferred"

// Origen de un traslado a partir de su nota y del destino ya conocido.
private fun String.transferOrigin(destination: String): String? {
    val body = removePrefix("Traslado de ").takeIf { it != this } ?: return null
    val marker = " a $destination"
    return if (marker in body) body.substringBefore(marker) else body.substringBefore(" a ").ifBlank { null }
}
