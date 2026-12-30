package stden.money.data.network

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import stden.money.data.AppDatabase
import stden.money.data.AppDatabaseAndDaoTest
import stden.money.data.SettingsRepository
import stden.money.data.SettingsRepositoryTest
import stden.money.data.TokenRepository
import stden.money.data.TokenUsageEntity
import stden.money.data.TransactionRepository
import stden.money.data.dataStore
import stden.money.ui.screen.HomeScreen
import stden.money.ui.theme.AndroidMoneyTheme
import stden.money.ui.viewmodel.ExpenseViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HaraCenterIntegrationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private lateinit var testDb: AppDatabase
    private lateinit var server: MockWebServer
    private lateinit var viewModelStore: ViewModelStore

    companion object {
        private val SAMPLE_METERS_JSON = """
            {
              "today": "2026-12-20",
              "locations": [
                {"code": "tallinn_2026_12", "label": "Таллинн, аренда с 15.12.2026", "move_in_date": "2026-12-15"}
              ],
              "meters": [
                {"id": 1, "location_code": "tallinn_2026_12", "model": "Apator AT-WMBUS-16-2", "tariff_register": "total", "unit": "m3", "unit_price_eur": "2.6000", "utility_type": "cold_water"},
                {"id": 3, "location_code": "tallinn_2026_12", "model": "Landis+Gyr E450", "tariff_register": "15.8.0", "unit": "kWh", "unit_price_eur": "0.2200", "utility_type": "electricity"}
              ],
              "readings": [
                {"reading_id": 8, "reading_date": "2026-12-19", "utility_type": "cold_water", "value": "222.776", "delta": "0.092", "unit": "m3", "unit_price_eur": "2.6000", "cost_eur": "0.24", "daily_cost_eur": "0.12", "days_elapsed": 2, "kind": "regular", "notes": "По фото"},
                {"reading_id": 7, "reading_date": "2026-12-19", "utility_type": "electricity", "value": "17299.000", "delta": "6.000", "unit": "kWh", "unit_price_eur": "0.2200", "cost_eur": "1.32", "daily_cost_eur": "0.66", "days_elapsed": 2, "kind": "regular", "notes": "15.8.0"},
                {"reading_id": 1, "reading_date": "2026-12-15", "utility_type": "cold_water", "value": "222.651", "delta": null, "unit": "m3", "unit_price_eur": "2.6000", "cost_eur": null, "daily_cost_eur": null, "days_elapsed": null, "kind": "handover_in", "notes": "Заезд"}
              ]
            }
        """.trimIndent()

        private val SAMPLE_WHERE_TO_BUY_JSON = """
            {
              "today": "2026-12-20",
              "chains": [{"id": 8, "name": "Bolt Market", "slug": "bolt-market", "website_url": "https://food.bolt.eu"}],
              "delivery_comparisons": [
                {
                  "channel_id": 14,
                  "name": "Bolt Market (Bolt Food)",
                  "chain_name": "Bolt Market",
                  "channel_kind": "delivery",
                  "address": "Bolt Market Pallasti",
                  "district": "Lasnamäe",
                  "goods_cents": 2229,
                  "deposit_cents": 0,
                  "total_cents": 2845,
                  "matched_count": 6,
                  "total_count": 6,
                  "is_complete": true,
                  "tariff_note": "Доставка 2,59 €",
                  "lines": [
                    {"matched_product_name": "Alma Piim 2,5%", "matched_pack_label": "1,5 л", "packs_needed": 1, "pack_price_cents": 149, "line_goods_cents": 149}
                  ]
                }
              ],
              "store_comparisons": [
                {
                  "channel_id": 6,
                  "name": "Prisma Lasnamäe",
                  "chain_name": "Prisma",
                  "channel_kind": "store",
                  "address": "Mustakivi tee 17",
                  "district": "Lasnamäe",
                  "goods_cents": 0,
                  "deposit_cents": 0,
                  "total_cents": null,
                  "matched_count": 0,
                  "total_count": 6,
                  "is_complete": false,
                  "walk_distance_m": 719,
                  "walk_duration_min": 10,
                  "lines": []
                }
              ]
            }
        """.trimIndent()

        private val SAMPLE_PLACES_JSON = """
            {
              "places": [
                {"id": 18, "title": "Läänemere Rimi mini", "address": "Läänemere tee 2c", "category": "grocery", "notes": "08:00-22:00", "lat": 59.450895, "lon": 24.861729},
                {"id": 24, "title": "Lasnamäe Prisma (24/7)", "address": "Mustakivi tee 17", "category": "grocery", "notes": "Круглосуточно", "lat": 59.443373, "lon": 24.862985}
              ]
            }
        """.trimIndent()
    }

    @Before
    fun setUp() {
        runBlocking {
            AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
            SettingsRepositoryTest.resetDataStoreSingleton()
            application = RuntimeEnvironment.getApplication()
            testDb = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val instanceField = AppDatabase::class.java.getDeclaredField("INSTANCE")
            instanceField.isAccessible = true
            instanceField.set(null, testDb)

            server = MockWebServer()
            server.dispatcher = createHaraCenterDispatcher(expectBearer = "hara-secret-token")
            server.start()
            viewModelStore = ViewModelStore()
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        shadowOf(Looper.getMainLooper()).idle()
        runBlocking {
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

    private fun createHaraCenterDispatcher(expectBearer: String): Dispatcher {
        return object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path?.substringBefore('?') ?: ""
                return when (path) {
                    "/transactions" -> MockResponse().setResponseCode(404)
                    "/healthz" -> MockResponse().setResponseCode(200).setBody("ok")
                    "/budget/api/public/meters" -> MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "application/json")
                        .setBody(SAMPLE_METERS_JSON)
                    "/budget/api/public/where-to-buy" -> MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "application/json")
                        .setBody(SAMPLE_WHERE_TO_BUY_JSON)
                    "/budget/api/public/places" -> MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "application/json")
                        .setBody(SAMPLE_PLACES_JSON)
                    "/mcp" -> handleMcpRequest(request, expectBearer)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
    }

    private fun handleMcpRequest(request: RecordedRequest, expectBearer: String): MockResponse {
        val auth = request.getHeader("Authorization")
        if (auth != "Bearer $expectBearer") {
            return MockResponse().setResponseCode(401).setBody("""{"error":"unauthorized"}""")
        }
        val bodyStr = request.body.readUtf8()
        val rpc = JSONObject(bodyStr)
        val method = rpc.optString("method")
        val id = rpc.optInt("id", -1)

        return when (method) {
            "initialize" -> {
                val sse = """data: {"jsonrpc":"2.0","id":$id,"result":{"protocolVersion":"2024-11-05","capabilities":{"tools":{}}}}""" + "\n\n"
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "text/event-stream")
                    .addHeader("Mcp-Session-Id", "session-hara-42")
                    .setBody(sse)
            }
            "notifications/initialized" -> MockResponse().setResponseCode(202)
            "tools/call" -> {
                val toolName = rpc.getJSONObject("params").getString("name")
                val toolPayload = when (toolName) {
                    "get_meta" -> """{"month_title":"Декабрь 2026","updated":"20.12.2026","salary":"3775.93","current_balance":"5200.27","rent_budget":"907.83","telia_budget":"58.60","household_budget":"725.00"}"""
                    "list_payments" -> """[{"name":"Аренда квартиры","amount":"907.83","due_display":"~03.12","paid":false},{"name":"Telia (связь)","amount":"58.60","due_display":"~03.12","paid":false}]"""
                    "get_subscriptions" -> """{"current_actual_buckets":[{"name":"Claude AI","amount":223.2},{"name":"OpenAI API","amount":40.0},{"name":"Hetzner","amount":145.95},{"name":"GitHub","amount":38.05}]}"""
                    "debt_burden_summary" -> """{"total_monthly_burden":"1433.38","total_debt_balance":"36101.31"}"""
                    else -> "{}"
                }
                val rpcResp = JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", id)
                    .put(
                        "result",
                        JSONObject().put(
                            "content",
                            org.json.JSONArray().put(
                                JSONObject().put("type", "text").put("text", toolPayload)
                            )
                        )
                    )
                val sse = "data: $rpcResp\n\n"
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "text/event-stream")
                    .setBody(sse)
            }
            else -> MockResponse().setResponseCode(400)
        }
    }

    @Test
    fun urlDetectionAndNormalizationHandleHaraCenterVariants() {
        assertTrue(TransactionRepository.isHaraCenterUrl("https://money.hara.center/"))
        assertTrue(TransactionRepository.isHaraCenterUrl("https://money.hara.center/budget"))
        assertTrue(TransactionRepository.isHaraCenterUrl("https://money.hara.center/mcp"))
        assertFalse(TransactionRepository.isHaraCenterUrl("http://localhost:8080/"))

        assertEquals("https://money.hara.center/", TransactionRepository.normalizeHaraBaseUrl("https://money.hara.center/budget/"))
        assertEquals("https://money.hara.center/", TransactionRepository.normalizeHaraBaseUrl("https://money.hara.center/mcp"))
    }

    @Test
    fun syncFromHaraCenterWithoutApiKeyLoadsLivePublicTallinnData() = runBlocking {
        application.dataStore.edit { prefs ->
            prefs[SettingsRepository.SERVER_URL_KEY] = server.url("/budget").toString()
            prefs[SettingsRepository.API_KEY] = ""
        }
        val settingsRepo = SettingsRepository(application)
        val tokenRepo = TokenRepository(testDb.tokenUsageDao())
        // Insert legacy demo rows (transaction, quota, usage) to verify real sync wipes all fake data
        testDb.transactionDao().insertTransaction(
            stden.money.data.TransactionEntity(
                title = "Такси до работы",
                amount = 650.0,
                category = "Транспорт",
                type = "EXPENSE",
                date = 1_000L
            )
        )
        tokenRepo.upsertQuota(
            stden.money.data.LlmQuotaEntity(
                provider = "Google Gemini",
                tokenLimit = 5_000_000L,
                connectivityFixedCostRub = 0.0
            )
        )
        tokenRepo.insertUsage(
            TokenUsageEntity(
                provider = "OpenAI",
                promptTokens = 100L,
                completionTokens = 50L,
                tokenCostRub = 10.0,
                connectivityCostRub = 5.0,
                note = "Генерация тестов + VPN-шлюз"
            )
        )

        val repo = TransactionRepository(
            transactionDao = testDb.transactionDao(),
            settingsRepository = settingsRepo,
            retrofitClient = RetrofitClient { "" },
            tokenRepository = tokenRepo
        )

        val ok = repo.syncWithServer(server.url("/budget").toString())
        assertTrue(ok)

        val snapshot = repo.liveSnapshot.value
        assertNotNull(snapshot)
        assertFalse(snapshot!!.isAuthenticatedMcp)
        assertEquals("Таллинн, аренда с 15.12.2026", snapshot.locationLabel)
        assertEquals(2, snapshot.meters.size)
        assertEquals(3, snapshot.readings.size)
        assertEquals(2, snapshot.basketComparisons.size)
        assertEquals(2, snapshot.places.size)

        val txs = repo.allTransactions.first()
        // Only the 2 real priced meter readings (0.24 € + 1.32 €) become transactions; reference grocery basket is NOT fabricated as a spent transaction
        assertEquals(2, txs.size)
        assertEquals(1.56, repo.totalSpent.first() ?: 0.0, 0.001)
        assertTrue(tokenRepo.allQuotas.first().isEmpty())
        assertTrue(tokenRepo.allTokenUsage.first().isEmpty())
    }

    @Test
    fun syncFromHaraCenterWithValidBearerTokenLoadsMcpFinanceAndTallinnData() = runBlocking {
        application.dataStore.edit { prefs ->
            prefs[SettingsRepository.SERVER_URL_KEY] = server.url("/").toString()
            prefs[SettingsRepository.API_KEY] = "hara-secret-token"
        }
        val settingsRepo = SettingsRepository(application)
        val tokenRepo = TokenRepository(testDb.tokenUsageDao())
        val repo = TransactionRepository(
            transactionDao = testDb.transactionDao(),
            settingsRepository = settingsRepo,
            retrofitClient = RetrofitClient { "hara-secret-token" },
            tokenRepository = tokenRepo
        )

        // Note: localhost falls back from /transactions (404) -> syncFromHaraCenter automatically!
        val ok = repo.syncWithServer(server.url("/").toString())
        assertTrue(ok)

        val snapshot = repo.liveSnapshot.value
        assertNotNull(snapshot)
        assertTrue(snapshot!!.isAuthenticatedMcp)
        val mcpSummary = snapshot.mcpSummary!!
        assertEquals(5200.27, mcpSummary.currentBalanceEur, 0.01)
        assertEquals(3775.93, mcpSummary.salaryEur, 0.01)
        assertEquals(1433.38, mcpSummary.monthlyDebtBurdenEur, 0.01)

        // Income is stored directly in real EUR (3775.93 €)
        assertEquals(3775.93, repo.totalIncome.first() ?: 0.0, 0.01)

        // Only real LLM subscriptions (Claude AI 223.20 €, OpenAI API 40.00 €) map to TokenUsageEntity, with zero fake default quotas invented
        val syncedTokenLogs = tokenRepo.allTokenUsage.first()
        assertEquals(2, syncedTokenLogs.size)
        assertTrue(tokenRepo.allQuotas.first().isEmpty())

        // Verify connectivity vs LLM costs are never double-counted (Telia 58.60 € + Hetzner 145.95 € = 204.55 €)
        val analytics = stden.money.ui.model.TokenAnalyticsCalculator.calculate(
            quotas = tokenRepo.allQuotas.first(),
            usageLogs = syncedTokenLogs,
            transactions = repo.allTransactions.first()
        )
        assertEquals(263.20, analytics.totalTokenCostRub, 0.01)
        assertEquals(204.55, analytics.telecomTransactionsCostRub, 0.01)
        assertEquals(204.55, analytics.totalConnectivityCostRub, 0.01)
    }

    @Test
    fun homeScreenTallinnTabDisplaysLiveMetersBasketPlacesAndMcpSummary() {
        runBlocking {
            application.dataStore.edit { prefs ->
                prefs[SettingsRepository.SERVER_URL_KEY] = server.url("/budget").toString()
                prefs[SettingsRepository.API_KEY] = "hara-secret-token"
            }
        }

        val viewModel = createViewModel()

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                HomeScreen(viewModel = viewModel)
            }
        }

        composeTestRule.waitUntil(3_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            viewModel.liveSnapshot.value != null
        }
        composeTestRule.waitForIdle()

        // Navigate via "Обзор" button on status banner to "Таллинн" tab
        composeTestRule.onNodeWithText("Обзор").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Личный кабинет MCP (Декабрь 2026)").assertIsDisplayed()
        composeTestRule.onNodeWithText("5200.27 €").assertIsDisplayed()

        val listNode = composeTestRule.onNode(hasScrollToIndexAction())
        listNode.performScrollToNode(hasText("Счётчики · Таллинн"))
        composeTestRule.onNodeWithText("Счётчики · Таллинн").assertIsDisplayed()

        listNode.performScrollToNode(hasText("Где купить · Сравнение корзин"))
        composeTestRule.onNodeWithText("Bolt Market (Bolt Food)").assertIsDisplayed()

        listNode.performScrollToNode(hasText("Места Таллинна (2)"))
        composeTestRule.onNodeWithText("Läänemere Rimi mini").assertIsDisplayed()
    }
}
