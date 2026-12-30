package stden.money.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import stden.money.ui.components.AddExpenseBottomSheet
import stden.money.ui.components.AddTokenUsageBottomSheet
import stden.money.ui.components.CategoryBreakdownCard
import stden.money.ui.components.HaraMcpSummaryCard
import stden.money.ui.components.HaraMetersCard
import stden.money.ui.components.HaraPlacesCard
import stden.money.ui.components.HaraSyncStatusBanner
import stden.money.ui.components.HaraWhereToBuyCard
import stden.money.ui.components.LlmProviderReservesCard
import stden.money.ui.components.LlmQuotaDialog
import stden.money.ui.components.LlmTokenOverviewCard
import stden.money.ui.components.SettingsDialog
import stden.money.ui.components.TokenUsageItem
import stden.money.ui.components.TotalSpentCard
import stden.money.ui.components.TransactionItem
import stden.money.ui.model.LlmProviderAnalytics
import stden.money.ui.model.LlmProviders
import stden.money.ui.viewmodel.ExpenseViewModel

private const val TAB_FINANCE = 0
private const val TAB_TALLINN = 1
private const val TAB_LLM = 2

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier
) {
    val transactions by viewModel.filteredTransactions.collectAsState()
    val totalSpent by viewModel.totalSpent.collectAsState()
    val totalIncome by viewModel.totalIncome.collectAsState()
    val balance by viewModel.balance.collectAsState()
    val categoryBreakdown by viewModel.categoryBreakdown.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()
    val apiKey by viewModel.apiKey.collectAsState()
    val liveSnapshot by viewModel.liveSnapshot.collectAsState()
    val syncState by viewModel.syncState.collectAsState()

    val tokenAnalytics by viewModel.tokenAnalytics.collectAsState()
    val tokenLogs by viewModel.filteredTokenUsageLogs.collectAsState()
    val selectedLlmFilter by viewModel.selectedLlmFilter.collectAsState()

    var selectedTab by remember { mutableIntStateOf(TAB_FINANCE) }
    var showAddBottomSheet by remember { mutableStateOf(false) }
    var showAddTokenSheet by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var editingQuotaTarget by remember { mutableStateOf<LlmProviderAnalytics?>(null) }
    var showNewQuotaDialog by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Column {
                LargeTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = when (selectedTab) {
                                    TAB_FINANCE -> Icons.Rounded.AccountBalanceWallet
                                    TAB_TALLINN -> Icons.Rounded.Public
                                    else -> Icons.Rounded.Memory
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Учет расходов",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.syncData() }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Синхронизировать с сервером",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Настройки сервера",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )

                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == TAB_FINANCE,
                        onClick = { selectedTab = TAB_FINANCE },
                        text = { Text("Финансы") }
                    )
                    Tab(
                        selected = selectedTab == TAB_TALLINN,
                        onClick = { selectedTab = TAB_TALLINN },
                        text = { Text("Таллинн") }
                    )
                    Tab(
                        selected = selectedTab == TAB_LLM,
                        onClick = { selectedTab = TAB_LLM },
                        text = { Text("LLM и Связь") }
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        TAB_FINANCE -> showAddBottomSheet = true
                        TAB_TALLINN -> viewModel.syncData()
                        else -> showAddTokenSheet = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Icon(
                    imageVector = if (selectedTab == TAB_TALLINN) {
                        Icons.Rounded.Refresh
                    } else {
                        Icons.Rounded.Add
                    },
                    contentDescription = when (selectedTab) {
                        TAB_FINANCE -> "Добавить транзакцию"
                        TAB_TALLINN -> "Обновить данные money.hara.center"
                        else -> "Учесть расход токенов"
                    }
                )
            }
        },
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        when (selectedTab) {
            TAB_FINANCE -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        HaraSyncStatusBanner(
                            syncState = syncState,
                            snapshot = liveSnapshot,
                            onRefresh = { viewModel.syncData() },
                            onOpenDetails = { selectedTab = TAB_TALLINN }
                        )
                    }

                    item {
                        TotalSpentCard(
                            balance = balance,
                            totalSpent = totalSpent,
                            totalIncome = totalIncome
                        )
                    }

                    if (categoryBreakdown.isNotEmpty()) {
                        item {
                            CategoryBreakdownCard(breakdown = categoryBreakdown)
                        }
                    }

                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = { Text("Поиск проектов и транзакций...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Поиск"
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription = "Очистить"
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = selectedFilter == "ALL",
                                    onClick = { viewModel.setFilter("ALL") },
                                    label = { Text("Все") }
                                )
                                FilterChip(
                                    selected = selectedFilter == "INCOME",
                                    onClick = { viewModel.setFilter("INCOME") },
                                    label = { Text("Заработок") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                                FilterChip(
                                    selected = selectedFilter == "EXPENSE",
                                    onClick = { viewModel.setFilter("EXPENSE") },
                                    label = { Text("Расходы") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer
                                    )
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Результаты",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${transactions.size} транзакций",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (transactions.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (searchQuery.isNotEmpty()) {
                                        "Ничего не найдено по запросу \"$searchQuery\""
                                    } else {
                                        "Пока нет транзакций.\nНажмите '+', чтобы добавить!"
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(
                            items = transactions,
                            key = { id -> id.id }
                        ) { transaction ->
                            TransactionItem(
                                transaction = transaction,
                                onClick = {
                                    viewModel.deleteTransaction(transaction)
                                }
                            )
                        }
                    }
                }
            }

            TAB_TALLINN -> {
                val snapshot = liveSnapshot
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        HaraSyncStatusBanner(
                            syncState = syncState,
                            snapshot = snapshot,
                            onRefresh = { viewModel.syncData() }
                        )
                    }

                    item {
                        HaraMcpSummaryCard(
                            snapshot = snapshot,
                            onOpenSettings = { showSettingsDialog = true }
                        )
                    }

                    if (snapshot != null && snapshot.readings.isNotEmpty()) {
                        item {
                            HaraMetersCard(snapshot = snapshot)
                        }
                    }

                    if (snapshot != null && snapshot.basketComparisons.isNotEmpty()) {
                        item {
                            HaraWhereToBuyCard(snapshot = snapshot)
                        }
                    }

                    if (snapshot != null && snapshot.places.isNotEmpty()) {
                        item {
                            HaraPlacesCard(snapshot = snapshot)
                        }
                    }

                    if (snapshot == null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Нажмите кнопку обновления, чтобы загрузить актуальные данные с money.hara.center.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        LlmTokenOverviewCard(
                            summary = tokenAnalytics,
                            onAddOrEditQuota = { showNewQuotaDialog = true }
                        )
                    }

                    if (tokenAnalytics.providers.isNotEmpty()) {
                        item {
                            LlmProviderReservesCard(
                                providers = tokenAnalytics.providers,
                                onEditProviderQuota = { providerAnalytics ->
                                    editingQuotaTarget = providerAnalytics
                                }
                            )
                        }
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = selectedLlmFilter == "ALL",
                                onClick = { viewModel.setLlmFilter("ALL") },
                                label = { Text("Все LLM") }
                            )
                            tokenAnalytics.providers.forEach { providerItem ->
                                FilterChip(
                                    selected = selectedLlmFilter.equals(providerItem.provider, ignoreCase = true),
                                    onClick = { viewModel.setLlmFilter(providerItem.provider) },
                                    label = { Text(providerItem.provider) }
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Журнал токенов и связи",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${tokenLogs.size} записей",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (tokenLogs.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Пока нет записей расхода токенов.\nНажмите '+', чтобы добавить!",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(
                            items = tokenLogs,
                            key = { item -> item.id }
                        ) { usage ->
                            TokenUsageItem(
                                usage = usage,
                                onClick = { viewModel.deleteTokenUsage(usage) }
                            )
                        }
                    }
                }
            }
        }

        if (showAddBottomSheet) {
            AddExpenseBottomSheet(
                onDismiss = { showAddBottomSheet = false },
                onSave = { title, amount, category, type ->
                    viewModel.addTransaction(title, amount, category, type)
                }
            )
        }

        if (showAddTokenSheet) {
            AddTokenUsageBottomSheet(
                availableProviders = tokenAnalytics.providers.map { it.provider },
                onDismiss = { showAddTokenSheet = false },
                onSave = { provider, promptTokens, completionTokens, tokenCost, connCost, note ->
                    viewModel.addTokenUsage(
                        provider = provider,
                        promptTokens = promptTokens,
                        completionTokens = completionTokens,
                        tokenCostRub = tokenCost,
                        connectivityCostRub = connCost,
                        note = note
                    )
                }
            )
        }

        if (showNewQuotaDialog) {
            LlmQuotaDialog(
                initialProvider = LlmProviders.presets.first().name,
                initialTokenLimit = 0L,
                initialConnectivityFixedCostRub = 0.0,
                onDismiss = { showNewQuotaDialog = false },
                onSave = { provider, limit, fixedConn ->
                    viewModel.upsertLlmQuota(provider, limit, fixedConn)
                }
            )
        }

        editingQuotaTarget?.let { target ->
            LlmQuotaDialog(
                initialProvider = target.provider,
                initialTokenLimit = target.tokenLimit,
                initialConnectivityFixedCostRub = target.fixedConnectivityCostRub,
                onDismiss = { editingQuotaTarget = null },
                onSave = { provider, limit, fixedConn ->
                    viewModel.upsertLlmQuota(provider, limit, fixedConn)
                }
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                currentServerUrl = serverUrl,
                currentApiKey = apiKey,
                onDismiss = { showSettingsDialog = false },
                onSave = { url, key ->
                    viewModel.saveSettings(url, key)
                }
            )
        }
    }
}
