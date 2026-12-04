@file:Suppress("ktlint:standard:function-naming", "UnnecessaryParentheses")

package mx.tec.sonrisas.asistencia.sprint3

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test

// CP-31 RNFR-03 concurrencia y escalabilidad, 500 usuarios (T5 / EJ-31).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
//
// Variables opcionales: LOAD_USERS=500 LOAD_RAMP_SEC=30 LOAD_HOLD_SEC=60
class CP31Test {

    @Test(timeout = 900_000)
    fun CP31_concurrency_500Users() = cp("CP-31") {
        val users = (System.getenv("LOAD_USERS") ?: "500").toInt()
        val ramp = (System.getenv("LOAD_RAMP_SEC") ?: "30").toLong()
        val hold = (System.getenv("LOAD_HOLD_SEC") ?: "60").toLong()
        val sessions = listOf(Fx.laura, Fx.diego, Fx.jorge, Fx.user("cp31a"), Fx.user("cp31b"))

        // 1) Carga: rampa gradual hasta `users` usuarios virtuales (/users/me + /daycares, 1 s de pausa)
        val lat = ConcurrentLinkedQueue<Long>()
        val codes = ConcurrentHashMap<Int, AtomicInteger>()
        val byRoute = ConcurrentHashMap<String, AtomicInteger>()
        val stop = System.nanoTime() + (ramp + hold) * 1_000_000_000L
        val pool = Executors.newFixedThreadPool(users)
        for (i in 0 until users) {
            pool.execute {
                Thread.sleep(ramp * 1000L * i / users)
                val sess = sessions[i % sessions.size]
                // Solo rutas que el rol SI puede usar: un 403 es autorizacion funcionando, no falta de capacidad
                val paths = mapOf("me" to "/users/me", "mis-asistencias" to "/users/${sess.id}/attendance")
                while (System.nanoTime() < stop) {
                    for ((label, path) in paths) {
                        val t0 = System.nanoTime()
                        val r = Http.call("GET", path, sess.token, retry429 = false)
                        lat += (System.nanoTime() - t0) / 1_000_000
                        codes.computeIfAbsent(r.code) { AtomicInteger() }.incrementAndGet()
                        byRoute.computeIfAbsent("$label ${r.code}") { AtomicInteger() }.incrementAndGet()
                    }
                    Thread.sleep(1000)
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(ramp + hold + 120, TimeUnit.SECONDS)

        val total = codes.values.sumOf { it.get() }
        val ok = codes.filterKeys { it in 200..299 }.values.sumOf { it.get() }
        val failRate = if (total == 0) 1.0 else (total - ok).toDouble() / total
        val sorted = lat.sorted()
        val p95 = if (sorted.isEmpty()) {
            Long.MAX_VALUE
        } else {
            sorted[
                (sorted.size * 0.95).toInt().coerceAtMost(
                    sorted.size - 1,
                ),
            ]
        }
        chk("$users usuarios concurrentes: $total peticiones", total > 0, "codigos=$codes por ruta=$byRoute")
        chk("tasa de error < 1%", failRate < 0.01, "%.2f%% fallidas; por ruta=$byRoute".format(failRate * 100))
        chk("p95 de latencia < 2000 ms", p95 < 2000, "p95=$p95 ms")
        chk("sin conexiones caidas (codigo 0)", (codes[0]?.get() ?: 0) == 0, "${codes[0]?.get() ?: 0}")

        // 2) Integridad: la misma entrada enviada en paralelo no se duplica
        val s = Fx.user("cp31", true)
        val uuid = UUID.randomUUID().toString()
        val n = 20
        val gate = CountDownLatch(1)
        val results = ConcurrentLinkedQueue<Int>()
        val ex = Executors.newFixedThreadPool(n)
        repeat(n) {
            ex.execute {
                gate.await()
                results +=
                    Http.call(
                        "POST",
                        "/attendance",
                        s.token,
                        mapOf("user_id" to s.id, "uuid" to uuid),
                        retry429 = false,
                    ).code
            }
        }
        gate.countDown()
        ex.shutdown()
        ex.awaitTermination(60, TimeUnit.SECONDS)
        chk("misma entrada enviada ${n}x a la vez: un solo 201", results.count { it == 201 } == 1, "$results")
        chk("sin errores 5xx ni conexiones caidas", results.none { it >= 500 || it == 0 })
        val rows = Http.call(
            "GET",
            "/users/${s.id}/attendance/details",
            Fx.diego.token,
            query = mapOf(
                "from" to TODAY,
                "to" to TODAY,
            ),
        ).items().size
        chk("un solo registro en BD, sin duplicados", rows == 1, "$rows")
    }
}
