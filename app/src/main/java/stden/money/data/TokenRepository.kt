package stden.money.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class TokenRepository(
    private val tokenUsageDao: TokenUsageDao
) {
    val allQuotas: Flow<List<LlmQuotaEntity>> = tokenUsageDao.getAllQuotas()
    val allTokenUsage: Flow<List<TokenUsageEntity>> = tokenUsageDao.getAllTokenUsage()

    suspend fun upsertQuota(quota: LlmQuotaEntity) {
        tokenUsageDao.upsertQuota(quota)
    }

    suspend fun ensureQuotaExists(provider: String, defaultLimit: Long) {
        val current = allQuotas.first()
        if (current.none { it.provider.equals(provider, ignoreCase = true) }) {
            tokenUsageDao.upsertQuota(
                LlmQuotaEntity(
                    provider = provider,
                    tokenLimit = defaultLimit,
                    connectivityFixedCostRub = 0.0
                )
            )
        }
    }

    suspend fun deleteQuota(quota: LlmQuotaEntity) {
        tokenUsageDao.deleteQuota(quota)
    }

    suspend fun insertUsage(usage: TokenUsageEntity) {
        tokenUsageDao.insertTokenUsage(usage)
    }

    suspend fun deleteUsage(usage: TokenUsageEntity) {
        tokenUsageDao.deleteTokenUsage(usage)
    }
}
