package stden.money.data.network

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MoneyApiServiceTest {
    private lateinit var server: MockWebServer
    private lateinit var retrofitClient: RetrofitClient
    private val hugeApiKey = "huge-secret-server-api-key-9876543210"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        retrofitClient = RetrofitClient { hugeApiKey }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun testGetTransactionsApiDefaultAndWithQuery() = runBlocking {
        val jsonResponse = """
            [
                {
                    "title": "Зарплата",
                    "amount": 50000.0,
                    "category": "Зарплата",
                    "type": "INCOME",
                    "date": 1710000000000
                }
            ]
        """.trimIndent()

        server.enqueue(MockResponse().setBody(jsonResponse).setResponseCode(200))
        server.enqueue(MockResponse().setBody("[]").setResponseCode(200))

        val service = retrofitClient.getService(server.url("/").toString())
        val transactions = service.getTransactions()
        assertEquals(1, transactions.size)
        assertEquals(0L, transactions[0].id)
        assertEquals("Зарплата", transactions[0].title)
        assertEquals(50000.0, transactions[0].amount, 0.001)

        val firstReq = server.takeRequest()
        assertEquals("GET /transactions HTTP/1.1", firstReq.requestLine)
        assertEquals("Bearer $hugeApiKey", firstReq.getHeader("Authorization"))
        assertEquals(hugeApiKey, firstReq.getHeader("X-API-Key"))

        val filtered = service.getTransactions(query = "food")
        assertTrue(filtered.isEmpty())
        val secondReq = server.takeRequest()
        assertEquals("GET /transactions?q=food HTTP/1.1", secondReq.requestLine)
    }

    @Test
    fun testSearchProjectsDefaultAndWithQuery() = runBlocking {
        val jsonResponse = """
            [
                {
                    "id": 9,
                    "title": "IT Project",
                    "amount": 120000.0,
                    "category": "Зарплата",
                    "type": "INCOME",
                    "date": 1710000000500,
                    "unknownExtra": "ignored"
                }
            ]
        """.trimIndent()

        server.enqueue(MockResponse().setBody(jsonResponse).setResponseCode(200))
        server.enqueue(MockResponse().setBody("[]").setResponseCode(200))

        val service = retrofitClient.getService(server.url("/").toString())
        val allProjects = service.searchProjects()
        assertEquals(1, allProjects.size)
        assertEquals(9L, allProjects[0].id)

        val req1 = server.takeRequest()
        assertEquals("GET /projects HTTP/1.1", req1.requestLine)

        val queriedProjects = service.searchProjects("IT")
        assertTrue(queriedProjects.isEmpty())
        val req2 = server.takeRequest()
        assertEquals("GET /projects?q=IT HTTP/1.1", req2.requestLine)
    }

    @Test
    fun testAddTransactionApi() = runBlocking {
        val jsonResponse = """
            {
                "id": 2,
                "title": "Обед",
                "amount": 450.0,
                "category": "Продукты",
                "type": "EXPENSE",
                "date": 1710000000000
            }
        """.trimIndent()

        server.enqueue(MockResponse().setBody(jsonResponse).setResponseCode(201))

        val service = retrofitClient.getService(server.url("/").toString())
        val newTx = RemoteTransaction(
            title = "Обед",
            amount = 450.0,
            category = "Продукты",
            type = "EXPENSE",
            date = 1710000000000
        )
        val result = service.addTransaction(newTx)

        assertEquals(2L, result.id)
        assertEquals("Обед", result.title)

        val recordedRequest = server.takeRequest()
        assertEquals("POST /transactions HTTP/1.1", recordedRequest.requestLine)
        assertEquals("Bearer $hugeApiKey", recordedRequest.getHeader("Authorization"))
        assertEquals(hugeApiKey, recordedRequest.getHeader("X-API-Key"))
    }

    @Test
    fun testDeleteTransactionApi() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))

        val service = retrofitClient.getService(server.url("/").toString())
        val response = service.deleteTransaction(123L)

        assertEquals(204, response.code())

        val recordedRequest = server.takeRequest()
        assertEquals("DELETE /transactions/123 HTTP/1.1", recordedRequest.requestLine)
        assertEquals("Bearer $hugeApiKey", recordedRequest.getHeader("Authorization"))
        assertEquals(hugeApiKey, recordedRequest.getHeader("X-API-Key"))
    }

    @Test
    fun testRemoteTransactionDataClassAndMoshiAdapter() {
        val tx = RemoteTransaction(
            id = 11L,
            title = "Такси",
            amount = 550.0,
            category = "Транспорт",
            type = "EXPENSE",
            date = 1710001111000L
        )
        val same = tx.copy()
        val diff = tx.copy(amount = 600.0)
        assertEquals(tx, same)
        assertEquals(tx.hashCode(), same.hashCode())
        assertNotEquals(tx, diff)
        assertTrue(tx.toString().contains("Такси"))

        val (id, title, amount, category, type, date) = tx
        assertEquals(11L, id)
        assertEquals("Такси", title)
        assertEquals(550.0, amount, 0.001)
        assertEquals("Транспорт", category)
        assertEquals("EXPENSE", type)
        assertEquals(1710001111000L, date)

        val adapter = RemoteTransactionJsonAdapter(Moshi.Builder().build())
        assertEquals("GeneratedJsonAdapter(RemoteTransaction)", adapter.toString())
        val json = adapter.toJson(tx)
        assertEquals(tx, adapter.fromJson(json))
    }

    @Test(expected = JsonDataException::class)
    fun testRemoteTransactionJsonAdapterRejectsMissingRequiredField() {
        val adapter = RemoteTransactionJsonAdapter(Moshi.Builder().build())
        adapter.fromJson("""{"id": 1}""")
    }
}
