@file:Suppress("ktlint:standard:function-naming", "CyclomaticComplexMethod")

package mx.tec.sonrisas.asistencia.sprint3

import java.io.File
import org.junit.Test

// CP-33 RNFI-01 persistencia de la base de datos (T5 / EJ-33). Reinicia el contenedor db.
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
//
// Reinicia el contenedor db con docker compose. Variable opcional: COMPOSE_DIR=../../sonrisas-cristal-backend
class CP33Test {

    @Test
    fun CP33_dbPersistenceAndIntegrity() = cp("CP-33") {
        val d = Fx.diego
        val u = Fx.user("cp33")
        val ar = Http.call(
            "POST",
            "/areas",
            d.token,
            mapOf(
                "daycare_id" to d.daycare,
                "name" to "CP33 $RUN",
                "minimum_active_staff" to 1,
            ),
        )
        if (!expect("crear area", ar, 201)) return@cp
        val areaId = ar.id("area_id", "id", "add_area") ?: run {
            chk("id del area", false, ar.text.take(150))
            return@cp
        }
        val sr = Http.call(
            "POST",
            "/shifts",
            d.token,
            mapOf(
                "user_id" to u.id,
                "area_id" to areaId,
                "entry_hour" to "08:00:00",
                "exit_hour" to "16:00:00",
                "workday" to 1,
                "valid_from" to TODAY,
                "is_active" to true,
            ),
        )
        if (!expect("crear turno ligado a usuario y area", sr, 201)) return@cp
        val shiftId = sr.id("shift_id", "id", "add_shift")

        val dir = File(System.getenv("COMPOSE_DIR") ?: "../../sonrisas-cristal-backend")
        val restarted = try {
            val p = ProcessBuilder("docker", "compose", "-f", "compose.yml", "-f", "compose.dev.yml", "restart", "db")
                .directory(dir).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            val ok = p.waitFor() == 0
            chk("reiniciar el contenedor db", ok, out.takeLast(150).trim())
            ok
        } catch (e: java.io.IOException) {
            chk("reiniciar el contenedor db", null, "docker no disponible: $e")
            false
        }
        if (restarted) {
            fun apiWorks() = Http.call("GET", "/users/me", d.token, retry429 = false).code == 200
            fun waitApi(ms: Long): Boolean {
                val end = System.currentTimeMillis() + ms
                while (System.currentTimeMillis() < end) {
                    if (apiWorks()) return true
                    Thread.sleep(2000)
                }
                return false
            }
            val recovered = waitApi(60_000)
            chk(
                "la API se recupera sola tras reiniciar la BD",
                recovered,
                if (recovered) "ok" else "sigue respondiendo 503 (conexiones viejas, sin reconexion)",
            )
            if (!recovered) {
                runCatching {
                    ProcessBuilder("docker", "compose", "-f", "compose.yml", "-f", "compose.dev.yml", "restart", "api")
                        .directory(dir).redirectErrorStream(true).start()
                        .also {
                            it.inputStream.readBytes()
                            it.waitFor()
                        }
                }
                chk("API operativa tras reiniciar su contenedor", waitApi(180_000))
            }
        }

        fun after(label: String, ok: Boolean, extra: String) = chk(label, if (restarted) ok else null, extra)
        val a = Http.call("GET", "/areas/$areaId", d.token)
        after("el area persiste tras el reinicio", a.code == 200 && a.text.contains("CP33 $RUN"), "HTTP ${a.code}")
        val sh = Http.call("GET", "/shifts/$shiftId", d.token)
        after(
            "el turno persiste y conserva su area",
            sh.code == 200 && sh.text.contains(areaId),
            "HTTP ${sh.code} ${sh.text.take(120)}",
        )
        val us = Http.call("GET", "/users/${u.id}", d.token)
        after(
            "el usuario persiste",
            us.code == 200 && us.text.contains("cp33$RUN"),
            "HTTP ${us.code} ${us.text.take(200)}",
        )

        // Referencias invalidas: deben rechazarse con 4xx controlado (un 500 es rechazo no controlado)
        fun rejected(label: String, r: Resp) = chk(label, r.code in 400..499, "HTTP ${r.code} ${r.text.take(100)}")
        rejected(
            "turno con area inexistente",
            Http.call(
                "POST",
                "/shifts",
                d.token,
                mapOf(
                    "user_id" to u.id,
                    "area_id" to UNKNOWN_ID,
                    "entry_hour" to "08:00:00",
                    "exit_hour" to "16:00:00",
                    "workday" to 1,
                    "is_active" to true,
                ),
            ),
        )
        rejected(
            "turno con usuario inexistente",
            Http.call(
                "POST",
                "/shifts",
                d.token,
                mapOf(
                    "user_id" to UNKNOWN_ID,
                    "area_id" to areaId,
                    "entry_hour" to "08:00:00",
                    "exit_hour" to "16:00:00",
                    "workday" to 1,
                    "is_active" to true,
                ),
            ),
        )
        rejected(
            "area con estancia inexistente",
            Http.call(
                "POST",
                "/areas",
                Fx.laura.token,
                mapOf(
                    "daycare_id" to UNKNOWN_ID,
                    "name" to "X",
                    "minimum_active_staff" to 1,
                ),
            ),
        )
    }
}
