package com.example.domain

import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.GoalContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class BudgetStatus {
    HEALTHY, WARNING, OVER
}

data class AccountBalanceSummary(
    val account: AccountEntity,
    val currentBalanceSen: Long,
    val monthInflowSen: Long,
    val monthOutflowSen: Long,
    val monthNetSen: Long,
    val sharePercent: Int
)

data class BudgetProgressItem(
    val budget: BudgetEntity,
    val categoryName: String,
    val iconKey: String,
    val spentSen: Long,
    val remainingSen: Long,
    val projectedSen: Long,
    val usedFraction: Float,
    val expectedPaceFraction: Float,
    val percentUsed: Int,
    val status: BudgetStatus
)

data class GoalProgressItem(
    val goal: SavingsGoalEntity,
    val savedSen: Long,
    val remainingSen: Long,
    val progressFraction: Float,
    val percentComplete: Int,
    val estimatedCompletionLabel: String,
    val contributions: List<GoalContributionEntity>
)

data class CategorySpendRow(
    val categoryId: Long?,
    val name: String,
    val colorKey: String,
    val iconKey: String,
    val amountSen: Long,
    val sharePercent: Int,
    val previousAmountSen: Long,
    val deltaPercent: Double?
)

data class MerchantSpendRow(
    val merchant: String,
    val totalSen: Long,
    val count: Int
)

data class MonthlyCashFlowPoint(
    val monthKey: String,
    val label: String,
    val incomeSen: Long,
    val expenseSen: Long,
    val netSen: Long
)

data class FinancialObservation(
    val title: String,
    val body: String,
    val explanation: String,
    val metricLabel: String,
    val tone: String // "positive", "warning", "negative", "neutral"
)

data class HealthScoreBreakdown(
    val totalScore: Int,
    val label: String,
    val healthyCount: Int,
    val savingsRatePercent: Double,
    val surplusSen: Long,
    val budgetsOnTrack: Int,
    val budgetsTotal: Int,
    val emergencyMonths: Double,
    val liquidBalanceSen: Long
)

data class SpendingPaceData(
    val actualCumulative: List<Long>,
    val previousCumulative: List<Long>,
    val projectedEndSen: Long?,
    val dailyAverageSen: Long,
    val currentSpendSen: Long,
    val previousTotalSen: Long,
    val deltaVsPreviousPercent: Double?,
    val totalDays: Int,
    val elapsedDays: Int
)

class InsufficientBalanceException(
    val accountName: String,
    val availableSen: Long,
    val requestedSen: Long,
    val currencyCode: String
) : IllegalStateException(
    "Insufficient balance in $accountName. Available: ${MoneyFormatter.format(availableSen.coerceAtLeast(0L), currencyCode)}."
)

object FinanceCalculators {

    /**
     * Exact current balance (in sen) for an account, optionally excluding one transaction ID
     * (used when editing an existing entry so its previous amount is credited back first).
     */
    fun computeAvailableBalanceSen(
        account: AccountEntity,
        transactions: List<TransactionEntity>,
        excludeTransactionId: Long = 0L
    ): Long {
        var balance = account.startingBalanceSen
        for (tx in transactions) {
            if (excludeTransactionId != 0L && tx.id == excludeTransactionId) continue
            when (tx.type) {
                TransactionType.INCOME -> {
                    if (tx.accountId == account.id) balance += tx.amountSen
                }
                TransactionType.EXPENSE -> {
                    if (tx.accountId == account.id) balance -= tx.amountSen
                }
                TransactionType.TRANSFER -> {
                    if (tx.accountId == account.id) balance -= tx.amountSen
                    if (tx.toAccountId == account.id) balance += tx.amountSen
                }
            }
        }
        return balance
    }

