package stden.money.ui.screen

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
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
import stden.money.MainActivity
import stden.money.data.AppDatabase
import stden.money.data.AppDatabaseAndDaoTest
import stden.money.data.SettingsRepository
import stden.money.data.SettingsRepositoryTest
import stden.money.data.TransactionEntity
import stden.money.data.dataStore
import stden.money.ui.theme.AndroidMoneyTheme
import stden.money.ui.viewmodel.ExpenseViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenAndMainActivityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private lateinit var testDb: AppDatabase
    private lateinit var server: MockWebServer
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

            server = MockWebServer()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return when (request.method) {
                        "GET" -> MockResponse().setResponseCode(200).setBody("[]")
                        "POST" -> MockResponse().setResponseCode(201).setBody(
                            """{"id":1,"title":"ok","amount":100.0,"category":"Продукты","type":"EXPENSE","date":1000}"""
                        )
                        "DELETE" -> MockResponse().setResponseCode(204)
                        else -> MockResponse().setResponseCode(200).setBody("[]")
                    }
                }
            }
            server.start()

            application.dataStore.edit { prefs ->
                prefs[SettingsRepository.SERVER_URL_KEY] = server.url("/").toString()
                prefs[SettingsRepository.API_KEY] = "test-key"
            }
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

    @Test
    fun homeScreenSupportsSearchFilterDeleteSettingsAndSync() {
        runBlocking {
            testDb.transactionDao().insertTransaction(
                TransactionEntity(
                    id = 1L,
                    title = "Ужин в кафе",
                    amount = 1800.0,
                    category = "Продукты",
                    type = "EXPENSE",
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

        // Top bar & actions
        composeTestRule.onNodeWithText("Учет расходов").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Синхронизировать с сервером").performClick()

        // Open and save SettingsDialog
        composeTestRule.onNodeWithContentDescription("Настройки сервера").performClick()
        composeTestRule.onNodeWithText("Настройки REST API сервера").assertIsDisplayed()
        composeTestRule.onNodeWithText("Сохранить").performClick()
        composeTestRule.waitForIdle()

        // Open and cancel SettingsDialog to cover onDismiss lambda too
        composeTestRule.onNodeWithContentDescription("Настройки сервера").performClick()
        composeTestRule.onNodeWithText("Отмена").performClick()
        composeTestRule.waitForIdle()

        val listNode = composeTestRule.onNode(hasScrollToIndexAction())

        // Scroll LazyColumn to Search & Filter section
        listNode.performScrollToNode(hasText("Заработок"))
        composeTestRule.onNodeWithText("Заработок").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Расходы").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Все").performClick()
        composeTestRule.waitForIdle()

        // Search with unmatched query -> shows "Ничего не найдено..." and Clear button
        listNode.performScrollToNode(hasText("Поиск проектов и транзакций..."))
        composeTestRule.onNodeWithText("Поиск проектов и транзакций...")
            .performTextInput("НесуществующийЗапрос")
        composeTestRule.waitForIdle()

        listNode.performScrollToNode(hasText("Ничего не найдено", substring = true))
        composeTestRule.onNodeWithText("Ничего не найдено", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Очистить").performClick()
        composeTestRule.waitForIdle()

        // Scroll to transaction item and click to delete it -> returns to empty state
        listNode.performScrollToNode(hasText("Ужин в кафе"))
        composeTestRule.onNodeWithText("Ужин в кафе").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(3_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            runBlocking { testDb.transactionDao().getAllTransactions().first().isEmpty() }
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp")
    fun homeScreenFabOpensAddExpenseBottomSheetAndAddsTransaction() {
        val viewModel = createViewModel()

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                HomeScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription("Добавить транзакцию").performClick()
        composeTestRule.onNodeWithText("Добавить транзакцию").assertIsDisplayed()
        composeTestRule.onNodeWithText("Название (например, Продукты, Зарплата)")
            .performTextInput("Кофе с собой")
        composeTestRule.onNodeWithText("Сумма (€)").performTextInput("3.50")
        composeTestRule.onNodeWithText("Сохранить транзакцию").performClick()

        composeTestRule.waitUntil(3_000L) {
            shadowOf(Looper.getMainLooper()).idle()
            runBlocking {
                testDb.transactionDao().getAllTransactions().first().any { it.title == "Кофе с собой" }
            }
        }
        assertTrue(
            runBlocking {
                testDb.transactionDao().getAllTransactions().first().any { it.title == "Кофе с собой" }
            }
        )
    }

    @Test
    fun mainActivityLaunchesAndDisplaysHomeScreen() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Учет расходов").assertIsDisplayed()
        }
    }
}
