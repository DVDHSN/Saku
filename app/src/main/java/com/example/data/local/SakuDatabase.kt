package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TagEntity::class,
        TransactionEntity::class,
        TransactionTagCrossRef::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        ImportHistoryEntity::class,
        MerchantRuleEntity::class,
        SubscriptionEntity::class,
        RecurringBillEntity::class,
        ManualAssetEntity::class,
        ManualLiabilityEntity::class,
        BalanceHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SakuDatabase : RoomDatabase() {
    abstract fun sakuDao(): SakuDao

    companion object {
        @Volatile
        private var INSTANCE: SakuDatabase? = null

        /**
         * Non-destructive migration from v1 to v2 preserving every existing account,
         * transaction, budget, goal, tag, and rule.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptPath TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptItemsSummary TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS subscriptions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        provider TEXT NOT NULL,
                        amountSen INTEGER NOT NULL,
                        frequency TEXT NOT NULL,
                        customIntervalDays INTEGER NOT NULL,
                        nextPaymentMillis INTEGER NOT NULL,
                        categoryId INTEGER,
                        accountId INTEGER,
                        status TEXT NOT NULL,
                        reminderEnabled INTEGER NOT NULL,
                        reminderDaysBefore INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_subscriptions_nextPaymentMillis ON subscriptions(nextPaymentMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_subscriptions_status ON subscriptions(status)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_bills (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        amountSen INTEGER NOT NULL,
                        dueDateMillis INTEGER NOT NULL,
                        frequency TEXT NOT NULL,
                        customIntervalDays INTEGER NOT NULL,
                        categoryId INTEGER,
                        accountId INTEGER,
                        lastPaidMillis INTEGER,
                        lastPaidAmountSen INTEGER,
                        linkedTransactionId INTEGER,
                        reminderEnabled INTEGER NOT NULL,
                        reminderDaysBefore INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_bills_dueDateMillis ON recurring_bills(dueDateMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_bills_linkedTransactionId ON recurring_bills(linkedTransactionId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS manual_assets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        currentValueSen INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS manual_liabilities (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        balanceSen INTEGER NOT NULL,
                        originalAmountSen INTEGER NOT NULL,
                        monthlyPaymentSen INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS balance_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recordType TEXT NOT NULL,
                        entityId INTEGER NOT NULL,
                        valueSen INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_balance_history_timestamp ON balance_history(timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_balance_history_recordType ON balance_history(recordType)")
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Food & Dining", kind = CategoryKind.EXPENSE, iconKey = "restaurant", colorKey = "amber", sortOrder = 0),
            CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, iconKey = "shopping_bag", colorKey = "amber", sortOrder = 1),
            CategoryEntity(name = "Transport", kind = CategoryKind.EXPENSE, iconKey = "directions_transit", colorKey = "emerald", sortOrder = 2),
            CategoryEntity(name = "Bills & Utilities", kind = CategoryKind.EXPENSE, iconKey = "bolt", colorKey = "emerald", sortOrder = 3),
            CategoryEntity(name = "Subscriptions", kind = CategoryKind.EXPENSE, iconKey = "entertainment", colorKey = "slate", sortOrder = 4),
            CategoryEntity(name = "Shopping & Personal", kind = CategoryKind.EXPENSE, iconKey = "styler", colorKey = "coral", sortOrder = 5),
            CategoryEntity(name = "Health", kind = CategoryKind.EXPENSE, iconKey = "health", colorKey = "emerald", sortOrder = 6),
            CategoryEntity(name = "Entertainment", kind = CategoryKind.EXPENSE, iconKey = "entertainment", colorKey = "slate", sortOrder = 7),
            CategoryEntity(name = "Coffee & Snacks", kind = CategoryKind.EXPENSE, iconKey = "coffee", colorKey = "amber", sortOrder = 8),
            CategoryEntity(name = "Education", kind = CategoryKind.EXPENSE, iconKey = "education", colorKey = "slate", sortOrder = 9),
            CategoryEntity(name = "Home & Rent", kind = CategoryKind.EXPENSE, iconKey = "home", colorKey = "emerald", sortOrder = 10),
            CategoryEntity(name = "Salary", kind = CategoryKind.INCOME, iconKey = "payments", colorKey = "emerald", sortOrder = 0),
            CategoryEntity(name = "Freelance", kind = CategoryKind.INCOME, iconKey = "freelance", colorKey = "emerald", sortOrder = 1),
            CategoryEntity(name = "Investments", kind = CategoryKind.INCOME, iconKey = "investment", colorKey = "emerald", sortOrder = 2),
            CategoryEntity(name = "Other Income", kind = CategoryKind.INCOME, iconKey = "payments", colorKey = "slate", sortOrder = 3)
        )

        fun getInstance(context: Context): SakuDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SakuDatabase::class.java,
                    "saku_local_ledger.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.sakuDao()?.insertCategories(defaultCategories())
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
