package stden.money.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "llm_quotas")
data class LlmQuotaEntity(
    @PrimaryKey
    val provider: String,
    val tokenLimit: Long,
    val connectivityFixedCostRub: Double = 0.0
)
