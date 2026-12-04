@file:Suppress(
    "LongParameterList",
    "CyclomaticComplexMethod",
    "ClassOrdering",
    "UnnecessaryParentheses",
    "UseDataClass",
)

package mx.tec.sonrisas.asistencia.sprint3

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// Harness compartido de las pruebas Sprint 3 (T2: CP-09..15, T5: CP-30..36).
// Corre en la JVM (sin emulador) contra el backend local con el seed cargado.
//   API_BASE   (default http://localhost:8000)
//   TEST_DATE  (default hoy en America/Monterrey)

const val PW = "Test1234!"
val BASE: String = (System.getenv("API_BASE") ?: "http://localhost:8000").trimEnd('/')
val TODAY: String = System.getenv("TEST_DATE") ?: LocalDate.now(ZoneId.of("America/Monterrey")).toString()
val RUN: String = (System.currentTimeMillis() / 1000 % 1_000_000).toString()
const val UNKNOWN_ID = "00000000-0000-0000-0000-000000000000"

private val gson = Gson()
private val JSON_TYPE = "application/json".toMediaType()
private val UUID_RE = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

class Resp(val code: Int, val bytes: ByteArray, val contentType: String, val headers: Headers?) {
    val text: String get() = bytes.toString(Charsets.UTF_8)
    val json: JsonElement? get() = runCatching { JsonParser.parseString(text) }.getOrNull()
    val obj: JsonObject? get() = json?.takeIf { it.isJsonObject }?.asJsonObject

    /** Lista de objetos: la respuesta es un arreglo, o un objeto cuyo primer valor-arreglo es la lista. */
    fun items(): List<JsonObject> {
        val j = json ?: return emptyList()
        val arr: JsonArray? = when {
            j.isJsonArray -> j.asJsonArray
            j.isJsonObject -> j.asJsonObject.entrySet().firstOrNull { it.value.isJsonArray }?.value?.asJsonArray
            else -> null
        }
        return arr?.filter { it.isJsonObject }?.map { it.asJsonObject }.orEmpty()
    }

    /** Id devuelto por un POST: llaves preferidas, o el primer valor con forma de UUID. */
    fun id(vararg preferred: String): String? {
        val o = obj ?: return null
        for (k in preferred) o.s(k)?.let { return it }
        return o.entrySet().firstNotNullOfOrNull { (_, v) ->
            v.takeIf { it.isJsonPrimitive }?.asString?.takeIf { UUID_RE.matches(it) }
        }
    }
}

fun JsonObject.s(key: String): String? =
    get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asString

object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false)
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 1000
                maxRequestsPerHost = 1000
            },
        )
        .connectionPool(ConnectionPool(600, 5, TimeUnit.MINUTES))
        .build()

    fun call(
        method: String,
        path: String,
        token: String? = null,
        body: Any? = null,
        query: Map<String, String> = emptyMap(),
        retry429: Boolean = true,
    ): Resp {
        val url = (BASE + path).toHttpUrl().newBuilder()
            .also { b -> query.forEach { (k, v) -> b.addQueryParameter(k, v) } }
            .build()
        for (attempt in 0 until 4) {
            val rb = if (method ==
                "GET"
            ) {
                null
            } else {
                (if (body == null) "" else gson.toJson(body)).toRequestBody(JSON_TYPE)
            }
            val req = Request.Builder().url(url).method(method, rb)
                .apply { token?.let { header("Authorization", "Bearer $it") } }
                .build()
            val resp = try {
                client.newCall(req).execute().use {
                    Resp(it.code, it.body?.bytes() ?: ByteArray(0), it.header("Content-Type") ?: "", it.headers)
                }
            } catch (e: java.io.IOException) {
                return Resp(0, e.toString().toByteArray(), "", null)
            }
            if (resp.code != 429 || !retry429 || attempt == 3) return resp
            println("  (429 rate limit, esperando 62 s...)")
            Thread.sleep(62_000)
        }
        error("unreachable")
    }
}

class Sess(val token: String, val user: JsonObject) {
    val id: String get() = user.s("user_id")!!
    val daycare: String get() = user.s("daycare_id")!!
    val role: String? get() = user.s("role_id")
    val position: String? get() = user.s("position_id")
    val email: String get() = user.s("email")!!
}

/** Sesiones del seed y usuarios desechables (invitacion + redeem) para no tocar datos del seed. */
object Fx {
    private fun login(email: String): Sess {
        val r = Http.call("POST", "/auth/login", body = mapOf("email" to email, "password" to PW))
        check(r.code == 200) { "login $email: HTTP ${r.code} ${r.text.take(200)}" }
        val o = r.obj!!
        return Sess(o.s("access_token")!!, o["user"].asJsonObject)
    }

