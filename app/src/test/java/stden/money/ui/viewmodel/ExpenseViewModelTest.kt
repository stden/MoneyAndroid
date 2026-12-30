package stden.money.ui.viewmodel

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import stden.money.data.AppDatabase
import stden.money.data.AppDatabaseAndDaoTest
import stden.money.data.SettingsRepositoryTest
import stden.money.data.dataStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpenseViewModelTest {

    private lateinit var application: Application
    private lateinit var server: MockWebServer
    private lateinit var collectorScope: CoroutineScope
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        runBlocking {
            AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
            SettingsRepositoryTest.resetDataStoreSingleton()
            application = RuntimeEnvironment.getApplication()
            val testDb = androidx.room.Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val instanceField = AppDatabase::class.java.getDeclaredField("INSTANCE")
            instanceField.isAccessible = true
            instanceField.set(null, testDb)

            server = MockWebServer()
            server.start()
            // Pre-configure blank serverUrl in DataStore so init does not hit external internet
            application.dataStore.edit { prefs ->
                prefs[stden.money.data.SettingsRepository.SERVER_URL_KEY] = ""
                prefs[stden.money.data.SettingsRepository.API_KEY] = "initial-key"
            }
            collectorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            viewModelStore = ViewModelStore()
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        runBlocking {
            collectorScope.cancel()
            server.shutdown()
            application.dataStore.edit { it.clear() }
            SettingsRepositoryTest.resetDataStoreSingleton()
            AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
        }
    }

    private fun createViewModel(): ExpenseViewModel =
        ViewModelProvider(
            viewModelStore,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[ExpenseViewModel::class.java]

    private fun <T> activate(flow: StateFlow<T>) {
        collectorScope.launch { flow.collect {} }
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(25)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun viewModelCrudFilteringBreakdownAndServerSyncWorkEndToEnd() = runBlocking {
        val viewModel = createViewModel()
        activate(viewModel.transactions)
        activate(viewModel.totalSpent)
        activate(viewModel.totalIncome)
        activate(viewModel.balance)
        activate(viewModel.categoryBreakdown)
        activate(viewModel.filteredTransactions)

        awaitCondition { viewModel.apiKey.value == "initial-key" && viewModel.serverUrl.value == "" }

        // syncData with blank serverUrl is a safe no-op
        viewModel.syncData()

        // Configure MockWebServer URL via saveSettings and verify single clean sync
        val remoteSyncJson = """
            [
                {"id": 101, "title": "Фриланс заказ", "amount": 50000.0, "category": "Зарплата", "type": "INCOME", "date": 10000}
            ]
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(remoteSyncJson))

        val mockUrl = server.url("/").toString()
        viewModel.saveSettings(mockUrl, "updated-secret-key")

        awaitCondition {
            viewModel.serverUrl.value == mockUrl &&
                viewModel.apiKey.value == "updated-secret-key" &&
                viewModel.transactions.value.size == 1
        }

        // Only INCOME exists: totalSpent == 0.0, categoryBreakdown is empty, balance == 50000.0
        awaitCondition {
            viewModel.totalIncome.value == 50000.0 &&
                viewModel.totalSpent.value == 0.0 &&
                viewModel.balance.value == 50000.0 &&
                viewModel.categoryBreakdown.value.isEmpty()
        }

        // Add two EXPENSE transactions across different categories
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"id": 102, "title": "Супермаркет", "amount": 3000.0, "category": "Продукты", "type": "EXPENSE", "date": 20000}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"id": 103, "title": "Метро", "amount": 1000.0, "category": "Транспорт", "type": "EXPENSE", "date": 30000}"""
            )
        )

        viewModel.addTransaction("Супермаркет", 3000.0, "Продукты", "EXPENSE")
        viewModel.addTransaction("Метро", 1000.0, "Транспорт", "EXPENSE")

        awaitCondition {
            viewModel.transactions.value.size == 3 &&
                viewModel.totalSpent.value == 4000.0 &&
                viewModel.balance.value == 46000.0 &&
                viewModel.categoryBreakdown.value.size == 2
        }

        val breakdown = viewModel.categoryBreakdown.value
        assertEquals("Продукты", breakdown[0].category)
        assertEquals(3000.0, breakdown[0].amount, 0.001)
        assertEquals(0.75f, breakdown[0].percentage, 0.001f)
        assertEquals("Транспорт", breakdown[1].category)
        assertEquals(1000.0, breakdown[1].amount, 0.001)
        assertEquals(0.25f, breakdown[1].percentage, 0.001f)

        // Test searchQuery & selectedFilter combinations
        viewModel.setFilter("INCOME")
        awaitCondition {
            viewModel.selectedFilter.value == "INCOME" &&
                viewModel.filteredTransactions.value.size == 1 &&
                viewModel.filteredTransactions.value[0].title == "Фриланс заказ"
        }

        viewModel.setFilter("EXPENSE")
        awaitCondition {
            viewModel.selectedFilter.value == "EXPENSE" &&
                viewModel.filteredTransactions.value.size == 2
        }

        // Filter by query matching category
        viewModel.setSearchQuery("транспорт")
        awaitCondition {
            viewModel.searchQuery.value == "транспорт" &&
                viewModel.filteredTransactions.value.size == 1 &&
                viewModel.filteredTransactions.value[0].title == "Метро"
        }

        // Filter by query matching amount
        viewModel.setFilter("ALL")
        viewModel.setSearchQuery("3000")
        awaitCondition {
            viewModel.filteredTransactions.value.size == 1 &&
                viewModel.filteredTransactions.value[0].title == "Супермаркет"
        }

        // Reset query
        viewModel.setSearchQuery("")
        awaitCondition { viewModel.filteredTransactions.value.size == 3 }

        // Test explicit syncData() when serverUrl is non-blank
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        viewModel.syncData()
        delay(100)

        // Delete a transaction
        server.enqueue(MockResponse().setResponseCode(204))
        val toDelete = viewModel.transactions.value.first { it.title == "Метро" }
        viewModel.deleteTransaction(toDelete)

        awaitCondition {
            viewModel.transactions.value.size == 2 &&
                viewModel.totalSpent.value == 3000.0
        }

        // Save blank URL branch in saveSettings
        viewModel.saveSettings("", "")
        awaitCondition { viewModel.serverUrl.value == "" && viewModel.apiKey.value == "" }
    }

    @Test
    fun viewModelLlmTokenReserveAndConnectivityAnalyticsWorkEndToEnd() = runBlocking {
        val viewModel = createViewModel()
        activate(viewModel.transactions)
        activate(viewModel.llmQuotas)
        activate(viewModel.tokenUsageLogs)
        activate(viewModel.filteredTokenUsageLogs)
        activate(viewModel.tokenAnalytics)

        viewModel.upsertLlmQuota("OpenAI", 1_000_000L, 45.0)
        awaitCondition { viewModel.llmQuotas.value.size == 1 }

        // Adding usage for an unconfigured provider does NOT invent a fake default quota
        viewModel.addTokenUsage(
            provider = "OpenAI",
            promptTokens = 300_000L,
            completionTokens = 100_000L,
            tokenCostRub = 25.0,
            connectivityCostRub = 5.0,
            note = "Code review"
        )
        viewModel.addTokenUsage(
            provider = "Google Gemini",
            promptTokens = 200_000L,
            completionTokens = 50_000L,
            tokenCostRub = 8.0,
            connectivityCostRub = 3.0,
            note = "Android Studio Agent"
        )
        viewModel.addTransaction("Оплата VPN прокси", 50.0, "Счета и ЖКХ", "EXPENSE")

        awaitCondition {
            viewModel.llmQuotas.value.size == 1 &&
                viewModel.tokenUsageLogs.value.size == 2 &&
                viewModel.tokenAnalytics.value.providers.size == 2 &&
                viewModel.tokenAnalytics.value.telecomTransactionsCostRub == 50.0
        }

        val analytics = viewModel.tokenAnalytics.value
        assertEquals(1_000_000L, analytics.totalTokenLimit)
        assertEquals(650_000L, analytics.totalUsedTokens)
        assertEquals(600_000L, analytics.totalRemainingTokens)
        // Fixed 45 + session (5 + 3) + telecom tx 50 = 103.0 €
        assertEquals(103.0, analytics.totalConnectivityCostRub, 0.001)

        // Filter logs by specific LLM
        viewModel.setLlmFilter("OpenAI")
        awaitCondition {
            viewModel.selectedLlmFilter.value == "OpenAI" &&
                viewModel.filteredTokenUsageLogs.value.size == 1 &&
                viewModel.filteredTokenUsageLogs.value[0].provider == "OpenAI"
        }

        viewModel.setLlmFilter("ALL")
        awaitCondition { viewModel.filteredTokenUsageLogs.value.size == 2 }

        // Delete usage and quota
        val logToDelete = viewModel.tokenUsageLogs.value.first { it.provider == "Google Gemini" }
        viewModel.deleteTokenUsage(logToDelete)
        awaitCondition { viewModel.tokenUsageLogs.value.size == 1 }

        val quotaToDelete = viewModel.llmQuotas.value.first { it.provider == "OpenAI" }
        viewModel.deleteLlmQuota(quotaToDelete)
        awaitCondition { viewModel.llmQuotas.value.isEmpty() }
    }
}
