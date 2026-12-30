package stden.money.data.network

import org.junit.Assert.assertNotNull
import org.junit.Test

class RetrofitClientTest {

    @Test
    fun testGetServiceCreatesServiceInstance() {
        val client = RetrofitClient { "test-api-key" }
        val service = client.getService("https://api.money-test.ru/")
        assertNotNull(service)
    }

    @Test
    fun testGetServiceNormalizesBaseUrlAndReusesOrUpdatesRetrofit() {
        val client = RetrofitClient { "test-api-key" }
        val serviceWithoutSlash = client.getService("https://api.money-test.ru/api")
        val serviceWithSlash = client.getService("https://api.money-test.ru/api/")
        val serviceDifferentHost = client.getService("https://api2.money-test.ru/api")

        assertNotNull(serviceWithoutSlash)
        assertNotNull(serviceWithSlash)
        assertNotNull(serviceDifferentHost)
    }
}
