package mx.tec.sonrisas.asistencia.network

import mx.tec.sonrisas.asistencia.data.local.TokenStore
import okhttp3.Interceptor
import okhttp3.Response

// Adjunta el access_token a cada request. Si el backend responde 401 (token
// vencido  limpia la sesion local; y la app detecta la sesion perdida la
// proxima vez que revise TokenStore.hasSession() (arranque o logout manual)

class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = TokenStore.getAccessToken()
        val request = if (token != null) {
            chain.request().newBuilder().addHeader("Authorization", "Bearer $token").build()
        } else {
            chain.request()
        }

        val response = chain.proceed(request)
        if (response.code == 401) {
            TokenStore.clear()
        }
        return response
    }
}
