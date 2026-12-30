package stden.money.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

data class LlmProviderInfo(
    val name: String,
    val color: Color,
    val icon: ImageVector,
    val defaultLimit: Long
)

object LlmProviders {
    val presets = listOf(
        LlmProviderInfo("Google Gemini", Color(0xFF1E88E5), Icons.Rounded.AutoAwesome, 5_000_000L),
        LlmProviderInfo("OpenAI", Color(0xFF00897B), Icons.Rounded.Psychology, 2_000_000L),
        LlmProviderInfo("Anthropic Claude", Color(0xFFD84315), Icons.Rounded.Hub, 1_500_000L),
        LlmProviderInfo("DeepSeek", Color(0xFF3949AB), Icons.Rounded.Memory, 4_000_000L),
        LlmProviderInfo("xAI Grok", Color(0xFF546E7A), Icons.Rounded.Bolt, 1_000_000L)
    )

    fun getInfo(providerName: String): LlmProviderInfo {
        return presets.find { it.name.equals(providerName.trim(), ignoreCase = true) }
            ?: LlmProviderInfo(
                name = providerName.trim().ifEmpty { "Другая LLM" },
                color = Color(0xFF6D4C41),
                icon = Icons.Rounded.SmartToy,
                defaultLimit = 1_000_000L
            )
    }

    fun formatTokens(tokens: Long): String {
        val absTokens = kotlin.math.abs(tokens)
        val sign = if (tokens < 0) "-" else ""
        return when {
            absTokens >= 1_000_000L -> {
                val millions = absTokens / 1_000_000.0
                "$sign${String.format(Locale.US, "%.2fM", millions)}"
            }
            absTokens >= 1_000L -> {
                val thousands = absTokens / 1_000.0
                "$sign${String.format(Locale.US, "%.1fK", thousands)}"
            }
            else -> "$sign$absTokens"
        }
    }
}
