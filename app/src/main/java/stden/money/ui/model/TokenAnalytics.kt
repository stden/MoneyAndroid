package stden.money.ui.model

import stden.money.data.LlmQuotaEntity
import stden.money.data.TokenUsageEntity
import stden.money.data.TransactionEntity
import stden.money.data.totalTokens

enum class LlmReserveStatus(val label: String) {
    HEALTHY("Резерв в норме"),
    LOW("Низкий резерв"),
    CRITICAL("Критический резерв")
}

data class LlmProviderAnalytics(
    val provider: String,
    val tokenLimit: Long,
    val promptTokensUsed: Long,
    val completionTokensUsed: Long,
    val usedTokens: Long,
    val remainingTokens: Long,
    val overageTokens: Long,
    val reserveRatio: Float,
    val tokenCostRub: Double,
    val fixedConnectivityCostRub: Double,
    val sessionConnectivityCostRub: Double,
    val totalConnectivityCostRub: Double,
    val totalCostRub: Double,
    val requestCount: Int,
    val status: LlmReserveStatus
)

data class TokenAnalyticsSummary(
    val totalTokenLimit: Long = 0L,
    val totalUsedTokens: Long = 0L,
    val totalRemainingTokens: Long = 0L,
    val overallReserveRatio: Float = 0f,
    val totalTokenCostRub: Double = 0.0,
    val llmConnectivityCostRub: Double = 0.0,
    val telecomTransactionsCostRub: Double = 0.0,
    val totalConnectivityCostRub: Double = 0.0,
    val totalAiAndConnectivityCostRub: Double = 0.0,
    val connectivityShareRatio: Float = 0f,
    val costPerMillionTokensRub: Double = 0.0,
    val providers: List<LlmProviderAnalytics> = emptyList()
)

object TokenAnalyticsCalculator {
    private val connectivityKeywords = listOf(
        "связь",
        "интернет",
        "vpn",
        "прокси",
        "proxy",
        "трафик",
        "сим",
        "тариф",
        "роуминг",
        "мтс",
        "билайн",
        "мегафон",
        "tele2",
        "ростелеком",
        "vps",
        "telia",
        "elisa",
        "hetzner",
        "cloudflare",
        "warp"
    )

    fun isConnectivityTransaction(transaction: TransactionEntity): Boolean {
        if (transaction.type != "EXPENSE") return false
        if (transaction.category.contains("связь", ignoreCase = true)) return true
        val lowerTitle = transaction.title.lowercase()
        return connectivityKeywords.any { keyword -> lowerTitle.contains(keyword) }
    }

    fun resolveReserveStatus(tokenLimit: Long, remainingTokens: Long, usedTokens: Long): LlmReserveStatus {
        if (tokenLimit <= 0L) {
            return if (usedTokens > 0L) LlmReserveStatus.CRITICAL else LlmReserveStatus.LOW
        }
        val ratio = remainingTokens.toDouble() / tokenLimit.toDouble()
        return when {
            remainingTokens <= 0L || ratio < 0.10 -> LlmReserveStatus.CRITICAL
            ratio < 0.30 -> LlmReserveStatus.LOW
            else -> LlmReserveStatus.HEALTHY
        }
    }

    fun calculate(
        quotas: List<LlmQuotaEntity>,
        usageLogs: List<TokenUsageEntity>,
        transactions: List<TransactionEntity>
    ): TokenAnalyticsSummary {
        val quotaByProvider = quotas.associateBy { it.provider }
        val usageByProvider = usageLogs.groupBy { it.provider }
        val allProviderNames = (quotaByProvider.keys + usageByProvider.keys).distinct()

        val providerAnalytics = allProviderNames.map { provider ->
            val quota = quotaByProvider[provider]
            val logs = usageByProvider[provider].orEmpty()

            val limit = quota?.tokenLimit ?: 0L
            val fixedConn = quota?.connectivityFixedCostRub ?: 0.0
            val promptUsed = logs.sumOf { it.promptTokens }
            val completionUsed = logs.sumOf { it.completionTokens }
            val totalUsed = logs.sumOf { it.totalTokens }
            val remaining = (limit - totalUsed).coerceAtLeast(0L)
            val overage = (totalUsed - limit).coerceAtLeast(0L)
            val reserveRatio = if (limit > 0L) {
                (remaining.toDouble() / limit.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }

            val tokenCost = logs.sumOf { it.tokenCostRub }
            val sessionConn = logs.sumOf { it.connectivityCostRub }
            val totalConn = fixedConn + sessionConn
            val totalCost = tokenCost + totalConn
            val status = resolveReserveStatus(limit, remaining, totalUsed)

            LlmProviderAnalytics(
                provider = provider,
                tokenLimit = limit,
                promptTokensUsed = promptUsed,
                completionTokensUsed = completionUsed,
                usedTokens = totalUsed,
                remainingTokens = remaining,
                overageTokens = overage,
                reserveRatio = reserveRatio,
                tokenCostRub = tokenCost,
                fixedConnectivityCostRub = fixedConn,
                sessionConnectivityCostRub = sessionConn,
                totalConnectivityCostRub = totalConn,
                totalCostRub = totalCost,
                requestCount = logs.size,
                status = status
            )
        }.sortedWith(
            compareBy<LlmProviderAnalytics> {
                when (it.status) {
                    LlmReserveStatus.CRITICAL -> 0
                    LlmReserveStatus.LOW -> 1
                    LlmReserveStatus.HEALTHY -> 2
                }
            }.thenByDescending { it.usedTokens }
                .thenBy { it.provider }
        )

        val totalLimit = providerAnalytics.sumOf { it.tokenLimit }
        val totalUsed = providerAnalytics.sumOf { it.usedTokens }
        val totalRemaining = providerAnalytics.sumOf { it.remainingTokens }
        val overallReserveRatio = if (totalLimit > 0L) {
            (totalRemaining.toDouble() / totalLimit.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val totalTokenCost = providerAnalytics.sumOf { it.tokenCostRub }
        val llmConnectivityCost = providerAnalytics.sumOf { it.totalConnectivityCostRub }
        val telecomTransactionsCost = transactions
            .filter { isConnectivityTransaction(it) }
            .sumOf { it.amount }
        val totalConnectivityCost = llmConnectivityCost + telecomTransactionsCost
        val totalAiAndConnectivityCost = totalTokenCost + totalConnectivityCost

        val connectivityShareRatio = if (totalAiAndConnectivityCost > 0.0) {
            (totalConnectivityCost / totalAiAndConnectivityCost).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val costPerMillionTokens = if (totalUsed > 0L) {
            (totalAiAndConnectivityCost / totalUsed.toDouble()) * 1_000_000.0
        } else {
            0.0
        }

        return TokenAnalyticsSummary(
            totalTokenLimit = totalLimit,
            totalUsedTokens = totalUsed,
            totalRemainingTokens = totalRemaining,
            overallReserveRatio = overallReserveRatio,
            totalTokenCostRub = totalTokenCost,
            llmConnectivityCostRub = llmConnectivityCost,
            telecomTransactionsCostRub = telecomTransactionsCost,
            totalConnectivityCostRub = totalConnectivityCost,
            totalAiAndConnectivityCostRub = totalAiAndConnectivityCost,
            connectivityShareRatio = connectivityShareRatio,
            costPerMillionTokensRub = costPerMillionTokens,
            providers = providerAnalytics
        )
    }
}
