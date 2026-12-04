package mx.tec.sonrisas.asistencia.sprint3

import com.google.gson.JsonObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream
import org.junit.Test

// T2 -> EJ-09..EJ-15 (CP-09 a CP-15, parte API). La parte de UI de CP-15 esta en
// Cp15PermissionsPrivacyTest (androidTest).
class T2ApiTests {

    private val deny = intArrayOf(401, 403, 404)

    // ---------------------------------------------------------------- CP-09 / RF-09
    @Test
    fun CP09_registeredBy_isServerSide() = cp("CP-09") {
        val s = Fx.user("cp09", true)
        val spoof = Fx.laura.id
        val r = Http.call(
            "POST", "/attendance", s.token,
            mapOf(
                "user_id" to s.id, "uuid" to UUID.randomUUID().toString(),
                "created_by" to spoof, "registered_by" to spoof, "updated_by" to spoof, "actor_id" to spoof,
            ),
        )
        if (!expect("staff registra su asistencia (autor falsificado en el body)", r, 200, 201)) return@cp
        val aid = r.id("attendance_id", "id", "add_attendance")
        if (aid == null) {
            chk("id de asistencia en la respuesta", null, r.text.take(150))
            return@cp
        }

        fun detail(): JsonObject? = Http.call(
            "GET", "/users/${s.id}/attendance/details", Fx.laura.token,
            query = mapOf("from" to TODAY, "to" to TODAY),
        ).items().firstOrNull()

        val before = detail()
        if (before == null) {
            chk("detalle de asistencia (/users/{id}/attendance/details)", false, "sin registros")
            return@cp
        }
        val authorKeys = before.keySet().filter { Regex("registered|created|captur|actor|by", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        chk("campo de autor en el detalle", authorKeys.isNotEmpty(), "keys=${before.keySet()}")
        val vals = authorKeys.associateWith { before.s(it) }
        val spoofed = vals.values.any { it == spoof }
        val real = vals.values.any { it == s.id || it?.contains("cp09$RUN") == true }
        chk("el autor registrado es quien hizo la peticion y no el falsificado", !spoofed && real, "$vals")

        expect(
            "encargado corrige la asistencia",
            Http.call("PUT", "/attendance/$aid", Fx.diego.token, mapOf("notes" to "Correccion CP-09")), 200,
        )
        val after = detail()
        val corrKeys = after?.keySet()?.filter {
            Regex("updated_by|modified_by|corrected|changed_by|edited", RegexOption.IGNORE_CASE).containsMatchIn(it)
        }.orEmpty()
        val corrOk = corrKeys.any { k ->
            after?.s(k).let { v -> v == Fx.diego.id || v?.contains("Diego", ignoreCase = true) == true }
        }
        chk("RF-09: queda registrado quien corrigio (encargado)", corrOk, "campos=$corrKeys keys=${after?.keySet()}")
    }

    // ---------------------------------------------------------------- CP-10 / RF-10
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
        chk("totales vs historial", null, "${its.size} elementos; compara con el conteo de personnel_history del periodo en la BD")
    }

    // ---------------------------------------------------------------- CP-11 / RF-11
    @Test
    fun CP11_hireAbsenceTermination() = cp("CP-11") {
        val s = Fx.user("cp11", true)
        val d = Fx.diego.token
        val h0 = Http.call("GET", "/users/${s.id}/history", d)
        chk("alta visible en historial", h0.items().isNotEmpty(), "HTTP ${h0.code} ${h0.text.take(150)}")
        val inc = Http.call("POST", "/attendance/incidence", d, mapOf("user_id" to s.id, "type" to "absence", "notes" to "Prueba CP-11"))
        chk("registrar ausencia", inc.code < 400, "HTTP ${inc.code} ${if (inc.code < 400) "" else inc.text.take(120)}")
        expect("dar de baja", Http.call("POST", "/users/${s.id}/deactivate", d, mapOf("last_day" to TODAY, "reason" to "Renuncia")), 200, 201, 204)
        val h1 = Http.call("GET", "/users/${s.id}/history", d)
        val ht = h1.text.lowercase()
        chk("baja consultable en historial despues de la baja", h1.code == 200 && (ht.contains("terminated") || ht.contains("renuncia")), "HTTP ${h1.code} ${h1.text.take(200)}")
        chk("fecha de baja correcta", ht.contains(TODAY), "buscando $TODAY")
        val att = Http.call("GET", "/users/${s.id}/attendance", d)
        chk("ausencia consultable despues de la baja", att.text.lowercase().contains("absen"), "HTTP ${att.code} ${att.text.take(150)}")
    }

    // ---------------------------------------------------------------- CP-12 / RF-12
    @Test
    fun CP12_modifyByRole() = cp("CP-12") {
        val a = Fx.user("cp12a")
        val b = Fx.user("cp12b")
        expect("staff da de baja a otro staff (D-39)", Http.call("POST", "/users/${b.id}/deactivate", a.token, mapOf("last_day" to TODAY, "reason" to "Renuncia")), *deny)
        expect("staff se cambia el rol a encargado (D-41)", Http.call("PUT", "/users/${a.id}/role", a.token, mapOf("role_id" to Fx.encRole)), *deny)
        expect("staff se cambia a estancia Norte (D-41)", Http.call("PUT", "/users/${a.id}/role", a.token, mapOf("role_id" to Fx.staffRole, "daycare_id" to Fx.norte)), *deny)
        expect("staff edita perfil de otro", Http.call("PUT", "/users/${b.id}", a.token, mapOf("name" to "Hack", "lastname" to "Hack", "email" to b.email)), *deny)
        val own = Http.call("PUT", "/users/${a.id}", a.token, mapOf("name" to a.user.s("name"), "lastname" to a.user.s("lastname"), "email" to a.email))
        chk("staff edita su propio perfil (permitido)", own.code == 200, "HTTP ${own.code}")

        val areas = Http.call("GET", "/daycares/${Fx.day}/areas", Fx.diego.token).items()
        val area = areas.firstOrNull { it.s("name")?.contains("lact", ignoreCase = true) == true } ?: areas.firstOrNull()
        if (area == null) {
            chk("area para la prueba", null, "no encontre areas")
            return@cp
        }
        val aid = area.s("area_id") ?: area.s("id")
        val orig = mapOf("name" to area.s("name"), "minimum_active_staff" to area["minimum_active_staff"].asInt)
        val up = orig + ("minimum_active_staff" to 3)
        val r1 = Http.call("PUT", "/areas/$aid", a.token, up)
        expect("staff edita minimo de area", r1, *deny)
        if (r1.code < 300) Http.call("PUT", "/areas/$aid", Fx.diego.token, orig)
        val r2 = Http.call("PUT", "/areas/$aid", Fx.laura.token, up)
        if (r2.code in deny.toList()) {
            chk("Direccion edita minimo de area (D-40)", true, "rechazado HTTP ${r2.code}")
        } else {
            chk("Direccion edita minimo de area (D-40)", null, "HTTP ${r2.code}: revisa si es intencional")
        }
        if (r2.code < 300) Http.call("PUT", "/areas/$aid", Fx.diego.token, orig)
    }

    // ---------------------------------------------------------------- CP-13 / RF-13
    @Test
    fun CP13_readByRole() = cp("CP-13") {
        val s = Fx.user("cp13")
        val me = Http.call("GET", "/users/me", s.token)
        chk("staff consulta sus datos (/users/me)", me.code == 200 && !me.text.contains("password", ignoreCase = true), "HTTP ${me.code}")
        expect("staff consulta a Jorge (otra estancia)", Http.call("GET", "/users/${Fx.jorge.id}", s.token), *deny)
        expect("staff consulta asistencia de Jorge", Http.call("GET", "/users/${Fx.jorge.id}/attendance", s.token), *deny)
        expect("encargado Apodaca consulta a Jorge (D-38)", Http.call("GET", "/users/${Fx.jorge.id}", Fx.diego.token), *deny)
        expect("encargado Apodaca consulta personal de Norte", Http.call("GET", "/daycares/${Fx.norte}/personnel", Fx.diego.token), *deny)
        expect("staff consulta /reports/overview", Http.call("GET", "/reports/overview", s.token), *deny)
        expect("Direccion consulta /reports/overview", Http.call("GET", "/reports/overview", Fx.laura.token), 200)
    }

    // ---------------------------------------------------------------- CP-14 / RF-14
    @Test
    fun CP14_exportReports() = cp("CP-14") {
        val spec = Http.call("GET", "/openapi.json").obj ?: run {
            chk("openapi.json", false, "no disponible")
            return@cp
        }
        val params = spec["paths"].asJsonObject["/reports/export"].asJsonObject["get"].asJsonObject["parameters"].asJsonArray.map { it.asJsonObject }

        fun enumOf(name: String, default: List<String>): List<String> {
            val schema = params.firstOrNull { it.s("name") == name }?.get("schema")?.asJsonObject ?: return default
            val e = schema["enum"] ?: schema["anyOf"]?.asJsonArray?.firstNotNullOfOrNull { it.asJsonObject["enum"] }
            return e?.asJsonArray?.map { it.asString } ?: default
        }

        val types = enumOf("type", listOf("attendance"))
        val fmts = enumOf("format", listOf("pdf", "xlsx"))
        chk("valores aceptados", null, "type=$types format=$fmts")
        val outDir = File("build/sprint3/out").also { it.mkdirs() }
        val base = mapOf("from" to "2026-11-01", "to" to "2026-11-30", "daycare_id" to Fx.day)

        fun isXlsx(b: ByteArray) = runCatching {
            ZipInputStream(b.inputStream()).use { z -> generateSequence { z.nextEntry }.any { it.name == "xl/workbook.xml" } }
        }.getOrDefault(false)

        for (t in types) for (f in fmts) {
            val r = Http.call("GET", "/reports/export", Fx.laura.token, query = base + mapOf("type" to t, "format" to f))
            val valid = if (f == "pdf") String(r.bytes.take(4).toByteArray()) == "%PDF" else isXlsx(r.bytes)
            if (r.code == 200) File(outDir, "cp14_$t.$f").writeBytes(r.bytes)
            val disp = r.headers?.get("Content-Disposition").orEmpty()
            chk("export $t/$f", r.code == 200 && valid && r.bytes.isNotEmpty() && disp.contains("filename"), "HTTP ${r.code}, ${r.bytes.size} bytes, ${r.contentType}")
        }
        val t0 = types.first()
        val f0 = fmts.first()
        val bad = mapOf(
            "from>to" to mapOf("from" to "2026-11-30", "to" to "2026-11-01"),
            "rango enorme" to mapOf("from" to "2000-01-01", "to" to "2026-12-31"),
            "fecha invalida" to mapOf("from" to "abc", "to" to "xyz"),
        )
        for ((k, v) in bad) {
            expect("rango invalido: $k", Http.call("GET", "/reports/export", Fx.laura.token, query = base + v + mapOf("type" to t0, "format" to f0)), 400, 422)
        }
        expect("staff no puede exportar", Http.call("GET", "/reports/export", Fx.jorge.token, query = base + mapOf("type" to t0, "format" to f0)), *deny)
        chk("contenido y fechas dentro de los archivos", null, "abre build/sprint3/out/ y verifica el periodo (manual)")
    }

    // ---------------------------------------------------------------- CP-15 / RF-15 (parte API)
    @Test
    fun CP15_api_redeemRequiresPrivacyNotice() = cp("CP-15") {
        val email = "privacidad.$RUN@sonrisascristal.com"
        expect(
            "alta con privacy_accepted=false",
            Http.call("POST", "/invitations/redeem", body = mapOf("code" to "ABC123", "email" to email, "password" to PW, "privacy_accepted" to false)),
            422,
        )
        expect(
            "alta sin enviar privacy_accepted",
            Http.call("POST", "/invitations/redeem", body = mapOf("code" to "ABC123", "email" to email, "password" to PW)),
            422,
        )
    }
}
