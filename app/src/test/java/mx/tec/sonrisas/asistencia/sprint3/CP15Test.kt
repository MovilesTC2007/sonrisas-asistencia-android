@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import org.junit.Test

// CP-15 RF-15 permisos y aviso de privacidad, parte API (T2 / EJ-15). La parte de UI esta en CP15InstrumentedTest (androidTest).
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
class CP15Test {

    @Test
    fun CP15_api_redeemRequiresPrivacyNotice() = cp("CP-15") {
        val email = "privacidad.$RUN@sonrisascristal.com"
        expect(
            "alta con privacy_accepted=false",
            Http.call(
                "POST",
                "/invitations/redeem",
                body = mapOf(
                    "code" to "ABC123",
                    "email" to email,
                    "password" to PW,
                    "privacy_accepted" to false,
                ),
            ),
            422,
        )
        expect(
            "alta sin enviar privacy_accepted",
            Http.call(
                "POST",
                "/invitations/redeem",
                body = mapOf("code" to "ABC123", "email" to email, "password" to PW),
            ),
            422,
        )
    }
}
