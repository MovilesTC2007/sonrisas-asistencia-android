package mx.tec.sonrisas.asistencia.ui.components

// Minutos de retraso que separan a tiempo / retardo menor / retardo mayor / falta (RF-06).
// Rangos semiabiertos, igual que el backend: menos de lowDelay es a tiempo, menos de mediumDelay
// retardo menor, menos de absence retardo mayor y desde absence falta.
data class DelayThresholds(val lowDelay: Int, val mediumDelay: Int, val absence: Int) {

    fun statusFor(minutesLate: Int): AttendanceStatus = when {
        minutesLate < lowDelay -> AttendanceStatus.OnTime
        minutesLate < mediumDelay -> AttendanceStatus.MinorDelay
        minutesLate < absence -> AttendanceStatus.MajorDelay
        else -> AttendanceStatus.Absent
    }

    // Un texto por estado, en orden: "0–4", "5–14", "15–29", "30+". Un rango vacio sale como "—".
    fun rangeLabels(): List<String> = listOf(
        range(0, lowDelay),
        range(lowDelay, mediumDelay),
        range(mediumDelay, absence),
        "$absence+",
    )

    private fun range(from: Int, until: Int): String = when {
        until <= from -> "—"
        until - 1 == from -> "$from"
        else -> "$from–${until - 1}"
    }

    companion object {
        // Valores por defecto de una estancia nueva en el backend.
        val Default = DelayThresholds(lowDelay = 5, mediumDelay = 15, absence = 30)

        val States = listOf(
            AttendanceStatus.OnTime,
            AttendanceStatus.MinorDelay,
            AttendanceStatus.MajorDelay,
            AttendanceStatus.Absent,
        )
    }
}
