package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.csv.CsvColumnMapping
import com.example.data.csv.CsvEngine
import com.example.data.csv.CsvPreviewRow
import com.example.data.csv.ParsedCsvDocument
import com.example.data.local.AccountEntity
import com.example.data.local.BalanceHistoryEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.GoalContributionEntity
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.ManualAssetEntity
import com.example.data.local.ManualLiabilityEntity
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.QuickTemplate
import com.example.data.local.RecurringBillEntity
import com.example.data.local.SakuDatabase
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TagEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.pdf.PdfStatementEngine
import com.example.data.repository.SakuRepository
import com.example.data.security.BackupCrypto
import com.example.domain.AccountBalanceSummary
import com.example.domain.AdvancedFinanceCalculators
import com.example.domain.BillsSummary
import com.example.domain.BudgetProgressItem
import com.example.domain.CategorySpendRow
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.FinancialObservation
import com.example.domain.ForecastResult
import com.example.domain.GoalProgressItem
import com.example.domain.HealthScoreBreakdown
import com.example.domain.InsufficientBalanceException
import com.example.domain.MerchantSpendRow
import com.example.domain.MonthlyCashFlowPoint
import com.example.domain.NetWorthSummary
import com.example.domain.SpendingPaceData
import com.example.domain.SubscriptionSummary
import com.example.notifications.SmartNotificationScheduler
import com.example.ui.theme.AppThemeMode
import com.example.widget.SakuQuickAddWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SakuUiState(
    val isLoading: Boolean = true,
    val prefs: UserPrefs = UserPrefs(),
    val selectedMonthKey: String = DateHelpers.currentMonthKey(),
    val accounts: List<AccountEntity> = emptyList(),
    val accountSummaries: List<AccountBalanceSummary> = emptyList(),
    val totalBalanceSen: Long = 0L,
    val monthIncomeSen: Long = 0L,
    val monthExpenseSen: Long = 0L,
    val monthNetSen: Long = 0L,
    val categories: List<CategoryEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val budgetProgress: List<BudgetProgressItem> = emptyList(),
    val overallBudgetSpentSen: Long = 0L,
    val overallBudgetLimitSen: Long = 0L,
    val goals: List<SavingsGoalEntity> = emptyList(),
    val goalProgress: List<GoalProgressItem> = emptyList(),
    val totalAllocatedGoalsSen: Long = 0L,
    val totalMonthlyGoalTargetSen: Long = 0L,
    val contributions: List<GoalContributionEntity> = emptyList(),
    val importHistory: List<ImportHistoryEntity> = emptyList(),
    val merchantRules: List<MerchantRuleEntity> = emptyList(),
    val spendingPace: SpendingPaceData? = null,
    val categoryBreakdown: List<CategorySpendRow> = emptyList(),
    val topMerchants: List<MerchantSpendRow> = emptyList(),
    val fourMonthSeries: List<MonthlyCashFlowPoint> = emptyList(),
    val sixMonthSeries: List<MonthlyCashFlowPoint> = emptyList(),
    val dailyHeatmap: Map<Int, Long> = emptyMap(),
    val observations: List<FinancialObservation> = emptyList(),
    val healthScore: HealthScoreBreakdown? = null,
    val keystoreAvailable: Boolean = false,
    // V2 Expansion State
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val subscriptionSummary: SubscriptionSummary? = null,
    val bills: List<RecurringBillEntity> = emptyList(),
    val billsSummary: BillsSummary? = null,
    val manualAssets: List<ManualAssetEntity> = emptyList(),
    val manualLiabilities: List<ManualLiabilityEntity> = emptyList(),
    val balanceHistory: List<BalanceHistoryEntity> = emptyList(),
    val netWorthSummary: NetWorthSummary? = null,
    val forecast: ForecastResult? = null
)

data class ImportUiState(
    val document: ParsedCsvDocument? = null,
    val targetAccountId: Long = 0L,
    val previewRows: List<CsvPreviewRow> = emptyList(),
    val error: String? = null,
    val message: String? = null,
    val isBusy: Boolean = false
)