    /**
     * Validates whether an outgoing transaction (TRANSFER or EXPENSE) can be funded from [account].
     * Credit card EXPENSE entries are allowed because credit cards track debt as a negative balance.
     * Returns null when allowed, or a user-facing error message when insufficient.
     */
    fun validateOutgoingBalance(
        account: AccountEntity,
        type: String,
        amountSen: Long,
        currencyCode: String,
        transactions: List<TransactionEntity>,
        excludeTransactionId: Long = 0L
    ): String? {
        if (type == TransactionType.INCOME) return null
        if (type == TransactionType.EXPENSE && account.type == com.example.data.local.AccountType.CREDIT_CARD) {
            return null
        }
        val availableSen = computeAvailableBalanceSen(account, transactions, excludeTransactionId)
        if (amountSen > availableSen) {
            return "Insufficient balance in ${account.name}. Available: ${MoneyFormatter.format(availableSen.coerceAtLeast(0L), currencyCode)}."
        }
        return null
    }

    fun calculateAccountBalances(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        monthKey: String
    ): List<AccountBalanceSummary> {
        val activeAccounts = accounts.filter { !it.isArchived }
        val (monthStart, monthEnd) = DateHelpers.monthRangeMillis(monthKey)

        val rawBalances = activeAccounts.map { acct ->
            var balance = acct.startingBalanceSen
            var monthIn = 0L
            var monthOut = 0L

            for (tx in transactions) {
                val inMonth = tx.timestamp in monthStart..monthEnd
                when (tx.type) {
                    TransactionType.INCOME -> {
                        if (tx.accountId == acct.id) {
                            balance += tx.amountSen
                            if (inMonth) monthIn += tx.amountSen
                        }
                    }
                    TransactionType.EXPENSE -> {
                        if (tx.accountId == acct.id) {
                            balance -= tx.amountSen
                            if (inMonth) monthOut += tx.amountSen
                        }
                    }
                    TransactionType.TRANSFER -> {
                        if (tx.accountId == acct.id) {
                            balance -= tx.amountSen
                            if (inMonth) monthOut += tx.amountSen
                        }
                        if (tx.toAccountId == acct.id) {
                            balance += tx.amountSen
                            if (inMonth) monthIn += tx.amountSen
                        }
                    }
                }
            }
            Triple(acct, balance, Pair(monthIn, monthOut))
        }

        val totalPositive = rawBalances.sumOf { it.second.coerceAtLeast(0L) }.coerceAtLeast(1L)
        return rawBalances.map { (acct, bal, flows) ->
            val share = ((bal.coerceAtLeast(0L) * 100.0) / totalPositive.toDouble()).roundToInt()
            AccountBalanceSummary(
                account = acct,
                currentBalanceSen = bal,
                monthInflowSen = flows.first,
                monthOutflowSen = flows.second,
                monthNetSen = flows.first - flows.second,
                sharePercent = share
            )
        }
    }

    /**
     * Generates a 30-point balance sparkline series ending at currentBalanceSen for a single account.
     */
    fun buildAccountSparkline(
        account: AccountEntity,
        transactions: List<TransactionEntity>,
        nowTs: Long = System.currentTimeMillis()
    ): List<Long> {
        val dayMs = 86_400_000L
        val startTs = nowTs - 29L * dayMs
        val relevant = transactions.filter { it.accountId == account.id || it.toAccountId == account.id }
            .sortedBy { it.timestamp }

        var running = account.startingBalanceSen
        var txIdx = 0
        while (txIdx < relevant.size && relevant[txIdx].timestamp < startTs) {
            running += deltaForAccount(account.id, relevant[txIdx])
            txIdx++
        }
        val points = mutableListOf<Long>()
        for (d in 0..29) {
            val dayEnd = startTs + (d + 1) * dayMs
            while (txIdx < relevant.size && relevant[txIdx].timestamp < dayEnd) {
                running += deltaForAccount(account.id, relevant[txIdx])
                txIdx++
            }
            points.add(running)
        }
        return points
    }

