package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.local.SakuDatabase
import com.example.data.local.SubscriptionStatus
import com.example.data.local.UserPreferencesRepository
import com.example.domain.AdvancedFinanceCalculators
import com.example.domain.BudgetStatus
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.MoneyFormatter
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object SmartNotificationScheduler {
    const val CHANNEL_ID = "saku_local_alerts"
    private const val PERIODIC_WORK_NAME = "saku_smart_alerts_daily"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Saku local alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Offline reminders for bills, subscriptions, budgets, and goals."
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (enabled) {
            ensureChannel(context)
            val request = PeriodicWorkRequestBuilder<SmartAlertsWorker>(12, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        } else {
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
        }
    }

    fun runCheckNow(context: Context) {
        ensureChannel(context)
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<SmartAlertsWorker>().build())
    }
}

class SmartAlertsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = UserPreferencesRepository(context).prefsFlow.first()
        if (!prefs.notificationsEnabled || !SmartNotificationScheduler.hasPermission(context)) {
            return Result.success()
        }

        SmartNotificationScheduler.ensureChannel(context)
        val dao = SakuDatabase.getInstance(context).sakuDao()
        val now = System.currentTimeMillis()
        val monthKey = DateHelpers.currentMonthKey()
        val hideAmt = prefs.notifyHideAmounts
        val currency = prefs.currencyCode

        val txs = dao.getAllTransactions()
        val categories = dao.getAllCategories()
        val budgets = dao.getAllBudgets()
        val goals = dao.getAllGoals()
        val contribs = dao.getAllContributions()
        val subs = dao.getAllSubscriptions()
        val bills = dao.getAllRecurringBills()

        var notifId = 1001

        fun post(title: String, body: String) {
            if (!SmartNotificationScheduler.hasPermission(context)) return
            val notification = NotificationCompat.Builder(context, SmartNotificationScheduler.CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(notifId++, notification)
            } catch (_: SecurityException) {
            }
        }

        // 1. Upcoming subscriptions
        if (prefs.notifySubscriptions) {
            subs.filter { it.status == SubscriptionStatus.ACTIVE && it.reminderEnabled }.forEach { sub ->
                val days = AdvancedFinanceCalculators.daysBetweenToday(sub.nextPaymentMillis, now)
                if (days in 0..sub.reminderDaysBefore) {
                    val whenLabel = if (days == 0) "today" else "in $days day(s)"
                    val amtText = if (hideAmt) "" else " (${MoneyFormatter.format(sub.amountSen, currency)})"
                    post("Subscription renewal", "${sub.name}$amtText is due $whenLabel.")
                }
            }
        }

        // 2. Upcoming & overdue bills
        if (prefs.notifyBills) {
            val summary = AdvancedFinanceCalculators.calculateBillsSummary(bills, monthKey, txs, now)
            summary.items.filter { it.bill.reminderEnabled }.forEach { item ->
                val amtText = if (hideAmt) "" else " (${MoneyFormatter.format(item.bill.amountSen, currency)})"
                when {
                    item.daysUntilDue < 0 && item.bill.lastPaidMillis == null ->
                        post("Overdue bill", "${item.bill.name}$amtText is ${-item.daysUntilDue} day(s) overdue.")
                    item.daysUntilDue in 0..item.bill.reminderDaysBefore && item.bill.lastPaidMillis == null ->
                        post("Upcoming bill", "${item.bill.name}$amtText due ${if (item.daysUntilDue == 0) "today" else "in ${item.daysUntilDue} day(s)"}.")
                }
            }
        }

        // 3. Budget thresholds
        if (prefs.notifyBudgets) {
            val bp = FinanceCalculators.calculateBudgetProgress(budgets, categories, txs, monthKey, now)
            bp.filter { it.status != BudgetStatus.HEALTHY }.take(2).forEach { item ->
                if (item.status == BudgetStatus.OVER) {
                    post("Budget exceeded", "${item.categoryName} is over your monthly limit.")
                } else {
                    post("Budget approaching limit", "${item.categoryName} reached ${item.percentUsed}% of its limit.")
                }
            }
        }

        // 4. Savings milestones
        if (prefs.notifyGoals) {
            val gp = FinanceCalculators.calculateGoalProgress(goals, contribs)
            gp.filter { it.percentComplete >= 100 }.take(1).forEach { g ->
                post("Savings milestone reached", "${g.goal.name} has reached 100% of its target.")
            }
        }

        // 5. Unusual spending
        if (prefs.notifyUnusualSpend) {
            val pace = FinanceCalculators.calculateSpendingPace(txs, monthKey, now)
            val delta = pace.deltaVsPreviousPercent
            if (delta != null && delta >= 25.0) {
                post("Unusual spending pace", "Spending is tracking higher than last month at this point.")
            }
        }

        // 6. Smart encrypted backup reminder
        val reminderDays = prefs.backupReminderDays
        if (reminderDays > 0 && txs.isNotEmpty()) {
            val lastBackup = prefs.lastBackupTimestamp
            val referenceTs = if (lastBackup > 0L) lastBackup else txs.minOf { it.createdAt }
            val dueMillis = reminderDays * 86_400_000L
            val cooldownMillis = 7L * 86_400_000L
            val backupOverdue = (now - referenceTs) >= dueMillis
            val cooledDown = (now - prefs.lastBackupReminderTs) >= cooldownMillis
            if (backupOverdue && cooledDown) {
                val label = if (lastBackup == 0L) {
                    "You haven't exported an encrypted backup yet. Save a copy to keep your local ledger safe."
                } else {
                    "It's been over $reminderDays days since your last encrypted backup."
                }
                post("Backup reminder", label)
                UserPreferencesRepository(context).setLastBackupReminderTs(now)
            }
        }

        return Result.success()
    }
}
