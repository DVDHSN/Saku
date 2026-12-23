package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionType
import com.example.domain.AccountBalanceSummary
import com.example.domain.CurrencyRegistry
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.BalanceSparklineChart
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuIcons
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuTheme

/**
 * 08. Accounts Overview & Inline Account Details
 */
@Composable
fun AccountsOverviewScreen(
    state: SakuUiState,
    onBack: () -> Unit,
    onOpenNetWorth: () -> Unit,
    onNewAccount: () -> Unit,
    onUpdateAccount: (AccountEntity) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onOpenTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.prefs.currencyCode
    val summaries = state.accountSummaries
    var selectedAccountId by remember(summaries) {
        mutableLongStateOf(summaries.firstOrNull()?.account?.id ?: 0L)
    }
    val selectedSummary = summaries.firstOrNull { it.account.id == selectedAccountId } ?: summaries.firstOrNull()
    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }

    val bankTotal = summaries.filter { it.account.type in listOf(AccountType.BANK, AccountType.SAVINGS, AccountType.CREDIT_CARD) }.sumOf { it.currentBalanceSen.coerceAtLeast(0L) }
    val walletTotal = summaries.filter { it.account.type == AccountType.EWALLET }.sumOf { it.currentBalanceSen.coerceAtLeast(0L) }
    val cashTotal = summaries.filter { it.account.type in listOf(AccountType.CASH, AccountType.CUSTOM) }.sumOf { it.currentBalanceSen.coerceAtLeast(0L) }
    val grandPos = (bankTotal + walletTotal + cashTotal).coerceAtLeast(1L)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column {
                            EditorialSectionLabel(text = "Liquidity")
                            Text(
                                "Accounts",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(onClick = onNewAccount) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                HairlineUnderlineTabs(
                    tabs = listOf("Accounts", "Net worth"),
                    selectedIndex = 0,
                    onSelect = { if (it == 1) onOpenNetWorth() }
                )
            }

            // Net Liquidity Hero + 3-Segment Proportional Bar
            item {
                val c = SakuTheme.colors
                val (whole, frac) = MoneyFormatter.splitParts(state.totalBalanceSen)
                SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EditorialSectionLabel(text = "Combined across ${summaries.size} accounts")
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = CurrencyRegistry.symbolFor(currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 5.dp, end = 4.dp)
                                )
                                Text(
                                    whole,
                                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    frac,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                                    color = c.textSecondary,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(c.surfaceElevated),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (bankTotal > 0L) Box(Modifier.weight(bankTotal.toFloat() / grandPos).fillMaxHeight().clip(CircleShape).background(c.positive))
                            if (walletTotal > 0L) Box(Modifier.weight(walletTotal.toFloat() / grandPos).fillMaxHeight().clip(CircleShape).background(c.info))
                            if (cashTotal > 0L) Box(Modifier.weight(cashTotal.toFloat() / grandPos).fillMaxHeight().clip(CircleShape).background(c.warning))
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            AllocationLegend(c.positive, "Bank", bankTotal, currency, Modifier.weight(1f))
                            AllocationLegend(c.info, "eWallet", walletTotal, currency, Modifier.weight(1f))
                            AllocationLegend(c.warning, "Cash", cashTotal, currency, Modifier.weight(1f))
                        }
                    }
                }
            }

            // Bank & Credit list
            val bankList = summaries.filter { it.account.type in listOf(AccountType.BANK, AccountType.SAVINGS, AccountType.CREDIT_CARD) }
            if (bankList.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EditorialSectionLabel(text = "Bank accounts")
                        HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.8.dp)
                        bankList.forEachIndexed { idx, s ->
                            AccountListRow(s, currency, s.account.id == selectedSummary?.account?.id) {
                                selectedAccountId = s.account.id
                            }
                            if (idx < bankList.lastIndex) HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.5f))
                        }
                    }
                }
            }

            // Selected Account Detail (signature sparkline card)
            if (selectedSummary != null) {
                item {
                    val c = SakuTheme.colors
                    val acct = selectedSummary.account
                    val spark = remember(acct, state.transactions) {
                        FinanceCalculators.buildAccountSparkline(acct, state.transactions)
                    }
                    val recentForAcct = remember(acct.id, state.transactions) {
                        state.transactions.filter { it.accountId == acct.id || it.toAccountId == acct.id }.take(3)
                    }
                    val trendPositive = selectedSummary.currentBalanceSen >= (spark.firstOrNull() ?: acct.startingBalanceSen)
                    val sparkColor = if (trendPositive) c.positive else c.negative
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SakuSurfaceCard(cornerRadius = 22.dp, elevation = 2.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        EditorialSectionLabel(text = "Selected${if (acct.lastFour.isNotBlank()) " · •••• ${acct.lastFour}" else ""}")
                                        Text(
                                            "${acct.name} · 30d",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(onClick = { editingAccount = acct }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textSecondary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit", color = MaterialTheme.colorScheme.primary)
                                    }
                                }

                                BalanceSparklineChart(values = spark, lineColor = sparkColor)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "30d ago · ${MoneyFormatter.formatCompact(spark.firstOrNull() ?: acct.startingBalanceSen, currency)}",
                                        style = MonoSmallStyle,
                                        color = c.textSecondary,
                                        maxLines = 1
                                    )
                                    Text(
                                        "Now · ${MoneyFormatter.formatCompact(selectedSummary.currentBalanceSen, currency)}",
                                        style = MonoSmallStyle,
                                        color = sparkColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.8.dp)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${DateHelpers.formatMonthShort(state.selectedMonthKey)} inflow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SakuTheme.colors.textSecondary,
                                    maxLines = 1
                                )
                                Text(
                                    MoneyFormatter.format(selectedSummary.monthInflowSen, currency, includeDecimals = false, showSign = true),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SakuTheme.colors.positive,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${DateHelpers.formatMonthShort(state.selectedMonthKey)} outflow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SakuTheme.colors.textSecondary,
                                    maxLines = 1
                                )
                                Text(
                                    MoneyFormatter.format(-selectedSummary.monthOutflowSen, currency, includeDecimals = false),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selectedSummary.monthOutflowSen > 0L) SakuTheme.colors.negative else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (recentForAcct.isNotEmpty()) {
                            HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.8.dp)
                            recentForAcct.forEach { tx ->
                                val isIn = tx.type == TransactionType.INCOME || (tx.type == TransactionType.TRANSFER && tx.toAccountId == acct.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { onOpenTransaction(tx.id) }
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            tx.merchant,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            DateHelpers.formatDayMonth(tx.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SakuTheme.colors.textSecondary
                                        )
                                    }
                                    Text(
                                        MoneyFormatter.format(if (isIn) tx.amountSen else -tx.amountSen, currency, showSign = true),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isIn) SakuTheme.colors.positive else SakuTheme.colors.negative,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.8.dp)
                    }
                }
            }

            // eWallets & Cash list
            val otherList = summaries.filter { it.account.type in listOf(AccountType.EWALLET, AccountType.CASH, AccountType.CUSTOM) }
            if (otherList.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EditorialSectionLabel(text = "eWallets & Cash")
                        HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.8.dp)
                        otherList.forEachIndexed { idx, s ->
                            AccountListRow(s, currency, s.account.id == selectedSummary?.account?.id) {
                                selectedAccountId = s.account.id
                            }
                            if (idx < otherList.lastIndex) HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }

    editingAccount?.let { acct ->
        var editName by remember(acct) { mutableStateOf(acct.name) }
        var editBal by remember(acct) {
            val (w, f) = MoneyFormatter.splitParts(acct.startingBalanceSen)
            mutableStateOf(w.replace(",", "") + f)
        }
        var editLastFour by remember(acct) { mutableStateOf(acct.lastFour) }
        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = { Text("Edit account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = editBal, onValueChange = { editBal = it }, label = { Text("Opening balance ($currency)") }, singleLine = true)
                    OutlinedTextField(value = editLastFour, onValueChange = { editLastFour = it.take(4) }, label = { Text("Last 4 digits (optional)") }, singleLine = true)
                    TextButton(onClick = { onDeleteAccount(acct); editingAccount = null }) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, tint = SakuTheme.colors.negative, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete account", color = SakuTheme.colors.negative)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val bal = MoneyFormatter.parseToSen(editBal) ?: acct.startingBalanceSen
                    onUpdateAccount(acct.copy(name = editName.trim().ifEmpty { acct.name }, startingBalanceSen = bal, lastFour = editLastFour.trim()))
                    editingAccount = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingAccount = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AllocationLegend(color: Color, label: String, amountSen: Long, currency: String, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
            Text(label, style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
        }
        Text(
            MoneyFormatter.format(amountSen, currency, includeDecimals = false),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun AccountListRow(
    summary: AccountBalanceSummary,
    currency: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val acct = summary.account
    val c = SakuTheme.colors
    val (badgeTint, badgeContainer) = when (acct.type) {
        AccountType.EWALLET -> c.info to c.infoTint
        AccountType.CASH, AccountType.CUSTOM -> c.warning to c.warningTint
        else -> c.positive to c.accentTint
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SakuCategoryBadge(
                icon = SakuIcons.forAccount(acct.type),
                contentDescription = acct.name,
                tint = badgeTint,
                containerColor = if (selected) badgeTint.copy(alpha = 0.22f) else badgeContainer,
                size = 38.dp
            )
            Column {
                Text(
                    acct.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = buildString {
                        if (acct.lastFour.isNotBlank()) append("•••• ${acct.lastFour} · ")
                        append(AccountType.label(acct.type))
                        if (selected) append(" · Selected")
                    },
                    style = MonoSmallStyle,
                    color = SakuTheme.colors.textSecondary
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                MoneyFormatter.format(summary.currentBalanceSen, currency),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (selected) MoneyFormatter.format(summary.monthNetSen, currency, showSign = true)
                else "${summary.sharePercent}% share",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected && summary.monthNetSen >= 0) SakuTheme.colors.positive
                else if (selected) SakuTheme.colors.negative else SakuTheme.colors.textSecondary
            )
        }
    }
}
