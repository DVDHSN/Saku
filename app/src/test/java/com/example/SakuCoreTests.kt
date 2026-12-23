package com.example

import com.example.data.csv.CsvEngine
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryKind
import com.example.data.local.GoalContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.security.BackupCrypto
import com.example.data.security.LedgerSnapshot
import com.example.domain.BudgetStatus
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SakuCoreTests {

    @Test
    fun moneyFormatter_exactSenParsingAndFormatting() {
        assertEquals(1245050L, MoneyFormatter.parseToSen("RM 12,450.50"))
        assertEquals(2400L, MoneyFormatter.parseToSen("24"))
        assertEquals(0L, MoneyFormatter.parseToSen("0.00"))
        assertEquals(1999L, MoneyFormatter.parseToSen("19.994"))
        assertNull(MoneyFormatter.parseToSen(""))
        assertEquals("RM 1,250.75", MoneyFormatter.format(125075L, "MYR"))
        assertEquals("+RM 50.00", MoneyFormatter.format(5000L, "MYR", showSign = true))
        assertEquals("-RM 12.30", MoneyFormatter.format(-1230L, "MYR"))
    }

    @Test
    fun moneyFormatter_expressionEvaluation() {
        assertEquals(3000L, MoneyFormatter.evaluateExpression("12+18"))
        assertEquals(2500L, MoneyFormatter.evaluateExpression("10+5×3"))
        assertEquals(1500L, MoneyFormatter.evaluateExpression("30÷2"))
        assertEquals(0L, MoneyFormatter.evaluateExpression("10÷0"))
        assertEquals(1450L, MoneyFormatter.evaluateExpression("20.00-5.50"))
    }

    @Test
    fun calculators_transfersExcludedFromIncomeAndExpense() {
        val monthKey = "2026-06"
        val (monthStart, _) = DateHelpers.monthRangeMillis(monthKey)
        val bank = AccountEntity(id = 1, name = "Maybank", type = AccountType.BANK, startingBalanceSen = 1000_00L)
        val wallet = AccountEntity(id = 2, name = "TNG eWallet", type = AccountType.EWALLET, startingBalanceSen = 100_00L)
        val txs = listOf(
            TransactionEntity(id = 1, amountSen = 5000_00L, type = TransactionType.INCOME, accountId = 1, merchant = "Salary", timestamp = monthStart + 86_400_000L),
            TransactionEntity(id = 2, amountSen = 1200_00L, type = TransactionType.EXPENSE, accountId = 1, merchant = "Rent", timestamp = monthStart + 172_800_000L),
            TransactionEntity(id = 3, amountSen = 300_00L, type = TransactionType.TRANSFER, accountId = 1, toAccountId = 2, merchant = "Top up", timestamp = monthStart + 259_200_000L)
        )

        val (income, expense, net) = FinanceCalculators.calculatePeriodCashFlow(txs, monthKey)
        assertEquals(5000_00L, income)
        assertEquals(1200_00L, expense)
        assertEquals(3800_00L, net)

        val summaries = FinanceCalculators.calculateAccountBalances(listOf(bank, wallet), txs, monthKey)
        val bankBal = summaries.first { it.account.id == 1L }.currentBalanceSen
        val walletBal = summaries.first { it.account.id == 2L }.currentBalanceSen
        assertEquals(4500_00L, bankBal) // 1000 + 5000 - 1200 - 300
        assertEquals(400_00L, walletBal) // 100 + 300
    }

    @Test
    fun calculators_budgetsAndGoalsAndEmptyHealth() {
        val monthKey = "2026-06"
        val (monthStart, _) = DateHelpers.monthRangeMillis(monthKey)
        val food = CategoryEntity(id = 10, name = "Food", kind = CategoryKind.EXPENSE)
        val budget = BudgetEntity(id = 1, categoryId = 10, monthKey = monthKey, limitSen = 500_00L, alertThresholdPercent = 80)
        val txs = listOf(
            TransactionEntity(id = 1, amountSen = 550_00L, type = TransactionType.EXPENSE, categoryId = 10, accountId = 1, merchant = "Groceries", timestamp = monthStart + 1000L)
        )
        val progress = FinanceCalculators.calculateBudgetProgress(listOf(budget), listOf(food), txs, monthKey, monthStart + 15L * 86_400_000L)
        assertEquals(1, progress.size)
        assertEquals(BudgetStatus.OVER, progress[0].status)
        assertEquals(-50_00L, progress[0].remainingSen)

        val goal = SavingsGoalEntity(id = 1, name = "Emergency", targetSen = 10000_00L, monthlyTargetSen = 500_00L)
        val contribs = listOf(
            GoalContributionEntity(id = 1, goalId = 1, amountSen = 2500_00L),
            GoalContributionEntity(id = 2, goalId = 1, amountSen = -500_00L)
        )
        val gp = FinanceCalculators.calculateGoalProgress(listOf(goal), contribs).first()
        assertEquals(2000_00L, gp.savedSen)
        assertEquals(20, gp.percentComplete)

        val emptyHealth = FinanceCalculators.calculateHealthScore(0L, 0L, 0L, emptyList())
        assertEquals(0, emptyHealth.totalScore)
    }

    @Test
    fun csvEngine_parsesAndFlagsDuplicatesAndErrors() {
        val csv = """
            Date,Merchant,Amount,Type
            12/06/2026,"Nasi Lemak, Village Park",18.50,Expense
            bad-date,Unknown Store,10.00,Expense
            12/06/2026,Bonus,500.00,Income
        """.trimIndent()
        val doc = CsvEngine.parseCsvText(csv, "stmt.csv")
        assertEquals(3, doc.rows.size)
        val existingTs = DateHelpers.parseFlexibleDate("12/06/2026")!!
        val existing = listOf(
            TransactionEntity(id = 9, amountSen = 1850L, type = TransactionType.EXPENSE, accountId = 1, merchant = "Nasi Lemak", timestamp = existingTs)
        )
        val preview = CsvEngine.buildPreview(doc, doc.mapping, 1L, existing, emptyList()) { null }
        assertTrue(preview[0].isDuplicate)
        assertNotNull(preview[1].error)
        assertEquals(TransactionType.INCOME, preview[2].type)
        assertEquals(50000L, preview[2].amountSen)
    }

    @Test
    fun backupCrypto_pinAndEncryptedRoundTrip() {
        val hash = BackupCrypto.hashPin("4829")
        assertTrue(BackupCrypto.verifyPin("4829", hash))
        assertFalse(BackupCrypto.verifyPin("1234", hash))

        val snapshot = LedgerSnapshot(
            accounts = listOf(AccountEntity(id = 1, name = "Main", type = AccountType.BANK, startingBalanceSen = 2500_00L)),
            categories = listOf(CategoryEntity(id = 1, name = "Food", kind = CategoryKind.EXPENSE)),
            tags = emptyList(),
            transactions = listOf(TransactionEntity(id = 1, amountSen = 1250L, type = TransactionType.EXPENSE, categoryId = 1, accountId = 1, merchant = "Cafe", timestamp = 1718150400000L)),
            budgets = emptyList(),
            goals = emptyList(),
            contributions = emptyList(),
            history = emptyList(),
            rules = emptyList()
        )
        val encrypted = BackupCrypto.encryptSnapshot(snapshot, "saku-strong-pass")
        val restored = BackupCrypto.decryptSnapshot(encrypted, "saku-strong-pass")
        assertEquals(1, restored.accounts.size)
        assertEquals(2500_00L, restored.accounts[0].startingBalanceSen)
        assertEquals("Cafe", restored.transactions[0].merchant)

        var failed = false
        try {
            BackupCrypto.decryptSnapshot(encrypted, "wrong-password")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Expected wrong password decryption to fail", failed)
    }

    @Test
    fun calculators_computeAvailableBalanceAndExcludeEditedTransaction() {
        val bank = AccountEntity(id = 1, name = "Maybank", type = AccountType.BANK, startingBalanceSen = 100_00L)
        val wallet = AccountEntity(id = 2, name = "TNG eWallet", type = AccountType.EWALLET, startingBalanceSen = 50_00L)
        val txs = listOf(
            TransactionEntity(id = 10, amountSen = 80_00L, type = TransactionType.EXPENSE, accountId = 1, merchant = "Groceries", timestamp = 1718150400000L),
            TransactionEntity(id = 11, amountSen = 25_00L, type = TransactionType.TRANSFER, accountId = 2, toAccountId = 1, merchant = "Top up", timestamp = 1718150400000L)
        )

        // Bank: 100 - 80 + 25 = 45.00; Wallet: 50 - 25 = 25.00
        assertEquals(45_00L, FinanceCalculators.computeAvailableBalanceSen(bank, txs))
        assertEquals(25_00L, FinanceCalculators.computeAvailableBalanceSen(wallet, txs))

        // Excluding tx 10 credits back RM 80.00 to bank => 125.00
        assertEquals(125_00L, FinanceCalculators.computeAvailableBalanceSen(bank, txs, excludeTransactionId = 10L))
        // Excluding tx 11 reverses the transfer => bank 20.00, wallet 50.00
        assertEquals(20_00L, FinanceCalculators.computeAvailableBalanceSen(bank, txs, excludeTransactionId = 11L))
        assertEquals(50_00L, FinanceCalculators.computeAvailableBalanceSen(wallet, txs, excludeTransactionId = 11L))
    }

    @Test
    fun calculators_validateOutgoingBalanceEnforcesRules() {
        val bank = AccountEntity(id = 1, name = "Maybank", type = AccountType.BANK, startingBalanceSen = 100_00L)
        val wallet = AccountEntity(id = 2, name = "TNG eWallet", type = AccountType.EWALLET, startingBalanceSen = 50_00L)
        val cash = AccountEntity(id = 3, name = "Cash", type = AccountType.CASH, startingBalanceSen = 30_00L)
        val creditCard = AccountEntity(id = 4, name = "Visa", type = AccountType.CREDIT_CARD, startingBalanceSen = 0L)
        val txs = listOf(
            TransactionEntity(id = 10, amountSen = 80_00L, type = TransactionType.EXPENSE, accountId = 1, merchant = "Groceries", timestamp = 1718150400000L)
        ) // Bank has 20.00 left

        // TRANSFER > available blocked, == available allowed
        assertEquals(
            "Insufficient balance in Maybank. Available: RM 20.00.",
            FinanceCalculators.validateOutgoingBalance(bank, TransactionType.TRANSFER, 20_01L, "MYR", txs)
        )
        assertNull(FinanceCalculators.validateOutgoingBalance(bank, TransactionType.TRANSFER, 20_00L, "MYR", txs))

        // EXPENSE > available blocked on BANK, EWALLET, CASH
        assertNotNull(FinanceCalculators.validateOutgoingBalance(bank, TransactionType.EXPENSE, 25_00L, "MYR", txs))
        assertNotNull(FinanceCalculators.validateOutgoingBalance(wallet, TransactionType.EXPENSE, 50_01L, "MYR", txs))
        assertNotNull(FinanceCalculators.validateOutgoingBalance(cash, TransactionType.EXPENSE, 30_01L, "MYR", txs))

        // Editing existing tx credits back its original amount (20.00 + 80.00 = 100.00)
        assertNull(FinanceCalculators.validateOutgoingBalance(bank, TransactionType.EXPENSE, 100_00L, "MYR", txs, excludeTransactionId = 10L))
        assertNotNull(FinanceCalculators.validateOutgoingBalance(bank, TransactionType.EXPENSE, 100_01L, "MYR", txs, excludeTransactionId = 10L))

        // CREDIT_CARD EXPENSE allowed, TRANSFER out of zero/negative credit card blocked
        assertNull(FinanceCalculators.validateOutgoingBalance(creditCard, TransactionType.EXPENSE, 500_00L, "MYR", txs))
        assertEquals(
            "Insufficient balance in Visa. Available: RM 0.00.",
            FinanceCalculators.validateOutgoingBalance(creditCard, TransactionType.TRANSFER, 10_00L, "MYR", txs)
        )

        // Legacy negative balance displays cleanly as RM 0.00 available
        val legacyOverdrawn = AccountEntity(id = 5, name = "Old Bank", type = AccountType.BANK, startingBalanceSen = -50_00L)
        assertEquals(
            "Insufficient balance in Old Bank. Available: RM 0.00.",
            FinanceCalculators.validateOutgoingBalance(legacyOverdrawn, TransactionType.EXPENSE, 1_00L, "MYR", emptyList())
        )

        // INCOME always allowed
        assertNull(FinanceCalculators.validateOutgoingBalance(legacyOverdrawn, TransactionType.INCOME, 500_00L, "MYR", emptyList()))
    }
}
