package stden.money.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import stden.money.ui.model.LlmProviders

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTokenUsageBottomSheet(
    availableProviders: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        provider: String,
        promptTokens: Long,
        completionTokens: Long,
        tokenCostRub: Double,
        connectivityCostRub: Double,
        note: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val chipProviders = remember(availableProviders) {
        (LlmProviders.presets.map { it.name } + availableProviders).distinct()
    }

    var provider by remember { mutableStateOf(chipProviders.first()) }
    var promptTokensStr by remember { mutableStateOf("") }
    var completionTokensStr by remember { mutableStateOf("") }
    var tokenCostStr by remember { mutableStateOf("") }
    var connectivityCostStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Учесть расход токенов и связи",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                chipProviders.forEach { name ->
                    val info = LlmProviders.getInfo(name)
                    FilterChip(
                        selected = provider.equals(name, ignoreCase = true),
                        onClick = {
                            provider = name
                            errorMessage = null
                        },
                        label = { Text(name) },
                        leadingIcon = {
                            Icon(
                                imageVector = info.icon,
                                contentDescription = null,
                                tint = info.color
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = provider,
                onValueChange = {
                    provider = it
                    errorMessage = null
                },
                label = { Text("LLM провайдер") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = promptTokensStr,
                    onValueChange = {
                        promptTokensStr = it
                        errorMessage = null
                    },
                    label = { Text("Вход (Prompt)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = completionTokensStr,
                    onValueChange = {
                        completionTokensStr = it
                        errorMessage = null
                    },
                    label = { Text("Выход (Output)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = tokenCostStr,
                    onValueChange = {
                        tokenCostStr = it
                        errorMessage = null
                    },
                    label = { Text("Токены (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = connectivityCostStr,
                    onValueChange = {
                        connectivityCostStr = it
                        errorMessage = null
                    },
                    label = { Text("Связь / VPN (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = {
                    note = it
                    errorMessage = null
                },
                label = { Text("Комментарий (задача или тариф связи)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    val trimmedProvider = provider.trim()
                    val promptTokens = promptTokensStr.trim().ifEmpty { "0" }.toLongOrNull()
                    val completionTokens = completionTokensStr.trim().ifEmpty { "0" }.toLongOrNull()
                    val tokenCost = tokenCostStr.trim().ifEmpty { "0" }.toDoubleOrNull()
                    val connectivityCost = connectivityCostStr.trim().ifEmpty { "0" }.toDoubleOrNull()

                    when {
                        trimmedProvider.isEmpty() -> {
                            errorMessage = "Пожалуйста, укажите LLM провайдера"
                        }
                        promptTokens == null || promptTokens < 0L || completionTokens == null || completionTokens < 0L -> {
                            errorMessage = "Введите корректное количество токенов"
                        }
                        tokenCost == null || tokenCost < 0.0 || connectivityCost == null || connectivityCost < 0.0 -> {
                            errorMessage = "Введите корректную сумму расходов"
                        }
                        promptTokens + completionTokens == 0L && tokenCost + connectivityCost == 0.0 -> {
                            errorMessage = "Укажите расход токенов или стоимость связи"
                        }
                        else -> {
                            onSave(
                                trimmedProvider,
                                promptTokens,
                                completionTokens,
                                tokenCost,
                                connectivityCost,
                                note.trim()
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Сохранить запись LLM", modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
