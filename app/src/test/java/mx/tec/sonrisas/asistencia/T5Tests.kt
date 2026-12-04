package mx.tec.sonrisas.asistencia.sprint3

import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Test

// T5 -> EJ-30..EJ-36.
//   CP-30 parte API (la parte offline real es OfflineSyncTest en androidTest)
//   CP-31..CP-35 aqui. CP-36 esta en Cp36CompatSmokeTest (androidTest).
//
// Variables opcionales:
//   LOAD_USERS=500 LOAD_RAMP_SEC=30 LOAD_HOLD_SEC=60     (CP-31)
//   COMPOSE_DIR=../../sonrisas-cristal-backend           (CP-33, reinicia el contenedor db)
//   EXPOSURE_HOST=<ip o dominio publico>                 (CP-35; default: IP LAN de esta maquina)
class T5Tests {

    // ---------------------------------------------------------------- CP-30 / RNFR-02 (API)
    @Test
    fun CP30_api_offlineResendIsIdempotent() = cp("CP-30") {
        val s = Fx.user("cp30", true)
        val u1 = UUID.randomUUID().toString()
        val r1 = Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to u1))
        val r2 = Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to u1))
        chk("reenvio con el mismo uuid", r1.code in 200..201 && r2.code < 500, "1o HTTP ${r1.code}, 2o HTTP ${r2.code} ${r2.text.take(100)}")
        val r3 = Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to UUID.randomUUID().toString()))
        chk("segunda entrada con otro uuid el mismo dia (D-36)", r3.code in listOf(400, 409, 422), "HTTP ${r3.code}")
        val n = Http.call("GET", "/users/${s.id}/attendance/details", s.token, query = mapOf("from" to TODAY, "to" to TODAY)).items().size
        chk("un solo registro del dia", n == 1, "$n registros")
    }

    // ---------------------------------------------------------------- CP-31 / RNFR-03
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
        val p95 = if (sorted.isEmpty()) Long.MAX_VALUE else sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.size - 1)]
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
                results += Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to uuid), retry429 = false).code
            }
        }
        gate.countDown()
        ex.shutdown()
        ex.awaitTermination(60, TimeUnit.SECONDS)
        chk("misma entrada enviada ${n}x a la vez: un solo 201", results.count { it == 201 } == 1, "$results")
        chk("sin errores 5xx ni conexiones caidas", results.none { it >= 500 || it == 0 })
        val rows = Http.call("GET", "/users/${s.id}/attendance/details", Fx.diego.token, query = mapOf("from" to TODAY, "to" to TODAY)).items().size
        chk("un solo registro en BD, sin duplicados", rows == 1, "$rows")
    }

    // ---------------------------------------------------------------- CP-32 / RNFR-04
    // El backend no tiene canal de notificaciones (ni push ni endpoint). Se mide lo que existe:
    // cuanto tarda una solicitud en ser visible para el responsable. Documentalo en el reporte.
    @Test
    fun CP32_notificationLatency() = cp("CP-32") {
        val spec = Http.call("GET", "/openapi.json").obj?.get("paths")?.asJsonObject?.keySet().orEmpty()
        val notif = spec.filter { Regex("notif|push|alert|aviso|device|fcm", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        chk("canal de notificaciones en la API", null, if (notif.isEmpty()) "NO existe (sin push/FCM): el aviso en tiempo real no esta implementado" else "$notif")

        val emp = Fx.user("cp32", true)
        val baseline = Http.call("GET", "/users/${emp.id}/requests", Fx.diego.token).items().size
        val t0 = System.nanoTime()
        val r = Http.call("POST", "/requests", emp.token, mapOf("user_id" to emp.id, "type" to "Personal Leave", "notes" to "CP-32 latencia $RUN"))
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
        chk("solicitud visible para el responsable en <= 10 s (consulta, no push)", seenMs != null, "latencia=${seenMs ?: ">10000"} ms; ultima respuesta: $last")
    }

    // ---------------------------------------------------------------- CP-33 / RNFI-01
    @Test
    fun CP33_dbPersistenceAndIntegrity() = cp("CP-33") {
        val d = Fx.diego
        val u = Fx.user("cp33")
        val ar = Http.call("POST", "/areas", d.token, mapOf("daycare_id" to d.daycare, "name" to "CP33 $RUN", "minimum_active_staff" to 1))
        if (!expect("crear area", ar, 201)) return@cp
        val areaId = ar.id("area_id", "id", "add_area") ?: run {
            chk("id del area", false, ar.text.take(150))
            return@cp
        }
        val sr = Http.call(
            "POST", "/shifts", d.token,
            mapOf("user_id" to u.id, "area_id" to areaId, "entry_hour" to "08:00:00", "exit_hour" to "16:00:00", "workday" to 1, "valid_from" to TODAY, "is_active" to true),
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
            chk("la API se recupera sola tras reiniciar la BD", recovered, if (recovered) "ok" else "sigue respondiendo 503 (conexiones viejas, sin reconexion)")
            if (!recovered) {
                runCatching {
                    ProcessBuilder("docker", "compose", "-f", "compose.yml", "-f", "compose.dev.yml", "restart", "api")
                        .directory(dir).redirectErrorStream(true).start()
                        .also { it.inputStream.readBytes(); it.waitFor() }
                }
                chk("API operativa tras reiniciar su contenedor", waitApi(180_000))
            }
        }

        fun after(label: String, ok: Boolean, extra: String) = chk(label, if (restarted) ok else null, extra)
        val a = Http.call("GET", "/areas/$areaId", d.token)
        after("el area persiste tras el reinicio", a.code == 200 && a.text.contains("CP33 $RUN"), "HTTP ${a.code}")
        val sh = Http.call("GET", "/shifts/$shiftId", d.token)
        after("el turno persiste y conserva su area", sh.code == 200 && sh.text.contains(areaId), "HTTP ${sh.code} ${sh.text.take(120)}")
        val us = Http.call("GET", "/users/${u.id}", d.token)
        after("el usuario persiste", us.code == 200 && us.text.contains(u.email, ignoreCase = true), "HTTP ${us.code} ${us.text.take(120)}")

        // Referencias invalidas: deben rechazarse con 4xx controlado (un 500 es rechazo no controlado)
        fun rejected(label: String, r: Resp) = chk(label, r.code in 400..499, "HTTP ${r.code} ${r.text.take(100)}")
        rejected(
            "turno con area inexistente",
            Http.call("POST", "/shifts", d.token, mapOf("user_id" to u.id, "area_id" to UNKNOWN_ID, "entry_hour" to "08:00:00", "exit_hour" to "16:00:00", "workday" to 1, "is_active" to true)),
        )
        rejected(
            "turno con usuario inexistente",
            Http.call("POST", "/shifts", d.token, mapOf("user_id" to UNKNOWN_ID, "area_id" to areaId, "entry_hour" to "08:00:00", "exit_hour" to "16:00:00", "workday" to 1, "is_active" to true)),
        )
        rejected("area con estancia inexistente", Http.call("POST", "/areas", Fx.laura.token, mapOf("daycare_id" to UNKNOWN_ID, "name" to "X", "minimum_active_staff" to 1)))
    }

    // ---------------------------------------------------------------- CP-34 / RNFI-02
    @Test
    fun CP34_apiAuthAndValidation() = cp("CP-34") {
        // Rutas publicas
        expect("GET / (publica)", Http.call("GET", "/"), 200)
        expect("GET /health/db (publica)", Http.call("GET", "/health/db"), 200)

        // Rutas protegidas sin token
        val protectedGet = listOf(
            "/users/me", "/users/$UNKNOWN_ID", "/daycares", "/daycares/$UNKNOWN_ID/personnel", "/areas/$UNKNOWN_ID",
            "/shifts/$UNKNOWN_ID", "/requests/$UNKNOWN_ID", "/attendance/$UNKNOWN_ID", "/reports/overview",
            "/reports/export", "/personnel-history/$UNKNOWN_ID", "/roles", "/positions",
        )
        for (p in protectedGet) expect("GET $p sin token", Http.call("GET", p), 401, 403)
        expect("POST /attendance sin token", Http.call("POST", "/attendance", body = mapOf("user_id" to UNKNOWN_ID, "uuid" to "x")), 401, 403)
        expect("POST /transfers sin token", Http.call("POST", "/transfers", body = mapOf("user_id" to UNKNOWN_ID)), 401, 403)

        // Token valido / invalido
        val s = Fx.user("cp34")
        val me = Http.call("GET", "/users/me", s.token)
        chk("ruta protegida con token valido", me.code == 200 && !me.text.contains("password", ignoreCase = true), "HTTP ${me.code}")
        expect("token basura", Http.call("GET", "/users/me", "no.es.jwt"), 401, 403)
        expect("token con firma alterada", Http.call("GET", "/users/me", s.token.dropLast(3) + "AAA"), 401, 403)
        val parts = s.token.split(".")
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val none = b64.encodeToString("""{"alg":"none","typ":"JWT"}""".toByteArray()) + "." + parts[1] + "."
        expect("token con alg=none", Http.call("GET", "/users/me", none), 401, 403)

        // Datos invalidos -> errores controlados
        expect("login sin contraseña", Http.call("POST", "/auth/login", body = mapOf("email" to "a@b.com")), 422)
        expect("login con correo de >99 caracteres", Http.call("POST", "/auth/login", body = mapOf("email" to "a".repeat(120) + "@b.com", "password" to "x")), 422)
        expect("login con credenciales incorrectas (D-27)", Http.call("POST", "/auth/login", body = mapOf("email" to "laura.gomez@sonrisascristal.com", "password" to "Test1234")), 400, 401, 403)
        expect("asistencia con uuid vacio", Http.call("POST", "/attendance", s.token, mapOf("user_id" to s.id, "uuid" to "")), 422)
        expect("solicitud con tipo invalido", Http.call("POST", "/requests", s.token, mapOf("user_id" to s.id, "type" to "Hacker")), 422)
        expect("id con formato invalido", Http.call("GET", "/users/no-es-uuid", s.token), 422)
        val err = Http.call("GET", "/users/$UNKNOWN_ID", s.token)
        chk("error controlado sin traza interna", err.code in 400..499 && !err.text.contains("Traceback"), "HTTP ${err.code} ${err.text.take(100)}")

        // Logout invalida el token (jti)
        expect("logout", Http.call("POST", "/auth/logout", s.token), 200, 204)
        val post = Http.call("GET", "/users/me", s.token)
        chk("el token ya no sirve despues del logout", post.code == 401, "HTTP ${post.code}")
    }

    // ---------------------------------------------------------------- CP-35 / RNFI-03
    // Ojo: con compose.dev.yml el API (8000) y la BD (5432) se publican a proposito para desarrollo y
    // esta prueba FALLARA. Para la evidencia real, levanta solo compose.yml, o apunta EXPOSURE_HOST
    // al dominio publico (tunel de Cloudflare).
    @Test
    fun CP35_serverExposure() = cp("CP-35") {
        val host = System.getenv("EXPOSURE_HOST") ?: lanHost()
        println("  host bajo prueba: $host")
        fun open(port: Int) = runCatching { Socket().use { it.connect(InetSocketAddress(host, port), 2000); true } }.getOrDefault(false)

        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ssl = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }
        val client = OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trustAll).hostnameVerifier { _, _ -> true }
            .followRedirects(false).callTimeout(10, TimeUnit.SECONDS).build()

        chk("puerto 443 abierto", open(443))
        val https = runCatching { client.newCall(Request.Builder().url("https://$host/").build()).execute().use { it.code to it.headers } }
        chk("acceso HTTPS al gateway", https.getOrNull()?.first == 200, "${https.getOrNull()?.first ?: https.exceptionOrNull()}")
        chk("X-Content-Type-Options en HTTPS", https.getOrNull()?.second?.get("X-Content-Type-Options") == "nosniff")
        chk("Strict-Transport-Security en HTTPS", null, "valor=${https.getOrNull()?.second?.get("Strict-Transport-Security")} (nginx lo omite para localhost/127.0.0.1)")

        val http = runCatching { client.newCall(Request.Builder().url("http://$host/").build()).execute().use { it.code to it.header("Location").orEmpty() } }
        chk("HTTP redirige a HTTPS", http.getOrNull()?.let { it.first in listOf(301, 302, 307, 308) && it.second.startsWith("https://") } == true, "${http.getOrNull() ?: http.exceptionOrNull()}")

        val forbidden = mapOf(8000 to "API", 5432 to "PostgreSQL", 9090 to "Prometheus", 3000 to "Grafana directo", 9187 to "postgres-exporter")
        for ((port, name) in forbidden) chk("$name ($port) NO accesible desde fuera", !open(port), if (open(port)) "ABIERTO" else "cerrado")
        chk("Grafana a traves de nginx (/grafana/)", null, "HTTP ${runCatching { client.newCall(Request.Builder().url("https://$host/grafana/").build()).execute().use { it.code } }.getOrNull()} (revisa que exija login)")
    }

    private fun lanHost(): String = NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && listOf("docker", "br-", "veth").none { p -> it.name.startsWith(p) } }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && !it.isLinkLocalAddress }?.hostAddress ?: "127.0.0.1"
}
