package stden.money.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import stden.money.data.network.HaraDataMapper
import stden.money.data.network.HaraLiveSnapshot
import stden.money.data.network.HaraMcpClient
import stden.money.data.network.HaraSyncState
import stden.money.data.network.RemoteTransaction
import stden.money.data.network.RetrofitClient
import java.util.Locale

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val settingsRepository: SettingsRepository,
    private val retrofitClient: RetrofitClient,
    private val tokenRepository: TokenRepository? = null
) {
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val totalSpent: Flow<Double?> = transactionDao.getTotalSpent()
    val totalIncome: Flow<Double?> = transactionDao.getTotalIncome()

    private val mcpClient = HaraMcpClient(retrofitClient.okHttpClient)

    private val _liveSnapshot = MutableStateFlow<HaraLiveSnapshot?>(null)
    val liveSnapshot: StateFlow<HaraLiveSnapshot?> = _liveSnapshot.asStateFlow()

    private val _syncState = MutableStateFlow(HaraSyncState())
    val syncState: StateFlow<HaraSyncState> = _syncState.asStateFlow()

    companion object {
        private val LEGACY_DEMO_USAGE_NOTES = setOf(
            "Анализ Android-проекта и рефакторинг",
            "Генерация тестов + VPN-шлюз",
            "Код-ревью и документация",
            "Пакетная обработка логов"
        )

        private val LEGACY_SEEDED_DEFAULT_QUOTAS = mapOf(
            "Google Gemini" to 5_000_000L,
            "OpenAI" to 2_000_000L,
            "Anthropic Claude" to 1_500_000L,
            "DeepSeek" to 4_000_000L
        )

        private fun isLegacySeededDefaultQuota(quota: LlmQuotaEntity): Boolean {
            return quota.connectivityFixedCostRub == 0.0 &&
                LEGACY_SEEDED_DEFAULT_QUOTAS[quota.provider] == quota.tokenLimit
        }

        fun isHaraCenterUrl(serverUrl: String): Boolean {
            val lower = serverUrl.trim().lowercase(Locale.ROOT)
            return lower.contains("hara.center") ||
                lower.contains("/budget") ||
                lower.endsWith("/mcp") ||
                lower.endsWith("/mcp/")
        }

        fun normalizeHaraBaseUrl(serverUrl: String): String {
            var cleaned = serverUrl.trim()
            while (cleaned.endsWith("/")) {
                cleaned = cleaned.dropLast(1)
            }
            if (cleaned.endsWith("/budget", ignoreCase = true)) {
                cleaned = cleaned.dropLast("/budget".length)
            } else if (cleaned.endsWith("/mcp", ignoreCase = true)) {
                cleaned = cleaned.dropLast("/mcp".length)
            }
            return "$cleaned/"
        }
    }

    suspend fun syncWithServer(serverUrl: String): Boolean = withContext(Dispatchers.IO) {
        if (serverUrl.isBlank()) return@withContext false
        _syncState.value = _syncState.value.copy(
            isSyncing = true,
            statusMessage = "Загрузка данных с $serverUrl…"
        )

        if (isHaraCenterUrl(serverUrl)) {
            syncFromHaraCenter(serverUrl)
        } else {
            try {
                val apiService = retrofitClient.getService(serverUrl)
                val remoteList = apiService.getTransactions()
                if (remoteList.isNotEmpty()) {
                    transactionDao.clearAll()
                    for (remote in remoteList) {
                        transactionDao.insertTransaction(
                            TransactionEntity(
                                id = remote.id,
                                title = remote.title,
                                amount = remote.amount,
                                category = remote.category,
                                type = remote.type,
                                date = remote.date
                            )
                        )
                    }
                }
                val now = System.currentTimeMillis()
                _syncState.value = HaraSyncState(
                    isSyncing = false,
                    lastSyncSuccess = true,
                    statusMessage = "Синхронизировано (${remoteList.size} зап.)",
                    lastSyncedAtMillis = now
                )
                true
            } catch (httpEx: HttpException) {
                if (httpEx.code() == 404) {
                    syncFromHaraCenter(serverUrl)
                } else {
                    markSyncFailed("Ошибка сервера HTTP ${httpEx.code()}")
                    false
                }
            } catch (e: Exception) {
                markSyncFailed("Не удалось подключиться: ${e.localizedMessage ?: "ошибка сети"}")
                false
            }
        }
    }

    suspend fun syncFromHaraCenter(serverUrl: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeHaraBaseUrl(serverUrl)
            val apiService = retrofitClient.getService(baseUrl)
            val now = System.currentTimeMillis()
            val hasApiKey = runCatching { settingsRepository.apiKey.first().isNotBlank() }.getOrDefault(false)

            val fetched = coroutineScope {
                val metersDeferred = async { runCatching { apiService.getPublicMeters() }.getOrNull() }
                val buyDeferred = async { runCatching { apiService.getPublicWhereToBuy() }.getOrNull() }
                val placesDeferred = async { runCatching { apiService.getPublicPlaces() }.getOrNull() }
                val mcpDeferred = async {
                    if (hasApiKey) {
                        runCatching { mcpClient.fetchFinancePayload(baseUrl, now) }.getOrNull()
                    } else {
                        null
                    }
                }
                HaraFetchBundle(
                    metersResp = metersDeferred.await(),
                    whereToBuyResp = buyDeferred.await(),
                    placesResp = placesDeferred.await(),
                    mcpPayload = mcpDeferred.await()
                )
            }
            val metersResp = fetched.metersResp
            val whereToBuyResp = fetched.whereToBuyResp
            val placesResp = fetched.placesResp
            val mcpPayload = fetched.mcpPayload

            if (metersResp == null && whereToBuyResp == null && placesResp == null && mcpPayload == null) {
                markSyncFailed("Сервер money.hara.center недоступен")
                return@withContext false
            }

            val publicTransactions = HaraDataMapper.mapPublicEndpointsToTransactions(
                metersResponse = metersResp,
                nowMillis = now
            )

            val combinedTransactions = buildList {
                if (mcpPayload != null) {
                    addAll(mcpPayload.transactions)
                }
                addAll(publicTransactions)
            }

            transactionDao.clearAll()
            for (tx in combinedTransactions) {
                transactionDao.insertTransaction(tx)
            }

            if (tokenRepository != null) {
                val existingQuotas = tokenRepository.allQuotas.first()
                for (quota in existingQuotas) {
                    if (isLegacySeededDefaultQuota(quota)) {
                        tokenRepository.deleteQuota(quota)
                    }
                }
                val existingUsages = tokenRepository.allTokenUsage.first()
                for (oldRow in existingUsages) {
                    if (oldRow.note in LEGACY_DEMO_USAGE_NOTES ||
                        oldRow.note.contains("money.hara.center", ignoreCase = true) ||
                        oldRow.id >= 2_300_000L
                    ) {
                        tokenRepository.deleteUsage(oldRow)
                    }
                }
                mcpPayload?.tokenUsages?.forEach { usage ->
                    tokenRepository.insertUsage(usage)
                }
            }

            val allComparisons = buildList {
                if (whereToBuyResp != null) {
                    addAll(whereToBuyResp.deliveryComparisons)
                    addAll(whereToBuyResp.storeComparisons)
                }
            }.sortedWith(
                compareByDescending<stden.money.data.network.HaraChannelComparison> { it.isComplete }
                    .thenBy { it.totalCents ?: Long.MAX_VALUE }
            )

            val locationLabel = metersResp?.locations?.firstOrNull()?.label
                ?: "Таллинн · money.hara.center"
            val sourceLabel = if (mcpPayload != null) {
                "money.hara.center • MCP + Открытые данные"
            } else {
                "money.hara.center • Открытые разделы Таллинна"
            }

            _liveSnapshot.value = HaraLiveSnapshot(
                serverUrl = baseUrl,
                syncedAtMillis = now,
                sourceLabel = sourceLabel,
                isAuthenticatedMcp = mcpPayload != null,
                locationLabel = locationLabel,
                meters = metersResp?.meters.orEmpty(),
                readings = metersResp?.readings.orEmpty(),
                basketComparisons = allComparisons,
                places = placesResp?.places.orEmpty(),
                mcpSummary = mcpPayload?.summary
            )

            _syncState.value = HaraSyncState(
                isSyncing = false,
                lastSyncSuccess = true,
                statusMessage = if (mcpPayload != null) {
                    "money.hara.center: полный доступ (MCP + Таллинн)"
                } else {
                    "money.hara.center: данные Таллинна загружены"
                },
                lastSyncedAtMillis = now
            )
            true
        } catch (e: Exception) {
            markSyncFailed("Ошибка синхронизации: ${e.localizedMessage ?: "неизвестная ошибка"}")
            false
        }
    }

    private fun markSyncFailed(message: String) {
        _syncState.value = _syncState.value.copy(
            isSyncing = false,
            lastSyncSuccess = false,
            statusMessage = message
        )
    }

    suspend fun insert(transaction: TransactionEntity, serverUrl: String) {
        transactionDao.insertTransaction(transaction)
        if (serverUrl.isBlank() || isHaraCenterUrl(serverUrl)) return
        try {
            val apiService = retrofitClient.getService(serverUrl)
            val remote = RemoteTransaction(
                id = transaction.id,
                title = transaction.title,
                amount = transaction.amount,
                category = transaction.category,
                type = transaction.type,
                date = transaction.date
            )
            apiService.addTransaction(remote)
        } catch (_: Exception) {
        }
    }

    suspend fun delete(transaction: TransactionEntity, serverUrl: String) {
        transactionDao.deleteTransaction(transaction)
        if (serverUrl.isBlank() || isHaraCenterUrl(serverUrl)) return
        try {
            val apiService = retrofitClient.getService(serverUrl)
            apiService.deleteTransaction(transaction.id)
        } catch (_: Exception) {
        }
    }

    private data class HaraFetchBundle(
        val metersResp: stden.money.data.network.HaraMetersResponse?,
        val whereToBuyResp: stden.money.data.network.HaraWhereToBuyResponse?,
        val placesResp: stden.money.data.network.HaraPlacesResponse?,
        val mcpPayload: stden.money.data.network.HaraMcpSyncPayload?
    )
}
