package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object AccountType {
    const val BANK = "BANK"
    const val EWALLET = "EWALLET"
    const val CASH = "CASH"
    const val CREDIT_CARD = "CREDIT_CARD"
    const val SAVINGS = "SAVINGS"
    const val CUSTOM = "CUSTOM"

    val all = listOf(BANK, EWALLET, CASH, CREDIT_CARD, SAVINGS, CUSTOM)

    fun label(type: String): String = when (type) {
        BANK -> "Bank"
        EWALLET -> "eWallet"
        CASH -> "Cash"
        CREDIT_CARD -> "Credit card"
        SAVINGS -> "Savings"
        else -> "Custom"
    }
}

object TransactionType {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    const val TRANSFER = "TRANSFER"
}

object CategoryKind {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val startingBalanceSen: Long,
    val currency: String = "MYR",
    val iconKey: String = "bank",
    val colorKey: String = "emerald",
    val lastFour: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    val iconKey: String = "category",
    val colorKey: String = "emerald",
    val sortOrder: Int = 0,
    val isArchived: Boolean = false
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("timestamp"),
        Index("type")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountSen: Long,
    val currency: String = "MYR",
    val type: String,
    val categoryId: Long? = null,
    val accountId: Long,
    val toAccountId: Long? = null,
    val merchant: String,
    val description: String = "",
    val timestamp: Long,
    val notes: String = "",
    val tagsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val receiptPath: String? = null,
    val receiptItemsSummary: String? = null
)

@Entity(
    tableName = "transaction_tags",
    primaryKeys = ["transactionId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tagId")]
)
data class TransactionTagCrossRef(
    val transactionId: Long,
    val tagId: Long
)

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("categoryId"),
        Index(value = ["categoryId", "monthKey"], unique = true)
    ]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long? = null, // null = overall monthly budget
    val monthKey: String, // "yyyy-MM"
    val limitSen: Long,
    val alertThresholdPercent: Int = 80
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetSen: Long,
    val monthlyTargetSen: Long,
    val targetDateMillis: Long? = null,
    val iconKey: String = "savings",
    val colorKey: String = "emerald",
    val isPriority: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goal_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId"), Index("timestamp")]
)
data class GoalContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amountSen: Long, // positive = contribution, negative = withdrawal
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "import_history")
data class ImportHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val accountId: Long,
    val rowsImported: Int,
    val rowsSkipped: Int,
    val rowsFailed: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["merchantPattern"], unique = true)]
)
data class MerchantRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val merchantPattern: String,
    val categoryId: Long
)

// ==================== V2 EXPANSION ENTITIES ====================

object BillingFrequency {
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    const val YEARLY = "YEARLY"
    const val CUSTOM = "CUSTOM"

    val all = listOf(WEEKLY, MONTHLY, YEARLY, CUSTOM)

    fun label(freq: String, customDays: Int = 30): String = when (freq) {
        WEEKLY -> "Weekly"
        MONTHLY -> "Monthly"
        YEARLY -> "Yearly"
        CUSTOM -> "Every ${customDays.coerceAtLeast(1)}d"
        else -> "Monthly"
    }
}

object SubscriptionStatus {
    const val ACTIVE = "ACTIVE"
    const val PAUSED = "PAUSED"
    const val CANCELLED = "CANCELLED"

    val all = listOf(ACTIVE, PAUSED, CANCELLED)

    fun label(status: String): String = when (status) {
        ACTIVE -> "Active"
        PAUSED -> "Paused"
        CANCELLED -> "Cancelled"
        else -> "Active"
    }
}

@Entity(
    tableName = "subscriptions",
    indices = [Index("nextPaymentMillis"), Index("status")]
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val provider: String = "",
    val amountSen: Long,
    val frequency: String = BillingFrequency.MONTHLY,
    val customIntervalDays: Int = 30,
    val nextPaymentMillis: Long,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val status: String = SubscriptionStatus.ACTIVE,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Int = 2,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recurring_bills",
    indices = [Index("dueDateMillis"), Index("linkedTransactionId")]
)
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountSen: Long,
    val dueDateMillis: Long,
    val frequency: String = BillingFrequency.MONTHLY,
    val customIntervalDays: Int = 30,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val lastPaidMillis: Long? = null,
    val lastPaidAmountSen: Long? = null,
    val linkedTransactionId: Long? = null,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Int = 3,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

object AssetCategory {
    const val CASH = "CASH"
    const val SAVINGS = "SAVINGS"
    const val INVESTMENT = "INVESTMENT"
    const val PROPERTY = "PROPERTY"
    const val VEHICLE = "VEHICLE"
    const val OTHER = "OTHER"

    val all = listOf(CASH, SAVINGS, INVESTMENT, PROPERTY, VEHICLE, OTHER)

    fun label(cat: String): String = when (cat) {
        CASH -> "Cash"
        SAVINGS -> "Savings"
        INVESTMENT -> "Investments"
        PROPERTY -> "Property"
        VEHICLE -> "Vehicle"
        else -> "Other"
    }
}

object LiabilityCategory {
    const val CREDIT_CARD = "CREDIT_CARD"
    const val LOAN = "LOAN"
    const val MORTGAGE = "MORTGAGE"
    const val OTHER = "OTHER"

    val all = listOf(CREDIT_CARD, LOAN, MORTGAGE, OTHER)

    fun label(cat: String): String = when (cat) {
        CREDIT_CARD -> "Credit card"
        LOAN -> "Loan"
        MORTGAGE -> "Mortgage"
        else -> "Other debt"
    }
}

@Entity(tableName = "manual_assets")
data class ManualAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = AssetCategory.OTHER,
    val currentValueSen: Long,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "manual_liabilities")
data class ManualLiabilityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = LiabilityCategory.LOAN,
    val balanceSen: Long,
    val originalAmountSen: Long = 0L,
    val monthlyPaymentSen: Long = 0L,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "balance_history",
    indices = [Index("timestamp"), Index("recordType")]
)
data class BalanceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordType: String, // "ASSET", "LIABILITY", "NET_WORTH"
    val entityId: Long = 0L,
    val valueSen: Long,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
