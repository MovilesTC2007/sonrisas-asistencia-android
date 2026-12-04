@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import java.util.Base64
import org.junit.Test

// CP-34 RNFI-02 API: rutas protegidas y validacion (T5 / EJ-34).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP34Test {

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
        expect(
            "POST /attendance sin token",
            Http.call(
                "POST",
                "/attendance",
                body = mapOf(
                    "user_id" to UNKNOWN_ID,
                    "uuid" to "x",
                ),
            ),
            401,
            403,
        )
        expect(
            "POST /transfers sin token",
            Http.call("POST", "/transfers", body = mapOf("user_id" to UNKNOWN_ID)),
            401,
            403,
        )

        // Token valido / invalido
        val s = Fx.user("cp34")
        val me = Http.call("GET", "/users/me", s.token)
        chk(
            "ruta protegida con token valido",
            me.code == 200 && !me.text.contains("password", ignoreCase = true),
            "HTTP ${me.code}",
        )
        expect("token basura", Http.call("GET", "/users/me", "no.es.jwt"), 401, 403)
        expect("token con firma alterada", Http.call("GET", "/users/me", s.token.dropLast(3) + "AAA"), 401, 403)
        val parts = s.token.split(".")
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val none = b64.encodeToString("""{"alg":"none","typ":"JWT"}""".toByteArray()) + "." + parts[1] + "."
        expect("token con alg=none", Http.call("GET", "/users/me", none), 401, 403)

        // Datos invalidos -> errores controlados
        expect("login sin contraseña", Http.call("POST", "/auth/login", body = mapOf("email" to "a@b.com")), 422)
        expect(
            "login con correo de >99 caracteres",
            Http.call(
                "POST",
                "/auth/login",
                body = mapOf(
                    "email" to "a".repeat(120) + "@b.com",
                    "password" to "x",
                ),
            ),
            422,
        )
        expect(
            "login con credenciales incorrectas (D-27)",
            Http.call(
                "POST",
                "/auth/login",
                body = mapOf(
                    "email" to "laura.gomez@sonrisascristal.com",
                    "password" to "Test1234",
                ),
            ),
            400,
            401,
            403,
        )
        expect(
            "asistencia con uuid vacio",
            Http.call(
                "POST",
                "/attendance",
                s.token,
                mapOf(
                    "user_id" to s.id,
                    "uuid" to "",
                ),
            ),
            422,
        )
        expect(
            "solicitud con tipo invalido",
            Http.call(
                "POST",
                "/requests",
                s.token,
                mapOf(
                    "user_id" to s.id,
                    "type" to "Hacker",
                ),
            ),
            422,
        )
        expect("id con formato invalido", Http.call("GET", "/users/no-es-uuid", s.token), 422)
        val err = Http.call("GET", "/users/$UNKNOWN_ID", s.token)
        chk(
            "error controlado sin traza interna",
            err.code in 400..499 && !err.text.contains("Traceback"),
            "HTTP ${err.code} ${err.text.take(100)}",
        )

        // Logout invalida el token (jti)
        expect("logout", Http.call("POST", "/auth/logout", s.token), 200, 204)
        val post = Http.call("GET", "/users/me", s.token)
        chk("el token ya no sirve despues del logout", post.code == 401, "HTTP ${post.code}")
    }
}
