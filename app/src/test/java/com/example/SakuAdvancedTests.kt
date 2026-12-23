package com.example

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.AssetCategory
import com.example.data.local.BalanceHistoryEntity
import com.example.data.local.BillingFrequency
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryKind
import com.example.data.local.LiabilityCategory
import com.example.data.local.ManualAssetEntity
import com.example.data.local.ManualLiabilityEntity
import com.example.data.local.RecurringBillEntity
import com.example.data.local.SakuDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.ocr.ReceiptOcrEngine
import com.example.data.pdf.PdfStatementEngine
import com.example.data.security.BackupCrypto
import com.example.data.security.LedgerSnapshot
import com.example.domain.AccountBalanceSummary
import com.example.domain.AdvancedFinanceCalculators
import com.example.domain.BalanceSource
import com.example.domain.BillStatus
import com.example.domain.DateHelpers
import com.example.domain.ForecastConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SakuAdvancedTests {

    @Test
    fun subscriptions_normalizationAndSummary() {
        val now = System.currentTimeMillis()
        val subs = listOf(
            SubscriptionEntity(
                id = 1, name = "Spotify", amountSen = 1590L, frequency = BillingFrequency.MONTHLY,
                nextPaymentMillis = now + 2 * 86_400_000L, status = SubscriptionStatus.ACTIVE
            ),
            SubscriptionEntity(
                id = 2, name = "Cloud Backup", amountSen = 12000L, frequency = BillingFrequency.YEARLY,
                nextPaymentMillis = now + 40 * 86_400_000L, status = SubscriptionStatus.ACTIVE
            ),
            SubscriptionEntity(
                id = 3, name = "Gym", amountSen = 10000L, frequency = BillingFrequency.MONTHLY,
                nextPaymentMillis = now + 3 * 86_400_000L, status = SubscriptionStatus.PAUSED
            )
        )
        assertEquals(1000L, AdvancedFinanceCalculators.normalizeToMonthlySen(12000L, BillingFrequency.YEARLY, 30))
        assertEquals(4333L, AdvancedFinanceCalculators.normalizeToMonthlySen(1000L, BillingFrequency.WEEKLY, 30))
        assertEquals(2000L, AdvancedFinanceCalculators.normalizeToMonthlySen(1000L, BillingFrequency.CUSTOM, 15))

        val summary = AdvancedFinanceCalculators.calculateSubscriptionSummary(subs, emptyList(), now)
        assertEquals(2, summary.activeCount)
        assertEquals(1, summary.pausedCount)
        assertEquals(2590L, summary.monthlyTotalSen) // 15.90 + 10.00
        assertEquals(1, summary.upcoming7Days.size)
        assertEquals("Spotify", summary.upcoming7Days.first().name)
    }

    @Test
    fun bills_doubleCountPreventionExcludesPaidBills() {
        val monthKey = "2026-06"
        val (monthStart, _) = DateHelpers.monthRangeMillis(monthKey)
        val paidTx = TransactionEntity(
            id = 99L, amountSen = 12000L, type = TransactionType.EXPENSE, accountId = 1L,
            merchant = "Internet", timestamp = monthStart + 2 * 86_400_000L
        )
        val bills = listOf(
            RecurringBillEntity(
                id = 1L, name = "Internet", amountSen = 12000L,
                dueDateMillis = monthStart + 5 * 86_400_000L,
                lastPaidMillis = monthStart + 2 * 86_400_000L,
                lastPaidAmountSen = 12000L,
                linkedTransactionId = 99L
            ),
            RecurringBillEntity(
                id = 2L, name = "Electricity", amountSen = 8500L,
                dueDateMillis = monthStart + 20 * 86_400_000L
            )
        )
        val summary = AdvancedFinanceCalculators.calculateBillsSummary(
            bills = bills,
            monthKey = monthKey,
            transactions = listOf(paidTx),
            nowMillis = monthStart + 10 * 86_400_000L
        )
        assertEquals(20500L, summary.monthlyCommitmentSen)
        assertEquals(8500L, summary.unpaidRemainingSen) // Internet excluded!
        assertEquals(12000L, summary.paidThisMonthSen)
        val internetItem = summary.items.first { it.bill.id == 1L }
        assertEquals(BillStatus.PAID, internetItem.status)
        assertTrue(internetItem.isLinkedToTransaction)
    }

    @Test
    fun netWorth_separatesCalculatedAndManualAssetsAndLiabilities() {
        val bankAcct = AccountEntity(id = 1, name = "Maybank", type = AccountType.BANK, startingBalanceSen = 10000_00L)
        val ccAcct = AccountEntity(id = 2, name = "Visa", type = AccountType.CREDIT_CARD, startingBalanceSen = -1500_00L)
        val summaries = listOf(
            AccountBalanceSummary(bankAcct, 10000_00L, 0, 0, 0, 100),
            AccountBalanceSummary(ccAcct, -1500_00L, 0, 0, 0, 0)
        )
        val manualAssets = listOf(ManualAssetEntity(id = 1, name = "EPF", category = AssetCategory.INVESTMENT, currentValueSen = 5000_00L))
        val manualLiabs = listOf(ManualLiabilityEntity(id = 1, name = "Car loan", category = LiabilityCategory.LOAN, balanceSen = 2000_00L))
        val history = listOf(BalanceHistoryEntity(id = 1, recordType = "NET_WORTH", valueSen = 11000_00L, timestamp = 1000L))

        val nw = AdvancedFinanceCalculators.calculateNetWorth(summaries, manualAssets, manualLiabs, history)
        assertEquals(15000_00L, nw.totalAssetsSen)
        assertEquals(3500_00L, nw.totalLiabilitiesSen)
        assertEquals(11500_00L, nw.netWorthSen)
        assertEquals(10000_00L, nw.calculatedAssetsSen)
        assertEquals(5000_00L, nw.manualAssetsSen)
        assertEquals(1500_00L, nw.calculatedLiabilitiesSen)
        assertEquals(2000_00L, nw.manualLiabilitiesSen)
        assertTrue(nw.assets.any { it.source == BalanceSource.CALCULATED })
        assertTrue(nw.assets.any { it.source == BalanceSource.MANUAL })
    }

    @Test
    fun forecasting_refusesInsufficientDataAndComputesWithHistory() {
        val monthKey = "2026-06"
        val (monthStart, _) = DateHelpers.monthRangeMillis(monthKey)
        val emptyBills = AdvancedFinanceCalculators.calculateBillsSummary(emptyList(), monthKey, emptyList(), monthStart)
        val insufficient = AdvancedFinanceCalculators.calculateForecast(
            totalBalanceSen = 1000_00L,
            transactions = emptyList(),
            categories = emptyList(),
            billsSummary = emptyBills,
            subscriptions = emptyList(),
            goals = emptyList(),
            monthlyIncomeBaselineSen = 0L,
            monthKey = monthKey,
            currencyCode = "MYR",
            nowMillis = monthStart + 5 * 86_400_000L
        )
        assertFalse(insufficient.hasEnoughData)
        assertEquals(ForecastConfidence.INSUFFICIENT, insufficient.confidence)

        val cats = listOf(CategoryEntity(id = 1, name = "Food", kind = CategoryKind.EXPENSE))
        val txs = listOf(
            TransactionEntity(id = 1, amountSen = 5000_00L, type = TransactionType.INCOME, accountId = 1, merchant = "Salary", timestamp = monthStart + 86_400_000L),
            TransactionEntity(id = 2, amountSen = 100_00L, type = TransactionType.EXPENSE, categoryId = 1, accountId = 1, merchant = "Cafe", timestamp = monthStart + 2 * 86_400_000L),
            TransactionEntity(id = 3, amountSen = 150_00L, type = TransactionType.EXPENSE, categoryId = 1, accountId = 1, merchant = "Grocer", timestamp = monthStart + 4 * 86_400_000L),
            TransactionEntity(id = 4, amountSen = 50_00L, type = TransactionType.EXPENSE, categoryId = 1, accountId = 1, merchant = "Lunch", timestamp = monthStart + 6 * 86_400_000L),
            // Transfer must NOT affect spending forecast
            TransactionEntity(id = 5, amountSen = 1000_00L, type = TransactionType.TRANSFER, accountId = 1, toAccountId = 2, merchant = "Transfer", timestamp = monthStart + 6 * 86_400_000L)
        )
        val forecast = AdvancedFinanceCalculators.calculateForecast(
            totalBalanceSen = 5000_00L,
            transactions = txs,
            categories = cats,
            billsSummary = emptyBills,
            subscriptions = emptyList(),
            goals = emptyList(),
            monthlyIncomeBaselineSen = 5000_00L,
            monthKey = monthKey,
            currencyCode = "MYR",
            nowMillis = monthStart + 10 * 86_400_000L
        )
        assertTrue(forecast.hasEnoughData)
        assertEquals(300_00L, forecast.actualExpenseSen)
        assertTrue(forecast.expectedTotalExpenseSen >= 300_00L)
        assertTrue(forecast.assumptions.isNotEmpty())
        assertEquals(4, forecast.balanceTimeline.size)
    }

    @Test
    fun receiptOcrParser_extractsMerchantDateTotalAndLineItems() {
        val sample = """
            KOPI KEDAI SDN BHD
            Date: 12/06/2026
            Latte Ice 12.50
            Croissant 9.00
            Sub Total 21.50
            GRAND TOTAL RM 22.80
            Cash 50.00
            Change 27.20
        """.trimIndent()
        val res = ReceiptOcrEngine.parseReceiptText(sample)
        assertEquals("KOPI KEDAI SDN BHD", res.merchant)
        assertNotNull(res.dateMillis)
        assertEquals(2280L, res.totalSen)
        assertTrue(res.lineItems.size >= 2)
        assertFalse(res.needsReview)

        val emptyRes = ReceiptOcrEngine.parseReceiptText("")
        assertTrue(emptyRes.needsReview)
        assertEquals(0f, emptyRes.confidence, 0.001f)
    }

    @Test
    fun pdfStatementParser_handlesMultipleBankFormats() {
        val text = """
            Opening Balance 1,000.00
            12/06/2026 GRABFOOD KUALA LUMPUR -24.50 975.50
            14 Jun 2026 SALARY DEPOSIT 4,000.00 CR 4,975.50
            2026-06-15 | TNB ELECTRICITY | 128.40 DR
            Closing Balance 4,847.10
        """.trimIndent()
        val rows = PdfStatementEngine.parseStatementLines(text)
        assertEquals(3, rows.size)
        assertEquals("Expense", rows[0][3])
        assertEquals("24.50", rows[0][2])
        assertEquals("Income", rows[1][3])
        assertEquals("4000.00", rows[1][2])
        assertEquals("Expense", rows[2][3])
        assertEquals("128.40", rows[2][2])
    }

    @Test
    fun backupCryptoV2_roundTripsAllNewEntities() {
        val snap = LedgerSnapshot(
            accounts = listOf(AccountEntity(id = 1, name = "Main", type = AccountType.BANK, startingBalanceSen = 1000_00L)),
            categories = listOf(CategoryEntity(id = 1, name = "Food", kind = CategoryKind.EXPENSE)),
            tags = emptyList(),
            transactions = listOf(
                TransactionEntity(
                    id = 1, amountSen = 2500L, type = TransactionType.EXPENSE, accountId = 1,
                    merchant = "Cafe", timestamp = 1_700_000_000_000L,
                    receiptPath = "/data/receipts/r1.jpg", receiptItemsSummary = "Coffee — RM 25.00"
                )
            ),
            budgets = emptyList(),
            goals = emptyList(),
            contributions = emptyList(),
            history = emptyList(),
            rules = emptyList(),
            subscriptions = listOf(SubscriptionEntity(id = 1, name = "Music", amountSen = 1590L, nextPaymentMillis = 1_700_100_000_000L)),
            bills = listOf(RecurringBillEntity(id = 1, name = "Rent", amountSen = 1200_00L, dueDateMillis = 1_700_200_000_000L)),
            assets = listOf(ManualAssetEntity(id = 1, name = "Gold", category = AssetCategory.OTHER, currentValueSen = 3000_00L)),
            liabilities = listOf(ManualLiabilityEntity(id = 1, name = "Loan", category = LiabilityCategory.LOAN, balanceSen = 500_00L)),
            balanceHistory = listOf(BalanceHistoryEntity(id = 1, recordType = "NET_WORTH", valueSen = 3500_00L, timestamp = 1_700_000_000_000L))
        )
        val encrypted = BackupCrypto.encryptSnapshot(snap, "saku-pass-99")
        val restored = BackupCrypto.decryptSnapshot(encrypted, "saku-pass-99")
        assertEquals(1, restored.subscriptions.size)
        assertEquals("Music", restored.subscriptions.first().name)
        assertEquals(1, restored.bills.size)
        assertEquals("Rent", restored.bills.first().name)
        assertEquals(1, restored.assets.size)
        assertEquals(1, restored.liabilities.size)
        assertEquals(1, restored.balanceHistory.size)
        assertEquals("/data/receipts/r1.jpg", restored.transactions.first().receiptPath)
    }

    @Test
    fun roomMigration_1_to_2_preservesExistingData() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration_test_saku.db"
        context.deleteDatabase(dbName)

        // Create minimal v1 schema directly
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `startingBalanceSen` INTEGER NOT NULL, `currency` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `colorKey` TEXT NOT NULL, `lastFour` TEXT NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amountSen` INTEGER NOT NULL, `currency` TEXT NOT NULL, `type` TEXT NOT NULL, `categoryId` INTEGER, `accountId` INTEGER NOT NULL, `toAccountId` INTEGER, `merchant` TEXT NOT NULL, `description` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `notes` TEXT NOT NULL, `tagsCsv` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                    db.execSQL("INSERT INTO accounts VALUES (1, 'Legacy Bank', 'BANK', 500000, 'MYR', 'bank', 'emerald', '1234', 0, 1000)")
                    db.execSQL("INSERT INTO transactions VALUES (1, 2500, 'MYR', 'EXPENSE', NULL, 1, NULL, 'Legacy Cafe', '', 2000, '', '', 2000, 2000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        SakuDatabase.MIGRATION_1_2.migrate(db)

        // Verify v1 rows preserved & new columns/tables exist
        val acctCursor = db.query("SELECT name, startingBalanceSen FROM accounts WHERE id = 1")
        assertTrue(acctCursor.moveToFirst())
        assertEquals("Legacy Bank", acctCursor.getString(0))
        assertEquals(500000L, acctCursor.getLong(1))
        acctCursor.close()

        val txCursor = db.query("SELECT merchant, receiptPath, receiptItemsSummary FROM transactions WHERE id = 1")
        assertTrue(txCursor.moveToFirst())
        assertEquals("Legacy Cafe", txCursor.getString(0))
        assertTrue(txCursor.isNull(1))
        txCursor.close()

        val subCursor = db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='subscriptions'")
        assertTrue(subCursor.moveToFirst())
        subCursor.close()

        db.close()
        context.deleteDatabase(dbName)
    }
}
