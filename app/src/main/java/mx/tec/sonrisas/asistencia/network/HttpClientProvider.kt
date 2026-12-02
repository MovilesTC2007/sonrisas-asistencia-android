package mx.tec.sonrisas.asistencia.network

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

// Mismo valor que el default de OkHttp (10s); se declara explicito para no
// depender en silencio de un default que podria cambiar entre versiones de
// la libreria.
private const val TIMEOUT_SECONDS = 10L

object HttpClientProvider {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor())
            .build()
    }
}
