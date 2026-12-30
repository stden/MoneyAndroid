package stden.money.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TokenUsageDao {
    @Query("SELECT * FROM llm_quotas ORDER BY provider ASC")
    fun getAllQuotas(): Flow<List<LlmQuotaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuota(quota: LlmQuotaEntity)

    @Delete
    suspend fun deleteQuota(quota: LlmQuotaEntity)

    @Query("SELECT * FROM token_usage ORDER BY date DESC")
    fun getAllTokenUsage(): Flow<List<TokenUsageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTokenUsage(usage: TokenUsageEntity)

    @Delete
    suspend fun deleteTokenUsage(usage: TokenUsageEntity)

    @Query("DELETE FROM token_usage")
    suspend fun clearAllUsage()

    @Query("DELETE FROM llm_quotas")
    suspend fun clearAllQuotas()
}
