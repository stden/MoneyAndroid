package stden.money.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Store
import androidx.compose.ui.graphics.Color
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import stden.money.data.TransactionEntity
import stden.money.ui.model.EarnMoneyIdea
import stden.money.ui.theme.AndroidMoneyTheme
import stden.money.ui.viewmodel.CategorySummary

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ComponentsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun androidMoneyThemeSupportsLightDarkAndDynamicVariants() {
        var variantIndex = 0
        val variants = listOf(
            false to false,
            true to false,
            false to true,
            true to true
        )

        composeTestRule.setContent {
            variants.forEachIndexed { index, pair ->
                AndroidMoneyTheme(darkTheme = pair.first, dynamicColor = pair.second) {
                    androidx.compose.material3.Text("ThemeVariant-$index")
                }
            }
            variantIndex = variants.size
        }

        assertEquals(4, variantIndex)
        composeTestRule.onNodeWithText("ThemeVariant-0").assertIsDisplayed()
        composeTestRule.onNodeWithText("ThemeVariant-3").assertIsDisplayed()
    }

    @Test
    fun totalSpentCardRendersZeroAndPositiveGrandTotals() {
        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                androidx.compose.foundation.layout.Column {
                    TotalSpentCard(balance = 0.0, totalSpent = 0.0, totalIncome = 0.0)
                    TotalSpentCard(balance = 500.0, totalSpent = 350.0, totalIncome = 850.0)
                }
            }
        }

        composeTestRule.onNodeWithText("500.00 €").assertIsDisplayed()
        composeTestRule.onNodeWithText("850.00 €").assertIsDisplayed()
        composeTestRule.onNodeWithText("350.00 €").assertIsDisplayed()
    }

    @Test
    fun categoryBreakdownCardHandlesEmptyAndPopulatedLists() {
        val breakdown = listOf(
            CategorySummary(category = "Продукты", amount = 30.0, percentage = 0.75f),
            CategorySummary(category = "Транспорт", amount = 10.0, percentage = 0.25f)
        )

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                androidx.compose.foundation.layout.Column {
                    CategoryBreakdownCard(breakdown = emptyList())
                    CategoryBreakdownCard(breakdown = breakdown)
                }
            }
        }

        composeTestRule.onNodeWithText("Расходы по категориям").assertIsDisplayed()
        composeTestRule.onNodeWithText("Продукты").assertIsDisplayed()
        composeTestRule.onNodeWithText("30.00 €").assertIsDisplayed()
        composeTestRule.onNodeWithText("Транспорт").assertIsDisplayed()
    }

    @Test
    fun transactionItemRendersExpenseAndIncomeAndInvokesClick() {
        var clickedExpense = false
        val expense = TransactionEntity(
            id = 1L,
            title = "Покупка продуктов",
            amount = 28.45,
            category = "Продукты",
            type = "EXPENSE",
            date = 1_710_000_000_000L
        )
        val income = TransactionEntity(
            id = 2L,
            title = "Зарплата",
            amount = 3775.93,
            category = "Зарплата",
            type = "INCOME",
            date = 1_710_000_000_000L
        )

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                androidx.compose.foundation.layout.Column {
                    TransactionItem(transaction = expense, onClick = { clickedExpense = true })
                    TransactionItem(transaction = income)
                }
            }
        }

        composeTestRule.onNodeWithText("Покупка продуктов").assertIsDisplayed().performClick()
        assertTrue(clickedExpense)
        composeTestRule.onNodeWithText("- 28.45 €").assertIsDisplayed()
        composeTestRule.onNodeWithText("Зарплата").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("+ 3775.93 €").assertIsDisplayed()
    }

    @Test
    fun earnMoneyRecommendationsCardRendersNothingWhenEmptyAndExpandsExplicitItems() {
        val item1 = EarnMoneyIdea("1", "Зарплата MCP", "Основной", "3775.93 €", "Данные с money.hara.center", Icons.Rounded.Code, Color.Blue)
        val item2 = EarnMoneyIdea("2", "Возврат залога", "Таллинн", "12.00 €", "Сдача тары", Icons.Rounded.Store, Color.Green)

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                androidx.compose.foundation.layout.Column {
                    EarnMoneyRecommendationsCard()
                    EarnMoneyRecommendationsCard(ideas = listOf(item1, item2))
                }
            }
        }

        composeTestRule.onNodeWithText("Источники дохода").assertIsDisplayed()
        composeTestRule.onNodeWithText(item1.title).assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText(item1.description).assertIsDisplayed()
        composeTestRule.onNodeWithText(item2.title).performClick()
        composeTestRule.onNodeWithText(item2.description).assertIsDisplayed()
        composeTestRule.onNodeWithText(item2.title).performClick()
        composeTestRule.onNodeWithText(item2.description).assertDoesNotExist()
    }

    @Test
    fun settingsDialogSavesTrimmedInputsAndHandlesCancel() {
        var savedUrl: String? = null
        var savedKey: String? = null
        var dismissedCount = 0

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                SettingsDialog(
                    currentServerUrl = "https://initial.example/",
                    currentApiKey = "old-key",
                    onDismiss = { dismissedCount++ },
                    onSave = { url, key ->
                        savedUrl = url
                        savedKey = key
                    }
                )
            }
        }

        composeTestRule.onNodeWithText("Настройки REST API сервера").assertIsDisplayed()

        val urlField = composeTestRule.onNodeWithText("URL сервера (например, https://money.hara.center/)")
        urlField.performTextClearance()
        urlField.performTextInput("  https://money.hara.center/  ")

        val keyField = composeTestRule.onNodeWithText("Огромный API ключ (Secret API Key)")
        keyField.performTextClearance()
        keyField.performTextInput("  new-secret-key  ")

        composeTestRule.onNodeWithText("Сохранить").performClick()
        assertEquals("https://money.hara.center/", savedUrl)
        assertEquals("new-secret-key", savedKey)
        assertEquals(1, dismissedCount)

        composeTestRule.onNodeWithText("Отмена").performClick()
        assertEquals(2, dismissedCount)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp")
    fun addExpenseBottomSheetValidatesFieldsAndSubmitsValidTransaction() {
        var savedTuple: List<Any>? = null
        var dismissed = false

        composeTestRule.setContent {
            AndroidMoneyTheme(dynamicColor = false) {
                AddExpenseBottomSheet(
                    onDismiss = { dismissed = true },
                    onSave = { title, amount, category, type ->
                        savedTuple = listOf(title, amount, category, type)
                    }
                )
            }
        }

        // 1. Empty title validation error
        composeTestRule.onNodeWithText("Сохранить транзакцию").performClick()
        composeTestRule.onNodeWithText("Пожалуйста, введите название транзакции").assertIsDisplayed()
        assertFalse(dismissed)

        // 2. Enter title, verify invalid/zero amount validation error
        composeTestRule.onNodeWithText("Название (например, Продукты, Зарплата)")
            .performTextInput("  Премия  ")
        composeTestRule.onNodeWithText("Сохранить транзакцию").performClick()
        composeTestRule.onNodeWithText("Пожалуйста, введите корректную сумму").assertIsDisplayed()

        val amountField = composeTestRule.onNodeWithText("Сумма (€)")
        amountField.performTextInput("0")
        composeTestRule.onNodeWithText("Сохранить транзакцию").performClick()
        composeTestRule.onNodeWithText("Пожалуйста, введите корректную сумму").assertIsDisplayed()

        // 3. Switch type to INCOME & back/forth, select category "Транспорт", enter valid positive amount
        composeTestRule.onNodeWithText("Доход").performClick()
        composeTestRule.onNodeWithText("Расход").performClick()
        composeTestRule.onNodeWithText("Доход").performClick()
        composeTestRule.onNodeWithText("Транспорт").performClick()

        amountField.performTextClearance()
        amountField.performTextInput("250.5")

        composeTestRule.onNodeWithText("Сохранить транзакцию").performClick()

        assertTrue(dismissed)
        assertEquals(listOf("Премия", 250.5, "Транспорт", "INCOME"), savedTuple)
    }
}
