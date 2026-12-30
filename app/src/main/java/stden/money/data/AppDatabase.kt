package stden.money.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TransactionEntity::class,
        LlmQuotaEntity::class,
        TokenUsageEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun tokenUsageDao(): TokenUsageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `llm_quotas` (
                        `provider` TEXT NOT NULL,
                        `tokenLimit` INTEGER NOT NULL,
                        `connectivityFixedCostRub` REAL NOT NULL,
                        PRIMARY KEY(`provider`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `token_usage` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `promptTokens` INTEGER NOT NULL,
                        `completionTokens` INTEGER NOT NULL,
                        `tokenCostRub` REAL NOT NULL,
                        `connectivityCostRub` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `date` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Purge legacy seeded demo transactions & old RUB-scaled synced rows
                db.execSQL(
                    """
                    DELETE FROM `transactions`
                    WHERE `title` IN (
                        'Покупка продуктов',
                        'Зарплата (Аванс)',
                        'Такси до работы',
                        'Фриланс проект'
                    )
                    OR `title` LIKE 'Корзина Таллинна:%'
                    OR `id` >= 1000000
                    """.trimIndent()
                )
                // Purge legacy seeded demo token usage & old RUB-scaled synced rows
                db.execSQL(
                    """
                    DELETE FROM `token_usage`
                    WHERE `note` IN (
                        'Анализ Android-проекта и рефакторинг',
                        'Генерация тестов + VPN-шлюз',
                        'Код-ревью и документация',
                        'Пакетная обработка логов'
                    )
                    OR `note` LIKE '%money.hara.center%'
                    OR `id` >= 2300000
                    """.trimIndent()
                )
                // Purge legacy pre-seeded mock LLM quotas
                db.execSQL(
                    """
                    DELETE FROM `llm_quotas`
                    WHERE `connectivityFixedCostRub` = 0.0
                    AND (
                        (`provider` = 'Google Gemini' AND `tokenLimit` = 5000000)
                        OR (`provider` = 'OpenAI' AND `tokenLimit` = 2000000)
                        OR (`provider` = 'Anthropic Claude' AND `tokenLimit` = 1500000)
                        OR (`provider` = 'DeepSeek' AND `tokenLimit` = 4000000)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "money_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
