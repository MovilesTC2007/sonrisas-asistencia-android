@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import com.google.gson.JsonObject
import java.util.UUID
import org.junit.Test

// CP-09 RF-09 quien registro o corrigio una asistencia (T2 / EJ-09).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP09Test {

    @Test
    fun CP09_registeredBy_isServerSide() = cp("CP-09") {
        val s = Fx.user("cp09", true)
        val spoof = Fx.laura.id
        val r = Http.call(
            "POST",
            "/attendance",
            s.token,
            mapOf(
                "user_id" to s.id,
                "uuid" to UUID.randomUUID().toString(),
                "created_by" to spoof,
                "registered_by" to spoof,
                "updated_by" to spoof,
                "actor_id" to spoof,
            ),
        )
        if (!expect("staff registra su asistencia (autor falsificado en el body)", r, 200, 201)) return@cp
        val aid = r.id("attendance_id", "id", "add_attendance")
        if (aid == null) {
            chk("id de asistencia en la respuesta", null, r.text.take(150))
            return@cp
        }

        fun detail(): JsonObject? = Http.call(
            "GET",
            "/users/${s.id}/attendance/details",
            Fx.laura.token,
            query = mapOf("from" to TODAY, "to" to TODAY),
        ).items().firstOrNull()

        val before = detail()
        if (before == null) {
            chk("detalle de asistencia (/users/{id}/attendance/details)", false, "sin registros")
            return@cp
        }
        val authorKeys = before.keySet().filter {
            Regex("registered|created|captur|actor|by", RegexOption.IGNORE_CASE).containsMatchIn(it)
        }
        chk("campo de autor en el detalle", authorKeys.isNotEmpty(), "keys=${before.keySet()}")
        val vals = authorKeys.associateWith { before.s(it) }
        val spoofed = vals.values.any { it == spoof }
        val real = vals.values.any { it == s.id || it?.contains("cp09$RUN") == true }
        chk("el autor registrado es quien hizo la peticion y no el falsificado", !spoofed && real, "$vals")

        expect(
            "encargado corrige la asistencia",
            Http.call("PUT", "/attendance/$aid", Fx.diego.token, mapOf("notes" to "Correccion CP-09")),
            200,
        )
        val after = detail()
        val corrKeys = after?.keySet()?.filter {
            Regex("updated_by|modified_by|corrected|changed_by|edited", RegexOption.IGNORE_CASE).containsMatchIn(it)
        }.orEmpty()
        val corrOk = corrKeys.any { k ->
            after?.s(k).let { v -> v == Fx.diego.id || v?.contains("Diego", ignoreCase = true) == true }
        }
        // Sin campo de correccion tambien vale que el autor pase a ser el encargado que corrigio
        val authorNow = authorKeys.associateWith { after?.s(it) }
        val authorIsDiego = authorNow.values.any { v ->
            v == Fx.diego.id ||
                v?.contains("Diego", ignoreCase = true) == true
        }
        chk(
            "RF-09: queda registrado quien corrigio (encargado)",
            corrOk || authorIsDiego,
            "campos=$corrKeys autor tras corregir=$authorNow",
        )
    }
}
