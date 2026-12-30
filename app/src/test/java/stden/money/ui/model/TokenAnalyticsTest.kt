package stden.money.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import stden.money.data.LlmQuotaEntity
import stden.money.data.TokenUsageEntity
import stden.money.data.TransactionEntity

class TokenAnalyticsTest {

    @Test
    fun llmProvidersGetInfoAndFormatTokensCoverAllBranches() {
        assertEquals(5, LlmProviders.presets.size)
        val gemini = LlmProviders.getInfo("  google gemini ")
        assertEquals("Google Gemini", gemini.name)
        assertEquals(5_000_000L, gemini.defaultLimit)

        val custom = LlmProviders.getInfo("Mistral Large")
        assertEquals("Mistral Large", custom.name)
        assertEquals(1_000_000L, custom.defaultLimit)

        val blankFallback = LlmProviders.getInfo("   ")
        assertEquals("Другая LLM", blankFallback.name)

        val copy = gemini.copy()
        assertEquals(gemini, copy)
        assertEquals(gemini.hashCode(), copy.hashCode())
        assertNotEquals(gemini, gemini.copy(defaultLimit = 999L))
        val (n, col, ic, defLim) = gemini
        assertEquals(gemini.name, n)
        assertEquals(gemini.color, col)
        assertEquals(gemini.icon, ic)
        assertEquals(gemini.defaultLimit, defLim)

        assertEquals("0", LlmProviders.formatTokens(0L))
        assertEquals("850", LlmProviders.formatTokens(850L))
        assertEquals("-450", LlmProviders.formatTokens(-450L))
        assertEquals("12.5K", LlmProviders.formatTokens(12_500L))
        assertEquals("-1.5K", LlmProviders.formatTokens(-1_500L))
        assertEquals("2.50M", LlmProviders.formatTokens(2_500_000L))
        assertEquals("-1.00M", LlmProviders.formatTokens(-1_000_000L))
    }

    @Test
    fun isConnectivityTransactionDetectsTelecomAndVpnExpensesOnly() {
        val incomeVpn = TransactionEntity(title = "Возврат VPN", amount = 500.0, category = "Прочее", type = "INCOME")
        val regularFood = TransactionEntity(title = "Продукты в магазине", amount = 1500.0, category = "Продукты", type = "EXPENSE")
        val vpnExpense = TransactionEntity(title = "Оплата VPN сервера", amount = 450.0, category = "Счета и ЖКХ", type = "EXPENSE")
        val internetExpense = TransactionEntity(title = "Домашний интернет Ростелеком", amount = 750.0, category = "Счета и ЖКХ", type = "EXPENSE")
        val telecomCategory = TransactionEntity(title = "Тариф", amount = 600.0, category = "Мобильная связь", type = "EXPENSE")

        assertFalse(TokenAnalyticsCalculator.isConnectivityTransaction(incomeVpn))
        assertFalse(TokenAnalyticsCalculator.isConnectivityTransaction(regularFood))
        assertTrue(TokenAnalyticsCalculator.isConnectivityTransaction(vpnExpense))
        assertTrue(TokenAnalyticsCalculator.isConnectivityTransaction(internetExpense))
        assertTrue(TokenAnalyticsCalculator.isConnectivityTransaction(telecomCategory))
    }

