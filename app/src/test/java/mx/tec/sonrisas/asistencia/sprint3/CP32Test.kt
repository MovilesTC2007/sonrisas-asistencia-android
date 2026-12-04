@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import org.junit.Test

// CP-32 RNFR-04 latencia de avisos (T5 / EJ-32).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP32Test {

    // El backend no tiene canal de notificaciones (ni push ni endpoint). Se mide lo que existe:
    // cuanto tarda una solicitud en ser visible para el responsable. Documentalo en el reporte.
    @Test
    fun CP32_notificationLatency() = cp("CP-32") {
        val spec = Http.call("GET", "/openapi.json").obj?.get("paths")?.asJsonObject?.keySet().orEmpty()
        val notif = spec.filter {
            Regex("notif|push|alert|aviso|device|fcm", RegexOption.IGNORE_CASE).containsMatchIn(it)
        }
        chk(
            "canal de notificaciones en la API",
            null,
            if (notif.isEmpty()) "NO existe (sin push/FCM): el aviso en tiempo real no esta implementado" else "$notif",
        )

        val emp = Fx.user("cp32", true)
        val baseline = Http.call("GET", "/users/${emp.id}/requests", Fx.diego.token).items().size
        val t0 = System.nanoTime()
        val r = Http.call(
            "POST",
            "/requests",
            emp.token,
            mapOf(
                "user_id" to emp.id,
                "type" to "Personal Leave",
                "notes" to "CP-32 latencia $RUN",
            ),
        )
        if (!expect("empleado envia la solicitud", r, 201)) return@cp
        var seenMs: Long? = null
        var last = ""
        while ((System.nanoTime() - t0) / 1_000_000 < 10_000) {
            val v = Http.call("GET", "/users/${emp.id}/requests", Fx.diego.token, retry429 = false)
            last = "HTTP ${v.code} ${v.text.take(120)}"
            if (v.items().size > baseline) {
                seenMs = (System.nanoTime() - t0) / 1_000_000
                break
            }
            Thread.sleep(250)
        }
        chk(
            "solicitud visible para el responsable en <= 10 s (consulta, no push)",
            seenMs != null,
            "latencia=${seenMs ?: ">10000"} ms; ultima respuesta: $last",
        )
    }
}
