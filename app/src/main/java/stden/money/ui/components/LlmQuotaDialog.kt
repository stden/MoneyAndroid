package stden.money.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import stden.money.ui.model.LlmProviders

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LlmQuotaDialog(
    initialProvider: String = LlmProviders.presets.first().name,
    initialTokenLimit: Long = 0L,
    initialConnectivityFixedCostRub: Double = 0.0,
    onDismiss: () -> Unit,
    onSave: (provider: String, tokenLimit: Long, connectivityFixedCostRub: Double) -> Unit
) {
    var provider by remember { mutableStateOf(initialProvider) }
    var tokenLimitStr by remember { mutableStateOf(initialTokenLimit.toString()) }
    var fixedConnectivityStr by remember {
        mutableStateOf(
            if (initialConnectivityFixedCostRub == 0.0) "0" else initialConnectivityFixedCostRub.toString()
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройка лимита LLM и связи") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LlmProviders.presets.forEach { preset ->
                        FilterChip(
                            selected = provider.equals(preset.name, ignoreCase = true),
                            onClick = {
                                provider = preset.name
                                errorMessage = null
                            },
                            label = { Text(preset.name) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = provider,
                    onValueChange = {
                        provider = it
                        errorMessage = null
                    },
                    label = { Text("Название LLM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = tokenLimitStr,
                    onValueChange = {
                        tokenLimitStr = it
                        errorMessage = null
                    },
                    label = { Text("Лимит / пакет токенов") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = fixedConnectivityStr,
                    onValueChange = {
                        fixedConnectivityStr = it
                        errorMessage = null
                    },
                    label = { Text("Абонплата за связь / VPN (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedProvider = provider.trim()
                    val parsedLimit = tokenLimitStr.trim().toLongOrNull()
                    val parsedConn = fixedConnectivityStr.trim().ifEmpty { "0" }.toDoubleOrNull()

                    when {
                        trimmedProvider.isEmpty() -> {
                            errorMessage = "Укажите название LLM"
                        }
                        parsedLimit == null || parsedLimit < 0L -> {
                            errorMessage = "Введите корректный лимит токенов"
                        }
                        parsedConn == null || parsedConn < 0.0 -> {
                            errorMessage = "Введите корректную стоимость связи"
                        }
                        else -> {
                            onSave(trimmedProvider, parsedLimit, parsedConn)
                            onDismiss()
                        }
                    }
                }
            ) {
                Text("Сохранить лимит")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
