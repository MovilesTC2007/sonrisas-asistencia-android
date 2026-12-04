@file:Suppress("ktlint:standard:function-naming")

package mx.tec.sonrisas.asistencia.sprint3

import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Test

// CP-35 RNFI-03 exposicion del servidor (T5 / EJ-35). Con compose.dev.yml falla a proposito: ver nota abajo.
// Corre en la JVM contra el backend local con el seed cargado (API_BASE, default http://localhost:8000).
//
// Ojo: con compose.dev.yml el API (8000) y la BD (5432) se publican a proposito para desarrollo y esta
// prueba FALLA. Para la evidencia real levanta solo compose.yml, o apunta EXPOSURE_HOST al dominio publico.
// Variable opcional: EXPOSURE_HOST=<ip o dominio publico> (default: IP LAN de esta maquina).
class CP35Test {

    // Ojo: con compose.dev.yml el API (8000) y la BD (5432) se publican a proposito para desarrollo y
    // esta prueba FALLARA. Para la evidencia real, levanta solo compose.yml, o apunta EXPOSURE_HOST
    // al dominio publico (tunel de Cloudflare).
    @Test
    fun CP35_serverExposure() = cp("CP-35") {
        val host = System.getenv("EXPOSURE_HOST") ?: lanHost()
        println("  host bajo prueba: $host")
        fun open(
            port: Int,
        ) = runCatching {
            Socket().use {
                it.connect(InetSocketAddress(host, port), 2000)
                true
            }
        }.getOrDefault(false)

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
        val https =
            runCatching {
                client.newCall(Request.Builder().url("https://$host/").build()).execute().use {
                    it.code to
                        it.headers
                }
            }
        chk(
            "acceso HTTPS al gateway",
            https.getOrNull()?.first == 200,
            "${https.getOrNull()?.first ?: https.exceptionOrNull()}",
        )
        chk("X-Content-Type-Options en HTTPS", https.getOrNull()?.second?.get("X-Content-Type-Options") == "nosniff")
        chk(
            "Strict-Transport-Security en HTTPS",
            null,
            "valor=${https.getOrNull()?.second?.get(
                "Strict-Transport-Security",
            )} (nginx lo omite para localhost/127.0.0.1)",
        )

        val http =
            runCatching {
                client.newCall(Request.Builder().url("http://$host/").build()).execute().use {
                    it.code to
                        it.header("Location").orEmpty()
                }
            }
        chk(
            "HTTP redirige a HTTPS",
            http.getOrNull()?.let {
                it.first in listOf(301, 302, 307, 308) && it.second.startsWith("https://")
            } == true,
            "${http.getOrNull() ?: http.exceptionOrNull()}",
        )

        val forbidden = mapOf(
            8000 to "API",
            5432 to "PostgreSQL",
            9090 to "Prometheus",
            3000 to "Grafana directo",
            9187 to "postgres-exporter",
        )
        for ((port, name) in forbidden) {
            chk(
                "$name ($port) NO accesible desde fuera",
                !open(port),
                if (open(port)) "ABIERTO" else "cerrado",
            )
        }
        chk(
            "Grafana a traves de nginx (/grafana/)",
            null,
            "HTTP ${runCatching {
                client.newCall(Request.Builder().url("https://$host/grafana/").build()).execute().use { it.code }
            }.getOrNull()} (revisa que exija login)",
        )
    }

    private fun lanHost(): String = NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && listOf("docker", "br-", "veth").none { p -> it.name.startsWith(p) } }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && !it.isLinkLocalAddress }?.hostAddress ?: "127.0.0.1"
}
