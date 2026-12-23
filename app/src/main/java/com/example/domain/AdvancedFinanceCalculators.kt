package com.example.domain

import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.BalanceHistoryEntity
import com.example.data.local.BillingFrequency
import com.example.data.local.CategoryEntity
import com.example.data.local.ManualAssetEntity
import com.example.data.local.ManualLiabilityEntity
import com.example.data.local.RecurringBillEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

// ==================== SUBSCRIPTIONS ====================

data class SubscriptionSummary(
    val monthlyTotalSen: Long,
    val yearlyTotalSen: Long,
    val activeCount: Int,
    val pausedCount: Int,
    val cancelledCount: Int,
    val upcoming7Days: List<SubscriptionEntity>,
    val categoryTotals: List<Pair<String, Long>>
)

// ==================== RECURRING BILLS ====================

enum class BillStatus {
    PAID, UPCOMING, DUE_SOON, OVERDUE
}

data class BillItemSummary(
    val bill: RecurringBillEntity,
    val status: BillStatus,
    val daysUntilDue: Int,
    val isLinkedToTransaction: Boolean
)

data class BillsSummary(
    val items: List<BillItemSummary>,
    val monthlyCommitmentSen: Long,
    val unpaidRemainingSen: Long,
    val paidThisMonthSen: Long,
    val overdueCount: Int,
    val dueSoonCount: Int
)

// ==================== NET WORTH ====================

enum class BalanceSource {
    CALCULATED, MANUAL
}

data class NetWorthItem(
    val name: String,
    val categoryLabel: String,
    val amountSen: Long,
    val source: BalanceSource
)

data class NetWorthSummary(
    val totalAssetsSen: Long,
    val totalLiabilitiesSen: Long,
    val netWorthSen: Long,
    val assets: List<NetWorthItem>,
    val liabilities: List<NetWorthItem>,
    val calculatedAssetsSen: Long,
    val manualAssetsSen: Long,
    val calculatedLiabilitiesSen: Long,
    val manualLiabilitiesSen: Long,
    val historyPoints: List<Pair<Long, Long>> // timestamp -> netWorthSen
)

// ==================== FORECASTING ====================

enum class ForecastConfidence(val label: String) {
    INSUFFICIENT("Insufficient data"),
    LOW("Low confidence"),
    MEDIUM("Moderate confidence"),
    HIGH("High confidence")
}

data class CategoryForecastRow(
    val categoryName: String,
    val actualSpentSen: Long,
    val projectedEndSen: Long,
    val historicalAvgSen: Long
)

data class GoalForecastRow(
    val goalName: String,
    val remainingSen: Long,
    val estimatedLabel: String,
    val monthlyContributionSen: Long
)

data class ForecastResult(
    val confidence: ForecastConfidence,
    val hasEnoughData: Boolean,
    val reasonIfInsufficient: String = "",
    val expectedIncomeSen: Long = 0L,
    val actualIncomeSen: Long = 0L,
    val actualExpenseSen: Long = 0L,
    val committedUpcomingBillsSen: Long = 0L,
    val committedUpcomingSubsSen: Long = 0L,
    val projectedVariableRemainingSen: Long = 0L,
    val expectedTotalExpenseSen: Long = 0L,
    val expectedEndBalanceSen: Long = 0L,
    val expectedSavingsSen: Long = 0L,
    val cashFlowPressureWarning: Boolean = false,
    val historicalMonthsUsed: Int = 0,
    val assumptions: List<String> = emptyList(),
    val categoryForecasts: List<CategoryForecastRow> = emptyList(),
    val goalForecasts: List<GoalForecastRow> = emptyList(),
    val balanceTimeline: List<Pair<String, Long>> = emptyList()
)

object AdvancedFinanceCalculators {
    private const val DAY_MS = 86_400_000L

    /**
     * Exact integer-safe conversion of any billing frequency into monthly sen equivalent.
     */
    fun normalizeToMonthlySen(amountSen: Long, frequency: String, customDays: Int): Long {
        if (amountSen <= 0L) return 0L
        return when (frequency) {
            BillingFrequency.WEEKLY -> (amountSen * 52L) / 12L
            BillingFrequency.MONTHLY -> amountSen
            BillingFrequency.YEARLY -> amountSen / 12L
            BillingFrequency.CUSTOM -> {
                val days = customDays.coerceAtLeast(1).toLong()
                (amountSen * 30L) / days
            }
            else -> amountSen
        }
    }