private data class RawLedgerBundle(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val tags: List<TagEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val contributions: List<GoalContributionEntity>,
    val importHistory: List<ImportHistoryEntity>,
    val rules: List<MerchantRuleEntity>,
    val subscriptions: List<SubscriptionEntity>,
    val bills: List<RecurringBillEntity>,
    val assets: List<ManualAssetEntity>,
    val liabilities: List<ManualLiabilityEntity>,
    val balanceHistory: List<BalanceHistoryEntity>
)

class SakuViewModel(application: Application) : AndroidViewModel(application) {
    private val db = SakuDatabase.getInstance(application)
    val repo = SakuRepository(db.sakuDao())
    val prefsRepo = UserPreferencesRepository(application)

    private val _selectedMonthKey = MutableStateFlow(DateHelpers.currentMonthKey())
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage

    private val _amountsHidden = MutableStateFlow(false)
    val amountsHidden: StateFlow<Boolean> = _amountsHidden

    private val _lastDeletedTx = MutableStateFlow<TransactionEntity?>(null)
    val lastDeletedTx: StateFlow<TransactionEntity?> = _lastDeletedTx

    private val keystoreOk: Boolean = BackupCrypto.ensureKeystoreVaultKey()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repo.ensureDefaultCategories()
        }
    }

    private val v2LedgerFlow = combine(
        repo.subscriptions,
        repo.bills,
        repo.assets,
        repo.liabilities,
        repo.balanceHistory
    ) { sub, b, a, l, bh ->
        arrayOf(sub, b, a, l, bh)
    }

    private val rawLedgerFlow = combine(
        repo.accounts,
        repo.categories,
        repo.tags,
        repo.transactions,
        repo.budgets
    ) { a, c, t, tx, b ->
        arrayOf(a, c, t, tx, b)
    }.combine(
        combine(repo.goals, repo.contributions, repo.importHistory, repo.merchantRules) { g, gc, h, r ->
            arrayOf(g, gc, h, r)
        }
    ) { left, right ->
        left to right
    }.combine(v2LedgerFlow) { pair, v2 ->
        val left = pair.first
        val right = pair.second
        @Suppress("UNCHECKED_CAST")
        RawLedgerBundle(
            accounts = left[0] as List<AccountEntity>,
            categories = left[1] as List<CategoryEntity>,
            tags = left[2] as List<TagEntity>,
            transactions = left[3] as List<TransactionEntity>,
            budgets = left[4] as List<BudgetEntity>,
            goals = right[0] as List<SavingsGoalEntity>,
            contributions = right[1] as List<GoalContributionEntity>,
            importHistory = right[2] as List<ImportHistoryEntity>,
            rules = right[3] as List<MerchantRuleEntity>,
            subscriptions = v2[0] as List<SubscriptionEntity>,
            bills = v2[1] as List<RecurringBillEntity>,
            assets = v2[2] as List<ManualAssetEntity>,
            liabilities = v2[3] as List<ManualLiabilityEntity>,
            balanceHistory = v2[4] as List<BalanceHistoryEntity>
        )
    }

    val uiState: StateFlow<SakuUiState> = combine(
        prefsRepo.prefsFlow,
        _selectedMonthKey,
        rawLedgerFlow
    ) { prefs, monthKey, raw ->
        val summaries = FinanceCalculators.calculateAccountBalances(raw.accounts, raw.transactions, monthKey)
        val totalBalance = summaries.sumOf { it.currentBalanceSen }
        val (income, expense, net) = FinanceCalculators.calculatePeriodCashFlow(raw.transactions, monthKey)
        val budgetProgress = FinanceCalculators.calculateBudgetProgress(raw.budgets, raw.categories, raw.transactions, monthKey)
        val (overallSpent, overallLimit) = FinanceCalculators.calculateOverallBudget(raw.budgets, raw.transactions, monthKey)
        val goalProgress = FinanceCalculators.calculateGoalProgress(raw.goals, raw.contributions)
        val pace = FinanceCalculators.calculateSpendingPace(raw.transactions, monthKey)
        val catBreakdown = FinanceCalculators.calculateCategoryBreakdown(raw.categories, raw.transactions, monthKey)
        val merchants = FinanceCalculators.calculateTopMerchants(raw.transactions, monthKey)
        val fourMonth = FinanceCalculators.calculateMonthlySeries(raw.transactions, monthKey, 4)
        val sixMonth = FinanceCalculators.calculateMonthlySeries(raw.transactions, monthKey, 6)
        val heatmap = FinanceCalculators.calculateDailyHeatmap(raw.transactions, monthKey)
        val obs = FinanceCalculators.generateObservations(raw.transactions, budgetProgress, catBreakdown, monthKey, prefs.currencyCode)
        val health = FinanceCalculators.calculateHealthScore(totalBalance, income, expense, budgetProgress)

        val subSummary = AdvancedFinanceCalculators.calculateSubscriptionSummary(raw.subscriptions, raw.categories)
        val billsSummary = AdvancedFinanceCalculators.calculateBillsSummary(raw.bills, monthKey, raw.transactions)
        val netWorth = AdvancedFinanceCalculators.calculateNetWorth(summaries, raw.assets, raw.liabilities, raw.balanceHistory)
        val forecast = AdvancedFinanceCalculators.calculateForecast(
            totalBalanceSen = totalBalance,
            transactions = raw.transactions,
            categories = raw.categories,
            billsSummary = billsSummary,
            subscriptions = raw.subscriptions,
            goals = goalProgress,
            monthlyIncomeBaselineSen = prefs.monthlyIncomeBaselineSen,
            monthKey = monthKey,
            currencyCode = prefs.currencyCode
        )

        SakuUiState(
            isLoading = false,
            prefs = prefs,
            selectedMonthKey = monthKey,
            accounts = raw.accounts,
            accountSummaries = summaries,
            totalBalanceSen = totalBalance,
            monthIncomeSen = income,
            monthExpenseSen = expense,
            monthNetSen = net,
            categories = raw.categories,
            tags = raw.tags,
            transactions = raw.transactions,
            budgets = raw.budgets,
            budgetProgress = budgetProgress,
            overallBudgetSpentSen = overallSpent,
            overallBudgetLimitSen = overallLimit,
            goals = raw.goals,
            goalProgress = goalProgress,
            totalAllocatedGoalsSen = goalProgress.sumOf { it.savedSen },
            totalMonthlyGoalTargetSen = raw.goals.sumOf { it.monthlyTargetSen },
            contributions = raw.contributions,
            importHistory = raw.importHistory,
            merchantRules = raw.rules,
            spendingPace = pace,
            categoryBreakdown = catBreakdown,
            topMerchants = merchants,
            fourMonthSeries = fourMonth,
            sixMonthSeries = sixMonth,
            dailyHeatmap = heatmap,
            observations = obs,
            healthScore = health,
            keystoreAvailable = keystoreOk,
            subscriptions = raw.subscriptions,
            subscriptionSummary = subSummary,
            bills = raw.bills,
            billsSummary = billsSummary,
            manualAssets = raw.assets,
            manualLiabilities = raw.liabilities,
            balanceHistory = raw.balanceHistory,
            netWorthSummary = netWorth,
            forecast = forecast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SakuUiState()
    )

    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    fun toggleHideAmounts() { _amountsHidden.value = !_amountsHidden.value }
    fun clearLastDeletedTx() { _lastDeletedTx.value = null }

    fun unlockVault() { _isUnlocked.value = true }
    fun lockVault() { _isUnlocked.value = false }

    fun selectMonth(monthKey: String) { _selectedMonthKey.value = monthKey }
    fun shiftMonth(delta: Int) {
        _selectedMonthKey.value = DateHelpers.shiftMonthKey(_selectedMonthKey.value, delta)
    }

    // Preferences
    fun setCurrency(code: String) = viewModelScope.launch {
        prefsRepo.setCurrency(code)
        SakuQuickAddWidget.refreshAll(getApplication())
    }
    fun setDisplayName(name: String) = viewModelScope.launch { prefsRepo.setDisplayName(name) }
    fun setMonthStartDay(day: Int) = viewModelScope.launch { prefsRepo.setMonthStartDay(day) }
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setCompactDensity(compact: Boolean) = viewModelScope.launch { prefsRepo.setCompactDensity(compact) }
    fun updateWidgetVisibility(
        balance: Boolean? = null,
        pace: Boolean? = null,
        insight: Boolean? = null,
        budgets: Boolean? = null,
        recent: Boolean? = null,
        upcomingBills: Boolean? = null,
        subscriptions: Boolean? = null,
        netWorth: Boolean? = null,
        forecast: Boolean? = null,
        milestones: Boolean? = null
    ) = viewModelScope.launch {
        prefsRepo.updateWidgetVisibility(
            balance, pace, insight, budgets, recent,
            upcomingBills, subscriptions, netWorth, forecast, milestones
        )
    }

    fun updateNotificationPrefs(
        enabled: Boolean? = null,
        subscriptions: Boolean? = null,
        bills: Boolean? = null,
        budgets: Boolean? = null,
        goals: Boolean? = null,
        unusualSpend: Boolean? = null,
        hideAmounts: Boolean? = null
    ) = viewModelScope.launch {
        prefsRepo.updateNotificationPrefs(enabled, subscriptions, bills, budgets, goals, unusualSpend, hideAmounts)
        if (enabled != null) {
            SmartNotificationScheduler.syncSchedule(getApplication(), enabled)
            if (enabled) SmartNotificationScheduler.runCheckNow(getApplication())
        }
    }

    fun runSmartAlertsCheckNow() {
        SmartNotificationScheduler.runCheckNow(getApplication())
        showToast("Checking local alerts")
    }

    fun resetDashboardLayout() = viewModelScope.launch { prefsRepo.resetDashboardLayout() }
    fun setBudgetAlertPercent(pct: Int) = viewModelScope.launch { prefsRepo.setBudgetAlertPercent(pct) }
    fun setBackupReminderDays(days: Int) = viewModelScope.launch {
        prefsRepo.setBackupReminderDays(days)
        if (days > 0) {
            SmartNotificationScheduler.syncSchedule(getApplication(), uiState.value.prefs.notificationsEnabled)
        }
    }

    fun enableVaultLock(pin: String) = viewModelScope.launch {
        prefsRepo.setVaultLock(true, BackupCrypto.hashPin(pin))
        _isUnlocked.value = true
        SakuQuickAddWidget.refreshAll(getApplication())
        showToast("Vault PIN lock enabled")
    }

    fun disableVaultLock() = viewModelScope.launch {
        prefsRepo.setVaultLock(false)
        SakuQuickAddWidget.refreshAll(getApplication())
        showToast("Vault lock disabled")
    }

    // Onboarding completion
    fun completeOnboardingWithAccount(
        accountName: String,
        accountType: String,
        startingBalanceSen: Long,
        colorKey: String,
        monthlyIncomeSen: Long?,
        firstBudgetSen: Long?,
        savingsGoalTargetSen: Long?,
        includeBaselines: Boolean
    ) = viewModelScope.launch(Dispatchers.IO) {
        repo.ensureDefaultCategories()
        val currency = uiState.value.prefs.currencyCode
        val acct = AccountEntity(
            name = accountName.trim().ifEmpty { "Main Account" },
            type = accountType,
            startingBalanceSen = startingBalanceSen,
            currency = currency,
            colorKey = colorKey
        )
        repo.addAccount(acct)

        if (includeBaselines) {
            monthlyIncomeSen?.let { if (it > 0L) prefsRepo.setMonthlyIncomeBaseline(it) }
            val cats = repo.categories
            val curMk = DateHelpers.currentMonthKey()
            val allCats = db.sakuDao().getAllCategories()
            if (firstBudgetSen != null && firstBudgetSen > 0L) {
                val foodId = allCats.firstOrNull { it.name.contains("Food", ignoreCase = true) }?.id
                if (foodId != null) {
                    repo.saveBudget(
                        BudgetEntity(
                            categoryId = foodId,
                            monthKey = curMk,
                            limitSen = firstBudgetSen,
                            alertThresholdPercent = uiState.value.prefs.budgetAlertPercent
                        )
                    )
                }
            }
            if (savingsGoalTargetSen != null && savingsGoalTargetSen > 0L) {
                repo.saveGoal(
                    SavingsGoalEntity(
                        name = "Emergency fund",
                        targetSen = savingsGoalTargetSen,
                        monthlyTargetSen = (savingsGoalTargetSen / 10L).coerceAtLeast(100_00L),
                        iconKey = "savings",
                        colorKey = "emerald",
                        isPriority = true
                    )
                )
            }
        }
        prefsRepo.setSampleWorkspace(false)
        prefsRepo.setOnboardingCompleted(true)
        _isUnlocked.value = true
    }

    fun loadDemoWorkspaceAndEnter() = viewModelScope.launch(Dispatchers.IO) {
        repo.loadDemoWorkspace(uiState.value.prefs.currencyCode)
        prefsRepo.setSampleWorkspace(true)
        prefsRepo.setOnboardingCompleted(true)
        _isUnlocked.value = true
        SakuQuickAddWidget.refreshAll(getApplication())
        showToast("Demo workspace loaded (editable anytime)")
    }

    fun clearAllData() = viewModelScope.launch(Dispatchers.IO) {
        repo.clearAllAndReseedCategories()
        prefsRepo.setSampleWorkspace(false)
        SakuQuickAddWidget.refreshAll(getApplication())
        showToast("Local ledger cleared")
    }

    // Accounts
    fun saveAccount(account: AccountEntity) = viewModelScope.launch(Dispatchers.IO) {
        if (account.id == 0L) repo.addAccount(account) else repo.updateAccount(account)
        SakuQuickAddWidget.refreshAll(getApplication())
        showToast("Account saved")
    }

    fun archiveAccount(account: AccountEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.updateAccount(account.copy(isArchived = !account.isArchived))
        SakuQuickAddWidget.refreshAll(getApplication())
    }

    fun deleteAccount(account: AccountEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteAccount(account)
        SakuQuickAddWidget.refreshAll(getApplication())
        showToast("Account removed")
    }

    // Categories & Tags
    fun saveCategory(category: CategoryEntity) = viewModelScope.launch(Dispatchers.IO) {
        if (category.id == 0L) repo.addCategory(category) else repo.updateCategory(category)
        showToast("Category saved")
    }

    fun deleteCategory(category: CategoryEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteCategory(category)
    }

    fun addTag(name: String) = viewModelScope.launch(Dispatchers.IO) {
        repo.addTag(name)
    }

    fun deleteTag(tag: TagEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteTag(tag)
    }

    // Transactions
    fun suggestCategoryForMerchant(merchant: String, type: String): Long? {
        if (type == TransactionType.TRANSFER) return null
        val state = uiState.value
        val filteredCats = state.categories.filter { it.kind == type && !it.isArchived }
        return repo.matchCategoryByRules(merchant, state.merchantRules, filteredCats)
    }

    suspend fun findDuplicate(accountId: Long, amountSen: Long, timestamp: Long, excludeId: Long): TransactionEntity? =
        withContext(Dispatchers.IO) {
            repo.checkPotentialDuplicate(accountId, amountSen, timestamp, excludeId)
        }

    fun availableBalanceForAccount(accountId: Long, excludeTxId: Long = 0L): Long? {
        val state = uiState.value
        val account = state.accounts.firstOrNull { it.id == accountId } ?: return null
        return FinanceCalculators.computeAvailableBalanceSen(account, state.transactions, excludeTxId)
    }

    fun saveTransaction(tx: TransactionEntity, onDone: (Long) -> Unit = {}) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val id = repo.saveTransaction(tx)
            if (tx.type != TransactionType.TRANSFER) {
                prefsRepo.setLastUsedSelection(tx.accountId, tx.categoryId)
            } else {
                prefsRepo.setLastUsedSelection(tx.accountId, null)
            }
            SakuQuickAddWidget.refreshAll(getApplication())
            withContext(Dispatchers.Main) {
                showToast(if (tx.id == 0L) "Entry saved" else "Entry updated")
                onDone(id)
            }
        } catch (e: InsufficientBalanceException) {
            withContext(Dispatchers.Main) {
                showToast(e.message ?: "Insufficient balance")
            }
        }
    }

    fun saveSplitTransactions(parts: List<TransactionEntity>, onDone: () -> Unit = {}) = viewModelScope.launch(Dispatchers.IO) {
        try {
            repo.saveSplitTransactions(parts)
            parts.firstOrNull()?.let { first ->
                prefsRepo.setLastUsedSelection(first.accountId, first.categoryId)
            }
            SakuQuickAddWidget.refreshAll(getApplication())
            withContext(Dispatchers.Main) {
                showToast("Split saved (${parts.size} items)")
                onDone()
            }
        } catch (e: InsufficientBalanceException) {
            withContext(Dispatchers.Main) {
                showToast(e.message ?: "Insufficient balance")
            }
        }
    }

    fun saveQuickTemplate(template: QuickTemplate) = viewModelScope.launch {
        prefsRepo.saveQuickTemplate(template)
        showToast("Saved template \"${template.merchant}\"")
    }

    fun deleteQuickTemplate(id: String) = viewModelScope.launch {
        prefsRepo.deleteQuickTemplate(id)
        showToast("Template removed")
    }

    fun deleteTransaction(id: Long, onDone: () -> Unit = {}) = viewModelScope.launch(Dispatchers.IO) {
        val snapshot = uiState.value.transactions.firstOrNull { it.id == id }
        repo.deleteTransactionById(id)
        SakuQuickAddWidget.refreshAll(getApplication())
        withContext(Dispatchers.Main) {
            if (snapshot != null) {
                _lastDeletedTx.value = snapshot
            } else {
                showToast("Entry deleted")
            }
            onDone()
        }
    }

    fun undoDeleteTransaction() = viewModelScope.launch(Dispatchers.IO) {
        val tx = _lastDeletedTx.value ?: return@launch
        _lastDeletedTx.value = null
        try {
            repo.saveTransaction(tx.copy(id = 0L))
            SakuQuickAddWidget.refreshAll(getApplication())
            withContext(Dispatchers.Main) {
                showToast("Entry restored")
            }
        } catch (e: InsufficientBalanceException) {
            withContext(Dispatchers.Main) {
                showToast(e.message ?: "Could not restore entry")
            }
        }
    }

    fun duplicateTransaction(id: Long, onDone: (Long?) -> Unit = {}) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val newId = repo.duplicateTransaction(id)
            SakuQuickAddWidget.refreshAll(getApplication())
            withContext(Dispatchers.Main) {
                showToast("Entry duplicated")
                onDone(newId)
            }
        } catch (e: InsufficientBalanceException) {
            withContext(Dispatchers.Main) {
                showToast(e.message ?: "Insufficient balance to duplicate")
            }
        }
    }

    // Budgets
    fun saveBudget(budget: BudgetEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveBudget(budget)
        showToast("Budget saved")
    }

    fun deleteBudget(budget: BudgetEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteBudget(budget)
        showToast("Budget removed")
    }

    // Goals
    fun saveGoal(goal: SavingsGoalEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveGoal(goal)
        showToast("Goal saved")
    }

    fun deleteGoal(goal: SavingsGoalEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteGoal(goal)
        showToast("Goal deleted")
    }

    fun addGoalContribution(goalId: Long, amountSen: Long, note: String) = viewModelScope.launch(Dispatchers.IO) {
        repo.addGoalContribution(goalId, amountSen, note)
        showToast(if (amountSen >= 0L) "Contribution added" else "Withdrawal recorded")
    }

    // CSV Import & Export
    fun loadCsvFromUri(uri: Uri, fileName: String) = viewModelScope.launch(Dispatchers.IO) {
        _importState.value = _importState.value.copy(isBusy = true, error = null, message = null)
        try {
            val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open selected file.")
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val doc = CsvEngine.parseCsvText(text, fileName)
            if (doc.headers.isEmpty() || doc.rows.isEmpty()) {
                _importState.value = ImportUiState(error = "CSV file appears empty or missing data rows.")
                return@launch
            }
            val state = uiState.value
            val targetAcctId = state.accounts.firstOrNull { !it.isArchived }?.id ?: 0L
            val preview = CsvEngine.buildPreview(
                doc = doc,
                mapping = doc.mapping,
                targetAccountId = targetAcctId,
                existingTransactions = state.transactions,
                categories = state.categories,
                autoCategorize = { m -> repo.matchCategoryByRules(m, state.merchantRules, state.categories) }
            )
            _importState.value = ImportUiState(
                document = doc,
                targetAccountId = targetAcctId,
                previewRows = preview
            )
        } catch (e: Exception) {
            _importState.value = ImportUiState(error = e.message ?: "CSV parsing failed.")
        }
    }

    fun updateImportMapping(mapping: CsvColumnMapping, targetAccountId: Long = _importState.value.targetAccountId) {
        val doc = _importState.value.document ?: return
        val state = uiState.value
        val preview = CsvEngine.buildPreview(
            doc = doc,
            mapping = mapping,
            targetAccountId = targetAccountId,
            existingTransactions = state.transactions,
            categories = state.categories,
            autoCategorize = { m -> repo.matchCategoryByRules(m, state.merchantRules, state.categories) }
        )
        _importState.value = _importState.value.copy(
            document = doc.copy(mapping = mapping),
            targetAccountId = targetAccountId,
            previewRows = preview
        )
    }

    fun toggleIncludeDuplicate(rowIndex: Int, include: Boolean) {
        val updated = _importState.value.previewRows.map {
            if (it.rowIndex == rowIndex) it.copy(includeDuplicate = include) else it
        }
        _importState.value = _importState.value.copy(previewRows = updated)
    }

    fun commitCsvImport(onSuccess: () -> Unit = {}) = viewModelScope.launch(Dispatchers.IO) {
        val cur = _importState.value
        val doc = cur.document ?: return@launch
        if (cur.targetAccountId == 0L) {
            _importState.value = cur.copy(error = "Please create or select an account first.")
            return@launch
        }
        val currency = uiState.value.prefs.currencyCode
        val toInsert = mutableListOf<TransactionEntity>()
        var skipped = 0
        var failed = 0
        for (row in cur.previewRows) {
            when {
                row.error != null || row.timestamp == null || row.amountSen == null -> failed++
                row.isDuplicate && !row.includeDuplicate -> skipped++
                else -> {
                    toInsert.add(
                        TransactionEntity(
                            amountSen = row.amountSen,
                            currency = currency,
                            type = row.type,
                            categoryId = row.suggestedCategoryId,
                            accountId = cur.targetAccountId,
                            merchant = row.merchant,
                            timestamp = row.timestamp,
                            notes = "Imported from ${doc.fileName}"
                        )
                    )
                }
            }
        }
        repo.importTransactionsAtomic(toInsert, doc.fileName, cur.targetAccountId, skipped, failed)
        SakuQuickAddWidget.refreshAll(getApplication())
        _importState.value = ImportUiState(message = "Imported ${toInsert.size} entries ($skipped skipped, $failed failed).")
        withContext(Dispatchers.Main) {
            showToast("Imported ${toInsert.size} transactions")
            onSuccess()
        }
    }

    fun clearImportState() {
        _importState.value = ImportUiState()
    }

    fun exportCsvToUri(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val state = uiState.value
            val csv = CsvEngine.exportTransactionsCsv(state.transactions, state.accounts, state.categories)
            val os = getApplication<Application>().contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open output location.")
            os.bufferedWriter(Charsets.UTF_8).use { it.write(csv) }
            showToast("Exported ${state.transactions.size} entries to CSV")
        } catch (e: Exception) {
            showToast("CSV export failed: ${e.message}")
        }
    }

    // Encrypted AES-256-GCM Backups
    fun exportEncryptedBackupToUri(uri: Uri, password: String) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val snapshot = repo.createSnapshot()
            val encrypted = BackupCrypto.encryptSnapshot(snapshot, password)
            val os = getApplication<Application>().contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open backup destination.")
            os.bufferedWriter(Charsets.UTF_8).use { it.write(encrypted) }
            prefsRepo.setLastBackupTimestamp(System.currentTimeMillis())
            showToast("Encrypted backup saved")
        } catch (e: Exception) {
            showToast("Backup failed: ${e.message}")
        }
    }

    // ==================== V2: SUBSCRIPTIONS, BILLS, NET WORTH & PDF IMPORT ====================

    fun saveSubscription(sub: SubscriptionEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveSubscription(sub)
        showToast("Subscription saved")
    }

    fun deleteSubscription(sub: SubscriptionEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteSubscription(sub)
        showToast("Subscription removed")
    }

    fun recordSubscriptionPayment(sub: SubscriptionEntity) = viewModelScope.launch(Dispatchers.IO) {
        try {
            repo.recordSubscriptionPayment(sub, uiState.value.prefs.currencyCode)
            SakuQuickAddWidget.refreshAll(getApplication())
            showToast("Payment logged & next cycle updated")
        } catch (e: InsufficientBalanceException) {
            showToast(e.message ?: "Insufficient balance")
        }
    }

    fun saveBill(bill: RecurringBillEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.saveBill(bill)
        showToast("Bill saved")
    }

    fun deleteBill(bill: RecurringBillEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteBill(bill)
        showToast("Bill removed")
    }

    fun markBillPaid(bill: RecurringBillEntity, amountSen: Long, recordTx: Boolean, advanceCycle: Boolean) =
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repo.markBillPaid(bill, amountSen, uiState.value.prefs.currencyCode, recordTx, advanceCycle)
                if (recordTx) SakuQuickAddWidget.refreshAll(getApplication())
                showToast(if (recordTx) "Bill paid & logged (no duplicate)" else "Bill marked paid")
            } catch (e: InsufficientBalanceException) {
                showToast(e.message ?: "Insufficient balance")
            }
        }

    fun saveManualAsset(asset: ManualAssetEntity) = viewModelScope.launch(Dispatchers.IO) {
        val nw = uiState.value.netWorthSummary?.netWorthSen
        repo.saveAsset(asset, nw)
        showToast("Asset saved")
    }

    fun deleteManualAsset(asset: ManualAssetEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteAsset(asset)
        showToast("Asset removed")
    }

    fun saveManualLiability(liability: ManualLiabilityEntity) = viewModelScope.launch(Dispatchers.IO) {
        val nw = uiState.value.netWorthSummary?.netWorthSen
        repo.saveLiability(liability, nw)
        showToast("Liability saved")
    }

    fun recordDebtRepayment(liability: ManualLiabilityEntity, repaymentSen: Long) = viewModelScope.launch(Dispatchers.IO) {
        repo.recordDebtRepayment(liability, repaymentSen)
        showToast("Repayment recorded")
    }

    fun deleteManualLiability(liability: ManualLiabilityEntity) = viewModelScope.launch(Dispatchers.IO) {
        repo.deleteLiability(liability)
        showToast("Liability removed")
    }

    fun recordNetWorthSnapshot() = viewModelScope.launch(Dispatchers.IO) {
        val nw = uiState.value.netWorthSummary?.netWorthSen ?: return@launch
        repo.recordNetWorthSnapshot(nw, "Manual snapshot")
        showToast("Net worth snapshot recorded")
    }

    fun loadPdfFromUri(uri: Uri, fileName: String) = viewModelScope.launch(Dispatchers.IO) {
        _importState.value = _importState.value.copy(isBusy = true, error = null, message = null)
        val outcome = PdfStatementEngine.extractStatementFromUri(getApplication(), uri, fileName)
        if (outcome.document == null) {
            _importState.value = ImportUiState(error = outcome.error ?: "Could not parse PDF statement.")
            return@launch
        }
        val doc = outcome.document
        val state = uiState.value
        val targetAcctId = state.accounts.firstOrNull { !it.isArchived }?.id ?: 0L
        val preview = CsvEngine.buildPreview(
            doc = doc,
            mapping = doc.mapping,
            targetAccountId = targetAcctId,
            existingTransactions = state.transactions,
            categories = state.categories,
            autoCategorize = { m -> repo.matchCategoryByRules(m, state.merchantRules, state.categories) }
        )
        val modeNote = if (outcome.usedOcrFallback) "Scanned PDF read via on-device OCR" else "Digital PDF parsed locally"
        _importState.value = ImportUiState(
            document = doc,
            targetAccountId = targetAcctId,
            previewRows = preview,
            message = "$modeNote · ${doc.rows.size} rows found."
        )
    }

    fun restoreEncryptedBackupFromUri(uri: Uri, password: String, onDone: () -> Unit = {}) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open backup file.")
            val content = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val snapshot = BackupCrypto.decryptSnapshot(content, password)
            repo.restoreSnapshot(snapshot)
            prefsRepo.setOnboardingCompleted(true)
            prefsRepo.setSampleWorkspace(false)
            _isUnlocked.value = true
            SakuQuickAddWidget.refreshAll(getApplication())
            withContext(Dispatchers.Main) {
                showToast("Restored ${snapshot.transactions.size} entries from encrypted backup")
                onDone()
            }
        } catch (e: Exception) {
            showToast("Restore failed: ${e.message ?: "Wrong password or invalid file."}")
        }
    }
}
