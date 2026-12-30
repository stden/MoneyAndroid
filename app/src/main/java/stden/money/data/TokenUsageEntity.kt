package stden.money.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "token_usage")
data class TokenUsageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val provider: String,
    val promptTokens: Long,
    val completionTokens: Long,
    val tokenCostRub: Double,
    val connectivityCostRub: Double,
    val note: String = "",
    val date: Long = System.currentTimeMillis()
)

val TokenUsageEntity.totalTokens: Long
    get() = promptTokens + completionTokens