    fun normalizeToYearlySen(amountSen: Long, frequency: String, customDays: Int): Long {
        if (amountSen <= 0L) return 0L
        return when (frequency) {
            BillingFrequency.WEEKLY -> amountSen * 52L
            BillingFrequency.MONTHLY -> amountSen * 12L
            BillingFrequency.YEARLY -> amountSen
            BillingFrequency.CUSTOM -> {
                val days = customDays.coerceAtLeast(1).toLong()
                (amountSen * 365L) / days
            }
            else -> amountSen * 12L
        }
    }

    fun advanceNextPaymentDate(currentMillis: Long, frequency: String, customDays: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
        when (frequency) {
            BillingFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            BillingFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            BillingFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
            BillingFrequency.CUSTOM -> cal.add(Calendar.DAY_OF_YEAR, customDays.coerceAtLeast(1))
            else -> cal.add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun daysBetweenToday(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val start = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            timeInMillis = targetMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return ((end - start) / DAY_MS).toInt()
    }

    fun calculateSubscriptionSummary(
        subscriptions: List<SubscriptionEntity>,
        categories: List<CategoryEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): SubscriptionSummary {
        val catMap = categories.associateBy { it.id }
        val active = subscriptions.filter { it.status == SubscriptionStatus.ACTIVE }
        val paused = subscriptions.count { it.status == SubscriptionStatus.PAUSED }
        val cancelled = subscriptions.count { it.status == SubscriptionStatus.CANCELLED }

        val monthlyTotal = active.sumOf { normalizeToMonthlySen(it.amountSen, it.frequency, it.customIntervalDays) }
        val yearlyTotal = active.sumOf { normalizeToYearlySen(it.amountSen, it.frequency, it.customIntervalDays) }
        val upcoming7 = active.filter {
            val d = daysBetweenToday(it.nextPaymentMillis, nowMillis)
            d in 0..7
        }.sortedBy { it.nextPaymentMillis }

        val catTotals = active.groupBy { catMap[it.categoryId]?.name ?: "Subscriptions" }
            .mapValues { (_, list) -> list.sumOf { normalizeToMonthlySen(it.amountSen, it.frequency, it.customIntervalDays) } }
            .entries.sortedByDescending { it.value }
            .map { it.key to it.value }

        return SubscriptionSummary(
            monthlyTotalSen = monthlyTotal,
            yearlyTotalSen = yearlyTotal,
            activeCount = active.size,
            pausedCount = paused,
            cancelledCount = cancelled,
            upcoming7Days = upcoming7,
            categoryTotals = catTotals
        )
    }

    /**
     * Prevents double-counting: if a bill is paid this month (via lastPaidMillis or linkedTransactionId),
     * it is marked PAID and excluded from unpaidRemainingSen so forecasts never count it twice.
     */
    fun calculateBillsSummary(
        bills: List<RecurringBillEntity>,
        monthKey: String,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): BillsSummary {
        val (monthStart, monthEnd) = DateHelpers.monthRangeMillis(monthKey)
        val txIds = transactions.mapTo(HashSet()) { it.id }
        var monthlyCommitment = 0L
        var unpaidRemaining = 0L
        var paidThisMonth = 0L
        var overdueCount = 0
        var dueSoonCount = 0

        val items = bills.map { bill ->
            val monthlyEq = normalizeToMonthlySen(bill.amountSen, bill.frequency, bill.customIntervalDays)
            monthlyCommitment += monthlyEq

            val linkedValid = bill.linkedTransactionId != null && bill.linkedTransactionId in txIds
            val paidInMonth = bill.lastPaidMillis != null && bill.lastPaidMillis in monthStart..monthEnd
            val daysLeft = daysBetweenToday(bill.dueDateMillis, nowMillis)

            val isAlreadyPaidForCycle = paidInMonth || (linkedValid && daysLeft > 7)

            val status = when {
                isAlreadyPaidForCycle -> BillStatus.PAID
                daysLeft < 0 -> BillStatus.OVERDUE
                daysLeft <= 5 -> BillStatus.DUE_SOON
                else -> BillStatus.UPCOMING
            }

            when (status) {
                BillStatus.PAID -> paidThisMonth += (bill.lastPaidAmountSen ?: bill.amountSen)
                BillStatus.OVERDUE -> {
                    overdueCount++
                    unpaidRemaining += bill.amountSen
                }
                BillStatus.DUE_SOON -> {
                    dueSoonCount++
                    if (bill.dueDateMillis <= monthEnd) unpaidRemaining += bill.amountSen
                }
                BillStatus.UPCOMING -> {
                    if (bill.dueDateMillis in monthStart..monthEnd) unpaidRemaining += bill.amountSen
                }
            }

            BillItemSummary(
                bill = bill,
                status = status,
                daysUntilDue = daysLeft,
                isLinkedToTransaction = linkedValid
            )
        }.sortedWith(compareBy<BillItemSummary> { it.status == BillStatus.PAID }.thenBy { it.bill.dueDateMillis })

        return BillsSummary(
            items = items,
            monthlyCommitmentSen = monthlyCommitment,
            unpaidRemainingSen = unpaidRemaining,
            paidThisMonthSen = paidThisMonth,
            overdueCount = overdueCount,
            dueSoonCount = dueSoonCount
        )
    }

    /**
     * Net Worth = Total Assets − Total Liabilities.
     * Transparently distinguishes calculated account balances from manually entered assets/debts.
     */
    fun calculateNetWorth(
        accountSummaries: List<AccountBalanceSummary>,
        manualAssets: List<ManualAssetEntity>,
        manualLiabilities: List<ManualLiabilityEntity>,
        history: List<BalanceHistoryEntity>
    ): NetWorthSummary {
        val assetItems = mutableListOf<NetWorthItem>()
        val liabilityItems = mutableListOf<NetWorthItem>()
        var calcAssets = 0L
        var calcLiabilities = 0L

        for (summary in accountSummaries) {
            val isCredit = summary.account.type == AccountType.CREDIT_CARD
            if (isCredit) {
                // Positive credit card debt or negative balance displayed under liabilities
                val debt = if (summary.currentBalanceSen < 0L) -summary.currentBalanceSen else 0L
                if (debt > 0L) {
                    liabilityItems.add(
                        NetWorthItem(summary.account.name, "Credit card", debt, BalanceSource.CALCULATED)
                    )
                    calcLiabilities += debt
                } else {
                    assetItems.add(
                        NetWorthItem(summary.account.name, AccountType.label(summary.account.type), summary.currentBalanceSen, BalanceSource.CALCULATED)
                    )
                    calcAssets += summary.currentBalanceSen
                }
            } else if (summary.currentBalanceSen >= 0L) {
                assetItems.add(
                    NetWorthItem(summary.account.name, AccountType.label(summary.account.type), summary.currentBalanceSen, BalanceSource.CALCULATED)
                )
                calcAssets += summary.currentBalanceSen
            } else {
                val overdraft = -summary.currentBalanceSen
                liabilityItems.add(
                    NetWorthItem("${summary.account.name} (overdraft)", AccountType.label(summary.account.type), overdraft, BalanceSource.CALCULATED)
                )
                calcLiabilities += overdraft
            }
        }

        val manAssets = manualAssets.sumOf { it.currentValueSen.coerceAtLeast(0L) }
        manualAssets.forEach { a ->
            assetItems.add(NetWorthItem(a.name, com.example.data.local.AssetCategory.label(a.category), a.currentValueSen.coerceAtLeast(0L), BalanceSource.MANUAL))
        }

        val manLiabilities = manualLiabilities.sumOf { it.balanceSen.coerceAtLeast(0L) }
        manualLiabilities.forEach { l ->
            liabilityItems.add(NetWorthItem(l.name, com.example.data.local.LiabilityCategory.label(l.category), l.balanceSen.coerceAtLeast(0L), BalanceSource.MANUAL))
        }

        val totalAssets = calcAssets + manAssets
        val totalLiabilities = calcLiabilities + manLiabilities
        val netWorth = totalAssets - totalLiabilities

        val nwHistory = history
            .filter { it.recordType == "NET_WORTH" }
            .sortedBy { it.timestamp }
            .map { it.timestamp to it.valueSen }

        return NetWorthSummary(
            totalAssetsSen = totalAssets,
            totalLiabilitiesSen = totalLiabilities,
            netWorthSen = netWorth,
            assets = assetItems.sortedByDescending { it.amountSen },
            liabilities = liabilityItems.sortedByDescending { it.amountSen },
            calculatedAssetsSen = calcAssets,
            manualAssetsSen = manAssets,
            calculatedLiabilitiesSen = calcLiabilities,
            manualLiabilitiesSen = manLiabilities,
            historyPoints = nwHistory
        )
    }

    /**
     * Deterministic, non-AI financial forecasting engine.
     * Refuses to invent projections when there is insufficient history.
     * Excludes already-paid bills and transfers so nothing is double-counted.
     */
    fun calculateForecast(
        totalBalanceSen: Long,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        billsSummary: BillsSummary,
        subscriptions: List<SubscriptionEntity>,
        goals: List<GoalProgressItem>,
        monthlyIncomeBaselineSen: Long,
        monthKey: String,
        currencyCode: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ForecastResult {
        val expenseTxs = transactions.filter { it.type == TransactionType.EXPENSE }
        if (expenseTxs.size < 3 && billsSummary.items.isEmpty() && subscriptions.isEmpty()) {
            return ForecastResult(
                confidence = ForecastConfidence.INSUFFICIENT,
                hasEnoughData = false,
                reasonIfInsufficient = "Record at least 3 expense entries (or add recurring bills) to generate a reliable projection."
            )
        }

        val (curMonthStart, curMonthEnd) = DateHelpers.monthRangeMillis(monthKey)
        val totalDays = DateHelpers.daysInMonth(monthKey).coerceAtLeast(1)
        val elapsedDays = DateHelpers.elapsedDaysInMonth(monthKey, nowMillis).coerceAtLeast(1)
        val remainingDays = (totalDays - elapsedDays).coerceAtLeast(0)

        val (actualIncome, actualExpense, _) = FinanceCalculators.calculatePeriodCashFlow(transactions, monthKey)

        // Inspect up to 3 completed prior months
        val priorMonthFlows = (1..3).map { offset ->
            val mk = DateHelpers.shiftMonthKey(monthKey, -offset)
            val (inc, exp, _) = FinanceCalculators.calculatePeriodCashFlow(transactions, mk)
            Triple(mk, inc, exp)
        }.filter { it.second > 0L || it.third > 0L }

        val histMonthsUsed = priorMonthFlows.size
        val avgHistIncome = if (histMonthsUsed > 0) priorMonthFlows.sumOf { it.second } / histMonthsUsed.toLong() else 0L
        val avgHistExpense = if (histMonthsUsed > 0) priorMonthFlows.sumOf { it.third } / histMonthsUsed.toLong() else 0L

        val expectedIncome = max(actualIncome, max(monthlyIncomeBaselineSen, avgHistIncome))

        // Unpaid bills due before end of month (already excludes paid bills)
        val unpaidBillsThisMonth = billsSummary.unpaidRemainingSen

        // Active subscriptions due between tomorrow and end of month (avoiding already-logged ones by name check)
        val curMonthMerchants = transactions
            .filter { it.type == TransactionType.EXPENSE && it.timestamp in curMonthStart..curMonthEnd }
            .map { it.merchant.lowercase() }

        val upcomingSubsThisMonth = subscriptions
            .filter { it.status == SubscriptionStatus.ACTIVE && it.nextPaymentMillis in (nowMillis + 1)..curMonthEnd }
            .filter { sub ->
                val n = sub.name.lowercase()
                val p = sub.provider.lowercase()
                curMonthMerchants.none { m -> (n.length >= 3 && m.contains(n)) || (p.length >= 3 && m.contains(p)) }
            }
            .sumOf { it.amountSen }

        // Variable daily spending rate based on actual spend this month (or historical fallback)
        val dailyRateSen = when {
            actualExpense > 0L && elapsedDays >= 3 -> actualExpense / elapsedDays.toLong()
            avgHistExpense > 0L -> avgHistExpense / 30L
            elapsedDays > 0 && actualExpense > 0L -> actualExpense / elapsedDays.toLong()
            else -> 0L
        }
        val projectedVariableRemaining = dailyRateSen * remainingDays.toLong()
        val expectedTotalExpense = actualExpense + unpaidBillsThisMonth + upcomingSubsThisMonth + projectedVariableRemaining
        val remainingIncomeExpected = (expectedIncome - actualIncome).coerceAtLeast(0L)
        val expectedEndBalance = totalBalanceSen + remainingIncomeExpected - (unpaidBillsThisMonth + upcomingSubsThisMonth + projectedVariableRemaining)
        val expectedSavings = expectedIncome - expectedTotalExpense

        val confidence = when {
            histMonthsUsed >= 3 && elapsedDays >= 7 -> ForecastConfidence.HIGH
            histMonthsUsed >= 1 && elapsedDays >= 5 -> ForecastConfidence.MEDIUM
            else -> ForecastConfidence.LOW
        }

        // Category forecasts
        val catMap = categories.associateBy { it.id }
        val curByCat = transactions
            .filter { it.type == TransactionType.EXPENSE && it.timestamp in curMonthStart..curMonthEnd }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountSen } }

        val histByCat = mutableMapOf<Long?, Long>()
        priorMonthFlows.forEach { (mk, _, _) ->
            val (s, e) = DateHelpers.monthRangeMillis(mk)
            transactions.filter { it.type == TransactionType.EXPENSE && it.timestamp in s..e }
                .forEach { tx -> histByCat[tx.categoryId] = (histByCat[tx.categoryId] ?: 0L) + tx.amountSen }
        }

        val allCatIds = (curByCat.keys + histByCat.keys).distinct()
        val categoryForecasts = allCatIds.map { cid ->
            val actual = curByCat[cid] ?: 0L
            val histAvg = if (histMonthsUsed > 0) (histByCat[cid] ?: 0L) / histMonthsUsed.toLong() else 0L
            val projected = if (elapsedDays > 0 && actual > 0L) {
                actual + ((actual / elapsedDays.toLong()) * remainingDays.toLong())
            } else histAvg
            CategoryForecastRow(
                categoryName = catMap[cid]?.name ?: "Uncategorised",
                actualSpentSen = actual,
                projectedEndSen = projected,
                historicalAvgSen = histAvg
            )
        }.filter { it.projectedEndSen > 0L || it.actualSpentSen > 0L }
            .sortedByDescending { it.projectedEndSen }
            .take(5)

        // Goal completion estimates using expected surplus allocation
        val goalForecasts = goals.map { g ->
            val rate = if (g.goal.monthlyTargetSen > 0L) {
                g.goal.monthlyTargetSen
            } else if (expectedSavings > 0L && goals.isNotEmpty()) {
                (expectedSavings / 2L) / goals.size.toLong()
            } else 0L
            val eta = when {
                g.remainingSen <= 0L -> "Funded"
                rate <= 0L -> "Set monthly target"
                else -> DateHelpers.estimateMonthsLabel(ceil(g.remainingSen.toDouble() / rate.toDouble()).toInt())
            }
            GoalForecastRow(
                goalName = g.goal.name,
                remainingSen = g.remainingSen,
                estimatedLabel = eta,
                monthlyContributionSen = rate
            )
        }

        // Balance timeline (Now -> +1w -> +2w -> Month end -> +2m)
        val monthlyDelta = expectedSavings
        val timeline = listOf(
            "Today" to totalBalanceSen,
            "End ${DateHelpers.formatMonthShort(monthKey)}" to expectedEndBalance,
            DateHelpers.formatMonthShort(DateHelpers.shiftMonthKey(monthKey, 1)) to (expectedEndBalance + monthlyDelta),
            DateHelpers.formatMonthShort(DateHelpers.shiftMonthKey(monthKey, 2)) to (expectedEndBalance + monthlyDelta * 2L)
        )

        val assumptions = buildList {
            add("Based on $elapsedDays elapsed day(s) in ${DateHelpers.formatMonthLabel(monthKey)} and $histMonthsUsed prior month(s) of history.")
            add("Variable spending rate: ${MoneyFormatter.format(dailyRateSen, currencyCode)}/day across $remainingDays remaining day(s).")
            if (unpaidBillsThisMonth > 0L) {
                add("Includes ${MoneyFormatter.format(unpaidBillsThisMonth, currencyCode)} in unpaid recurring bills (paid bills excluded to avoid double-counting).")
            }
            if (upcomingSubsThisMonth > 0L) {
                add("Includes ${MoneyFormatter.format(upcomingSubsThisMonth, currencyCode)} in active subscriptions due before month-end.")
            }
            add("Transfers between accounts are excluded from income and spending projections.")
            add("Projections are estimates, not guarantees.")
        }

        return ForecastResult(
            confidence = confidence,
            hasEnoughData = true,
            expectedIncomeSen = expectedIncome,
            actualIncomeSen = actualIncome,
            actualExpenseSen = actualExpense,
            committedUpcomingBillsSen = unpaidBillsThisMonth,
            committedUpcomingSubsSen = upcomingSubsThisMonth,
            projectedVariableRemainingSen = projectedVariableRemaining,
            expectedTotalExpenseSen = expectedTotalExpense,
            expectedEndBalanceSen = expectedEndBalance,
            expectedSavingsSen = expectedSavings,
            cashFlowPressureWarning = expectedEndBalance < 0L || expectedSavings < 0L,
            historicalMonthsUsed = histMonthsUsed,
            assumptions = assumptions,
            categoryForecasts = categoryForecasts,
            goalForecasts = goalForecasts,
            balanceTimeline = timeline
        )
    }
}
