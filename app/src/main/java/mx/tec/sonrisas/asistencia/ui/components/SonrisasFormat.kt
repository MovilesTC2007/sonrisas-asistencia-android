package mx.tec.sonrisas.asistencia.ui.components

import java.util.Locale

// Cifras con separador de miles: 1269 -> "1,269".
fun formatCount(value: Int): String = String.format(Locale.US, "%,d", value)
