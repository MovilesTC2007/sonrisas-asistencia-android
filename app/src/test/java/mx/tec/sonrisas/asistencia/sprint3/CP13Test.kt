@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import org.junit.Test

// CP-13 RF-13 consultar informacion segun rol (T2 / EJ-13).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP13Test {

    private val deny = intArrayOf(401, 403, 404)

    @Test
    fun CP13_readByRole() = cp("CP-13") {
        val s = Fx.user("cp13")
        val me = Http.call("GET", "/users/me", s.token)
        chk(
            "staff consulta sus datos (/users/me)",
            me.code == 200 && !me.text.contains("password", ignoreCase = true),
            "HTTP ${me.code}",
        )
        expect("staff consulta a Jorge (otra estancia)", Http.call("GET", "/users/${Fx.jorge.id}", s.token), *deny)
        expect(
            "staff consulta asistencia de Jorge",
            Http.call("GET", "/users/${Fx.jorge.id}/attendance", s.token),
            *deny,
        )
        expect(
            "encargado Apodaca consulta a Jorge (D-38)",
            Http.call("GET", "/users/${Fx.jorge.id}", Fx.diego.token),
            *deny,
        )
        expect(
            "encargado Apodaca consulta personal de Norte",
            Http.call("GET", "/daycares/${Fx.norte}/personnel", Fx.diego.token),
            *deny,
        )
        expect("staff consulta /reports/overview", Http.call("GET", "/reports/overview", s.token), *deny)
        expect("Direccion consulta /reports/overview", Http.call("GET", "/reports/overview", Fx.laura.token), 200)
    }
}
