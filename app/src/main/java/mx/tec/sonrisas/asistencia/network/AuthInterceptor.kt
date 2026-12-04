package mx.tec.sonrisas.asistencia.network

import mx.tec.sonrisas.asistencia.data.local.TokenStore
import okhttp3.Interceptor
import okhttp3.Response

private const val HTTP_UNAUTHORIZED = 401

// Adjunta el access_token a cada request. Un 401 con token (vencido o revocado) marca la sesion
// como expirada y SonrisasApp regresa a login. Sin token (contraseña incorrecta) es un error normal.
class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = TokenStore.getAccessToken()
        val request = if (token != null) {
            chain.request().newBuilder().addHeader("Authorization", "Bearer $token").build()
        } else {
            chain.request()
        }

        val response = chain.proceed(request)
        if (response.code == HTTP_UNAUTHORIZED && token != null) {
            TokenStore.expire()
        }
        return response
    }
}
