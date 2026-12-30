package stden.money.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import stden.money.data.network.RetrofitClient

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionRepositoryTest {

    private class FakeTransactionDao : TransactionDao {
        private val items = MutableStateFlow<List<TransactionEntity>>(emptyList())

        override fun getAllTransactions(): Flow<List<TransactionEntity>> =
            items.map { list -> list.sortedByDescending { it.date } }

        override suspend fun insertTransaction(transaction: TransactionEntity) {
            val assigned = if (transaction.id == 0L) {
                val nextId = (items.value.maxOfOrNull { it.id } ?: 0L) + 1L
                transaction.copy(id = nextId)
            } else {
                transaction
            }
            items.value = items.value.filterNot { it.id == assigned.id } + assigned
        }

        override suspend fun deleteTransaction(transaction: TransactionEntity) {
            items.value = items.value.filterNot { it.id == transaction.id }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }

        override fun getTotalSpent(): Flow<Double?> = items.map { list ->
            val expenses = list.filter { it.type == "EXPENSE" }
            if (expenses.isEmpty()) null else expenses.sumOf { it.amount }
        }

        override fun getTotalIncome(): Flow<Double?> = items.map { list ->
            val incomes = list.filter { it.type == "INCOME" }
            if (incomes.isEmpty()) null else incomes.sumOf { it.amount }
        }
    }

    private lateinit var fakeDao: FakeTransactionDao
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var server: MockWebServer
    private lateinit var retrofitClient: RetrofitClient
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        fakeDao = FakeTransactionDao()
        settingsRepository = SettingsRepository(RuntimeEnvironment.getApplication())
        server = MockWebServer()
        server.start()
        retrofitClient = RetrofitClient { "test-secret-key" }
        repository = TransactionRepository(fakeDao, settingsRepository, retrofitClient)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun syncWithServerReplacesLocalTransactionsWhenRemoteIsNotEmpty() = runBlocking {
        fakeDao.insertTransaction(
            TransactionEntity(id = 99L, title = "Old", amount = 10.0, category = "Прочее", type = "EXPENSE", date = 100L)
        )

        val json = """
            [
                {"id": 1, "title": "Зарплата", "amount": 90000.0, "category": "Зарплата", "type": "INCOME", "date": 2000},
                {"id": 2, "title": "Обед", "amount": 600.0, "category": "Продукты", "type": "EXPENSE", "date": 1000}
            ]
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(json))

        val success = repository.syncWithServer(server.url("/").toString())

        assertTrue(success)
        val all = repository.allTransactions.first()
        assertEquals(2, all.size)
        assertEquals("Зарплата", all[0].title)
        assertEquals("Обед", all[1].title)
        assertEquals(600.0, repository.totalSpent.first() ?: 0.0, 0.001)
        assertEquals(90000.0, repository.totalIncome.first() ?: 0.0, 0.001)
    }

    @Test
    fun syncWithServerPreservesLocalTransactionsWhenRemoteListIsEmpty() = runBlocking {
        fakeDao.insertTransaction(
            TransactionEntity(id = 10L, title = "Локальная запись", amount = 500.0, category = "Продукты", type = "EXPENSE", date = 500L)
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val success = repository.syncWithServer(server.url("/").toString())

        assertTrue(success)
        val all = repository.allTransactions.first()
        assertEquals(1, all.size)
        assertEquals("Локальная запись", all[0].title)
    }

    @Test
    fun syncWithServerReturnsFalseOnServerError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Server Error"))

        val success = repository.syncWithServer(server.url("/").toString())

        assertFalse(success)
        assertNull(repository.totalSpent.first())
    }

    @Test
    fun insertSavesLocallyAndPostsToServer() = runBlocking {
        val responseJson = """
            {"id": 5, "title": "Такси", "amount": 450.0, "category": "Транспорт", "type": "EXPENSE", "date": 3000}
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(201).setBody(responseJson))

        val tx = TransactionEntity(id = 5L, title = "Такси", amount = 450.0, category = "Транспорт", type = "EXPENSE", date = 3000L)
        repository.insert(tx, server.url("/").toString())

        val all = repository.allTransactions.first()
        assertEquals(1, all.size)
        assertEquals("Такси", all[0].title)

        val request = server.takeRequest()
        assertEquals("POST /transactions HTTP/1.1", request.requestLine)
    }

    @Test
    fun insertKeepsLocalRecordWhenNetworkFails() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))

        val tx = TransactionEntity(id = 6L, title = "Кино", amount = 800.0, category = "Развлечения", type = "EXPENSE", date = 4000L)
        repository.insert(tx, server.url("/").toString())

        val all = repository.allTransactions.first()
        assertEquals(1, all.size)
        assertEquals("Кино", all[0].title)
    }

    @Test
    fun deleteRemovesLocallyAndCallsServer() = runBlocking {
        val tx = TransactionEntity(id = 7L, title = "Кофе", amount = 300.0, category = "Продукты", type = "EXPENSE", date = 5000L)
        fakeDao.insertTransaction(tx)
        server.enqueue(MockResponse().setResponseCode(204))

        repository.delete(tx, server.url("/").toString())

        assertTrue(repository.allTransactions.first().isEmpty())
        val request = server.takeRequest()
        assertEquals("DELETE /transactions/7 HTTP/1.1", request.requestLine)
    }

    @Test
    fun deleteRemovesLocallyEvenWhenNetworkFails() = runBlocking {
        val tx = TransactionEntity(id = 8L, title = "Одежда", amount = 3500.0, category = "Покупки", type = "EXPENSE", date = 6000L)
        fakeDao.insertTransaction(tx)

        // Invalid base URL triggers exception inside delete() catch block
        repository.delete(tx, "not-a-valid-url")

        assertTrue(repository.allTransactions.first().isEmpty())
    }
}
