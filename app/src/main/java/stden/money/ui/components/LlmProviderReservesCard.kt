package stden.money.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import stden.money.ui.model.LlmProviderAnalytics
import stden.money.ui.model.LlmProviders
import stden.money.ui.model.LlmReserveStatus
import stden.money.ui.theme.ExpenseRed
import stden.money.ui.theme.IncomeGreen
import stden.money.util.CurrencyFormatter

private val WarningAmber = Color(0xFFF57C00)

@Composable
fun LlmProviderReservesCard(
    providers: List<LlmProviderAnalytics>,
    onEditProviderQuota: (LlmProviderAnalytics) -> Unit,
    modifier: Modifier = Modifier
) {
    if (providers.isEmpty()) return

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = "Резерв токенов и связь по LLM",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            providers.forEachIndexed { index, item ->
                val providerInfo = LlmProviders.getInfo(item.provider)
                val statusColor = when (item.status) {
                    LlmReserveStatus.HEALTHY -> IncomeGreen
                    LlmReserveStatus.LOW -> WarningAmber
                    LlmReserveStatus.CRITICAL -> ExpenseRed
                }
                val reservePercent = (item.reserveRatio * 100f).toInt()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = providerInfo.color.copy(alpha = 0.2f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = providerInfo.icon,
                                    contentDescription = item.provider,
                                    tint = providerInfo.color,
                                    modifier = Modifier.padding(7.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = item.provider,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = statusColor.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = "${item.status.label} • $reservePercent%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        IconButton(onClick = { onEditProviderQuota(item) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Настроить лимит ${item.provider}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (item.overageTokens > 0L) {
                                "Перерасход: +${LlmProviders.formatTokens(item.overageTokens)} сверх ${LlmProviders.formatTokens(item.tokenLimit)}"
                            } else {
                                "Резерв: ${LlmProviders.formatTokens(item.remainingTokens)} из ${LlmProviders.formatTokens(item.tokenLimit)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Расход: ${LlmProviders.formatTokens(item.usedTokens)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = { item.reserveRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = statusColor,
                        trackColor = MaterialTheme.colorScheme.surface
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Вход: ${LlmProviders.formatTokens(item.promptTokensUsed)} • Выход: ${LlmProviders.formatTokens(item.completionTokensUsed)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "Токены: ${CurrencyFormatter.formatDirectEuro(item.tokenCostRub)} • Связь: ${CurrencyFormatter.formatDirectEuro(item.totalConnectivityCostRub)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (index < providers.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