    private fun deltaForAccount(accountId: Long, tx: TransactionEntity): Long = when (tx.type) {
        TransactionType.INCOME -> if (tx.accountId == accountId) tx.amountSen else 0L
        TransactionType.EXPENSE -> if (tx.accountId == accountId) -tx.amountSen else 0L
        TransactionType.TRANSFER -> {
            var delta = 0L
            if (tx.accountId == accountId) delta -= tx.amountSen
            if (tx.toAccountId == accountId) delta += tx.amountSen
            delta
        }
        else -> 0L
    }

    /**
     * Income/Expense totals strictly EXCLUDE transfers so money moved between accounts is never double counted.
     */
    fun calculatePeriodCashFlow(
        transactions: List<TransactionEntity>,
        monthKey: String
    ): Triple<Long, Long, Long> {
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)
        var income = 0L
        var expense = 0L
        for (tx in transactions) {
            if (tx.timestamp !in start..end) continue
            when (tx.type) {
                TransactionType.INCOME -> income += tx.amountSen
                TransactionType.EXPENSE -> expense += tx.amountSen
            }
        }
        return Triple(income, expense, income - expense)
    }

    fun calculateSpendingPace(
        transactions: List<TransactionEntity>,
        monthKey: String,
        nowTs: Long = System.currentTimeMillis()
    ): SpendingPaceData {
        val totalDays = DateHelpers.daysInMonth(monthKey)
        val elapsed = DateHelpers.elapsedDaysInMonth(monthKey, nowTs).coerceAtLeast(1)
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)

        val prevKey = DateHelpers.shiftMonthKey(monthKey, -1)
        val prevTotalDays = DateHelpers.daysInMonth(prevKey)
        val (prevStart, prevEnd) = DateHelpers.monthRangeMillis(prevKey)

        val curDaily = LongArray(totalDays)
        val prevDaily = LongArray(prevTotalDays)

        for (tx in transactions) {
            if (tx.type != TransactionType.EXPENSE) continue
            if (tx.timestamp in start..end) {
                val d = (DateHelpers.dayOfMonth(tx.timestamp) - 1).coerceIn(0, totalDays - 1)
                curDaily[d] += tx.amountSen
            } else if (tx.timestamp in prevStart..prevEnd) {
                val d = (DateHelpers.dayOfMonth(tx.timestamp) - 1).coerceIn(0, prevTotalDays - 1)
                prevDaily[d] += tx.amountSen
            }
        }

        val actualCum = mutableListOf<Long>()
        var sum = 0L
        for (i in 0 until elapsed.coerceAtMost(totalDays)) {
            sum += curDaily[i]
            actualCum.add(sum)
        }

        val prevCum = mutableListOf<Long>()
        var pSum = 0L
        for (i in 0 until prevTotalDays) {
            pSum += prevDaily[i]
            prevCum.add(pSum)
        }

        val dailyAvg = if (elapsed > 0) sum / elapsed.toLong() else 0L
        val projectedEnd = if (elapsed < totalDays && sum > 0L) {
            sum + dailyAvg * (totalDays - elapsed).toLong()
        } else null

        val prevTotal = prevCum.lastOrNull() ?: 0L
        val deltaPct = if (prevTotal > 0L && sum > 0L) {
            val prevAtSameDay = prevCum.getOrElse(elapsed - 1) { prevTotal }
            if (prevAtSameDay > 0L) ((sum - prevAtSameDay).toDouble() / prevAtSameDay.toDouble()) * 100.0
            else ((sum - prevTotal).toDouble() / prevTotal.toDouble()) * 100.0
        } else null

        return SpendingPaceData(
            actualCumulative = actualCum,
            previousCumulative = prevCum,
            projectedEndSen = projectedEnd,
            dailyAverageSen = dailyAvg,
            currentSpendSen = sum,
            previousTotalSen = prevTotal,
            deltaVsPreviousPercent = deltaPct,
            totalDays = totalDays,
            elapsedDays = elapsed
        )
    }

    fun calculateBudgetProgress(
        budgets: List<BudgetEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        monthKey: String,
        nowTs: Long = System.currentTimeMillis()
    ): List<BudgetProgressItem> {
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)
        val totalDays = DateHelpers.daysInMonth(monthKey).coerceAtLeast(1)
        val elapsed = DateHelpers.elapsedDaysInMonth(monthKey, nowTs).coerceAtLeast(1)
        val expectedPace = (elapsed.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
        val catMap = categories.associateBy { it.id }

        val monthBudgets = budgets.filter { it.monthKey == monthKey && it.categoryId != null }
        return monthBudgets.map { budget ->
            val cat = catMap[budget.categoryId]
            val spent = transactions.sumOf { tx ->
                if (tx.type == TransactionType.EXPENSE && tx.categoryId == budget.categoryId && tx.timestamp in start..end) {
                    tx.amountSen
                } else 0L
            }
            val remaining = budget.limitSen - spent
            val projected = if (elapsed > 0) (spent / elapsed.toLong()) * totalDays.toLong() else spent
            val fraction = if (budget.limitSen > 0L) spent.toFloat() / budget.limitSen.toFloat() else 0f
            val pct = (fraction * 100f).roundToInt()
            val status = when {
                spent > budget.limitSen -> BudgetStatus.OVER
                pct >= budget.alertThresholdPercent -> BudgetStatus.WARNING
                else -> BudgetStatus.HEALTHY
            }
            BudgetProgressItem(
                budget = budget,
                categoryName = cat?.name ?: "Category",
                iconKey = cat?.iconKey ?: "category",
                spentSen = spent,
                remainingSen = remaining,
                projectedSen = projected,
                usedFraction = fraction,
                expectedPaceFraction = expectedPace,
                percentUsed = pct,
                status = status
            )
        }.sortedByDescending { it.percentUsed }
    }

    fun calculateOverallBudget(
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        monthKey: String,
        nowTs: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val explicitOverall = budgets.firstOrNull { it.monthKey == monthKey && it.categoryId == null }?.limitSen
        val sumCategories = budgets.filter { it.monthKey == monthKey && it.categoryId != null }.sumOf { it.limitSen }
        val limit = explicitOverall ?: sumCategories
        val (_, expense, _) = calculatePeriodCashFlow(transactions, monthKey)
        return expense to limit
    }

    fun calculateGoalProgress(
        goals: List<SavingsGoalEntity>,
        contributions: List<GoalContributionEntity>
    ): List<GoalProgressItem> {
        val grouped = contributions.groupBy { it.goalId }
        return goals.map { goal ->
            val list = grouped[goal.id].orEmpty().sortedByDescending { it.timestamp }
            val saved = list.sumOf { it.amountSen }.coerceAtLeast(0L)
            val remaining = (goal.targetSen - saved).coerceAtLeast(0L)
            val fraction = if (goal.targetSen > 0L) (saved.toFloat() / goal.targetSen.toFloat()).coerceIn(0f, 1f) else 0f
            val pct = (fraction * 100f).roundToInt()
            val eta = if (remaining == 0L) {
                "Funded"
            } else if (goal.monthlyTargetSen > 0L) {
                val months = ceil(remaining.toDouble() / goal.monthlyTargetSen.toDouble()).toInt()
                DateHelpers.estimateMonthsLabel(months)
            } else {
                "Set monthly target"
            }
            GoalProgressItem(
                goal = goal,
                savedSen = saved,
                remainingSen = remaining,
                progressFraction = fraction,
                percentComplete = pct,
                estimatedCompletionLabel = eta,
                contributions = list
            )
        }
    }

    fun calculateCategoryBreakdown(
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        monthKey: String
    ): List<CategorySpendRow> {
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)
        val prevKey = DateHelpers.shiftMonthKey(monthKey, -1)
        val (prevStart, prevEnd) = DateHelpers.monthRangeMillis(prevKey)
        val catMap = categories.associateBy { it.id }

        val curTotals = mutableMapOf<Long?, Long>()
        val prevTotals = mutableMapOf<Long?, Long>()

        for (tx in transactions) {
            if (tx.type != TransactionType.EXPENSE) continue
            when (tx.timestamp) {
                in start..end -> curTotals[tx.categoryId] = (curTotals[tx.categoryId] ?: 0L) + tx.amountSen
                in prevStart..prevEnd -> prevTotals[tx.categoryId] = (prevTotals[tx.categoryId] ?: 0L) + tx.amountSen
            }
        }

        val totalExpense = curTotals.values.sum().coerceAtLeast(1L)
        return curTotals.entries
            .filter { it.value > 0L }
            .map { (catId, amt) ->
                val cat = catMap[catId]
                val prev = prevTotals[catId] ?: 0L
                val delta = if (prev > 0L) ((amt - prev).toDouble() / prev.toDouble()) * 100.0 else null
                CategorySpendRow(
                    categoryId = catId,
                    name = cat?.name ?: "Uncategorised",
                    colorKey = cat?.colorKey ?: "slate",
                    iconKey = cat?.iconKey ?: "category",
                    amountSen = amt,
                    sharePercent = ((amt * 100.0) / totalExpense.toDouble()).roundToInt(),
                    previousAmountSen = prev,
                    deltaPercent = delta
                )
            }
            .sortedByDescending { it.amountSen }
    }

    fun calculateTopMerchants(
        transactions: List<TransactionEntity>,
        monthKey: String,
        limit: Int = 6
    ): List<MerchantSpendRow> {
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)
        return transactions
            .filter { it.type == TransactionType.EXPENSE && it.timestamp in start..end && it.merchant.isNotBlank() }
            .groupBy { it.merchant.trim() }
            .map { (name, list) ->
                MerchantSpendRow(
                    merchant = name,
                    totalSen = list.sumOf { it.amountSen },
                    count = list.size
                )
            }
            .sortedByDescending { it.totalSen }
            .take(limit)
    }

    fun calculateMonthlySeries(
        transactions: List<TransactionEntity>,
        endMonthKey: String,
        monthsCount: Int
    ): List<MonthlyCashFlowPoint> {
        val out = mutableListOf<MonthlyCashFlowPoint>()
        for (i in (monthsCount - 1) downTo 0) {
            val mk = DateHelpers.shiftMonthKey(endMonthKey, -i)
            val (inc, exp, net) = calculatePeriodCashFlow(transactions, mk)
            out.add(
                MonthlyCashFlowPoint(
                    monthKey = mk,
                    label = DateHelpers.formatMonthShort(mk),
                    incomeSen = inc,
                    expenseSen = exp,
                    netSen = net
                )
            )
        }
        return out
    }

    fun calculateDailyHeatmap(
        transactions: List<TransactionEntity>,
        monthKey: String
    ): Map<Int, Long> {
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)
        val map = mutableMapOf<Int, Long>()
        for (tx in transactions) {
            if (tx.type == TransactionType.EXPENSE && tx.timestamp in start..end) {
                val day = DateHelpers.dayOfMonth(tx.timestamp)
                map[day] = (map[day] ?: 0L) + tx.amountSen
            }
        }
        return map
    }

    fun calculateHealthScore(
        liquidBalanceSen: Long,
        monthIncomeSen: Long,
        monthExpenseSen: Long,
        budgetProgress: List<BudgetProgressItem>
    ): HealthScoreBreakdown {
        val surplus = monthIncomeSen - monthExpenseSen
        val savingsRate = if (monthIncomeSen > 0L) {
            (surplus.toDouble() / monthIncomeSen.toDouble()) * 100.0
        } else 0.0

        val onTrack = budgetProgress.count { it.status != BudgetStatus.OVER }
        val totalBudgets = budgetProgress.size
        val budgetRatio = if (totalBudgets > 0) onTrack.toFloat() / totalBudgets.toFloat() else 0.8f

        val monthlyBurn = monthExpenseSen.coerceAtLeast(1L)
        val emergencyMonths = if (monthExpenseSen > 0L) {
            (liquidBalanceSen.coerceAtLeast(0L).toDouble() / monthlyBurn.toDouble())
        } else if (liquidBalanceSen > 0L) 6.0 else 0.0

        val savingsScore = ((savingsRate / 25.0).coerceIn(0.0, 1.0) * 30.0).roundToInt()
        val cashFlowScore = if (surplus > 0L) 25 else if (surplus == 0L) 15 else 5
        val budgetScore = (budgetRatio * 20f).roundToInt()
        val emergencyScore = ((emergencyMonths / 6.0).coerceIn(0.0, 1.0) * 25.0).roundToInt()

        val hasData = monthIncomeSen > 0L || monthExpenseSen > 0L || liquidBalanceSen > 0L
        val total = if (hasData) (savingsScore + cashFlowScore + budgetScore + emergencyScore).coerceIn(0, 100) else 0

        var healthyCount = 0
        if (savingsRate >= 20.0) healthyCount++
        if (surplus > 0L) healthyCount++
        if (totalBudgets == 0 || onTrack == totalBudgets) healthyCount++
        if (emergencyMonths >= 3.0) healthyCount++

        val label = when {
            !hasData -> "Awaiting data"
            total >= 80 -> "Strong financial health"
            total >= 60 -> "Steady financial health"
            total >= 40 -> "Needs attention"
            else -> "Building resilience"
        }

        return HealthScoreBreakdown(
            totalScore = total,
            label = label,
            healthyCount = healthyCount,
            savingsRatePercent = savingsRate,
            surplusSen = surplus,
            budgetsOnTrack = onTrack,
            budgetsTotal = totalBudgets,
            emergencyMonths = emergencyMonths,
            liquidBalanceSen = liquidBalanceSen
        )
    }

    /**
     * Deterministic, non-AI financial analysis engine with explicit calculation explanations.
     */
    fun generateObservations(
        transactions: List<TransactionEntity>,
        budgets: List<BudgetProgressItem>,
        categoryRows: List<CategorySpendRow>,
        monthKey: String,
        currencyCode: String
    ): List<FinancialObservation> {
        val list = mutableListOf<FinancialObservation>()
        val (income, expense, net) = calculatePeriodCashFlow(transactions, monthKey)
        val prevKey = DateHelpers.shiftMonthKey(monthKey, -1)
        val (_, prevExpense, _) = calculatePeriodCashFlow(transactions, prevKey)

        if (income > 0L) {
            val rate = (net.toDouble() / income.toDouble()) * 100.0
            if (rate >= 20.0) {
                list.add(
                    FinancialObservation(
                        title = "Strong savings rate",
                        body = "You retained ${"%.1f".format(rate)}% of your ${MoneyFormatter.format(income, currencyCode)} income, ahead of the 20% benchmark.",
                        explanation = "Calculated as (Income − Expenses) ÷ Income for ${DateHelpers.formatMonthLabel(monthKey, true)}. Transfers are excluded.",
                        metricLabel = "${"%.1f".format(rate)}% saved",
                        tone = "positive"
                    )
                )
            } else if (net < 0L) {
                list.add(
                    FinancialObservation(
                        title = "Negative monthly cash flow",
                        body = "Expenses exceeded income by ${MoneyFormatter.format(abs(net), currencyCode)} this month.",
                        explanation = "Calculated as Income (${MoneyFormatter.format(income, currencyCode)}) − Expenses (${MoneyFormatter.format(expense, currencyCode)}).",
                        metricLabel = MoneyFormatter.format(net, currencyCode, showSign = true),
                        tone = "negative"
                    )
                )
            }
        }

        budgets.filter { it.status == BudgetStatus.OVER }.forEach { b ->
            val over = b.spentSen - b.budget.limitSen
            list.add(
                FinancialObservation(
                    title = "${b.categoryName} exceeded budget",
                    body = "${MoneyFormatter.format(b.spentSen, currencyCode)} spent against your ${MoneyFormatter.format(b.budget.limitSen, currencyCode)} limit (+${MoneyFormatter.format(over, currencyCode)} over).",
                    explanation = "Summed all expense entries assigned to ${b.categoryName} in ${DateHelpers.formatMonthLabel(monthKey, true)}.",
                    metricLabel = "+${MoneyFormatter.format(over, currencyCode)}",
                    tone = "warning"
                )
            )
        }

        if (prevExpense > 0L && expense > 0L) {
            val diff = expense - prevExpense
            val pct = (diff.toDouble() / prevExpense.toDouble()) * 100.0
            val absPct = abs(pct)
            if (absPct >= 5.0) {
                val direction = if (diff < 0L) "below" else "above"
                list.add(
                    FinancialObservation(
                        title = "Spending pace $direction last month",
                        body = "Outflow is ${MoneyFormatter.format(abs(diff), currencyCode)} (${"%.1f".format(absPct)}%) $direction ${DateHelpers.formatMonthLabel(prevKey)}.",
                        explanation = "Compared total expenses in ${DateHelpers.formatMonthLabel(monthKey)} against ${DateHelpers.formatMonthLabel(prevKey)}.",
                        metricLabel = "${if (diff < 0) "-" else "+"}${"%.1f".format(absPct)}%",
                        tone = if (diff < 0L) "positive" else "warning"
                    )
                )
            }
        }

        // Largest category change vs previous month (minimum RM 50 threshold)
        categoryRows.firstOrNull { it.deltaPercent != null && it.previousAmountSen >= 50_00L && abs(it.deltaPercent) >= 15.0 }?.let { row ->
            val d = row.deltaPercent!!
            val verb = if (d > 0) "increased" else "decreased"
            list.add(
                FinancialObservation(
                    title = "${row.name} $verb ${"%.1f".format(abs(d))}%",
                    body = "${MoneyFormatter.format(row.amountSen, currencyCode)} this month vs ${MoneyFormatter.format(row.previousAmountSen, currencyCode)} last month.",
                    explanation = "Month-over-month comparison for ${row.name} using actual recorded expenses (minimum RM 50 baseline).",
                    metricLabel = "${if (d > 0) "+" else ""}${"%.1f".format(d)}%",
                    tone = if (d > 0) "warning" else "positive"
                )
            )
        }

        // Statistical large transaction note (neutral phrasing, requires >= 5 expenses)
        val (start, end) = DateHelpers.monthRangeMillis(monthKey)
        val monthExpenses = transactions.filter { it.type == TransactionType.EXPENSE && it.timestamp in start..end }
        if (monthExpenses.size >= 5) {
            val avg = monthExpenses.sumOf { it.amountSen } / monthExpenses.size.toLong()
            val outlier = monthExpenses.maxByOrNull { it.amountSen }
            if (outlier != null && outlier.amountSen > avg * 3L && outlier.amountSen >= 100_00L) {
                list.add(
                    FinancialObservation(
                        title = "Larger-than-average entry noted",
                        body = "${outlier.merchant} (${MoneyFormatter.format(outlier.amountSen, currencyCode)}) is more than 3× your ${MoneyFormatter.format(avg, currencyCode)} average expense.",
                        explanation = "Statistical comparison against the mean of ${monthExpenses.size} recorded expenses in ${DateHelpers.formatMonthLabel(monthKey)}.",
                        metricLabel = MoneyFormatter.format(outlier.amountSen, currencyCode),
                        tone = "neutral"
                    )
                )
            }
        }

        return list
    }
}