    val laura by lazy { login("laura.gomez@sonrisascristal.com") } // director Apodaca (D-01)
    val diego by lazy { login("diego.hernandez@sonrisascristal.com") } // encargado Apodaca (D-02)
    val jorge by lazy { login("jorge.salinas@sonrisascristal.com") } // staff Norte (D-06)

    val staffRole: String get() = jorge.role!!
    val encRole: String get() = diego.role!!
    val day: String get() = diego.daycare
    val norte: String get() = jorge.daycare

    private val cache = HashMap<String, Sess>()

    private fun inviteCode(r: Resp): String? {
        if (r.code != 200 && r.code != 201) return null
        val o = r.obj ?: return null
        val v = o["code"] ?: o["invitation_code"] ?: o["generate_invitation_code"] ?: o.entrySet().firstOrNull()?.value
        return when {
            v == null -> null
            v.isJsonPrimitive -> v.asString
            v.isJsonObject -> v.asJsonObject.s("code") ?: v.asJsonObject.entrySet().firstOrNull()?.value?.asString
            else -> null
        }
    }

    @Synchronized
    fun user(tag: String, shift: Boolean = false): Sess = cache.getOrPut(tag) {
        val body = mutableMapOf<String, Any>(
            "daycare_id" to day,
            "role_id" to staffRole,
            "name" to "Test",
            "lastname" to "$tag$RUN",
        )
        jorge.position?.let { body["position_id"] = it }
        var code: String? = null
        for (issuer in listOf(diego, laura)) {
            val r = Http.call("POST", "/invitations", issuer.token, body)
            println("   invitacion -> ${r.code} ${r.text.take(200)}")
            code = inviteCode(r)
            if (code != null) break
        }
        checkNotNull(code) { "No se pudo generar invitacion para $tag" }
        val email = "test.$tag.$RUN@sonrisascristal.com"
        val red = Http.call(
            "POST",
            "/invitations/redeem",
            body = mapOf("code" to code, "email" to email, "password" to PW, "privacy_accepted" to true),
        )
        check(red.code == 200 || red.code == 201) { "redeem fallo: ${red.code} ${red.text.take(200)}" }
        val s = login(email)
        if (shift) {
            val areas = Http.call("GET", "/daycares/$day/areas", diego.token).items()
            val aid = areas.first().let { it.s("area_id") ?: it.s("id") }
            for (wd in 0..6) {
                val rs = Http.call(
                    "POST",
                    "/shifts",
                    diego.token,
                    mapOf(
                        "user_id" to s.id,
                        "area_id" to aid,
                        "entry_hour" to "00:00:00",
                        "exit_hour" to "23:59:00",
                        "workday" to wd,
                        "valid_from" to "2026-11-01",
                        "is_active" to true,
                    ),
                )
                if (rs.code >= 300) {
                    println("   turno fallo $wd ${rs.code} ${rs.text.take(150)}")
                    break
                }
            }
        }
        s
    }
}

/** Acumula checks por CP y mapea a Pasó / Falló / Revisar igual que cp_tests.py. */
class Cp(private val id: String) {
    private val rows = mutableListOf<Pair<Boolean?, String>>()

    fun chk(label: String, ok: Boolean?, extra: String = "") {
        rows += ok to (label + if (extra.isNotEmpty()) " -> $extra" else "")
        val tag = when (ok) {
            true -> "OK"
            false -> "FAIL"
            null -> "REVISAR"
        }
        println("  [$tag] $id $label $extra")
    }

    fun expect(label: String, r: Resp, vararg codes: Int): Boolean {
        val ok = r.code in codes
        chk(label, ok, "HTTP ${r.code} (esperado ${codes.joinToString("/")})" + if (ok) "" else " " + r.text.take(200))
        return ok
    }

    fun finish() {
        val res = when {
            rows.any { it.first == false } -> "Falló"
            rows.all { it.first == true } -> "Pasó"
            else -> "Revisar"
        }
        println("==> $id: $res")
        val f = File("build/sprint3/results.jsonl")
        f.parentFile?.mkdirs()
        f.appendText(
            gson.toJson(mapOf("cp" to id, "resultado" to res, "observado" to rows.joinToString(" | ") { it.second })) +
                "\n",
        )
        val bad = rows.filter { it.first == false }
        if (bad.isNotEmpty()) throw AssertionError("$id falló:\n" + bad.joinToString("\n") { " - " + it.second })
    }
}

fun cp(id: String, block: Cp.() -> Unit) {
    val c = Cp(id)
    try {
        c.block()
    } catch (e: Throwable) {
        c.chk("excepcion en la prueba", false, e.toString())
    }
    c.finish()
}
