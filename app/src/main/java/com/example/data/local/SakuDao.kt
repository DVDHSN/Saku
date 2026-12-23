package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SakuDao {
    // Accounts
    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, createdAt ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    // Categories
    @Query("SELECT * FROM categories ORDER BY kind ASC, sortOrder ASC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    // Tags
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun getAllTags(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    fun observeTransactionById(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<TransactionEntity>): List<Long>

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    // Transaction tags
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionTag(ref: TransactionTagCrossRef)

    @Query("DELETE FROM transaction_tags WHERE transactionId = :txId")
    suspend fun clearTransactionTags(txId: Long)

    @Query("SELECT * FROM transaction_tags")
    suspend fun getAllTransactionTags(): List<TransactionTagCrossRef>

    // Budgets
    @Query("SELECT * FROM budgets ORDER BY monthKey DESC, categoryId ASC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgets(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity): Long

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    // Savings goals
    @Query("SELECT * FROM savings_goals ORDER BY isPriority DESC, createdAt ASC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllGoals(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    // Goal contributions
    @Query("SELECT * FROM goal_contributions ORDER BY timestamp DESC")
    fun observeContributions(): Flow<List<GoalContributionEntity>>

    @Query("SELECT * FROM goal_contributions")
    suspend fun getAllContributions(): List<GoalContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContribution(c: GoalContributionEntity): Long

    @Delete
    suspend fun deleteContribution(c: GoalContributionEntity)

    // Import history
    @Query("SELECT * FROM import_history ORDER BY timestamp DESC")
    fun observeImportHistory(): Flow<List<ImportHistoryEntity>>

    @Query("SELECT * FROM import_history")
    suspend fun getAllImportHistory(): List<ImportHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportHistory(h: ImportHistoryEntity): Long

    // Merchant rules
    @Query("SELECT * FROM merchant_rules")
    fun observeMerchantRules(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules")
    suspend fun getAllMerchantRules(): List<MerchantRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMerchantRule(rule: MerchantRuleEntity)

    // Subscriptions
    @Query("SELECT * FROM subscriptions ORDER BY status ASC, nextPaymentMillis ASC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAllSubscriptions(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(sub: SubscriptionEntity): Long

    @Update
    suspend fun updateSubscription(sub: SubscriptionEntity)

    @Delete
    suspend fun deleteSubscription(sub: SubscriptionEntity)

    // Recurring bills
    @Query("SELECT * FROM recurring_bills ORDER BY dueDateMillis ASC")
    fun observeRecurringBills(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills")
    suspend fun getAllRecurringBills(): List<RecurringBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringBill(bill: RecurringBillEntity): Long

    @Update
    suspend fun updateRecurringBill(bill: RecurringBillEntity)

    @Delete
    suspend fun deleteRecurringBill(bill: RecurringBillEntity)

    // Manual assets
    @Query("SELECT * FROM manual_assets ORDER BY currentValueSen DESC, name ASC")
    fun observeManualAssets(): Flow<List<ManualAssetEntity>>

    @Query("SELECT * FROM manual_assets")
    suspend fun getAllManualAssets(): List<ManualAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManualAsset(asset: ManualAssetEntity): Long

    @Update
    suspend fun updateManualAsset(asset: ManualAssetEntity)

    @Delete
    suspend fun deleteManualAsset(asset: ManualAssetEntity)

    // Manual liabilities
    @Query("SELECT * FROM manual_liabilities ORDER BY balanceSen DESC, name ASC")
    fun observeManualLiabilities(): Flow<List<ManualLiabilityEntity>>

    @Query("SELECT * FROM manual_liabilities")
    suspend fun getAllManualLiabilities(): List<ManualLiabilityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManualLiability(liability: ManualLiabilityEntity): Long

    @Update
    suspend fun updateManualLiability(liability: ManualLiabilityEntity)

    @Delete
    suspend fun deleteManualLiability(liability: ManualLiabilityEntity)

    // Balance history
    @Query("SELECT * FROM balance_history ORDER BY timestamp DESC")
    fun observeBalanceHistory(): Flow<List<BalanceHistoryEntity>>

    @Query("SELECT * FROM balance_history ORDER BY timestamp ASC")
    suspend fun getAllBalanceHistory(): List<BalanceHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBalanceHistory(entry: BalanceHistoryEntity): Long

    // Clear tables for reset / restore
    @Query("DELETE FROM transaction_tags")
    suspend fun clearAllTransactionTags()

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM budgets")
    suspend fun clearAllBudgets()

    @Query("DELETE FROM goal_contributions")
    suspend fun clearAllContributions()

    @Query("DELETE FROM savings_goals")
    suspend fun clearAllGoals()

    @Query("DELETE FROM import_history")
    suspend fun clearAllImportHistory()

    @Query("DELETE FROM merchant_rules")
    suspend fun clearAllMerchantRules()

    @Query("DELETE FROM subscriptions")
    suspend fun clearAllSubscriptions()

    @Query("DELETE FROM recurring_bills")
    suspend fun clearAllRecurringBills()

    @Query("DELETE FROM manual_assets")
    suspend fun clearAllManualAssets()

    @Query("DELETE FROM manual_liabilities")
    suspend fun clearAllManualLiabilities()

    @Query("DELETE FROM balance_history")
    suspend fun clearAllBalanceHistory()

    @Query("DELETE FROM tags")
    suspend fun clearAllTags()

    @Query("DELETE FROM accounts")
    suspend fun clearAllAccounts()

    @Query("DELETE FROM categories")
    suspend fun clearAllCategories()

    @Transaction
    suspend fun clearAllFinancialData() {
        clearAllTransactionTags()
        clearAllTransactions()
        clearAllBudgets()
        clearAllContributions()
        clearAllGoals()
        clearAllImportHistory()
        clearAllMerchantRules()
        clearAllSubscriptions()
        clearAllRecurringBills()
        clearAllManualAssets()
        clearAllManualLiabilities()
        clearAllBalanceHistory()
        clearAllTags()
        clearAllAccounts()
        clearAllCategories()
    }

    @Transaction
    suspend fun importBatchAtomic(
        transactions: List<TransactionEntity>,
        history: ImportHistoryEntity
    ) {
        if (transactions.isNotEmpty()) {
            insertTransactions(transactions)
        }
        insertImportHistory(history)
    }

    @Transaction
    suspend fun restoreSnapshotAtomic(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        tags: List<TagEntity>,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        goals: List<SavingsGoalEntity>,
        contributions: List<GoalContributionEntity>,
        history: List<ImportHistoryEntity>,
        rules: List<MerchantRuleEntity>,
        subscriptions: List<SubscriptionEntity> = emptyList(),
        bills: List<RecurringBillEntity> = emptyList(),
        assets: List<ManualAssetEntity> = emptyList(),
        liabilities: List<ManualLiabilityEntity> = emptyList(),
        balanceHistory: List<BalanceHistoryEntity> = emptyList()
    ) {
        clearAllFinancialData()
        accounts.forEach { insertAccount(it) }
        categories.forEach { insertCategory(it) }
        tags.forEach { insertTag(it) }
        transactions.forEach { insertTransaction(it) }
        budgets.forEach { insertBudget(it) }
        goals.forEach { insertGoal(it) }
        contributions.forEach { insertContribution(it) }
        history.forEach { insertImportHistory(it) }
        rules.forEach { insertMerchantRule(it) }
        subscriptions.forEach { insertSubscription(it) }
        bills.forEach { insertRecurringBill(it) }
        assets.forEach { insertManualAsset(it) }
        liabilities.forEach { insertManualLiability(it) }
        balanceHistory.forEach { insertBalanceHistory(it) }
    }
}
