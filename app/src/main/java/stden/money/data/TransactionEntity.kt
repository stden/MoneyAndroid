package stden.money.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amount: Double,
    val category: String,
    val type: String, // "EXPENSE" or "INCOME"
    val date: Long = System.currentTimeMillis()
)
