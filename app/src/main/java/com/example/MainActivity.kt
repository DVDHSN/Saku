package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionType
import com.example.ui.SakuViewModel
import com.example.widget.SakuQuickAddWidget
import com.example.ui.components.PrimaryDestination
import com.example.ui.components.SakuBottomNav
import com.example.ui.components.SakuQuickAddFab
import com.example.ui.screens.AccountsOverviewScreen
import com.example.ui.screens.AddTransactionScreen
import com.example.ui.screens.BudgetManagementScreen
import com.example.ui.screens.CreateAccountScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinancialPreferencesScreen
import com.example.ui.screens.ImportCentreScreen
import com.example.ui.screens.InsightsOverviewScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SpendingAnalysisScreen
import com.example.ui.screens.SupportingStatesScreen
import com.example.ui.screens.TransactionDetailsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.screens.VaultLockScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.ForecastScreen
import com.example.ui.screens.NetWorthScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.SakuAppTheme

private object SakuRoutes {
    const val WELCOME = "welcome"
    const val ONBOARDING_PREFS = "onboarding_prefs"
    const val ONBOARDING_CREATE = "onboarding_create"
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val ACCOUNTS = "accounts"
    const val NET_WORTH = "net_worth"
    const val CREATE_ACCOUNT = "create_account"
    const val ADD_TX = "add_tx"
    const val ADD_TX_TYPED = "add_tx?type={type}"
    const val EDIT_TX = "add_tx/{txId}"
    const val TX_DETAIL = "tx_detail/{txId}"
    const val IMPORT = "import"
    const val INSIGHTS = "insights"
    const val SPENDING = "spending"
    const val TRENDS = "trends"
    const val FORECAST = "forecast"
    const val PLANNING = "planning"
    const val GOALS = "goals"
    const val BILLS = "bills"
    const val SUBS = "subs"
    const val PROFILE = "profile"
    const val STATES = "states"
}

class MainActivity : ComponentActivity() {
    private val viewModel: SakuViewModel by viewModels()
    private val pendingQuickAddType = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureQuickAddIntent(intent)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
            val importState by viewModel.importState.collectAsStateWithLifecycle()
            val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
            val quickAddType by pendingQuickAddType

            SakuAppTheme(themeMode = state.prefs.themeMode) {
                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    state.prefs.onboardingCompleted && state.prefs.vaultLockEnabled && !isUnlocked -> {
                        VaultLockScreen(
                            storedPinHash = state.prefs.vaultPinHash,
                            onUnlocked = { viewModel.unlockVault() }
                        )
                    }

                    else -> {
                        SakuAppRoot(
                            viewModel = viewModel,
                            state = state,
                            importState = importState,
                            toastMessage = toastMessage,
                            pendingQuickAddType = quickAddType,
                            onConsumeQuickAddType = { pendingQuickAddType.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureQuickAddIntent(intent)
    }

    private fun captureQuickAddIntent(intent: Intent?) {
        val type = intent?.getStringExtra(SakuQuickAddWidget.EXTRA_QUICK_ADD_TYPE)
        if (!type.isNullOrBlank()) {
            pendingQuickAddType.value = type
            intent.removeExtra(SakuQuickAddWidget.EXTRA_QUICK_ADD_TYPE)
        }
    }
}

@Composable
private fun SakuAppRoot(
    viewModel: SakuViewModel,
    state: com.example.ui.SakuUiState,
    importState: com.example.ui.ImportUiState,
    toastMessage: String?,
    pendingQuickAddType: String?,
    onConsumeQuickAddType: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ""
    val snackbarHostState = remember { SnackbarHostState() }
    val amountsHidden by viewModel.amountsHidden.collectAsStateWithLifecycle()
    val lastDeletedTx by viewModel.lastDeletedTx.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage)
            viewModel.clearToast()
        }
    }