    @Test
    fun calculateComputesReservesOverageStatusesAndConnectivityShares() {
        // Empty case
        val emptySummary = TokenAnalyticsCalculator.calculate(emptyList(), emptyList(), emptyList())
        assertEquals(0L, emptySummary.totalTokenLimit)
        assertEquals(0f, emptySummary.overallReserveRatio, 0.001f)
        assertEquals(0f, emptySummary.connectivityShareRatio, 0.001f)
        assertEquals(0.0, emptySummary.costPerMillionTokensRub, 0.001)
        assertTrue(emptySummary.providers.isEmpty())

        // Zero-limit unused vs used branches
        assertEquals(LlmReserveStatus.LOW, TokenAnalyticsCalculator.resolveReserveStatus(0L, 0L, 0L))
        assertEquals(LlmReserveStatus.CRITICAL, TokenAnalyticsCalculator.resolveReserveStatus(0L, 0L, 100L))

        val quotas = listOf(
            LlmQuotaEntity(provider = "Gemini", tokenLimit = 1_000_000L, connectivityFixedCostRub = 200.0), // healthy (80% left)
            LlmQuotaEntity(provider = "OpenAI", tokenLimit = 1_000_000L, connectivityFixedCostRub = 300.0), // low (20% left)
            LlmQuotaEntity(provider = "Claude", tokenLimit = 500_000L, connectivityFixedCostRub = 250.0)    // critical (overage)
        )

        val logs = listOf(
            TokenUsageEntity(id = 1, provider = "Gemini", promptTokens = 150_000L, completionTokens = 50_000L, tokenCostRub = 100.0, connectivityCostRub = 50.0),
            TokenUsageEntity(id = 2, provider = "OpenAI", promptTokens = 500_000L, completionTokens = 300_000L, tokenCostRub = 600.0, connectivityCostRub = 100.0),
            TokenUsageEntity(id = 3, provider = "Claude", promptTokens = 400_000L, completionTokens = 200_000L, tokenCostRub = 700.0, connectivityCostRub = 80.0),
            // Provider without explicit quota entry
            TokenUsageEntity(id = 4, provider = "UnlistedLLM", promptTokens = 10_000L, completionTokens = 5_000L, tokenCostRub = 20.0, connectivityCostRub = 10.0)
        )

        val transactions = listOf(
            TransactionEntity(id = 1, title = "Мобильный интернет МТС", amount = 650.0, category = "Счета и ЖКХ", type = "EXPENSE"),
            TransactionEntity(id = 2, title = "Супермаркет", amount = 2000.0, category = "Продукты", type = "EXPENSE")
        )

        val summary = TokenAnalyticsCalculator.calculate(quotas, logs, transactions)

        assertEquals(2_500_000L, summary.totalTokenLimit)
        assertEquals(1_615_000L, summary.totalUsedTokens)
        // Gemini remaining 800K + OpenAI remaining 200K + Claude remaining 0 + Unlisted remaining 0 = 1,000,000
        assertEquals(1_000_000L, summary.totalRemainingTokens)
        assertEquals(0.40f, summary.overallReserveRatio, 0.001f)

        assertEquals(1420.0, summary.totalTokenCostRub, 0.001)
        // Fixed conn (200+300+250=750) + session conn (50+100+80+10=240) = 990
        assertEquals(990.0, summary.llmConnectivityCostRub, 0.001)
        assertEquals(650.0, summary.telecomTransactionsCostRub, 0.001)
        assertEquals(1640.0, summary.totalConnectivityCostRub, 0.001)
        assertEquals(3060.0, summary.totalAiAndConnectivityCostRub, 0.001)
        assertTrue(summary.connectivityShareRatio > 0.5f)
        assertTrue(summary.costPerMillionTokensRub > 1000.0)

        // Sorted CRITICAL first (Claude, UnlistedLLM), then LOW (OpenAI), then HEALTHY (Gemini)
        assertEquals("Claude", summary.providers[0].provider)
        assertEquals(LlmReserveStatus.CRITICAL, summary.providers[0].status)
        assertEquals("Критический резерв", summary.providers[0].status.label)
        assertEquals(100_000L, summary.providers[0].overageTokens)

        val openAi = summary.providers.first { it.provider == "OpenAI" }
        assertEquals(LlmReserveStatus.LOW, openAi.status)
        assertEquals("Низкий резерв", openAi.status.label)
        assertEquals(200_000L, openAi.remainingTokens)

        val gemini = summary.providers.first { it.provider == "Gemini" }
        assertEquals(LlmReserveStatus.HEALTHY, gemini.status)
        assertEquals("Резерв в норме", gemini.status.label)
        assertEquals(800_000L, gemini.remainingTokens)

        // Data class methods coverage
        assertEquals(gemini, gemini.copy())
        assertEquals(gemini.hashCode(), gemini.copy().hashCode())
        assertEquals(summary, summary.copy())
        assertEquals(summary.hashCode(), summary.copy().hashCode())
    }
}
