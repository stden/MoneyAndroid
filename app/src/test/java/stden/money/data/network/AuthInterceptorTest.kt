package stden.money.data.network

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInterceptorTest {

    private fun runInterceptor(apiKey: String): Request? {
        val interceptor = AuthInterceptor { apiKey }
        val request = Request.Builder().url("https://example.com/api").build()
        var capturedRequest: Request? = null

        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .addInterceptor { chain ->
                val outgoing = chain.request()
                capturedRequest = outgoing
                Response.Builder()
                    .request(outgoing)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody(null))
                    .build()
            }
            .build()

        client.newCall(request).execute().close()
        return capturedRequest
    }

    @Test
    fun testAuthInterceptorAddsHeaders() {
        val apiKey = "huge-secret-api-key-12345"
        val capturedRequest = runInterceptor(apiKey)

        assertEquals("Bearer $apiKey", capturedRequest?.header("Authorization"))
        assertEquals(apiKey, capturedRequest?.header("X-API-Key"))
    }

    @Test
    fun testAuthInterceptorNoHeadersWhenBlank() {
        val capturedEmpty = runInterceptor("")
        assertNull(capturedEmpty?.header("Authorization"))
        assertNull(capturedEmpty?.header("X-API-Key"))

        val capturedWhitespace = runInterceptor("   ")
        assertNull(capturedWhitespace?.header("Authorization"))
        assertNull(capturedWhitespace?.header("X-API-Key"))
    }
}
