package stden.money.data.network

import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val apiKeyProvider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val apiKey = apiKeyProvider()
        val newRequest = if (apiKey.isNotBlank()) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $apiKey")
                .header("X-API-Key", apiKey)
                .build()
        } else {
            originalRequest
        }
        return chain.proceed(newRequest)
    }
}
