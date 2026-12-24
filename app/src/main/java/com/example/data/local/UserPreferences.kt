package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.sakuDataStore: DataStore<Preferences> by preferencesDataStore(name = "saku_preferences")

data class QuickTemplate(
    val id: String,
    val type: String = TransactionType.EXPENSE,
    val merchant: String,
    val amountSen: Long,
    val categoryId: Long? = null,
    val accountId: Long = 0L,
    val toAccountId: Long? = null,
    val notes: String = ""
)

data class UserPrefs(
    val onboardingCompleted: Boolean = false,
    val displayName: String = "Aiman Hakim",
    val currencyCode: String = "MYR",
    val monthStartDay: Int = 1,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val compactDensity: Boolean = false,
    val showBalanceWidget: Boolean = true,
    val showPaceWidget: Boolean = true,
    val showInsightWidget: Boolean = true,
    val showBudgetsWidget: Boolean = true,
    val showRecentWidget: Boolean = true,
    val budgetAlertPercent: Int = 80,
    val vaultLockEnabled: Boolean = false,
    val vaultPinHash: String = "",
    val lastBackupTimestamp: Long = 0L,
    val isSampleWorkspace: Boolean = false,
    val monthlyIncomeBaselineSen: Long = 0L,
    // Optional dashboard expansion widgets (default false to keep home uncluttered)
    val showUpcomingBillsWidget: Boolean = false,
    val showSubscriptionsWidget: Boolean = false,
    val showNetWorthWidget: Boolean = false,
    val showForecastWidget: Boolean = false,
    val showMilestonesWidget: Boolean = false,
    // Smart local notifications
    val notificationsEnabled: Boolean = false,
    val notifySubscriptions: Boolean = true,
    val notifyBills: Boolean = true,
    val notifyBudgets: Boolean = true,
    val notifyGoals: Boolean = true,
    val notifyUnusualSpend: Boolean = false,
    val notifyHideAmounts: Boolean = true,
    // Fast logging & backup reminders
    val lastAccountId: Long = 0L,
    val lastCategoryId: Long = 0L,
    val backupReminderDays: Int = 30,
    val lastBackupReminderTs: Long = 0L,
    val quickTemplates: List<QuickTemplate> = emptyList()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val MONTH_START_DAY = intPreferencesKey("month_start_day")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COMPACT_DENSITY = booleanPreferencesKey("compact_density")
        val SHOW_BALANCE = booleanPreferencesKey("show_balance")
        val SHOW_PACE = booleanPreferencesKey("show_pace")
        val SHOW_INSIGHT = booleanPreferencesKey("show_insight")
        val SHOW_BUDGETS = booleanPreferencesKey("show_budgets")
        val SHOW_RECENT = booleanPreferencesKey("show_recent")
        val BUDGET_ALERT_PERCENT = intPreferencesKey("budget_alert_percent")
        val VAULT_LOCK_ENABLED = booleanPreferencesKey("vault_lock_enabled")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val IS_SAMPLE_WORKSPACE = booleanPreferencesKey("is_sample_workspace")
        val MONTHLY_INCOME_BASELINE = longPreferencesKey("monthly_income_baseline_sen")

        val SHOW_UPCOMING_BILLS = booleanPreferencesKey("show_upcoming_bills")
        val SHOW_SUBSCRIPTIONS = booleanPreferencesKey("show_subscriptions")
        val SHOW_NET_WORTH = booleanPreferencesKey("show_net_worth")
        val SHOW_FORECAST = booleanPreferencesKey("show_forecast")
        val SHOW_MILESTONES = booleanPreferencesKey("show_milestones")

        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_SUBSCRIPTIONS = booleanPreferencesKey("notify_subscriptions")
        val NOTIFY_BILLS = booleanPreferencesKey("notify_bills")
        val NOTIFY_BUDGETS = booleanPreferencesKey("notify_budgets")
        val NOTIFY_GOALS = booleanPreferencesKey("notify_goals")
        val NOTIFY_UNUSUAL_SPEND = booleanPreferencesKey("notify_unusual_spend")
        val NOTIFY_HIDE_AMOUNTS = booleanPreferencesKey("notify_hide_amounts")
        val LAST_ACCOUNT_ID = longPreferencesKey("last_account_id")
        val LAST_CATEGORY_ID = longPreferencesKey("last_category_id")
        val BACKUP_REMINDER_DAYS = intPreferencesKey("backup_reminder_days")
        val LAST_BACKUP_REMINDER_TS = longPreferencesKey("last_backup_reminder_ts")
        val QUICK_TEMPLATES_JSON = stringPreferencesKey("quick_templates_json")
    }

    val prefsFlow: Flow<UserPrefs> = context.sakuDataStore.data.map { p ->
        val mode = when (p[Keys.THEME_MODE]) {
            AppThemeMode.LIGHT.name -> AppThemeMode.LIGHT
            AppThemeMode.SYSTEM.name -> AppThemeMode.SYSTEM
            else -> AppThemeMode.DARK
        }
        UserPrefs(
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            displayName = p[Keys.DISPLAY_NAME] ?: "Aiman Hakim",
            currencyCode = p[Keys.CURRENCY_CODE] ?: "MYR",
            monthStartDay = p[Keys.MONTH_START_DAY] ?: 1,
            themeMode = mode,
            compactDensity = p[Keys.COMPACT_DENSITY] ?: false,
            showBalanceWidget = p[Keys.SHOW_BALANCE] ?: true,
            showPaceWidget = p[Keys.SHOW_PACE] ?: true,
            showInsightWidget = p[Keys.SHOW_INSIGHT] ?: true,
            showBudgetsWidget = p[Keys.SHOW_BUDGETS] ?: true,
            showRecentWidget = p[Keys.SHOW_RECENT] ?: true,
            budgetAlertPercent = p[Keys.BUDGET_ALERT_PERCENT] ?: 80,
            vaultLockEnabled = p[Keys.VAULT_LOCK_ENABLED] ?: false,
            vaultPinHash = p[Keys.VAULT_PIN_HASH] ?: "",
            lastBackupTimestamp = p[Keys.LAST_BACKUP_TS] ?: 0L,
            isSampleWorkspace = p[Keys.IS_SAMPLE_WORKSPACE] ?: false,
            monthlyIncomeBaselineSen = p[Keys.MONTHLY_INCOME_BASELINE] ?: 0L,
            showUpcomingBillsWidget = p[Keys.SHOW_UPCOMING_BILLS] ?: false,
            showSubscriptionsWidget = p[Keys.SHOW_SUBSCRIPTIONS] ?: false,
            showNetWorthWidget = p[Keys.SHOW_NET_WORTH] ?: false,
            showForecastWidget = p[Keys.SHOW_FORECAST] ?: false,
            showMilestonesWidget = p[Keys.SHOW_MILESTONES] ?: false,
            notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: false,
            notifySubscriptions = p[Keys.NOTIFY_SUBSCRIPTIONS] ?: true,
            notifyBills = p[Keys.NOTIFY_BILLS] ?: true,
            notifyBudgets = p[Keys.NOTIFY_BUDGETS] ?: true,
            notifyGoals = p[Keys.NOTIFY_GOALS] ?: true,
            notifyUnusualSpend = p[Keys.NOTIFY_UNUSUAL_SPEND] ?: false,
            notifyHideAmounts = p[Keys.NOTIFY_HIDE_AMOUNTS] ?: true,
            lastAccountId = p[Keys.LAST_ACCOUNT_ID] ?: 0L,
            lastCategoryId = p[Keys.LAST_CATEGORY_ID] ?: 0L,
            backupReminderDays = p[Keys.BACKUP_REMINDER_DAYS] ?: 30,
            lastBackupReminderTs = p[Keys.LAST_BACKUP_REMINDER_TS] ?: 0L,
            quickTemplates = parseQuickTemplates(p[Keys.QUICK_TEMPLATES_JSON])
        )
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.sakuDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }
    }

    suspend fun setDisplayName(name: String) {
        context.sakuDataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().ifEmpty { "Local User" } }
    }

    suspend fun setCurrency(code: String) {
        context.sakuDataStore.edit { it[Keys.CURRENCY_CODE] = code }
    }

    suspend fun setMonthStartDay(day: Int) {
        context.sakuDataStore.edit { it[Keys.MONTH_START_DAY] = day.coerceIn(1, 28) }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.sakuDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCompactDensity(compact: Boolean) {
        context.sakuDataStore.edit { it[Keys.COMPACT_DENSITY] = compact }
    }

    suspend fun updateWidgetVisibility(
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
    ) {
        context.sakuDataStore.edit { p ->
            balance?.let { p[Keys.SHOW_BALANCE] = it }
            pace?.let { p[Keys.SHOW_PACE] = it }
            insight?.let { p[Keys.SHOW_INSIGHT] = it }
            budgets?.let { p[Keys.SHOW_BUDGETS] = it }
            recent?.let { p[Keys.SHOW_RECENT] = it }
            upcomingBills?.let { p[Keys.SHOW_UPCOMING_BILLS] = it }
            subscriptions?.let { p[Keys.SHOW_SUBSCRIPTIONS] = it }
            netWorth?.let { p[Keys.SHOW_NET_WORTH] = it }
            forecast?.let { p[Keys.SHOW_FORECAST] = it }
            milestones?.let { p[Keys.SHOW_MILESTONES] = it }
        }
    }

    suspend fun updateNotificationPrefs(
        enabled: Boolean? = null,
        subscriptions: Boolean? = null,
        bills: Boolean? = null,
        budgets: Boolean? = null,
        goals: Boolean? = null,
        unusualSpend: Boolean? = null,
        hideAmounts: Boolean? = null
    ) {
        context.sakuDataStore.edit { p ->
            enabled?.let { p[Keys.NOTIFICATIONS_ENABLED] = it }
            subscriptions?.let { p[Keys.NOTIFY_SUBSCRIPTIONS] = it }
            bills?.let { p[Keys.NOTIFY_BILLS] = it }
            budgets?.let { p[Keys.NOTIFY_BUDGETS] = it }
            goals?.let { p[Keys.NOTIFY_GOALS] = it }
            unusualSpend?.let { p[Keys.NOTIFY_UNUSUAL_SPEND] = it }
            hideAmounts?.let { p[Keys.NOTIFY_HIDE_AMOUNTS] = it }
        }
    }

    suspend fun resetDashboardLayout() {
        context.sakuDataStore.edit { p ->
            p[Keys.COMPACT_DENSITY] = false
            p[Keys.SHOW_BALANCE] = true
            p[Keys.SHOW_PACE] = true
            p[Keys.SHOW_INSIGHT] = true
            p[Keys.SHOW_BUDGETS] = true
            p[Keys.SHOW_RECENT] = true
            p[Keys.SHOW_UPCOMING_BILLS] = false
            p[Keys.SHOW_SUBSCRIPTIONS] = false
            p[Keys.SHOW_NET_WORTH] = false
            p[Keys.SHOW_FORECAST] = false
            p[Keys.SHOW_MILESTONES] = false
        }
    }

    suspend fun setBudgetAlertPercent(percent: Int) {
        context.sakuDataStore.edit { it[Keys.BUDGET_ALERT_PERCENT] = percent.coerceIn(50, 100) }
    }

    suspend fun setVaultLock(enabled: Boolean, pinHash: String = "") {
        context.sakuDataStore.edit { p ->
            p[Keys.VAULT_LOCK_ENABLED] = enabled
            if (!enabled) p[Keys.VAULT_PIN_HASH] = ""
            else if (pinHash.isNotEmpty()) p[Keys.VAULT_PIN_HASH] = pinHash
        }
    }

    suspend fun setLastBackupTimestamp(ts: Long) {
        context.sakuDataStore.edit { it[Keys.LAST_BACKUP_TS] = ts }
    }

    suspend fun setSampleWorkspace(isSample: Boolean) {
        context.sakuDataStore.edit { it[Keys.IS_SAMPLE_WORKSPACE] = isSample }
    }

    suspend fun setMonthlyIncomeBaseline(sen: Long) {
        context.sakuDataStore.edit { it[Keys.MONTHLY_INCOME_BASELINE] = sen.coerceAtLeast(0L) }
    }

    suspend fun setLastUsedSelection(accountId: Long, categoryId: Long?) {
        context.sakuDataStore.edit { p ->
            if (accountId > 0L) p[Keys.LAST_ACCOUNT_ID] = accountId
            if (categoryId != null && categoryId > 0L) p[Keys.LAST_CATEGORY_ID] = categoryId
        }
    }

    suspend fun setBackupReminderDays(days: Int) {
        context.sakuDataStore.edit { it[Keys.BACKUP_REMINDER_DAYS] = days.coerceIn(0, 90) }
    }

    suspend fun setLastBackupReminderTs(ts: Long) {
        context.sakuDataStore.edit { it[Keys.LAST_BACKUP_REMINDER_TS] = ts }
    }

    suspend fun saveQuickTemplate(template: QuickTemplate) {
        context.sakuDataStore.edit { p ->
            val current = parseQuickTemplates(p[Keys.QUICK_TEMPLATES_JSON]).toMutableList()
            current.removeAll {
                it.id == template.id ||
                    (it.merchant.equals(template.merchant, ignoreCase = true) &&
                        it.type == template.type &&
                        it.amountSen == template.amountSen &&
                        it.categoryId == template.categoryId &&
                        it.accountId == template.accountId)
            }
            current.add(0, template)
            p[Keys.QUICK_TEMPLATES_JSON] = encodeQuickTemplates(current.take(12))
        }
    }

    suspend fun deleteQuickTemplate(id: String) {
        context.sakuDataStore.edit { p ->
            val updated = parseQuickTemplates(p[Keys.QUICK_TEMPLATES_JSON]).filterNot { it.id == id }
            p[Keys.QUICK_TEMPLATES_JSON] = encodeQuickTemplates(updated)
        }
    }

    private fun parseQuickTemplates(raw: String?): List<QuickTemplate> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val merchant = obj.optString("merchant")
                    val amountSen = obj.optLong("amountSen", 0L)
                    if (id.isBlank() || merchant.isBlank() || amountSen <= 0L) continue
                    val catId = if (obj.has("categoryId") && !obj.isNull("categoryId")) obj.optLong("categoryId") else null
                    val toAcctId = if (obj.has("toAccountId") && !obj.isNull("toAccountId")) obj.optLong("toAccountId") else null
                    add(
                        QuickTemplate(
                            id = id,
                            type = obj.optString("type", TransactionType.EXPENSE),
                            merchant = merchant,
                            amountSen = amountSen,
                            categoryId = catId,
                            accountId = obj.optLong("accountId", 0L),
                            toAccountId = toAcctId,
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeQuickTemplates(list: List<QuickTemplate>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type)
                    put("merchant", t.merchant)
                    put("amountSen", t.amountSen)
                    if (t.categoryId != null) put("categoryId", t.categoryId)
                    put("accountId", t.accountId)
                    if (t.toAccountId != null) put("toAccountId", t.toAccountId)
                    put("notes", t.notes)
                }
            )
        }
        return arr.toString()
    }
}
