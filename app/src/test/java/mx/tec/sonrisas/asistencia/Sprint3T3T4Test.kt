package mx.tec.sonrisas.asistencia

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters

// Casos de la sesión de pruebas del Sprint 3 asignados a T3 (CP-16 a CP-22) y T4 (CP-23 a CP-27).
// Pegan contra el backend local con el seed cargado (cuentas D-01, D-02 y D-06 de la hoja de datos):
//   ./gradlew :app:testDebugUnitTest --tests "*Sprint3T3T4Test"
// Otra dirección: variable API_BASE. Si el backend no está arriba, las pruebas se saltan.
//
// Van en orden porque comparten un empleado nuevo: se da de alta por invitación, recibe turno
// y solicitud, se traslada a Norte en CP-22 y CP-23 revisa su historial.
// CP-18, CP-25, CP-28 y CP-29 se hacen a mano.
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Sprint3T3T4Test {

    // CP-16 / RF-16: identificador único y sin correos repetidos
    @Test
    fun `cp16 cada usuario tiene id propio y el correo no se repite`() {
        val nuevo = newcomer()
        assertTrue("el id no es UUID: ${nuevo.id}", UUID_REGEX.matches(nuevo.id))
        assertFalse("el id choca con una cuenta del seed", nuevo.id in listOf(laura.id, diego.id, jorge.id))

        val personal = call("GET", "/daycares/${diego.daycareId}/personnel", diego).list().map { it.str("user_id") }
        assertEquals("ids repetidos en el personal", personal.size, personal.toSet().size)

        // mismo correo pero en mayúsculas
        val repetido = redeem(invite("Duplicado"), newcomerEmail.uppercase())
        assertCode(409, repetido, "alta con correo repetido")
    }

    // CP-17 / RF-17: áreas de la estancia y su mínimo de personal
    @Test
    fun `cp17 la responsable crea un area y cambia su minimo`() {
        val nombre = "Area prueba $RUN"
        val creada = call("POST", "/areas", diego, area(nombre, 2))
        assertCode(201, creada, "crear área")
        val areaId = creada.str("add_area")!!
        assertEquals(2, call("GET", "/areas/$areaId", diego).obj().get("minimum_active_staff").asInt)

        assertCode(
            200,
            call("PUT", "/areas/$areaId", diego, mapOf("name" to nombre, "minimum_active_staff" to 3)),
            "editar",
        )
        val guardada = call("GET", "/areas/$areaId", diego).obj()
        assertEquals(3, guardada.get("minimum_active_staff").asInt)
        assertEquals(diego.daycareId, guardada.str("daycare_id"))

        // la cobertura del inicio ya usa el mínimo nuevo
        val cobertura = call("GET", "/daycares/${diego.daycareId}/dashboard?date=$TODAY", diego).list()
        val fila = cobertura.firstOrNull { it.str("area_id") == areaId }
        assertNotNull("el área no aparece en la cobertura", fila)
        assertEquals(3, fila!!.get("minimum_active_staff").asInt)

        assertCode(422, call("POST", "/areas", diego, area("Negativa $RUN", -1)), "mínimo negativo")
        assertCode(403, call("POST", "/areas", newcomer(), area("Sin permiso $RUN", 1)), "personal creando área")
    }

    // CP-19 / RF-19: crear cuenta con código de invitación
    @Test
    fun `cp19 alta con codigo de invitacion y el codigo no se reusa`() {
        val code = invite("CP19")
        assertEquals("el código debe tener 6 caracteres: $code", 6, code.length)

        val alta = redeem(code, "prueba.cp19.$RUN@sonrisascristal.com")
        assertCode(201, alta, "canjear código")
        val cuenta = call("GET", "/users/${alta.str("user_id")}", laura).obj()
        assertEquals("rol", jorge.roleId, cuenta.str("role_id"))
        assertEquals("estancia", diego.daycareId, cuenta.str("daycare_id"))
        assertTrue("la cuenta quedó inactiva", cuenta.get("is_active").asBoolean)

        assertCode(400, redeem(code, "prueba.cp19b.$RUN@sonrisascristal.com"), "reusar el código")
        // la O no está en el alfabeto de los códigos, así que este nunca existe
        assertCode(400, redeem("OOOOOO", "prueba.cp19c.$RUN@sonrisascristal.com"), "código inexistente")
    }

    // CP-20 / RF-20: asignar y modificar turno
    @Test
    fun `cp20 la responsable asigna y modifica un turno`() {
        val nuevo = newcomer()
        val areaId = call("GET", "/daycares/${diego.daycareId}/areas", diego).list().first().str("area_id")!!
        fun turno(entrada: String, salida: String, dia: Int = 1, area: String = areaId, activo: Boolean = true) =
            mapOf(
                "user_id" to nuevo.id,
                "area_id" to area,
                "entry_hour" to entrada,
                "exit_hour" to salida,
                "workday" to dia,
                "valid_from" to TODAY,
                "is_active" to activo,
            )

        val creado = call("POST", "/shifts", diego, turno("08:00:00", "14:00:00"))
        assertCode(201, creado, "crear turno")
        val shiftId = creado.str("add_shift")!!
        val guardado = call("GET", "/shifts/$shiftId", diego).obj()
        assertEquals(nuevo.id, guardado.str("user_id"))
        assertEquals(areaId, guardado.str("area_id"))
        assertEquals("08:00:00", guardado.str("entry_hour"))

        assertCode(200, call("PUT", "/shifts/$shiftId", diego, turno("08:00:00", "15:00:00")), "cambiar salida")
        assertEquals("15:00:00", call("GET", "/shifts/$shiftId", diego).str("exit_hour"))
        val suyos = call("GET", "/users/${nuevo.id}/shifts", diego).list().map { it.str("shift_id") }
        assertTrue("el turno no sale en su horario", shiftId in suyos)

        val areaNorte = call("GET", "/daycares/${jorge.daycareId}/areas", diego).list().first().str("area_id")!!
        assertCode(422, call("POST", "/shifts", diego, turno("08:00:00", "14:00:00", dia = 7)), "día 7")
        assertCode(
            400,
            call("POST", "/shifts", diego, turno("08:00:00", "14:00:00", area = areaNorte)),
            "área de otra estancia",
        )
        assertCode(
            403,
            call("POST", "/shifts", nuevo, turno("08:00:00", "14:00:00", dia = 3)),
            "empleado asignándose turno",
        )

        val alReves = call("POST", "/shifts", diego, turno("14:00:00", "08:00:00", dia = 2))
        if (alReves.code == 201) {
            // se apaga para que no se arrastre al traslado de CP-22
            call(
                "PUT",
                "/shifts/${alReves.str("add_shift")}",
                diego,
                turno("14:00:00", "08:00:00", dia = 2, activo = false),
            )
        }
        assertCode(400, alReves, "salida antes que la entrada")
    }

    // CP-21 / RF-21: solicitud de permiso y su estado
    @Test
    fun `cp21 el empleado pide permiso y ve cuando se resuelve`() {
        val nuevo = newcomer()
        val enviada = call(
            "POST",
            "/requests",
            nuevo,
            mapOf("user_id" to nuevo.id, "type" to "Personal Leave", "notes" to "Cita médica $RUN"),
        )
        assertCode(201, enviada, "enviar solicitud")
        val requestId = enviada.str("add_request")!!
        assertEquals("Pending", call("GET", "/requests/$requestId", nuevo).str("status"))

        val bandeja = call("GET", "/users/${nuevo.id}/requests", diego).list().map { it.str("request_id") }
        assertTrue("la responsable no ve la solicitud", requestId in bandeja)
        assertCode(403, call("GET", "/requests/$requestId", jorge), "personal de otra estancia")
        assertCode(403, call("PUT", "/requests/$requestId", nuevo, resolve("Approved")), "aprobarse a sí mismo")

        assertCode(200, call("PUT", "/requests/$requestId", diego, resolve("Approved")), "aprobar")
        val resuelta = call("GET", "/requests/$requestId", nuevo).obj()
        assertEquals("Approved", resuelta.str("status"))
        assertEquals(diego.id, resuelta.str("resolved_by"))
    }

    // CP-22 / RF-22: traslado a otra estancia
    @Test
    fun `cp22 la responsable traslada al empleado a otra estancia`() {
        val nuevo = newcomer()
        val areaNorte = call("GET", "/daycares/${jorge.daycareId}/areas", diego).list().first()
        val areaApodaca = call("GET", "/daycares/${diego.daycareId}/areas", diego).list().first()
        fun destino(daycare: String, area: JsonObject) =
            mapOf(
                "user_id" to nuevo.id,
                "destination_daycare_id" to daycare,
                "destination_area_id" to area.str("area_id"),
            )

        assertCode(403, call("POST", "/transfers", jorge, destino(jorge.daycareId, areaNorte)), "personal trasladando")
        assertCode(400, call("POST", "/transfers", diego, destino(diego.daycareId, areaApodaca)), "misma estancia")
        assertCode(200, call("POST", "/transfers", diego, destino(jorge.daycareId, areaNorte)), "traslado")

        assertEquals(jorge.daycareId, call("GET", "/users/${nuevo.id}", laura).str("daycare_id"))
        val turnos = call("GET", "/users/${nuevo.id}/shifts", laura).list()
        assertTrue("se quedó sin turnos tras el traslado", turnos.isNotEmpty())
        assertTrue(
            "turnos fuera del área destino: ${turnos.map { it.str("area_name") }}",
            turnos.all { it.str("area_name") == areaNorte.str("name") },
        )
        assertCode(403, call("GET", "/users/${nuevo.id}", diego), "la responsable anterior lo sigue viendo")
    }

    // CP-23 / RF-23: historial de personal
    @Test
    fun `cp23 el historial muestra alta y traslado y nadie sin permiso lo edita`() {
        val nuevo = newcomer()
        val ids = call("GET", "/users/${nuevo.id}/history", laura).list().map { it.str("personnel_history_id")!! }
        val movimientos = ids.associateWith { call("GET", "/personnel-history/$it", laura).obj() }
        val acciones = movimientos.values.map { it.str("action") }

        val alta = movimientos.values.firstOrNull { it.str("action") == "Hired" }
        val traslado = movimientos.values.firstOrNull { it.str("action") == "Transferred" }
        assertNotNull("falta el alta: $acciones", alta)
        assertNotNull("falta el traslado (CP-22 corre antes): $acciones", traslado)
        assertEquals("autor del alta", diego.id, alta!!.str("changed_by"))
        assertEquals("autor del traslado", diego.id, traslado!!.str("changed_by"))
        assertEquals(TODAY, traslado.str("action_date"))

        val historyId = ids.first()
        assertCode(200, call("GET", "/personnel-history/$historyId", nuevo), "el empleado ve su historial")
        val cambio = mapOf("action" to "Editado", "action_date" to TODAY, "notes" to "no debería guardarse")
        listOf(
            "el propio empleado" to nuevo,
            "dirección" to laura,
            "responsable de otra estancia" to diego,
            "compañero" to jorge,
        )
            .forEach { (quien, s) -> assertCode(403, call("PUT", "/personnel-history/$historyId", s, cambio), quien) }
    }

    // CP-24 / RNFS-01: contraseñas no legibles (la revisión en la base va en el paso manual)
    @Test
    fun `cp24 la contrasena solo sirve exacta y nunca regresa en las respuestas`() {
        val nuevo = newcomer()
        val ok = login(newcomerEmail)
        assertCode(200, ok, "contraseña correcta")
        assertCode(401, login(newcomerEmail, PASSWORD + "x"), "contraseña incorrecta")
        assertCode(401, login(newcomerEmail, PASSWORD.lowercase()), "otras mayúsculas")

        val respuestas = listOf(ok, call("GET", "/users/me", nuevo), call("GET", "/users/${nuevo.id}", laura))
        respuestas.forEach {
            assertFalse("aparece la contraseña: ${it.body}", it.body.contains(PASSWORD))
            assertFalse("aparece un campo de contraseña: ${it.body}", it.body.contains("password", ignoreCase = true))
        }
    }

    // CP-26 / RNFS-03: el texto capturado se guarda como dato, no como SQL
    @Test
    fun `cp26 texto con sql se guarda literal`() {
        assertCode(401, login("' OR '1'='1' --", "' OR '1'='1"), "login con inyección")

        val nombre = "Sala'); DROP TABLE area; -- $RUN"
        val creada = call("POST", "/areas", diego, area(nombre, 0))
        assertCode(201, creada, "área con comillas")
        assertEquals(nombre, call("GET", "/areas/${creada.str("add_area")}", diego).str("name"))
        assertCode(200, call("GET", "/daycares/${diego.daycareId}/areas", diego), "las áreas siguen ahí")

        assertCode(422, call("GET", "/users/1' OR '1'='1", laura), "inyección en la ruta")
    }

    // CP-27 / RNFS-04: cada quien ve solo lo que le toca
    @Test
    fun `cp27 datos personales solo para quien tiene permiso`() {
        val staffApodaca = call("GET", "/daycares/${diego.daycareId}/personnel", diego).list()
            .map { it.str("user_id")!! }
            .first { call("GET", "/users/$it", laura).str("role_id") == jorge.roleId }

        assertCode(403, call("GET", "/users/$staffApodaca", jorge), "perfil de otra estancia")
        assertCode(403, call("GET", "/users/$staffApodaca/attendance", jorge), "asistencias de otra estancia")
        assertCode(403, call("GET", "/daycares/${diego.daycareId}/personnel", jorge), "lista de otra estancia")
        assertCode(403, call("GET", "/users/${jorge.id}", diego), "responsable viendo otra estancia")
        assertCode(403, call("GET", "/users/${jorge.id}", newcomer()), "compañero de la misma estancia")
        assertCode(403, call("GET", "/daycares/${jorge.daycareId}/summary", jorge), "reportes de dirección")
        assertCode(401, call("GET", "/users/me"), "sin token")
        assertCode(401, call("GET", "/users/me", bearer = "token.falso.123"), "token inventado")

        val propio = call("GET", "/users/me", jorge)
        assertCode(200, propio, "perfil propio")
        assertFalse(propio.body.contains("password", ignoreCase = true))
    }

    private class Res(val code: Int, val body: String) {
        fun obj(): JsonObject = JsonParser.parseString(body).asJsonObject
        fun list(): List<JsonObject> = JsonParser.parseString(body).asJsonArray.map { it.asJsonObject }
        fun str(key: String): String? = obj().str(key)
    }

    private class Session(val token: String, user: JsonObject) {
        val id: String = user.str("user_id")!!
        val daycareId: String = user.str("daycare_id")!!
        val roleId: String? = user.str("role_id")
        val positionId: String? = user.str("position_id")
    }

    companion object {
        private const val PASSWORD = "Test1234!"
        private const val RATE_LIMIT_TRIES = 3
        private const val RATE_LIMIT_WAIT_MS = 61_000L
        private val BASE = (System.getenv("API_BASE") ?: "http://localhost:8000").trimEnd('/')
        private val TODAY = LocalDate.now(ZoneId.of("America/Monterrey")).toString()
        private val RUN = (System.currentTimeMillis() % 1_000_000).toString()
        private val UUID_REGEX = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
        private val JSON = "application/json".toMediaType()
        private val gson = Gson()
        private val client = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()

        private lateinit var laura: Session // Dirección, Apodaca (D-01)
        private lateinit var diego: Session // Responsable, Apodaca (D-02)
        private lateinit var jorge: Session // Personal, Norte (D-06)
        private var nuevo: Session? = null
        private val newcomerEmail = "prueba.t3.$RUN@sonrisascristal.com"

        @BeforeClass
        @JvmStatic
        fun conectar() {
            val arriba = runCatching { call("GET", "/users/me").code == 401 }.getOrDefault(false)
            assumeTrue("No hay backend en $BASE", arriba)
            laura = session("laura.gomez@sonrisascristal.com")
            diego = session("diego.hernandez@sonrisascristal.com")
            jorge = session("jorge.salinas@sonrisascristal.com")
        }

        private fun JsonObject.str(key: String): String? = get(key)?.takeUnless { it.isJsonNull }?.asString

        private fun call(
            method: String,
            path: String,
            who: Session? = null,
            body: Any? = null,
            bearer: String? = who?.token,
        ): Res {
            val payload = when {
                body != null -> gson.toJson(body).toRequestBody(JSON)
                method == "GET" -> null
                else -> "".toRequestBody(JSON)
            }
            val request = Request.Builder()
                .url(BASE + path)
                .method(method, payload)
                .apply { bearer?.let { header("Authorization", "Bearer $it") } }
                .build()
            repeat(RATE_LIMIT_TRIES) {
                val res = client.newCall(request).execute().use { Res(it.code, it.body?.string().orEmpty()) }
                if (res.code != 429) return res
                // login y canje de invitación aceptan 5 por minuto
                Thread.sleep(RATE_LIMIT_WAIT_MS)
            }
            error("$path sigue en 429")
        }

        private fun assertCode(expected: Int, res: Res, what: String) =
            assertEquals("$what -> ${res.body.take(300)}", expected, res.code)

        private fun login(email: String, password: String = PASSWORD) =
            call("POST", "/auth/login", body = mapOf("email" to email, "password" to password))

        private fun session(email: String): Session {
            val res = login(email)
            check(res.code == 200) { "No entra $email: ${res.code} ${res.body}" }
            return Session(res.str("access_token")!!, res.obj().getAsJsonObject("user"))
        }

        private fun invite(lastname: String): String {
            val body = mapOf(
                "daycare_id" to diego.daycareId,
                "role_id" to jorge.roleId,
                "position_id" to jorge.positionId,
                "name" to "Prueba",
                "lastname" to "$lastname $RUN",
            )
            val res = call("POST", "/invitations", diego, body)
            check(res.code == 201) { "Invitación: ${res.code} ${res.body}" }
            return res.str("generate_invitation_code")!!
        }

        private fun redeem(code: String, email: String) = call(
            "POST",
            "/invitations/redeem",
            body = mapOf("code" to code, "email" to email, "password" to PASSWORD, "privacy_accepted" to true),
        )

        // empleado de Apodaca creado por invitación; se reutiliza en todos los casos
        private fun newcomer(): Session = nuevo ?: run {
            val res = redeem(invite("T3"), newcomerEmail)
            check(res.code == 201) { "Alta del empleado de prueba: ${res.code} ${res.body}" }
            session(newcomerEmail).also { nuevo = it }
        }

        private fun area(name: String, minimum: Int) =
            mapOf("daycare_id" to diego.daycareId, "name" to name, "minimum_active_staff" to minimum)

        private fun resolve(status: String) = mapOf("status" to status, "notes" to "Revisado en pruebas")
    }
}
