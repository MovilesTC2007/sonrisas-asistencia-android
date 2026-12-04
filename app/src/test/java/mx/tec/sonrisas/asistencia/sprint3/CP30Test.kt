@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import java.util.UUID
import org.junit.Test

// CP-30 RNFR-02 reenvio offline idempotente, parte API (T5 / EJ-30). La parte offline real esta en CP30InstrumentedTest (androidTest).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP30Test {

    @Test
    fun CP30_api_offlineResendIsIdempotent() = cp("CP-30") {
        val s = Fx.user("cp30", true)
        val u1 = UUID.randomUUID().toString()
        val r1 = Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to u1))
        val r2 = Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to u1))
        chk(
            "reenvio con el mismo uuid",
            r1.code in 200..201 && r2.code < 500,
            "1o HTTP ${r1.code}, 2o HTTP ${r2.code} ${r2.text.take(100)}",
        )
        val r3 = Http.call(
            "POST",
            "/attendance",
            s.token,
            mapOf(
                "user_id" to s.id,
                "uuid" to UUID.randomUUID().toString(),
            ),
        )
        chk("segunda entrada con otro uuid el mismo dia (D-36)", r3.code in listOf(400, 409, 422), "HTTP ${r3.code}")
        val n = Http.call(
            "GET",
            "/users/${s.id}/attendance/details",
            s.token,
            query = mapOf(
                "from" to TODAY,
                "to" to TODAY,
            ),
        ).items().size
        chk("un solo registro del dia", n == 1, "$n registros")
    }
}
