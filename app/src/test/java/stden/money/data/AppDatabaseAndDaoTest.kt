package stden.money.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseAndDaoTest {

    private lateinit var context: Context
    private lateinit var inMemoryDb: AppDatabase
    private lateinit var dao: TransactionDao

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        resetAppDatabaseSingleton()
        inMemoryDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = inMemoryDb.transactionDao()
    }

    @After
    fun tearDown() {
        inMemoryDb.close()
        resetAppDatabaseSingleton()
    }

    companion object {
        fun resetAppDatabaseSingleton() {
            val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? AppDatabase)?.close()
            field.set(null, null)
        }
    }

    @Test
    fun emptyDatabaseEmitsEmptyListAndNullTotals() = runBlocking {
        assertEquals(emptyList<TransactionEntity>(), dao.getAllTransactions().first())
        assertNull(dao.getTotalSpent().first())
        assertNull(dao.getTotalIncome().first())
    }

    @Test
    fun insertQueryOrderingReplaceDeleteAndClearAllWorkProperly() = runBlocking {
        val olderExpense = TransactionEntity(
            id = 1L,
            title = "Такси",
            amount = 500.0,
            category = "Транспорт",
            type = "EXPENSE",
            date = 1_000L
        )
        val newerIncome = TransactionEntity(
            id = 2L,
            title = "Зарплата",
            amount = 80_000.0,
            category = "Зарплата",
            type = "INCOME",
            date = 2_000L
        )
        val newestExpense = TransactionEntity(
            id = 3L,
            title = "Продукты",
            amount = 1_500.0,
            category = "Продукты",
            type = "EXPENSE",
            date = 3_000L
        )

        dao.insertTransaction(olderExpense)
        dao.insertTransaction(newerIncome)
        dao.insertTransaction(newestExpense)

        val all = dao.getAllTransactions().first()
        assertEquals(listOf(3L, 2L, 1L), all.map { it.id })
        assertEquals(2_000.0, dao.getTotalSpent().first() ?: 0.0, 0.001)
        assertEquals(80_000.0, dao.getTotalIncome().first() ?: 0.0, 0.001)

        // Replace on conflict
        val updatedExpense = newestExpense.copy(amount = 2_500.0)
        dao.insertTransaction(updatedExpense)
        assertEquals(3_000.0, dao.getTotalSpent().first() ?: 0.0, 0.001)

        // Delete one transaction
        dao.deleteTransaction(olderExpense)
        assertEquals(2, dao.getAllTransactions().first().size)
        assertEquals(2_500.0, dao.getTotalSpent().first() ?: 0.0, 0.001)

        // Clear all
        dao.clearAll()
        assertEquals(emptyList<TransactionEntity>(), dao.getAllTransactions().first())
        assertNull(dao.getTotalSpent().first())
        assertNull(dao.getTotalIncome().first())
    }

    @Test
    fun getDatabaseReturnsSingletonWithZeroPreSeededData() = runBlocking {
        val db1 = AppDatabase.getDatabase(context)
        val db2 = AppDatabase.getDatabase(context)
        assertSame(db1, db2)

        val singletonTxDao = db1.transactionDao()
        val singletonTokenDao = db1.tokenUsageDao()

        assertEquals(emptyList<LlmQuotaEntity>(), singletonTokenDao.getAllQuotas().first())
        assertEquals(emptyList<TokenUsageEntity>(), singletonTokenDao.getAllTokenUsage().first())
        assertEquals(emptyList<TransactionEntity>(), singletonTxDao.getAllTransactions().first())
        assertNull(singletonTxDao.getTotalSpent().first())
        assertNull(singletonTxDao.getTotalIncome().first())
    }
}
