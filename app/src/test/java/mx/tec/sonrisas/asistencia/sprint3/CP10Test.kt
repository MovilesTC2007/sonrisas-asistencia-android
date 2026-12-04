@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import org.junit.Test

// CP-10 RF-10 reporte historico de rotacion (T2 / EJ-10).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP10Test {

    @Test
    fun CP10_turnoverHistory() = cp("CP-10") {
        val r = Http.call("GET", "/reports/history", Fx.laura.token, query = mapOf("period" to "month"))
        if (!expect("GET /reports/history (period=month)", r, 200)) return@cp
        val its = r.items()
        val kinds = its.groupingBy { it.s("kind") ?: "?" }.eachCount()
        chk("hay movimientos y tipos", its.isNotEmpty(), "$kinds")
        chk("incluye la baja de Carlos Ibarra (D-25)", r.text.contains("ibarra", ignoreCase = true))
        chk(
            "incluye altas iniciales (D-24/D-55)",
            kinds.keys.any { Regex("add|alta|hire", RegexOption.IGNORE_CASE).containsMatchIn(it) } ||
                r.text.contains("alta", ignoreCase = true),
        )
        chk(
            "totales vs historial",
            null,
            "${its.size} elementos; compara con el conteo de personnel_history del periodo en la BD",
        )
    }
}
