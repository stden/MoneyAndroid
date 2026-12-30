package stden.money.ui.components

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import stden.money.data.LlmQuotaEntity
import stden.money.data.SettingsRepository
import stden.money.data.SettingsRepositoryTest
import stden.money.data.TokenUsageEntity
import stden.money.data.dataStore
import stden.money.ui.model.LlmProviderAnalytics
import stden.money.ui.model.LlmReserveStatus
import stden.money.ui.model.TokenAnalyticsSummary
import stden.money.ui.screen.HomeScreen
import stden.money.ui.theme.AndroidMoneyTheme
import stden.money.ui.viewmodel.ExpenseViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmComponentsAndScreenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private lateinit var testDb: AppDatabase
    private lateinit var viewModelStore: ViewModelStore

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

            application.dataStore.edit { prefs ->
                prefs[SettingsRepository.SERVER_URL_KEY] = ""
                prefs[SettingsRepository.API_KEY] = ""
            }
            viewModelStore = ViewModelStore()
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        shadowOf(Looper.getMainLooper()).idle()
        runBlocking {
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

    @Test
    fun overviewReservesAndTokenUsageItemsRenderAllStates() {
        var quotaClicked = false
        var editedProvider: String? = null
        var itemClicked = false

        val populatedSummary = TokenAnalyticsSummary(
            totalTokenLimit = 5_000_000L,
            totalUsedTokens = 1_250_000L,
            totalRemainingTokens = 3_750_000L,
            overallReserveRatio = 0.75f,
            totalTokenCostRub = 600.0,
            llmConnectivityCostRub = 350.0,
            telecomTransactionsCostRub = 500.0,
            totalConnectivityCostRub = 850.0,
            totalAiAndConnectivityCostRub = 1450.0,
            connectivityShareRatio = 850f / 1450f,
            costPerMillionTokensRub = 1160.0
        )

        val providers = listOf(
            LlmProviderAnalytics(
                provider = "Google Gemini",
                tokenLimit = 5_000_000L,
                promptTokensUsed = 800_000L,
                completionTokensUsed = 200_000L,
                usedTokens = 1_000_000L,
                remainingTokens = 4_000_000L,
                overageTokens = 0L,
                reserveRatio = 0.8f,
                tokenCostRub = 300.0,
                fixedConnectivityCostRub = 200.0,
                sessionConnectivityCostRub = 50.0,
                totalConnectivityCostRub = 250.0,
                totalCostRub = 550.0,
                requestCount = 2,
                status = LlmReserveStatus.HEALTHY
            ),
            LlmProviderAnalytics(
                provider = "OpenAI",
                tokenLimit = 1_000_000L,
                promptTokensUsed = 600_000L,
                completionTokensUsed = 200_000L,
                usedTokens = 800_000L,
                remainingTokens = 200_000L,
                overageTokens = 0L,
                reserveRatio = 0.2f,
                tokenCostRub = 500.0,
                fixedConnectivityCostRub = 300.0,
                sessionConnectivityCostRub = 0.0,
                totalConnectivityCostRub = 300.0,
                totalCostRub = 800.0,
                requestCount = 1,
                status = LlmReserveStatus.LOW
            ),
            LlmProviderAnalytics(
                provider = "Anthropic Claude",
                tokenLimit = 500_000L,
                promptTokensUsed = 400_000L,
                completionTokensUsed = 200_000L,
                usedTokens = 600_000L,
                remainingTokens = 0L,
                overageTokens = 100_000L,
                reserveRatio = 0f,
                tokenCostRub = 700.0,
                fixedConnectivityCostRub = 250.0,
                sessionConnectivityCostRub = 50.0,
                totalConnectivityCostRub = 300.0,
                totalCostRub = 1000.0,
                requestCount = 1,
                status = LlmReserveStatus.CRITICAL
            )
        )

        val usageWithNoteAndConn = TokenUsageEntity(
            id = 1L,
            provider = "Google Gemini",
            promptTokens = 50_000L,
            completionTokens = 25_000L,
            tokenCostRub = 40.0,
            connectivityCostRub = 15.0,
            note = "Анализ архитектуры",
            date = 1_710_000_000_000L
        )
        val usageBlankNoteZeroConn = TokenUsageEntity(
            id = 2L,
            provider = "DeepSeek",
            promptTokens = 10_000L,
            completionTokens = 5_000L,
            tokenCostRub = 5.0,
            connectivityCostRub = 0.0,
            note = "",
            date = 1_710_000_000_000L
        )

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    LlmTokenOverviewCard(
                        summary = TokenAnalyticsSummary(),
                        onAddOrEditQuota = {}
                    )
                    LlmTokenOverviewCard(
                        summary = populatedSummary,
                        onAddOrEditQuota = { quotaClicked = true }
                    )
                    LlmProviderReservesCard(
                        providers = emptyList(),
                        onEditProviderQuota = {}
                    )
                    LlmProviderReservesCard(
                        providers = providers,
                        onEditProviderQuota = { editedProvider = it.provider }
                    )
                    TokenUsageItem(
                        usage = usageWithNoteAndConn,
                        onClick = { itemClicked = true }
                    )
                    TokenUsageItem(usage = usageBlankNoteZeroConn)
                    TokenUsageItem(
                        usage = TokenUsageEntity(
                            id = 3L,
                            provider = "Anthropic Claude",
                            promptTokens = 0L,
                            completionTokens = 0L,
                            tokenCostRub = 223.20,
                            connectivityCostRub = 0.0,
                            note = "Подписка с money.hara.center: Claude AI",
                            date = 1_710_000_000_000L
                        )
                    )
                }
            }
        }

        composeTestRule.onAllNodesWithText("Лимит LLM")[1].performScrollTo().performClick()
        assertTrue(quotaClicked)

        composeTestRule.onNodeWithContentDescription("Настроить лимит OpenAI")
            .performScrollTo()
            .performClick()
        assertEquals("OpenAI", editedProvider)

        composeTestRule.onNodeWithText("Анализ архитектуры").performScrollTo().performClick()
        assertTrue(itemClicked)
        composeTestRule.onNodeWithText("Сессия DeepSeek").performScrollTo().assertIsDisplayed().performClick()
    }

    @Test
    fun llmQuotaDialogValidatesInputsAndSaves() {
        var saved: Triple<String, Long, Double>? = null
        var dismissed = 0

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                LlmQuotaDialog(
                    initialProvider = "OpenAI",
                    initialTokenLimit = 2_000_000L,
                    initialConnectivityFixedCostRub = 300.0,
                    onDismiss = { dismissed++ },
                    onSave = { p, l, c -> saved = Triple(p, l, c) }
                )
            }
        }

        // Empty provider validation
        val providerField = composeTestRule.onNodeWithText("Название LLM")
        providerField.performScrollTo().performTextClearance()
        composeTestRule.onNodeWithText("Сохранить лимит").performClick()
        composeTestRule.onNodeWithText("Укажите название LLM").performScrollTo().assertIsDisplayed()

        // Select preset chip & test invalid limit
        val limitField = composeTestRule.onNodeWithText("Лимит / пакет токенов")
        limitField.performScrollTo().performTextClearance()
        composeTestRule.onNodeWithText("DeepSeek").performScrollTo().performClick()
        limitField.performScrollTo().performTextClearance()
        limitField.performTextInput("abc")
        composeTestRule.onNodeWithText("Сохранить лимит").performClick()
        composeTestRule.onNodeWithText("Введите корректный лимит токенов").performScrollTo().assertIsDisplayed()

        limitField.performScrollTo().performTextClearance()
        limitField.performTextInput("4000000")

        // Invalid connectivity cost
        val connField = composeTestRule.onNodeWithText("Абонплата за связь / VPN (€)")
        connField.performScrollTo().performTextClearance()
        connField.performTextInput("bad")
        composeTestRule.onNodeWithText("Сохранить лимит").performClick()
        composeTestRule.onNodeWithText("Введите корректную стоимость связи").performScrollTo().assertIsDisplayed()

        connField.performScrollTo().performTextClearance()
        connField.performTextInput("250.5")

        composeTestRule.onNodeWithText("Сохранить лимит").performClick()
        assertEquals(Triple("DeepSeek", 4_000_000L, 250.5), saved)
        assertEquals(1, dismissed)

        composeTestRule.onNodeWithText("Отмена").performClick()
        assertEquals(2, dismissed)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp")
    fun addTokenUsageBottomSheetValidatesAndSubmits() {
        var savedArgs: List<Any>? = null
        var dismissed = false

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                AddTokenUsageBottomSheet(
                    availableProviders = listOf("CustomLocalLLM"),
                    onDismiss = { dismissed = true },
                    onSave = { p, pr, co, tc, cc, note ->
                        savedArgs = listOf(p, pr, co, tc, cc, note)
                    }
                )
            }
        }

        // 1. All zeros error
        composeTestRule.onNodeWithText("Сохранить запись LLM").performClick()
        composeTestRule.onNodeWithText("Укажите расход токенов или стоимость связи").assertIsDisplayed()
        assertFalse(dismissed)

        // 2. Blank provider error
        val providerField = composeTestRule.onNodeWithText("LLM провайдер")
        providerField.performTextClearance()
        composeTestRule.onNodeWithText("Сохранить запись LLM").performClick()
        composeTestRule.onNodeWithText("Пожалуйста, укажите LLM провайдера").assertIsDisplayed()

        // 3. Select chip & invalid token number
        composeTestRule.onNodeWithText("CustomLocalLLM").performClick()
        val promptField = composeTestRule.onNodeWithText("Вход (Prompt)")
        promptField.performTextInput("bad")
        composeTestRule.onNodeWithText("Сохранить запись LLM").performClick()
        composeTestRule.onNodeWithText("Введите корректное количество токенов").assertIsDisplayed()

        // 4. Invalid cost number
        promptField.performTextClearance()
        promptField.performTextInput("120000")
        composeTestRule.onNodeWithText("Выход (Output)").performTextInput("30000")
        val connField = composeTestRule.onNodeWithText("Связь / VPN (€)")
        connField.performTextInput("bad")
        composeTestRule.onNodeWithText("Сохранить запись LLM").performClick()
        composeTestRule.onNodeWithText("Введите корректную сумму расходов").assertIsDisplayed()

        // 5. Valid submission
        composeTestRule.onNodeWithText("Токены (€)").performTextInput("95.5")
        connField.performTextClearance()
        connField.performTextInput("45.0")
        composeTestRule.onNodeWithText("Комментарий (задача или тариф связи)")
            .performTextInput("Оплата прокси и генерация кода")

        composeTestRule.onNodeWithText("Сохранить запись LLM").performClick()
        assertTrue(dismissed)
        assertEquals(
            listOf("CustomLocalLLM", 120_000L, 30_000L, 95.5, 45.0, "Оплата прокси и генерация кода"),
            savedArgs
        )
    }

    @Test
    fun homeScreenLlmTabDisplaysReservesFiltersDialogsAndDeletesUsage() {
        runBlocking {
            testDb.tokenUsageDao().upsertQuota(
                LlmQuotaEntity(provider = "OpenAI", tokenLimit = 2_000_000L, connectivityFixedCostRub = 400.0)
            )
            testDb.tokenUsageDao().insertTokenUsage(
                TokenUsageEntity(
                    id = 10L,
                    provider = "OpenAI",
                    promptTokens = 250_000L,
                    completionTokens = 50_000L,
                    tokenCostRub = 180.0,
                    connectivityCostRub = 60.0,
                    note = "Генерация архитектуры",
                    date = 1_710_000_000_000L
                )
            )
        }

        val viewModel = createViewModel()

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                HomeScreen(viewModel = viewModel)
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        // Switch to "LLM и Связь" tab
        composeTestRule.onNodeWithText("LLM и Связь").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Общий резерв токенов LLM").assertIsDisplayed()

        // Open & save new quota dialog via "Лимит LLM" button
        composeTestRule.onNodeWithText("Лимит LLM").performClick()
        composeTestRule.onNodeWithText("Настройка лимита LLM и связи").assertIsDisplayed()
        composeTestRule.onNodeWithText("Сохранить лимит").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        val listNode = composeTestRule.onNode(hasScrollToIndexAction())

        // Scroll to per-provider edit quota icon and open/save it
        listNode.performScrollToNode(hasContentDescription("Настроить лимит OpenAI"))
        composeTestRule.onNodeWithContentDescription("Настроить лимит OpenAI").performClick()
        composeTestRule.onNodeWithText("Сохранить лимит").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        // Filter by provider chip and back to "Все LLM"
        listNode.performScrollToNode(hasText("Все LLM"))
        composeTestRule.onNodeWithText("Все LLM").performClick()
        composeTestRule.waitForIdle()

        // Scroll to usage item and delete it
        listNode.performScrollToNode(hasText("Генерация архитектуры"))
        composeTestRule.onNodeWithText("Генерация архитектуры").performClick()

        composeTestRule.waitUntil(3_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            runBlocking { testDb.tokenUsageDao().getAllTokenUsage().first().isEmpty() }
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp")
    fun homeScreenLlmTabFabAddsTokenAndConnectivityRecord() {
        val viewModel = createViewModel()

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                HomeScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("LLM и Связь").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription("Учесть расход токенов").performClick()
        composeTestRule.onNodeWithText("Учесть расход токенов и связи").assertIsDisplayed()
        composeTestRule.onNodeWithText("Вход (Prompt)").performTextInput("80000")
        composeTestRule.onNodeWithText("Связь / VPN (€)").performTextInput("12")
        composeTestRule.onNodeWithText("Сохранить запись LLM").performClick()

        composeTestRule.waitUntil(3_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            runBlocking { testDb.tokenUsageDao().getAllTokenUsage().first().isNotEmpty() }
        }
    }
}
