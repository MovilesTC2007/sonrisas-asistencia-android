package mx.tec.sonrisas.asistencia.network

import mx.tec.sonrisas.asistencia.data.local.TokenStore
import okhttp3.Interceptor
import okhttp3.Response

private const val HTTP_UNAUTHORIZED = 401

// Adjunta el access_token a cada request. Si el backend responde 401 (token
// vencido o revocado por logout), marca la sesion como expirada: TokenStore lo expone como StateFlow
// y SonrisasApp lo observa para regresar a login, sin que el interceptor
// tenga que conocer la navegacion.
class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = TokenStore.getAccessToken()
        val request = if (token != null) {
            chain.request().newBuilder().addHeader("Authorization", "Bearer $token").build()
        } else {
            chain.request()
        }

        val response = chain.proceed(request)
        if (response.code == HTTP_UNAUTHORIZED) {
            TokenStore.expire()
        }
        return response
    }
}
