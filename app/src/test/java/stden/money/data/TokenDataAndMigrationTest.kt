package stden.money.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TokenDataAndMigrationTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var dao: TokenUsageDao
    private lateinit var repository: TokenRepository

    @Before
    fun setUp() {
        AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.tokenUsageDao()
        repository = TokenRepository(dao)
    }

    @After
    fun tearDown() {
        db.close()
        AppDatabaseAndDaoTest.resetAppDatabaseSingleton()
    }

    @Test
    fun entitiesDataClassOperationsAndTotalTokensExtension() {
        val quota = LlmQuotaEntity(
            provider = "OpenAI",
            tokenLimit = 2_000_000L,
            connectivityFixedCostRub = 450.0
        )
        val defaultQuota = LlmQuotaEntity(provider = "Custom", tokenLimit = 500_000L)
        assertEquals(0.0, defaultQuota.connectivityFixedCostRub, 0.001)
        assertEquals(quota, quota.copy())
        assertEquals(quota.hashCode(), quota.copy().hashCode())
        assertNotEquals(quota, quota.copy(tokenLimit = 1_000_000L))
        assertEquals("OpenAI", quota.component1())
        assertEquals(2_000_000L, quota.component2())
        assertEquals(450.0, quota.component3(), 0.001)
        assertTrue(quota.toString().contains("OpenAI"))

        val before = System.currentTimeMillis()
        val usage = TokenUsageEntity(
            provider = "Google Gemini",
            promptTokens = 120_000L,
            completionTokens = 30_000L,
            tokenCostRub = 55.0,
            connectivityCostRub = 15.0
        )
        val after = System.currentTimeMillis()

        assertEquals(0L, usage.id)
        assertEquals("", usage.note)
        assertTrue(usage.date in before..after)
        assertEquals(150_000L, usage.totalTokens)
        assertEquals(usage, usage.copy())
        assertEquals(usage.hashCode(), usage.copy().hashCode())
        assertNotEquals(usage, usage.copy(note = "Updated"))
        assertEquals(0L, usage.component1())
        assertEquals("Google Gemini", usage.component2())
        assertEquals(120_000L, usage.component3())
        assertEquals(30_000L, usage.component4())
        assertEquals(55.0, usage.component5(), 0.001)
        assertEquals(15.0, usage.component6(), 0.001)
        assertEquals("", usage.component7())
        assertEquals(usage.date, usage.component8())
    }

    @Test
    fun repositoryAndDaoCrudQuotasAndTokenUsage() = runBlocking {
        repository.ensureQuotaExists("OpenAI", 2_000_000L)
        // Calling ensureQuotaExists again should not overwrite updated custom quota
        repository.upsertQuota(LlmQuotaEntity("OpenAI", 3_000_000L, 500.0))
        repository.ensureQuotaExists("openai", 1_000_000L)

        val quotas = repository.allQuotas.first()
        assertEquals(1, quotas.size)
        assertEquals(3_000_000L, quotas[0].tokenLimit)
        assertEquals(500.0, quotas[0].connectivityFixedCostRub, 0.001)

        val u1 = TokenUsageEntity(
            provider = "OpenAI",
            promptTokens = 10_000L,
            completionTokens = 5_000L,
            tokenCostRub = 25.0,
            connectivityCostRub = 10.0,
            note = "First",
            date = 1_000L
        )
        val u2 = TokenUsageEntity(
            provider = "OpenAI",
            promptTokens = 20_000L,
            completionTokens = 10_000L,
            tokenCostRub = 50.0,
            connectivityCostRub = 20.0,
            note = "Second",
            date = 2_000L
        )
        repository.insertUsage(u1)
        repository.insertUsage(u2)

        val logs = repository.allTokenUsage.first()
        assertEquals(2, logs.size)
        assertEquals("Second", logs[0].note)
        assertEquals("First", logs[1].note)

        repository.deleteUsage(logs[1])
        assertEquals(1, repository.allTokenUsage.first().size)

        repository.deleteQuota(quotas[0])
        assertTrue(repository.allQuotas.first().isEmpty())

        dao.clearAllUsage()
        dao.clearAllQuotas()
        assertTrue(repository.allTokenUsage.first().isEmpty())
    }

    @Test
    fun migrations1To2And2To3PurgeLegacyMockDataWhileKeepingRealRows() = runBlocking {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `transactions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `amount` REAL NOT NULL,
                            `category` TEXT NOT NULL,
                            `type` TEXT NOT NULL,
                            `date` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
            val sqliteDb = helper.writableDatabase
            AppDatabase.MIGRATION_1_2.migrate(sqliteDb)

            // Insert legacy seeded demo rows + real user rows
            sqliteDb.execSQL(
                "INSERT INTO transactions (id, title, amount, category, type, date) VALUES (1, 'Покупка продуктов', 3450.0, 'Продукты', 'EXPENSE', 1000)"
            )
            sqliteDb.execSQL(
                "INSERT INTO transactions (id, title, amount, category, type, date) VALUES (2, 'Корзина Таллинна: Bolt Market (6 поз.)', 2845.0, 'Продукты', 'EXPENSE', 2000)"
            )
            sqliteDb.execSQL(
                "INSERT INTO transactions (id, title, amount, category, type, date) VALUES (5, 'Реальная оплата', 42.5, 'Покупки', 'EXPENSE', 3000)"
            )

            sqliteDb.execSQL(
                "INSERT INTO llm_quotas (provider, tokenLimit, connectivityFixedCostRub) VALUES ('Google Gemini', 5000000, 0.0)"
            )
            sqliteDb.execSQL(
                "INSERT INTO llm_quotas (provider, tokenLimit, connectivityFixedCostRub) VALUES ('OpenAI', 500000, 19.99)"
            )

            sqliteDb.execSQL(
                "INSERT INTO token_usage (id, provider, promptTokens, completionTokens, tokenCostRub, connectivityCostRub, note, date) VALUES (1, 'OpenAI', 100, 50, 10.0, 5.0, 'Генерация тестов + VPN-шлюз', 1000)"
            )
            sqliteDb.execSQL(
                "INSERT INTO token_usage (id, provider, promptTokens, completionTokens, tokenCostRub, connectivityCostRub, note, date) VALUES (2, 'Anthropic Claude', 2000, 1000, 3.5, 0.0, 'Реальный запрос API', 2000)"
            )

            // Run MIGRATION_2_3 to purge mock rows
            AppDatabase.MIGRATION_2_3.migrate(sqliteDb)

            sqliteDb.query("SELECT title FROM transactions").use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("Реальная оплата", cursor.getString(0))
            }
            sqliteDb.query("SELECT provider FROM llm_quotas").use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("OpenAI", cursor.getString(0))
            }
            sqliteDb.query("SELECT note FROM token_usage").use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("Реальный запрос API", cursor.getString(0))
            }
        }

        // Fresh AppDatabase starts completely empty without any pre-seeded rows
        val singletonDb = AppDatabase.getDatabase(context)
        assertTrue(singletonDb.tokenUsageDao().getAllQuotas().first().isEmpty())
        assertTrue(singletonDb.tokenUsageDao().getAllTokenUsage().first().isEmpty())
        assertTrue(singletonDb.transactionDao().getAllTransactions().first().isEmpty())
    }
}
