package stden.money.ui.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class EarnMoneyIdea(
    val id: String,
    val title: String,
    val category: String,
    val estimatedEarnings: String,
    val description: String,
    val icon: ImageVector,
    val color: Color
)

object EarnMoneyRepository {
    val ideas: List<EarnMoneyIdea> = emptyList()
}
