@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import org.junit.Test

// CP-12 RF-12 modificar informacion segun rol (T2 / EJ-12).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP12Test {

    private val deny = intArrayOf(401, 403, 404)

    @Test
    fun CP12_modifyByRole() = cp("CP-12") {
        val a = Fx.user("cp12a")
        val b = Fx.user("cp12b")
        expect(
            "staff da de baja a otro staff (D-39)",
            Http.call(
                "POST",
                "/users/${b.id}/deactivate",
                a.token,
                mapOf(
                    "last_day" to TODAY,
                    "reason" to "Renuncia",
                ),
            ),
            *deny,
        )
        expect(
            "staff se cambia el rol a encargado (D-41)",
            Http.call(
                "PUT",
                "/users/${a.id}/role",
                a.token,
                mapOf(
                    "role_id" to Fx.encRole,
                ),
            ),
            *deny,
        )
        expect(
            "staff se cambia a estancia Norte (D-41)",
            Http.call(
                "PUT",
                "/users/${a.id}/role",
                a.token,
                mapOf(
                    "role_id" to Fx.staffRole,
                    "daycare_id" to Fx.norte,
                ),
            ),
            *deny,
        )
        expect(
            "staff edita perfil de otro",
            Http.call(
                "PUT",
                "/users/${b.id}",
                a.token,
                mapOf(
                    "name" to "Hack",
                    "lastname" to "Hack",
                    "email" to b.email,
                ),
            ),
            *deny,
        )
        val own = Http.call(
            "PUT",
            "/users/${a.id}",
            a.token,
            mapOf(
                "name" to a.user.s("name"),
                "lastname" to a.user.s("lastname"),
                "email" to a.email,
            ),
        )
        chk("staff edita su propio perfil (permitido)", own.code == 200, "HTTP ${own.code}")

        val areas = Http.call("GET", "/daycares/${Fx.day}/areas", Fx.diego.token).items()
        val area =
            areas.firstOrNull { it.s("name")?.contains("lact", ignoreCase = true) == true } ?: areas.firstOrNull()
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
}
