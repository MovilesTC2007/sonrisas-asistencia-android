package mx.tec.sonrisas.asistencia.ui.components

import java.time.LocalTime
import java.util.Locale

// Cifras con separador de miles: 1269 -> "1,269".
fun formatCount(value: Int): String = String.format(Locale.US, "%,d", value)

// Saludo segun la hora del telefono.
internal fun timeGreeting(now: LocalTime = LocalTime.now()): String = when {
    now.hour < NOON -> "Buenos días"
    now.hour < EVENING -> "Buenas tardes"
    else -> "Buenas noches"
}

private const val NOON = 12
private const val EVENING = 19
