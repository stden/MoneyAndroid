package stden.money.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import stden.money.ui.model.LlmProviders
import stden.money.ui.model.TokenAnalyticsSummary
import stden.money.ui.theme.ExpenseRed
import stden.money.ui.theme.IncomeGreen
import stden.money.util.CurrencyFormatter
import java.util.Locale

@Composable
fun LlmTokenOverviewCard(
    summary: TokenAnalyticsSummary,
    onAddOrEditQuota: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reservePercent = (summary.overallReserveRatio * 100f).toInt()
    val connectivitySharePercent = (summary.connectivityShareRatio * 100f).toInt()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Общий резерв токенов LLM",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${LlmProviders.formatTokens(summary.totalRemainingTokens)} / ${LlmProviders.formatTokens(summary.totalTokenLimit)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                FilledTonalButton(onClick = onAddOrEditQuota) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null
                    )
                    Text(
                        text = "Лимит LLM",
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Reserve vs Used progress bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f))
            ) {
                if (summary.totalTokenLimit > 0L) {
                    val reserveWeight = summary.overallReserveRatio.coerceIn(0f, 1f)
                    val usedWeight = (1f - reserveWeight).coerceIn(0f, 1f)
                    if (reserveWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(reserveWeight.coerceAtLeast(0.01f))
                                .background(IncomeGreen)
                        )
                    }
                    if (usedWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(usedWeight.coerceAtLeast(0.01f))
                                .background(ExpenseRed)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Остаток резерва: $reservePercent%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Расход: ${LlmProviders.formatTokens(summary.totalUsedTokens)} ток.",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(14.dp))

            // Connectivity & Token Costs Summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Router,
                    contentDescription = "Связь",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Расходы на связь и API",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Расходы на связь",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                    Text(
                        text = CurrencyFormatter.formatDirectEuro(summary.totalConnectivityCostRub),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Доля связи: $connectivitySharePercent%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Токены LLM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                    Text(
                        text = CurrencyFormatter.formatDirectEuro(summary.totalTokenCostRub),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f € / 1M ток.", summary.costPerMillionTokensRub),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                }
            }

            if (summary.telecomTransactionsCostRub > 0.0 || summary.llmConnectivityCostRub > 0.0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "VPN/Шлюзы LLM: ${CurrencyFormatter.formatDirectEuro(summary.llmConnectivityCostRub)} • Тарифы связи из бюджета: ${CurrencyFormatter.formatDirectEuro(summary.telecomTransactionsCostRub)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}
