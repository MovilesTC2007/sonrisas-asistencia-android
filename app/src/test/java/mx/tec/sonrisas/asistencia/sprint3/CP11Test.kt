@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import org.junit.Test

// CP-11 RF-11 alta, baja y ausentismo (T2 / EJ-11).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP11Test {

    @Test
    fun CP11_hireAbsenceTermination() = cp("CP-11") {
        val s = Fx.user("cp11", true)
        val d = Fx.diego.token
        val h0 = Http.call("GET", "/users/${s.id}/history", d)
        chk("alta visible en historial", h0.items().isNotEmpty(), "HTTP ${h0.code} ${h0.text.take(150)}")
        val inc = Http.call(
            "POST",
            "/attendance/incidence",
            d,
            mapOf(
                "user_id" to s.id,
                "type" to "absence",
                "notes" to "Prueba CP-11",
            ),
        )
        chk("registrar ausencia", inc.code < 400, "HTTP ${inc.code} ${if (inc.code < 400) "" else inc.text.take(120)}")
        expect(
            "dar de baja",
            Http.call(
                "POST",
                "/users/${s.id}/deactivate",
                d,
                mapOf(
                    "last_day" to TODAY,
                    "reason" to "Renuncia",
                ),
            ),
            200,
            201,
            204,
        )
        val h1 = Http.call("GET", "/users/${s.id}/history", d)
        val ht = h1.text.lowercase()
        chk(
            "baja consultable en historial despues de la baja",
            h1.code == 200 && (ht.contains("terminated") || ht.contains("renuncia")),
            "HTTP ${h1.code} ${h1.text.take(200)}",
        )
        chk("fecha de baja correcta", ht.contains(TODAY), "buscando $TODAY")
        // Diagnostico: si el historial por usuario da 404, revisa si la baja al menos sale en el reporte global
        val rep = Http.call("GET", "/reports/history", Fx.laura.token, query = mapOf("period" to "month"))
        chk(
            "la baja aparece en el reporte historico (/reports/history)",
            rep.code == 200 && rep.text.contains("cp11$RUN"),
            "HTTP ${rep.code}",
        )
        val att = Http.call("GET", "/users/${s.id}/attendance", d)
        chk(
            "ausencia consultable despues de la baja",
            att.text.lowercase().contains("absen"),
            "HTTP ${att.code} ${att.text.take(150)}",
        )
    }
}
