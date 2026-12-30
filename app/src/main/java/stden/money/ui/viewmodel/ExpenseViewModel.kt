package stden.money.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import stden.money.data.AppDatabase
import stden.money.data.LlmQuotaEntity
import stden.money.data.SettingsRepository
import stden.money.data.TokenRepository
import stden.money.data.TokenUsageEntity
import stden.money.data.TransactionEntity
import stden.money.data.TransactionRepository
import stden.money.data.network.HaraLiveSnapshot
import stden.money.data.network.HaraSyncState
import stden.money.data.network.RetrofitClient
import stden.money.ui.model.TokenAnalyticsCalculator
import stden.money.ui.model.TokenAnalyticsSummary

data class CategorySummary(
    val category: String,
    val amount: Double,
    val percentage: Float
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = SettingsRepository(application)
    private val retrofitClient = RetrofitClient { apiKey.value }
    private val repository: TransactionRepository
    private val tokenRepository: TokenRepository

    val transactions: StateFlow<List<TransactionEntity>>
    val totalSpent: StateFlow<Double>
    val totalIncome: StateFlow<Double>
    val balance: StateFlow<Double>
    val categoryBreakdown: StateFlow<List<CategorySummary>>

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow("ALL") // "ALL", "INCOME", "EXPENSE"
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    val filteredTransactions: StateFlow<List<TransactionEntity>>

    val llmQuotas: StateFlow<List<LlmQuotaEntity>>
    val tokenUsageLogs: StateFlow<List<TokenUsageEntity>>

    private val _selectedLlmFilter = MutableStateFlow("ALL")
    val selectedLlmFilter: StateFlow<String> = _selectedLlmFilter.asStateFlow()

    val filteredTokenUsageLogs: StateFlow<List<TokenUsageEntity>>
    val tokenAnalytics: StateFlow<TokenAnalyticsSummary>

    private val _serverUrl = MutableStateFlow("")
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    val liveSnapshot: StateFlow<HaraLiveSnapshot?>
    val syncState: StateFlow<HaraSyncState>

    init {
        val database = AppDatabase.getDatabase(application)
        tokenRepository = TokenRepository(database.tokenUsageDao())
        repository = TransactionRepository(
            transactionDao = database.transactionDao(),
            settingsRepository = settingsRepository,
            retrofitClient = retrofitClient,
            tokenRepository = tokenRepository
        )
        liveSnapshot = repository.liveSnapshot
        syncState = repository.syncState

        transactions = repository.allTransactions
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        totalSpent = repository.totalSpent
            .map { it ?: 0.0 }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0.0
            )

        totalIncome = repository.totalIncome
            .map { it ?: 0.0 }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0.0
            )

        balance = combine(totalIncome, totalSpent) { income, spent ->
            income - spent
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0.0
        )

        categoryBreakdown = combine(transactions, totalSpent) { txs, spent ->
            val expenses = txs.filter { it.type == "EXPENSE" }
            val total = if (spent > 0.0) spent else 1.0
            expenses.groupBy { it.category }
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amount }
                    CategorySummary(
                        category = cat,
                        amount = sum,
                        percentage = (sum / total).toFloat().coerceIn(0f, 1f)
                    )
                }
                .sortedByDescending { it.amount }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        filteredTransactions = combine(transactions, searchQuery, selectedFilter) { txs, query, filter ->
            txs.filter { tx ->
                val matchesQuery = query.isBlank() ||
                        tx.title.contains(query, ignoreCase = true) ||
                        tx.category.contains(query, ignoreCase = true) ||
                        tx.amount.toString().contains(query)

                val matchesFilter = when (filter) {
                    "INCOME" -> tx.type == "INCOME"
                    "EXPENSE" -> tx.type == "EXPENSE"
                    else -> true
                }
                matchesQuery && matchesFilter
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        llmQuotas = tokenRepository.allQuotas
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        tokenUsageLogs = tokenRepository.allTokenUsage
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        filteredTokenUsageLogs = combine(tokenUsageLogs, selectedLlmFilter) { logs, providerFilter ->
            if (providerFilter == "ALL") {
                logs
            } else {
                logs.filter { it.provider.equals(providerFilter, ignoreCase = true) }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        tokenAnalytics = combine(llmQuotas, tokenUsageLogs, transactions) { quotas, logs, txs ->
            TokenAnalyticsCalculator.calculate(
                quotas = quotas,
                usageLogs = logs,
                transactions = txs
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TokenAnalyticsSummary()
        )

        viewModelScope.launch {
            settingsRepository.settings.collect { pair ->
                val url = pair.first
                val key = pair.second
                _apiKey.value = key
                _serverUrl.value = url
                if (url.isNotBlank()) {
                    repository.syncWithServer(url)
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun setLlmFilter(provider: String) {
        _selectedLlmFilter.value = provider
    }

    fun saveSettings(url: String, key: String) {
        viewModelScope.launch {
            val previousUrl = _serverUrl.value
            val previousKey = _apiKey.value
            _apiKey.value = key
            _serverUrl.value = url
            settingsRepository.saveSettings(url, key)
            // If settings did not change in DataStore, combine() won't re-emit; trigger explicit sync
            if (url == previousUrl && key == previousKey && url.isNotBlank()) {
                repository.syncWithServer(url)
            }
        }
    }

    fun syncData() {
        viewModelScope.launch {
            if (_serverUrl.value.isNotBlank()) {
                repository.syncWithServer(_serverUrl.value)
            }
        }
    }

    fun addTransaction(title: String, amount: Double, category: String, type: String) {
        viewModelScope.launch {
            val transaction = TransactionEntity(
                title = title,
                amount = amount,
                category = category,
                type = type,
                date = System.currentTimeMillis()
            )
            repository.insert(transaction, _serverUrl.value)
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.delete(transaction, _serverUrl.value)
        }
    }

    fun upsertLlmQuota(provider: String, tokenLimit: Long, connectivityFixedCostRub: Double) {
        viewModelScope.launch {
            tokenRepository.upsertQuota(
                LlmQuotaEntity(
                    provider = provider.trim(),
                    tokenLimit = tokenLimit.coerceAtLeast(0L),
                    connectivityFixedCostRub = connectivityFixedCostRub.coerceAtLeast(0.0)
                )
            )
        }
    }

    fun deleteLlmQuota(quota: LlmQuotaEntity) {
        viewModelScope.launch {
            tokenRepository.deleteQuota(quota)
        }
    }

    fun addTokenUsage(
        provider: String,
        promptTokens: Long,
        completionTokens: Long,
        tokenCostRub: Double,
        connectivityCostRub: Double,
        note: String
    ) {
        viewModelScope.launch {
            val trimmedProvider = provider.trim()
            tokenRepository.insertUsage(
                TokenUsageEntity(
                    provider = trimmedProvider,
                    promptTokens = promptTokens.coerceAtLeast(0L),
                    completionTokens = completionTokens.coerceAtLeast(0L),
                    tokenCostRub = tokenCostRub.coerceAtLeast(0.0),
                    connectivityCostRub = connectivityCostRub.coerceAtLeast(0.0),
                    note = note.trim(),
                    date = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteTokenUsage(usage: TokenUsageEntity) {
        viewModelScope.launch {
            tokenRepository.deleteUsage(usage)
        }
    }
}
