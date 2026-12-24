package com.example.data.repository

import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.AssetCategory
import com.example.data.local.BalanceHistoryEntity
import com.example.data.local.BillingFrequency
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryKind
import com.example.data.local.GoalContributionEntity
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.LiabilityCategory
import com.example.data.local.ManualAssetEntity
import com.example.data.local.ManualLiabilityEntity
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.RecurringBillEntity
import com.example.data.local.SakuDao
import com.example.data.local.SakuDatabase
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.TagEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.ocr.ReceiptOcrEngine
import com.example.data.security.LedgerSnapshot
import com.example.domain.AdvancedFinanceCalculators
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.InsufficientBalanceException
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class SakuRepository(private val dao: SakuDao) {
    val accounts: Flow<List<AccountEntity>> = dao.observeAccounts()
    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()
    val tags: Flow<List<TagEntity>> = dao.observeTags()
    val transactions: Flow<List<TransactionEntity>> = dao.observeTransactions()
    val budgets: Flow<List<BudgetEntity>> = dao.observeBudgets()
    val goals: Flow<List<SavingsGoalEntity>> = dao.observeGoals()
    val contributions: Flow<List<GoalContributionEntity>> = dao.observeContributions()
    val importHistory: Flow<List<ImportHistoryEntity>> = dao.observeImportHistory()
    val merchantRules: Flow<List<MerchantRuleEntity>> = dao.observeMerchantRules()
    val subscriptions: Flow<List<SubscriptionEntity>> = dao.observeSubscriptions()
    val bills: Flow<List<RecurringBillEntity>> = dao.observeRecurringBills()
    val assets: Flow<List<ManualAssetEntity>> = dao.observeManualAssets()
    val liabilities: Flow<List<ManualLiabilityEntity>> = dao.observeManualLiabilities()
    val balanceHistory: Flow<List<BalanceHistoryEntity>> = dao.observeBalanceHistory()

    fun observeTransactionById(id: Long): Flow<TransactionEntity?> = dao.observeTransactionById(id)

    suspend fun ensureDefaultCategories() {
        if (dao.getAllCategories().isEmpty()) {
            dao.insertCategories(SakuDatabase.defaultCategories())
        }
    }

    suspend fun addAccount(account: AccountEntity): Long = dao.insertAccount(account)
    suspend fun updateAccount(account: AccountEntity) = dao.updateAccount(account)
    suspend fun deleteAccount(account: AccountEntity) = dao.deleteAccount(account)

    suspend fun addCategory(category: CategoryEntity): Long = dao.insertCategory(category)
    suspend fun updateCategory(category: CategoryEntity) = dao.updateCategory(category)
    suspend fun deleteCategory(category: CategoryEntity) = dao.deleteCategory(category)

    suspend fun addTag(name: String): Long {
        val clean = name.trim().removePrefix("#").lowercase()
        if (clean.isEmpty()) return -1L
        return dao.insertTag(TagEntity(name = clean))
    }

    suspend fun deleteTag(tag: TagEntity) = dao.deleteTag(tag)

    suspend fun saveTransaction(tx: TransactionEntity): Long {
        val allTxs = dao.getAllTransactions()
        val existing = if (tx.id != 0L) allTxs.firstOrNull { it.id == tx.id } else null
        val financialFieldsChanged = existing == null ||
            existing.type != tx.type ||
            existing.accountId != tx.accountId ||
            existing.amountSen != tx.amountSen

        if (financialFieldsChanged && tx.type != TransactionType.INCOME) {
            val account = dao.getAllAccounts().firstOrNull { it.id == tx.accountId }
            if (account != null) {
                val err = FinanceCalculators.validateOutgoingBalance(
                    account = account,
                    type = tx.type,
                    amountSen = tx.amountSen,
                    currencyCode = tx.currency,
                    transactions = allTxs,
                    excludeTransactionId = tx.id
                )
                if (err != null) {
                    val avail = FinanceCalculators.computeAvailableBalanceSen(account, allTxs, tx.id)
                    throw InsufficientBalanceException(account.name, avail, tx.amountSen, tx.currency)
                }
            }
        }

        val id = dao.insertTransaction(tx.copy(updatedAt = System.currentTimeMillis()))
        // Learn local rule-based categorization for future entries
        if (tx.type != TransactionType.TRANSFER && tx.categoryId != null && tx.merchant.isNotBlank()) {
            dao.insertMerchantRule(
                MerchantRuleEntity(
                    merchantPattern = tx.merchant.trim().lowercase(),
                    categoryId = tx.categoryId
                )
            )
        }
        // Store any inline tags into the tag registry
        tx.tagsCsv.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.forEach {
            dao.insertTag(TagEntity(name = it.lowercase()))
        }
        return id
    }

    suspend fun saveSplitTransactions(parts: List<TransactionEntity>) {
        if (parts.isEmpty()) return
        val first = parts.first()
        val totalSen = parts.sumOf { it.amountSen }
        if (first.type != TransactionType.INCOME) {
            val allTxs = dao.getAllTransactions()
            val account = dao.getAllAccounts().firstOrNull { it.id == first.accountId }
            if (account != null) {
                val err = FinanceCalculators.validateOutgoingBalance(
                    account = account,
                    type = first.type,
                    amountSen = totalSen,
                    currencyCode = first.currency,
                    transactions = allTxs
                )
                if (err != null) {
                    val avail = FinanceCalculators.computeAvailableBalanceSen(account, allTxs)
                    throw InsufficientBalanceException(account.name, avail, totalSen, first.currency)
                }
            }
        }
        val now = System.currentTimeMillis()
        parts.forEach { tx ->
            dao.insertTransaction(tx.copy(id = 0L, createdAt = now, updatedAt = now))
            tx.tagsCsv.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.forEach {
                dao.insertTag(TagEntity(name = it.lowercase()))
            }
        }
    }

    suspend fun deleteTransactionById(id: Long) {
        val tx = dao.getTransactionById(id)
        ReceiptOcrEngine.deleteReceiptFile(tx?.receiptPath)
        dao.deleteTransactionById(id)
    }

    suspend fun duplicateTransaction(id: Long): Long? {
        val src = dao.getTransactionById(id) ?: return null
        if (src.type != TransactionType.INCOME) {
            val account = dao.getAllAccounts().firstOrNull { it.id == src.accountId }
            if (account != null) {
                val allTxs = dao.getAllTransactions()
                val err = FinanceCalculators.validateOutgoingBalance(
                    account = account,
                    type = src.type,
                    amountSen = src.amountSen,
                    currencyCode = src.currency,
                    transactions = allTxs
                )
                if (err != null) {
                    val avail = FinanceCalculators.computeAvailableBalanceSen(account, allTxs)
                    throw InsufficientBalanceException(account.name, avail, src.amountSen, src.currency)
                }
            }
        }
        return dao.insertTransaction(
            src.copy(
                id = 0,
                timestamp = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun checkPotentialDuplicate(
        accountId: Long,
        amountSen: Long,
        timestamp: Long,
        excludeId: Long = 0L
    ): TransactionEntity? {
        val dk = DateHelpers.dayKey(timestamp)
        return dao.getAllTransactions().firstOrNull { ex ->
            ex.id != excludeId &&
                ex.accountId == accountId &&
                ex.amountSen == amountSen &&
                DateHelpers.dayKey(ex.timestamp) == dk
        }
    }

    fun matchCategoryByRules(
        merchant: String,
        rules: List<MerchantRuleEntity>,
        categories: List<CategoryEntity>
    ): Long? {
        val lower = merchant.trim().lowercase()
        if (lower.isEmpty()) return null

        rules.firstOrNull { lower.contains(it.merchantPattern) || it.merchantPattern.contains(lower) }?.let {
            return it.categoryId
        }

        val keywords = mapOf(
            "nasi" to "Food & Dining",
            "cafe" to "Coffee & Snacks",
            "coffee" to "Coffee & Snacks",
            "kopi" to "Coffee & Snacks",
            "starbucks" to "Coffee & Snacks",
            "zus" to "Coffee & Snacks",
            "mamak" to "Food & Dining",
            "restaurant" to "Food & Dining",
            "lunch" to "Food & Dining",
            "dinner" to "Food & Dining",
            "grocer" to "Groceries",
            "lotus" to "Groceries",
            "aeon" to "Groceries",
            "village grocer" to "Groceries",
            "mydin" to "Groceries",
            "rapidkl" to "Transport",
            "grab" to "Transport",
            "petronas" to "Transport",
            "shell" to "Transport",
            "toll" to "Transport",
            "tng" to "Transport",
            "tenaga" to "Bills & Utilities",
            "tnb" to "Bills & Utilities",
            "unifi" to "Bills & Utilities",
            "maxis" to "Bills & Utilities",
            "celcom" to "Bills & Utilities",
            "water" to "Bills & Utilities",
            "syabas" to "Bills & Utilities",
            "shopee" to "Shopping & Personal",
            "lazada" to "Shopping & Personal",
            "uniqlo" to "Shopping & Personal",
            "salary" to "Salary",
            "payroll" to "Salary",
            "dividend" to "Investments",
            "clinic" to "Health",
            "pharmacy" to "Health",
            "watsons" to "Health",
            "cinema" to "Entertainment",
            "netflix" to "Entertainment",
            "spotify" to "Entertainment"
        )
        val matchedCatName = keywords.entries.firstOrNull { lower.contains(it.key) }?.value ?: return null
        return categories.firstOrNull { it.name.equals(matchedCatName, ignoreCase = true) }?.id
    }

    suspend fun saveBudget(budget: BudgetEntity): Long = dao.insertBudget(budget)
    suspend fun deleteBudget(budget: BudgetEntity) = dao.deleteBudget(budget)

    suspend fun saveGoal(goal: SavingsGoalEntity): Long = dao.insertGoal(goal)
    suspend fun deleteGoal(goal: SavingsGoalEntity) = dao.deleteGoal(goal)

    suspend fun addGoalContribution(goalId: Long, amountSen: Long, note: String) {
        dao.insertContribution(
            GoalContributionEntity(
                goalId = goalId,
                amountSen = amountSen,
                note = note.trim(),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteGoalContribution(c: GoalContributionEntity) = dao.deleteContribution(c)

    suspend fun importTransactionsAtomic(
        batch: List<TransactionEntity>,
        fileName: String,
        accountId: Long,
        skippedCount: Int,
        failedCount: Int
    ) {
        val history = ImportHistoryEntity(
            fileName = fileName,
            accountId = accountId,
            rowsImported = batch.size,
            rowsSkipped = skippedCount,
            rowsFailed = failedCount
        )
        dao.importBatchAtomic(batch, history)
    }

    // Subscriptions
    suspend fun saveSubscription(sub: SubscriptionEntity): Long = dao.insertSubscription(sub)
    suspend fun deleteSubscription(sub: SubscriptionEntity) = dao.deleteSubscription(sub)

    suspend fun recordSubscriptionPayment(sub: SubscriptionEntity, currencyCode: String) {
        val allAccounts = dao.getAllAccounts()
        val acct = sub.accountId?.let { id -> allAccounts.firstOrNull { it.id == id } }
            ?: allAccounts.firstOrNull { !it.isArchived }
        if (acct != null) {
            val allTxs = dao.getAllTransactions()
            val err = FinanceCalculators.validateOutgoingBalance(
                account = acct,
                type = TransactionType.EXPENSE,
                amountSen = sub.amountSen,
                currencyCode = currencyCode,
                transactions = allTxs
            )
            if (err != null) {
                val avail = FinanceCalculators.computeAvailableBalanceSen(acct, allTxs)
                throw InsufficientBalanceException(acct.name, avail, sub.amountSen, currencyCode)
            }
            dao.insertTransaction(
                TransactionEntity(
                    amountSen = sub.amountSen,
                    currency = currencyCode,
                    type = TransactionType.EXPENSE,
                    categoryId = sub.categoryId,
                    accountId = acct.id,
                    merchant = sub.provider.ifBlank { sub.name },
                    timestamp = System.currentTimeMillis(),
                    notes = "Subscription payment: ${sub.name}",
                    tagsCsv = "subscription"
                )
            )
        }
        val nextDue = AdvancedFinanceCalculators.advanceNextPaymentDate(sub.nextPaymentMillis, sub.frequency, sub.customIntervalDays)
        dao.updateSubscription(sub.copy(nextPaymentMillis = nextDue))
    }

    // Recurring bills
    suspend fun saveBill(bill: RecurringBillEntity): Long = dao.insertRecurringBill(bill)
    suspend fun deleteBill(bill: RecurringBillEntity) = dao.deleteRecurringBill(bill)

    /**
     * Marks a recurring bill paid. Optionally creates a single linked transaction so
     * forecasts and ledgers never double-count the obligation.
     */
    suspend fun markBillPaid(
        bill: RecurringBillEntity,
        paidAmountSen: Long,
        currencyCode: String,
        recordTransaction: Boolean,
        advanceCycle: Boolean
    ) {
        val now = System.currentTimeMillis()
        var linkedTxId = bill.linkedTransactionId
        if (recordTransaction) {
            val allAccounts = dao.getAllAccounts()
            val acct = bill.accountId?.let { id -> allAccounts.firstOrNull { it.id == id } }
                ?: allAccounts.firstOrNull { !it.isArchived }
            if (acct != null) {
                val allTxs = dao.getAllTransactions()
                val err = FinanceCalculators.validateOutgoingBalance(
                    account = acct,
                    type = TransactionType.EXPENSE,
                    amountSen = paidAmountSen,
                    currencyCode = currencyCode,
                    transactions = allTxs
                )
                if (err != null) {
                    val avail = FinanceCalculators.computeAvailableBalanceSen(acct, allTxs)
                    throw InsufficientBalanceException(acct.name, avail, paidAmountSen, currencyCode)
                }
                linkedTxId = dao.insertTransaction(
                    TransactionEntity(
                        amountSen = paidAmountSen,
                        currency = currencyCode,
                        type = TransactionType.EXPENSE,
                        categoryId = bill.categoryId,
                        accountId = acct.id,
                        merchant = bill.name,
                        timestamp = now,
                        notes = "Recurring bill payment",
                        tagsCsv = "bill"
                    )
                )
            }
        }
        val nextDue = if (advanceCycle) {
            AdvancedFinanceCalculators.advanceNextPaymentDate(bill.dueDateMillis, bill.frequency, bill.customIntervalDays)
        } else bill.dueDateMillis
        dao.updateRecurringBill(
            bill.copy(
                dueDateMillis = nextDue,
                lastPaidMillis = now,
                lastPaidAmountSen = paidAmountSen,
                linkedTransactionId = linkedTxId
            )
        )
    }

    // Assets & Liabilities + history
    suspend fun saveAsset(asset: ManualAssetEntity, netWorthSnapshotSen: Long? = null): Long {
        val id = dao.insertManualAsset(asset.copy(updatedAt = System.currentTimeMillis()))
        dao.insertBalanceHistory(
            BalanceHistoryEntity(recordType = "ASSET", entityId = id, valueSen = asset.currentValueSen, note = asset.name)
        )
        netWorthSnapshotSen?.let {
            dao.insertBalanceHistory(BalanceHistoryEntity(recordType = "NET_WORTH", valueSen = it, note = "Updated ${asset.name}"))
        }
        return id
    }

    suspend fun deleteAsset(asset: ManualAssetEntity) = dao.deleteManualAsset(asset)

    suspend fun saveLiability(liability: ManualLiabilityEntity, netWorthSnapshotSen: Long? = null): Long {
        val id = dao.insertManualLiability(liability.copy(updatedAt = System.currentTimeMillis()))
        dao.insertBalanceHistory(
            BalanceHistoryEntity(recordType = "LIABILITY", entityId = id, valueSen = liability.balanceSen, note = liability.name)
        )
        netWorthSnapshotSen?.let {
            dao.insertBalanceHistory(BalanceHistoryEntity(recordType = "NET_WORTH", valueSen = it, note = "Updated ${liability.name}"))
        }
        return id
    }

    suspend fun recordDebtRepayment(liability: ManualLiabilityEntity, repaymentSen: Long) {
        val newBal = (liability.balanceSen - repaymentSen).coerceAtLeast(0L)
        dao.updateManualLiability(liability.copy(balanceSen = newBal, updatedAt = System.currentTimeMillis()))
        dao.insertBalanceHistory(
            BalanceHistoryEntity(recordType = "LIABILITY", entityId = liability.id, valueSen = newBal, note = "Repayment: ${liability.name}")
        )
    }

    suspend fun deleteLiability(liability: ManualLiabilityEntity) = dao.deleteManualLiability(liability)

    suspend fun recordNetWorthSnapshot(netWorthSen: Long, note: String = "Snapshot") {
        dao.insertBalanceHistory(BalanceHistoryEntity(recordType = "NET_WORTH", valueSen = netWorthSen, note = note))
    }

    suspend fun createSnapshot(): LedgerSnapshot = LedgerSnapshot(
        accounts = dao.getAllAccounts(),
        categories = dao.getAllCategories(),
        tags = dao.getAllTags(),
        transactions = dao.getAllTransactions(),
        budgets = dao.getAllBudgets(),
        goals = dao.getAllGoals(),
        contributions = dao.getAllContributions(),
        history = dao.getAllImportHistory(),
        rules = dao.getAllMerchantRules(),
        subscriptions = dao.getAllSubscriptions(),
        bills = dao.getAllRecurringBills(),
        assets = dao.getAllManualAssets(),
        liabilities = dao.getAllManualLiabilities(),
        balanceHistory = dao.getAllBalanceHistory()
    )

    suspend fun restoreSnapshot(snapshot: LedgerSnapshot) {
        dao.restoreSnapshotAtomic(
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            tags = snapshot.tags,
            transactions = snapshot.transactions,
            budgets = snapshot.budgets,
            goals = snapshot.goals,
            contributions = snapshot.contributions,
            history = snapshot.history,
            rules = snapshot.rules,
            subscriptions = snapshot.subscriptions,
            bills = snapshot.bills,
            assets = snapshot.assets,
            liabilities = snapshot.liabilities,
            balanceHistory = snapshot.balanceHistory
        )
    }

    suspend fun clearAllAndReseedCategories() {
        dao.clearAllFinancialData()
        dao.insertCategories(SakuDatabase.defaultCategories())
    }

    /**
     * Explicit, clearly-labeled optional demo workspace generator so users can explore Saku's
     * charts and Malaysian Ringgit analytics immediately. Stored as real Room DB records and
     * easily wiped anytime from Profile settings.
     */
    suspend fun loadDemoWorkspace(currencyCode: String = "MYR") {
        dao.clearAllFinancialData()
        dao.insertCategories(SakuDatabase.defaultCategories())
        val cats = dao.getAllCategories().associateBy { it.name }

        val maybankId = dao.insertAccount(
            AccountEntity(name = "Maybank Savings", type = AccountType.BANK, startingBalanceSen = 9_450_00L, currency = currencyCode, colorKey = "emerald", lastFour = "4821")
        )
        val cimbId = dao.insertAccount(
            AccountEntity(name = "CIMB Current", type = AccountType.BANK, startingBalanceSen = 4_950_00L, currency = currencyCode, colorKey = "slate", lastFour = "9014")
        )
        val tngId = dao.insertAccount(
            AccountEntity(name = "Touch 'n Go eWallet", type = AccountType.EWALLET, startingBalanceSen = 1_120_00L, currency = currencyCode, colorKey = "amber", lastFour = "7732")
        )
        val cashId = dao.insertAccount(
            AccountEntity(name = "Cash Wallet", type = AccountType.CASH, startingBalanceSen = 520_00L, currency = currencyCode, colorKey = "slate")
        )

        val now = Calendar.getInstance()
        fun tsForOffset(monthsBack: Int, day: Int, hour: Int, min: Int): Long {
            val c = (now.clone() as Calendar).apply {
                add(Calendar.MONTH, -monthsBack)
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, maxDay))
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
            }
            return c.timeInMillis
        }

        val currentDay = now.get(Calendar.DAY_OF_MONTH)
        val txs = mutableListOf<TransactionEntity>()

        // Past 3 months of realistic Malaysian Ringgit ledger history
        for (m in 3 downTo 1) {
            txs.add(TransactionEntity(amountSen = 4_000_00L, currency = currencyCode, type = TransactionType.INCOME, categoryId = cats["Salary"]?.id, accountId = maybankId, merchant = "Monthly Salary", timestamp = tsForOffset(m, 1, 9, 0)))
            txs.add(TransactionEntity(amountSen = 880_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Bills & Utilities"]?.id, accountId = cimbId, merchant = "Home Rent & TNB", timestamp = tsForOffset(m, 4, 10, 30)))
            txs.add(TransactionEntity(amountSen = (620 + m * 25) * 100L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Groceries"]?.id, accountId = maybankId, merchant = "Jaya Grocer Bangsar", timestamp = tsForOffset(m, 8, 18, 15)))
            txs.add(TransactionEntity(amountSen = (430 + m * 15) * 100L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Food & Dining"]?.id, accountId = tngId, merchant = "Village Park & Cafes", timestamp = tsForOffset(m, 12, 13, 0)))
            txs.add(TransactionEntity(amountSen = (220 + m * 10) * 100L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Transport"]?.id, accountId = tngId, merchant = "RapidKL & Petronas", timestamp = tsForOffset(m, 16, 8, 30)))
            txs.add(TransactionEntity(amountSen = (560 + m * 35) * 100L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Shopping & Personal"]?.id, accountId = cimbId, merchant = "Shopee Malaysia", timestamp = tsForOffset(m, 20, 21, 10)))
        }

        // Current month entries
        txs.add(TransactionEntity(amountSen = 4_000_00L, currency = currencyCode, type = TransactionType.INCOME, categoryId = cats["Salary"]?.id, accountId = maybankId, merchant = "Monthly Salary", timestamp = tsForOffset(0, 1, 9, 5), tagsCsv = "payroll"))
        txs.add(TransactionEntity(amountSen = 883_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Bills & Utilities"]?.id, accountId = cimbId, merchant = "Tenaga Nasional Berhad", timestamp = tsForOffset(0, 3.coerceAtMost(currentDay), 11, 20), tagsCsv = "utilities"))
        txs.add(TransactionEntity(amountSen = 725_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Shopping & Personal"]?.id, accountId = maybankId, merchant = "Uniqlo & Shopee", timestamp = tsForOffset(0, 6.coerceAtMost(currentDay), 15, 45), tagsCsv = "shopping"))
        txs.add(TransactionEntity(amountSen = 640_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Groceries"]?.id, accountId = maybankId, merchant = "Jaya Grocer Bangsar", timestamp = tsForOffset(0, 10.coerceAtMost(currentDay), 18, 30), tagsCsv = "groceries"))
        txs.add(TransactionEntity(amountSen = 160_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Transport"]?.id, accountId = tngId, merchant = "Petronas Jalan Ampang", timestamp = tsForOffset(0, 12.coerceAtMost(currentDay), 8, 25), tagsCsv = "fuel"))
        txs.add(TransactionEntity(amountSen = 360_50L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Food & Dining"]?.id, accountId = tngId, merchant = "Nasi Kandar & Kopi", timestamp = tsForOffset(0, 14.coerceAtMost(currentDay), 13, 15), tagsCsv = "dining"))
        txs.add(TransactionEntity(amountSen = 300_00L, currency = currencyCode, type = TransactionType.TRANSFER, accountId = maybankId, toAccountId = tngId, merchant = "Touch 'n Go Top-up", timestamp = tsForOffset(0, 15.coerceAtMost(currentDay), 9, 0)))
        txs.add(TransactionEntity(amountSen = 50_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Transport"]?.id, accountId = tngId, merchant = "RapidKL MRT Pass", timestamp = tsForOffset(0, currentDay, 8, 15), tagsCsv = "commute"))
        txs.add(TransactionEntity(amountSen = 24_50L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Food & Dining"]?.id, accountId = tngId, merchant = "Village Park Nasi Lemak", timestamp = tsForOffset(0, currentDay, 12, 40), notes = "Lunch with team after sprint review, paid via DuitNow QR.", tagsCsv = "lunch,damansara"))
        txs.add(TransactionEntity(amountSen = 70_00L, currency = currencyCode, type = TransactionType.EXPENSE, categoryId = cats["Coffee & Snacks"]?.id, accountId = cashId, merchant = "ZUS Coffee", timestamp = tsForOffset(0, (currentDay - 1).coerceAtLeast(1), 16, 10), tagsCsv = "coffee"))

        dao.insertTransactions(txs)

        // Tags
        listOf("lunch", "damansara", "groceries", "commute", "utilities", "payroll", "fuel", "coffee").forEach {
            dao.insertTag(TagEntity(name = it))
        }

        // Budgets for current and previous months
        val curMk = DateHelpers.currentMonthKey()
        val prevMk = DateHelpers.shiftMonthKey(curMk, -1)
        val prev2Mk = DateHelpers.shiftMonthKey(curMk, -2)

        listOf(curMk, prevMk, prev2Mk).forEach { mk ->
            dao.insertBudget(BudgetEntity(categoryId = null, monthKey = mk, limitSen = 3_100_00L, alertThresholdPercent = 80))
        }
        cats["Food & Dining"]?.id?.let { dao.insertBudget(BudgetEntity(categoryId = it, monthKey = curMk, limitSen = 500_00L, alertThresholdPercent = 75)) }
        cats["Transport"]?.id?.let { dao.insertBudget(BudgetEntity(categoryId = it, monthKey = curMk, limitSen = 300_00L, alertThresholdPercent = 80)) }
        cats["Groceries"]?.id?.let { dao.insertBudget(BudgetEntity(categoryId = it, monthKey = curMk, limitSen = 750_00L, alertThresholdPercent = 80)) }
        cats["Shopping & Personal"]?.id?.let { dao.insertBudget(BudgetEntity(categoryId = it, monthKey = curMk, limitSen = 650_00L, alertThresholdPercent = 80)) }

        // Savings Goals
        val emergencyId = dao.insertGoal(
            SavingsGoalEntity(name = "Emergency fund", targetSen = 3_000_00L, monthlyTargetSen = 350_00L, iconKey = "savings", colorKey = "emerald", isPriority = true)
        )
        val macId = dao.insertGoal(
            SavingsGoalEntity(name = "MacBook Air upgrade", targetSen = 5_200_00L, monthlyTargetSen = 400_00L, iconKey = "laptop", colorKey = "emerald", isPriority = false)
        )
        val kyotoId = dao.insertGoal(
            SavingsGoalEntity(name = "Kyoto autumn trip", targetSen = 6_000_00L, monthlyTargetSen = 400_00L, iconKey = "travel", colorKey = "amber", isPriority = false)
        )

        dao.insertContribution(GoalContributionEntity(goalId = emergencyId, amountSen = 1_950_00L, note = "Initial reserve allocation", timestamp = tsForOffset(1, 2, 10, 0)))
        dao.insertContribution(GoalContributionEntity(goalId = macId, amountSen = 3_800_00L, note = "Year-end tech fund", timestamp = tsForOffset(1, 15, 12, 0)))
        dao.insertContribution(GoalContributionEntity(goalId = kyotoId, amountSen = 2_400_00L, note = "Travel allocation", timestamp = tsForOffset(2, 5, 11, 0)))

        // Sample Subscriptions
        val dayMs = 86_400_000L
        val nowMs = System.currentTimeMillis()
        dao.insertSubscription(
            SubscriptionEntity(
                name = "Spotify Duo", provider = "Spotify", amountSen = 21_50L,
                frequency = BillingFrequency.MONTHLY, nextPaymentMillis = nowMs + 4L * dayMs,
                categoryId = cats["Subscriptions"]?.id, accountId = maybankId, status = SubscriptionStatus.ACTIVE
            )
        )
        dao.insertSubscription(
            SubscriptionEntity(
                name = "iCloud+ 200GB", provider = "Apple", amountSen = 11_90L,
                frequency = BillingFrequency.MONTHLY, nextPaymentMillis = nowMs + 11L * dayMs,
                categoryId = cats["Subscriptions"]?.id, accountId = cimbId, status = SubscriptionStatus.ACTIVE
            )
        )
        dao.insertSubscription(
            SubscriptionEntity(
                name = "YouTube Premium", provider = "Google", amountSen = 229_00L,
                frequency = BillingFrequency.YEARLY, nextPaymentMillis = nowMs + 95L * dayMs,
                categoryId = cats["Subscriptions"]?.id, accountId = maybankId, status = SubscriptionStatus.ACTIVE
            )
        )

        // Sample Recurring Bills
        dao.insertRecurringBill(
            RecurringBillEntity(
                name = "Unifi Home Fibre", amountSen = 139_00L,
                dueDateMillis = nowMs + 3L * dayMs, frequency = BillingFrequency.MONTHLY,
                categoryId = cats["Bills & Utilities"]?.id, accountId = cimbId
            )
        )
        dao.insertRecurringBill(
            RecurringBillEntity(
                name = "Apartment Rent", amountSen = 950_00L,
                dueDateMillis = nowMs + 10L * dayMs, frequency = BillingFrequency.MONTHLY,
                categoryId = cats["Home & Rent"]?.id, accountId = maybankId
            )
        )

        // Sample Manual Assets & Liabilities
        dao.insertManualAsset(
            ManualAssetEntity(name = "ASB Savings Fund", category = AssetCategory.INVESTMENT, currentValueSen = 18_500_00L, notes = "Manual annual dividend estimate")
        )
        dao.insertManualLiability(
            ManualLiabilityEntity(name = "PTPTN Education Loan", category = LiabilityCategory.LOAN, balanceSen = 12_400_00L, originalAmountSen = 24_000_00L, monthlyPaymentSen = 250_00L)
        )
        dao.insertBalanceHistory(BalanceHistoryEntity(recordType = "NET_WORTH", valueSen = 18_800_00L, note = "3 months ago", timestamp = tsForOffset(3, 28, 12, 0)))
        dao.insertBalanceHistory(BalanceHistoryEntity(recordType = "NET_WORTH", valueSen = 19_950_00L, note = "2 months ago", timestamp = tsForOffset(2, 28, 12, 0)))
        dao.insertBalanceHistory(BalanceHistoryEntity(recordType = "NET_WORTH", valueSen = 21_120_00L, note = "Last month", timestamp = tsForOffset(1, 28, 12, 0)))
    }
}