    LaunchedEffect(lastDeletedTx) {
        val deleted = lastDeletedTx ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Deleted ${deleted.merchant}",
            actionLabel = "Undo",
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoDeleteTransaction()
        } else {
            viewModel.clearLastDeletedTx()
        }
    }

    LaunchedEffect(pendingQuickAddType, state.prefs.onboardingCompleted) {
        if (!pendingQuickAddType.isNullOrBlank() && state.prefs.onboardingCompleted) {
            navController.navigate("add_tx?type=$pendingQuickAddType") {
                launchSingleTop = true
            }
            onConsumeQuickAddType()
        }
    }

    val startDestination = remember {
        if (state.prefs.onboardingCompleted) SakuRoutes.HOME else SakuRoutes.WELCOME
    }

    val primaryRoutes = remember {
        setOf(
            SakuRoutes.HOME,
            SakuRoutes.ACTIVITY,
            SakuRoutes.ACCOUNTS,
            SakuRoutes.NET_WORTH,
            SakuRoutes.INSIGHTS,
            SakuRoutes.SPENDING,
            SakuRoutes.TRENDS,
            SakuRoutes.FORECAST,
            SakuRoutes.PLANNING,
            SakuRoutes.GOALS,
            SakuRoutes.BILLS,
            SakuRoutes.SUBS
        )
    }
    val showChrome = currentRoute in primaryRoutes

    fun navigateToPrimary(dest: PrimaryDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateInsightsTab(tabIndex: Int) {
        val target = when (tabIndex) {
            1 -> SakuRoutes.SPENDING
            2 -> SakuRoutes.TRENDS
            3 -> SakuRoutes.FORECAST
            else -> SakuRoutes.INSIGHTS
        }
        navController.navigate(target) {
            launchSingleTop = true
            popUpTo(SakuRoutes.INSIGHTS) { inclusive = (tabIndex == 0) }
        }
    }

    fun navigatePlanningTab(tabIndex: Int) {
        val target = when (tabIndex) {
            1 -> SakuRoutes.GOALS
            2 -> SakuRoutes.BILLS
            3 -> SakuRoutes.SUBS
            else -> SakuRoutes.PLANNING
        }
        navController.navigate(target) {
            launchSingleTop = true
            popUpTo(SakuRoutes.PLANNING) { inclusive = (tabIndex == 0) }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = { fadeIn(animationSpec = tween(180)) },
                exitTransition = { fadeOut(animationSpec = tween(150)) },
                popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                popExitTransition = { fadeOut(animationSpec = tween(150)) },
                modifier = Modifier.fillMaxSize()
            ) {
            // 01 — Welcome
            composable(SakuRoutes.WELCOME) {
                WelcomeScreen(
                    onGetStarted = { navController.navigate(SakuRoutes.ONBOARDING_PREFS) },
                    onRestoreBackup = { navController.navigate(SakuRoutes.IMPORT) },
                    onLoadDemoWorkspace = {
                        viewModel.loadDemoWorkspaceAndEnter()
                        navController.navigate(SakuRoutes.HOME) {
                            popUpTo(SakuRoutes.WELCOME) { inclusive = true }
                        }
                    }
                )
            }

            // 02 — Financial Preferences
            composable(SakuRoutes.ONBOARDING_PREFS) {
                FinancialPreferencesScreen(
                    selectedCurrency = state.prefs.currencyCode,
                    monthStartDay = state.prefs.monthStartDay,
                    themeMode = state.prefs.themeMode,
                    onCurrencyChange = { viewModel.setCurrency(it) },
                    onMonthStartDayChange = { viewModel.setMonthStartDay(it) },
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onBack = { navController.popBackStack() },
                    onContinue = { navController.navigate(SakuRoutes.ONBOARDING_CREATE) }
                )
            }

            // 03 — Create First Account & Baselines
            composable(SakuRoutes.ONBOARDING_CREATE) {
                CreateAccountScreen(
                    currencyCode = state.prefs.currencyCode,
                    isStandaloneCreate = false,
                    onBack = { navController.popBackStack() },
                    onCreate = { name, type, startBal, colorKey, monthlyInc, firstBudget, goalTarget, includeBaselines ->
                        viewModel.completeOnboardingWithAccount(
                            accountName = name,
                            accountType = type,
                            startingBalanceSen = startBal,
                            colorKey = colorKey,
                            monthlyIncomeSen = monthlyInc,
                            firstBudgetSen = firstBudget,
                            savingsGoalTargetSen = goalTarget,
                            includeBaselines = includeBaselines
                        )
                        navController.navigate(SakuRoutes.HOME) {
                            popUpTo(SakuRoutes.WELCOME) { inclusive = true }
                        }
                    }
                )
            }

            // Standalone New Account
            composable(SakuRoutes.CREATE_ACCOUNT) {
                CreateAccountScreen(
                    currencyCode = state.prefs.currencyCode,
                    isStandaloneCreate = true,
                    onBack = { navController.popBackStack() },
                    onCreate = { name, type, startBal, colorKey, _, _, _, _ ->
                        viewModel.saveAccount(
                            AccountEntity(
                                name = name,
                                type = type,
                                startingBalanceSen = startBal,
                                currency = state.prefs.currencyCode,
                                colorKey = colorKey
                            )
                        )
                        navController.popBackStack()
                    }
                )
            }

            // 04 — Main Dashboard
            composable(SakuRoutes.HOME) {
                DashboardScreen(
                    state = state,
                    onOpenAccounts = { navController.navigate(SakuRoutes.ACCOUNTS) },
                    onOpenActivity = { navigateToPrimary(PrimaryDestination.ACTIVITY) },
                    onOpenBudgets = { navigateToPrimary(PrimaryDestination.PLANNING) },
                    onOpenGoals = { navController.navigate(SakuRoutes.GOALS) },
                    onOpenBills = { navigatePlanningTab(2) },
                    onOpenSubs = { navigatePlanningTab(3) },
                    onOpenNetWorth = { navController.navigate(SakuRoutes.NET_WORTH) },
                    onOpenForecast = { navigateInsightsTab(3) },
                    onOpenBackup = { navController.navigate(SakuRoutes.IMPORT) },
                    onOpenSettings = { navController.navigate(SakuRoutes.PROFILE) },
                    onOpenTransaction = { id -> navController.navigate("tx_detail/$id") },
                    onSetDensity = { viewModel.setCompactDensity(it) },
                    onToggleWidget = { b, p, i, bg, r, ub, sub, nw, fc, ms ->
                        viewModel.updateWidgetVisibility(b, p, i, bg, r, ub, sub, nw, fc, ms)
                    },
                    onResetLayout = { viewModel.resetDashboardLayout() },
                    onLoadSampleWorkspace = { viewModel.loadDemoWorkspaceAndEnter() },
                    amountsHidden = amountsHidden,
                    onToggleHideAmounts = { viewModel.toggleHideAmounts() }
                )
            }

            // 05 — Transaction History
            composable(SakuRoutes.ACTIVITY) {
                TransactionHistoryScreen(
                    state = state,
                    onShiftMonth = { viewModel.shiftMonth(it) },
                    onOpenAccounts = { navController.navigate(SakuRoutes.ACCOUNTS) },
                    onOpenImport = { navController.navigate(SakuRoutes.IMPORT) },
                    onOpenTransaction = { id -> navController.navigate("tx_detail/$id") },
                    amountsHidden = amountsHidden
                )
            }

            // 06 — Add Transaction (supports widget deep-link type)
            composable(
                route = SakuRoutes.ADD_TX_TYPED,
                arguments = listOf(
                    navArgument("type") {
                        type = NavType.StringType
                        defaultValue = TransactionType.EXPENSE
                    }
                )
            ) { entry ->
                val initialType = entry.arguments?.getString("type") ?: TransactionType.EXPENSE
                AddTransactionScreen(
                    currencyCode = state.prefs.currencyCode,
                    accounts = state.accounts,
                    categories = state.categories,
                    existingTransaction = null,
                    initialType = initialType,
                    defaultAccountId = state.prefs.lastAccountId,
                    defaultCategoryId = state.prefs.lastCategoryId.takeIf { it > 0L },
                    recentTransactions = state.transactions,
                    savedTemplates = state.prefs.quickTemplates,
                    onSaveTemplate = { viewModel.saveQuickTemplate(it) },
                    onDeleteTemplate = { viewModel.deleteQuickTemplate(it) },
                    availableBalanceFor = { acctId -> viewModel.availableBalanceForAccount(acctId) },
                    suggestCategory = { merchant, type -> viewModel.suggestCategoryForMerchant(merchant, type) },
                    checkDuplicate = { a, amt, ts, ex -> viewModel.findDuplicate(a, amt, ts, ex) },
                    onSave = { tx ->
                        viewModel.saveTransaction(tx) {
                            navController.popBackStack()
                        }
                    },
                    onSaveSplit = { parts ->
                        viewModel.saveSplitTransactions(parts) {
                            navController.popBackStack()
                        }
                    },
                    onClose = { navController.popBackStack() }
                )
            }

            // Edit Transaction
            composable(
                route = SakuRoutes.EDIT_TX,
                arguments = listOf(navArgument("txId") { type = NavType.LongType })
            ) { entry ->
                val txId = entry.arguments?.getLong("txId") ?: 0L
                val existing = state.transactions.firstOrNull { it.id == txId }
                AddTransactionScreen(
                    currencyCode = state.prefs.currencyCode,
                    accounts = state.accounts,
                    categories = state.categories,
                    existingTransaction = existing,
                    availableBalanceFor = { acctId -> viewModel.availableBalanceForAccount(acctId, excludeTxId = txId) },
                    suggestCategory = { merchant, type -> viewModel.suggestCategoryForMerchant(merchant, type) },
                    checkDuplicate = { a, amt, ts, ex -> viewModel.findDuplicate(a, amt, ts, ex) },
                    onSave = { tx ->
                        viewModel.saveTransaction(tx) {
                            navController.popBackStack()
                        }
                    },
                    onClose = { navController.popBackStack() }
                )
            }

            // 07 — Transaction Details
            composable(
                route = SakuRoutes.TX_DETAIL,
                arguments = listOf(navArgument("txId") { type = NavType.LongType })
            ) { entry ->
                val txId = entry.arguments?.getLong("txId") ?: 0L
                val tx = state.transactions.firstOrNull { it.id == txId }
                if (tx != null) {
                    TransactionDetailsScreen(
                        tx = tx,
                        state = state,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("add_tx/${tx.id}") },
                        onDuplicate = {
                            viewModel.duplicateTransaction(tx.id) { newId ->
                                if (newId != null) {
                                    navController.navigate("tx_detail/$newId") {
                                        popUpTo("tx_detail/${tx.id}") { inclusive = true }
                                    }
                                }
                            }
                        },
                        onDelete = {
                            viewModel.deleteTransaction(tx.id) {
                                navController.popBackStack()
                            }
                        },
                        onClearReceipt = {
                            viewModel.saveTransaction(tx.copy(receiptPath = null, receiptItemsSummary = null))
                        }
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }

            // 08 — Accounts & Details
            composable(SakuRoutes.ACCOUNTS) {
                AccountsOverviewScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenNetWorth = { navController.navigate(SakuRoutes.NET_WORTH) { launchSingleTop = true } },
                    onNewAccount = { navController.navigate(SakuRoutes.CREATE_ACCOUNT) },
                    onUpdateAccount = { viewModel.saveAccount(it) },
                    onDeleteAccount = { viewModel.deleteAccount(it) },
                    onOpenTransaction = { id -> navController.navigate("tx_detail/$id") }
                )
            }

            // Net Worth & Debt Tracking
            composable(SakuRoutes.NET_WORTH) {
                NetWorthScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenAccounts = {
                        navController.navigate(SakuRoutes.ACCOUNTS) {
                            launchSingleTop = true
                            popUpTo(SakuRoutes.ACCOUNTS) { inclusive = true }
                        }
                    },
                    onSaveAsset = { viewModel.saveManualAsset(it) },
                    onDeleteAsset = { viewModel.deleteManualAsset(it) },
                    onSaveLiability = { viewModel.saveManualLiability(it) },
                    onDeleteLiability = { viewModel.deleteManualLiability(it) },
                    onRecordRepayment = { liab, amt -> viewModel.recordDebtRepayment(liab, amt) },
                    onRecordSnapshot = { viewModel.recordNetWorthSnapshot() }
                )
            }

            // 09 — Import Centre & Encrypted Backups
            composable(SakuRoutes.IMPORT) {
                ImportCentreScreen(
                    state = state,
                    importState = importState,
                    onBack = { navController.popBackStack() },
                    onLoadCsv = { uri, fileName -> viewModel.loadCsvFromUri(uri, fileName) },
                    onLoadPdf = { uri, fileName -> viewModel.loadPdfFromUri(uri, fileName) },
                    onSelectAccount = { acctId ->
                        val doc = importState.document
                        if (doc != null) viewModel.updateImportMapping(doc.mapping, acctId)
                    },
                    onToggleIncludeDuplicate = { idx, include -> viewModel.toggleIncludeDuplicate(idx, include) },
                    onCommitImport = { viewModel.commitCsvImport() },
                    onExportCsv = { uri -> viewModel.exportCsvToUri(uri) },
                    onExportEncryptedBackup = { uri, pwd -> viewModel.exportEncryptedBackupToUri(uri, pwd) },
                    onRestoreEncryptedBackup = { uri, pwd ->
                        viewModel.restoreEncryptedBackupFromUri(uri, pwd) {
                            navController.navigate(SakuRoutes.HOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                )
            }

            // 10 — Insights Overview
            composable(SakuRoutes.INSIGHTS) {
                InsightsOverviewScreen(
                    state = state,
                    onShiftMonth = { viewModel.shiftMonth(it) },
                    onNavigateTab = { navigateInsightsTab(it) },
                    onOpenAddTransaction = { navController.navigate(SakuRoutes.ADD_TX) }
                )
            }

            // 11 — Spending Analysis
            composable(SakuRoutes.SPENDING) {
                SpendingAnalysisScreen(
                    state = state,
                    onShiftMonth = { viewModel.shiftMonth(it) },
                    onNavigateTab = { navigateInsightsTab(it) },
                    onOpenTransaction = { id -> navController.navigate("tx_detail/$id") }
                )
            }

            // 12 — Trends & Comparisons
            composable(SakuRoutes.TRENDS) {
                TrendsScreen(
                    state = state,
                    onShiftMonth = { viewModel.shiftMonth(it) },
                    onNavigateTab = { navigateInsightsTab(it) }
                )
            }

            // Deterministic Forecasting
            composable(SakuRoutes.FORECAST) {
                ForecastScreen(
                    state = state,
                    onNavigateTab = { navigateInsightsTab(it) }
                )
            }

            // 13 — Budgets
            composable(SakuRoutes.PLANNING) {
                BudgetManagementScreen(
                    state = state,
                    onShiftMonth = { viewModel.shiftMonth(it) },
                    onSelectTab = { navigatePlanningTab(it) },
                    onSaveBudget = { viewModel.saveBudget(it) },
                    onDeleteBudget = { viewModel.deleteBudget(it) }
                )
            }

            // 14 — Savings Goals
            composable(SakuRoutes.GOALS) {
                SavingsGoalsScreen(
                    state = state,
                    onSelectTab = { navigatePlanningTab(it) },
                    onSaveGoal = { viewModel.saveGoal(it) },
                    onDeleteGoal = { viewModel.deleteGoal(it) },
                    onAddContribution = { gId, amt, note -> viewModel.addGoalContribution(gId, amt, note) }
                )
            }

            // Recurring Bills
            composable(SakuRoutes.BILLS) {
                BillsScreen(
                    state = state,
                    onSelectTab = { navigatePlanningTab(it) },
                    onSaveBill = { viewModel.saveBill(it) },
                    onDeleteBill = { viewModel.deleteBill(it) },
                    onMarkBillPaid = { bill, amt, logTx, advance -> viewModel.markBillPaid(bill, amt, logTx, advance) }
                )
            }

            // Subscriptions
            composable(SakuRoutes.SUBS) {
                SubscriptionsScreen(
                    state = state,
                    onSelectTab = { navigatePlanningTab(it) },
                    onSaveSubscription = { viewModel.saveSubscription(it) },
                    onDeleteSubscription = { viewModel.deleteSubscription(it) },
                    onRecordPayment = { viewModel.recordSubscriptionPayment(it) }
                )
            }

            // 15 — Settings (formerly Profile)
            composable(SakuRoutes.PROFILE) {
                ProfileSettingsScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenImportCentre = { navController.navigate(SakuRoutes.IMPORT) },
                    onOpenSupportingStates = { navController.navigate(SakuRoutes.STATES) },
                    onSetDisplayName = { viewModel.setDisplayName(it) },
                    onSetCurrency = { viewModel.setCurrency(it) },
                    onSetThemeMode = { viewModel.setThemeMode(it) },
                    onSetBudgetAlertPercent = { viewModel.setBudgetAlertPercent(it) },
                    onSetMonthStartDay = { viewModel.setMonthStartDay(it) },
                    onSetBackupReminderDays = { viewModel.setBackupReminderDays(it) },
                    onUpdateNotificationPrefs = { en, sub, b, bg, g, us, hide ->
                        viewModel.updateNotificationPrefs(en, sub, b, bg, g, us, hide)
                    },
                    onCheckAlertsNow = { viewModel.runSmartAlertsCheckNow() },
                    onEnablePinLock = { viewModel.enableVaultLock(it) },
                    onDisablePinLock = { viewModel.disableVaultLock() },
                    onSaveCategory = { viewModel.saveCategory(it) },
                    onDeleteCategory = { viewModel.deleteCategory(it) },
                    onAddTag = { viewModel.addTag(it) },
                    onDeleteTag = { viewModel.deleteTag(it) },
                    onExportCsv = { viewModel.exportCsvToUri(it) },
                    onLoadDemoWorkspace = { viewModel.loadDemoWorkspaceAndEnter() },
                    onClearAllData = { viewModel.clearAllData() }
                )
            }

            // 16 — Supporting States & Dialogs
            composable(SakuRoutes.STATES) {
                SupportingStatesScreen(
                    onBack = { navController.popBackStack() },
                    onOpenImportCentre = { navController.navigate(SakuRoutes.IMPORT) },
                    onOpenAddTransaction = { navController.navigate(SakuRoutes.ADD_TX) }
                )
            }
        }

        // Persistent Bottom Nav + Quick-Add FAB on primary destinations
        if (showChrome) {
            SakuQuickAddFab(
                onClick = { navController.navigate(SakuRoutes.ADD_TX) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 86.dp)
            )

            SakuBottomNav(
                currentRoute = currentRoute,
                onNavigate = { navigateToPrimary(it) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showChrome) 76.dp else 16.dp, start = 16.dp, end = 16.dp)
        )
        }
    }
}
