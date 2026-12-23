package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.ocr.ReceiptOcrEngine
import com.example.domain.CurrencyRegistry
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.EditorialCalloutBlock
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuHairlineButton
import com.example.ui.components.SakuIcons
import com.example.ui.theme.FiraCode
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuTheme

/**
 * 05. Transaction History (Activity) — Swiss Ledger Minimalism
 */
@Composable
fun TransactionHistoryScreen(
    state: SakuUiState,
    onShiftMonth: (Int) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var showCatFilter by remember { mutableStateOf(false) }
    var showAcctFilter by remember { mutableStateOf(false) }
    var showMonthFilter by remember { mutableStateOf(false) }

    val currency = state.prefs.currencyCode
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val acctMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val (monthStart, monthEnd) = remember(state.selectedMonthKey) {
        DateHelpers.monthRangeMillis(state.selectedMonthKey)
    }

    val filtered = remember(state.transactions, state.selectedMonthKey, searchQuery, selectedCategoryId, selectedAccountId) {
        val q = searchQuery.trim().lowercase()
        state.transactions.filter { tx ->
            val inMonth = tx.timestamp in monthStart..monthEnd
            val matchCat = selectedCategoryId == null || tx.categoryId == selectedCategoryId
            val matchAcct = selectedAccountId == null || tx.accountId == selectedAccountId || tx.toAccountId == selectedAccountId
            val matchQuery = q.isEmpty() ||
                tx.merchant.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.tagsCsv.lowercase().contains(q) ||
                (catMap[tx.categoryId]?.name?.lowercase()?.contains(q) == true)
            inMonth && matchCat && matchAcct && matchQuery
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { DateHelpers.dayKey(it.timestamp) }
            .entries.sortedByDescending { it.key }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Minimal Header: Activity + Search / Filter / Import toggles
            item {
                val hasActiveFilter = selectedCategoryId != null || selectedAccountId != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Activity",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showSearch = !showSearch },
                            modifier = Modifier.testTag("activity_search_toggle")
                        ) {
                            Icon(
                                if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = if (showSearch) "Close search" else "Search transactions",
                                tint = if (showSearch || searchQuery.isNotEmpty()) MaterialTheme.colorScheme.primary else SakuTheme.colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier.testTag("activity_filter_toggle")
                        ) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = "Filter transactions",
                                tint = if (showFilters || hasActiveFilter) MaterialTheme.colorScheme.primary else SakuTheme.colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenImport,
                            modifier = Modifier.testTag("activity_import_btn")
                        ) {
                            Icon(
                                Icons.Outlined.UploadFile,
                                contentDescription = "Import statement",
                                tint = SakuTheme.colors.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Collapsible search & filters + warm month summary strip
            item {
                val hasActiveFilter = selectedCategoryId != null || selectedAccountId != null
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(visible = showSearch || searchQuery.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = "Search",
                                tint = SakuTheme.colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("activity_search_input"),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "Search merchant or category",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SakuTheme.colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    inner()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                Text(
                                    "Clear",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { searchQuery = "" }
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showFilters || hasActiveFilter) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UnderlineFilterChip(
                                label = DateHelpers.formatMonthLabel(state.selectedMonthKey),
                                active = true,
                                showDropdown = true,
                                onClick = { showMonthFilter = true }
                            )
                            UnderlineFilterChip(
                                label = selectedCategoryId?.let { catMap[it]?.name } ?: "Category",
                                active = selectedCategoryId != null,
                                showDropdown = true,
                                onClick = { showCatFilter = true }
                            )
                            UnderlineFilterChip(
                                label = selectedAccountId?.let { acctMap[it]?.name } ?: "Account",
                                active = selectedAccountId != null,
                                showDropdown = true,
                                onClick = { showAcctFilter = true }
                            )
                            Text(
                                "Accounts",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onOpenAccounts)
                                    .padding(horizontal = 4.dp, vertical = 10.dp)
                                    .testTag("activity_accounts_btn")
                            )
                        }
                    }

                    // Warm rounded month summary strip (sage income / terracotta expense)
                    Surface(
                        onClick = { showMonthFilter = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateHelpers.formatMonthLabel(state.selectedMonthKey),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = MoneyFormatter.format(state.monthIncomeSen, currency, includeDecimals = false, showSign = true),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                color = if (state.monthIncomeSen > 0L) SakuTheme.colors.positive else SakuTheme.colors.textSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = MoneyFormatter.format(-state.monthExpenseSen, currency, includeDecimals = false),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                color = if (state.monthExpenseSen > 0L) SakuTheme.colors.negative else SakuTheme.colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                    }
                }
            }

            if (grouped.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = SakuTheme.colors.textSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            "No transactions",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Tap + to record an entry or adjust filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SakuTheme.colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (searchQuery.isNotEmpty() || selectedCategoryId != null || selectedAccountId != null) {
                            TextButton(onClick = {
                                searchQuery = ""
                                selectedCategoryId = null
                                selectedAccountId = null
                            }) {
                                Text("Clear filters", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } else {
                grouped.forEach { (_, txs) ->
                    val sampleTs = txs.first().timestamp
                    val dayNet = txs.sumOf { tx ->
                        when (tx.type) {
                            TransactionType.INCOME -> tx.amountSen
                            TransactionType.EXPENSE -> -tx.amountSen
                            else -> 0L
                        }
                    }
                    item(key = "hdr_$sampleTs") {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = DateHelpers.groupHeaderForDay(sampleTs).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = MoneyFormatter.format(dayNet, currency, showSign = dayNet != 0L),
                                    style = MonoSmallStyle,
                                    color = when {
                                        dayNet > 0L -> SakuTheme.colors.positive
                                        dayNet < 0L -> SakuTheme.colors.negative
                                        else -> SakuTheme.colors.textSecondary
                                    }
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f), thickness = 0.8.dp)
                            txs.forEachIndexed { idx, tx ->
                                TransactionLedgerRow(
                                    tx = tx,
                                    categoryName = if (tx.type == TransactionType.TRANSFER) "Transfer" else catMap[tx.categoryId]?.name ?: "Uncategorised",
                                    categoryIconKey = if (tx.type == TransactionType.TRANSFER) "transfer" else catMap[tx.categoryId]?.iconKey ?: "category",
                                    accountName = acctMap[tx.accountId]?.name ?: "Account",
                                    currencyCode = currency,
                                    onClick = { onOpenTransaction(tx.id) }
                                )
                                if (idx < txs.lastIndex) {
                                    HorizontalDivider(
                                        color = SakuTheme.colors.hairline.copy(alpha = 0.7f),
                                        thickness = 0.6.dp,
                                        modifier = Modifier.padding(start = 54.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthFilter) {
        AlertDialog(
            onDismissRequest = { showMonthFilter = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Select month") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onShiftMonth(-1) }) { Text("Prev") }
                    Text(DateHelpers.formatMonthLabel(state.selectedMonthKey), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onShiftMonth(1) }) { Text("Next") }
                }
            },
            confirmButton = { TextButton(onClick = { showMonthFilter = false }) { Text("Done", color = MaterialTheme.colorScheme.primary) } }
        )
    }

    if (showCatFilter) {
        AlertDialog(
            onDismissRequest = { showCatFilter = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Category") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FilterPickRow("All categories", selectedCategoryId == null) {
                        selectedCategoryId = null; showCatFilter = false
                    }
                    state.categories.filter { !it.isArchived }.forEach { c ->
                        FilterPickRow(c.name, selectedCategoryId == c.id) {
                            selectedCategoryId = c.id; showCatFilter = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCatFilter = false }) { Text("Close") } }
        )
    }

    if (showAcctFilter) {
        AlertDialog(
            onDismissRequest = { showAcctFilter = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Account") },
            text = {
                Column {
                    FilterPickRow("All accounts", selectedAccountId == null) {
                        selectedAccountId = null; showAcctFilter = false
                    }
                    state.accounts.filter { !it.isArchived }.forEach { a ->
                        FilterPickRow(a.name, selectedAccountId == a.id) {
                            selectedAccountId = a.id; showAcctFilter = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAcctFilter = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun UnderlineFilterChip(
    label: String,
    active: Boolean,
    showDropdown: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (active) MaterialTheme.colorScheme.onBackground else SakuTheme.colors.textSecondary
            )
            if (showDropdown) {
                Icon(
                    Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onBackground else SakuTheme.colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(1.5.dp)
                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
        )
    }
}

@Composable
private fun FilterPickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        if (selected) Text("Active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * 07. Transaction Details — Swiss Receipt Layout
 */
@Composable
fun TransactionDetailsScreen(
    tx: TransactionEntity,
    state: SakuUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onClearReceipt: () -> Unit = {}
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val currency = state.prefs.currencyCode
    val category = state.categories.firstOrNull { it.id == tx.categoryId }
    val fromAccount = state.accounts.firstOrNull { it.id == tx.accountId }
    val toAccount = state.accounts.firstOrNull { it.id == tx.toAccountId }
    val budgetImpact = state.budgetProgress.firstOrNull { it.budget.categoryId == tx.categoryId }
    val isIncome = tx.type == TransactionType.INCOME
    val isTransfer = tx.type == TransactionType.TRANSFER
    val (whole, frac) = MoneyFormatter.splitParts(tx.amountSen)
    val prefix = when {
        isIncome -> "+"
        isTransfer -> ""
        else -> "-"
    }
    val heroColor = when {
        isIncome -> SakuTheme.colors.positive
        isTransfer -> MaterialTheme.colorScheme.onBackground
        else -> SakuTheme.colors.negative
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tx_detail_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    EditorialSectionLabel(text = "Entry")
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("tx_detail_edit")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit transaction", tint = SakuTheme.colors.textSecondary, modifier = Modifier.size(19.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val iconKey = if (isTransfer) "transfer" else category?.iconKey ?: "category"
                        val (badgeTint, badgeBg) = when {
                            isIncome -> SakuTheme.colors.positive to SakuTheme.colors.accentTint
                            isTransfer -> SakuTheme.colors.info to SakuTheme.colors.infoTint
                            else -> SakuIcons.categoryStyle(iconKey)
                        }
                        SakuCategoryBadge(
                            icon = SakuIcons.forCategory(iconKey),
                            tint = badgeTint,
                            containerColor = badgeBg,
                            contentDescription = category?.name,
                            size = 38.dp,
                            iconSize = 18.dp
                        )
                        EditorialSectionLabel(
                            text = if (isTransfer) "Transfer" else (category?.name ?: "Uncategorised")
                        )
                    }
                    Text(
                        text = tx.merchant,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$prefix${CurrencyRegistry.symbolFor(currency)} $whole",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp),
                            color = heroColor
                        )
                        Text(
                            text = frac,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
                            color = SakuTheme.colors.textSecondary,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Text(
                        text = "${DateHelpers.formatFullDate(tx.timestamp)} · ${DateHelpers.formatTime(tx.timestamp)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SakuTheme.colors.textSecondary
                    )
                }

                HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.7.dp)

                DetailRow("Account", fromAccount?.name ?: "Deleted account")
                if (isTransfer && toAccount != null) {
                    HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.65f), thickness = 0.6.dp)
                    DetailRow("Destination", toAccount.name)
                }
                if (budgetImpact != null) {
                    HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.65f), thickness = 0.6.dp)
                    DetailRow(
                        "Budget",
                        "${MoneyFormatter.format(budgetImpact.spentSen, currency, includeDecimals = false)} / ${MoneyFormatter.format(budgetImpact.budget.limitSen, currency, includeDecimals = false)}"
                    )
                }
                if (tx.tagsCsv.isNotBlank()) {
                    HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.65f), thickness = 0.6.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tags", style = MaterialTheme.typography.bodyMedium, color = SakuTheme.colors.textSecondary)
                        Text(
                            text = tx.tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("  ") { "#${it.removePrefix("#")}" },
                            style = MonoSmallStyle,
                            color = SakuTheme.colors.textSecondary
                        )
                    }
                }
                HorizontalDivider(color = SakuTheme.colors.hairline, thickness = 0.7.dp)

                if (tx.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    EditorialCalloutBlock(accentColor = SakuTheme.colors.hairline) {
                        EditorialSectionLabel(text = "Note")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(tx.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                    }
                }

                if (!tx.receiptPath.isNullOrBlank() || !tx.receiptItemsSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    EditorialCalloutBlock(accentColor = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorialSectionLabel(text = "Receipt")
                            TextButton(onClick = {
                                ReceiptOcrEngine.deleteReceiptFile(tx.receiptPath)
                                onClearReceipt()
                            }) {
                                Text("Remove", style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.negative)
                            }
                        }
                        if (!tx.receiptItemsSummary.isNullOrBlank()) {
                            Text(tx.receiptItemsSummary, style = MaterialTheme.typography.bodySmall, color = SakuTheme.colors.textSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Duplicate entry",
                    style = MaterialTheme.typography.labelLarge,
                    color = SakuTheme.colors.textSecondary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onDuplicate)
                        .padding(vertical = 10.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SakuHairlineButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).testTag("tx_detail_edit_btn")
                ) {
                    Text("Edit", style = MaterialTheme.typography.labelLarge)
                }
                Surface(
                    onClick = { confirmDelete = true },
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Transparent,
                    contentColor = SakuTheme.colors.negative,
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, SakuTheme.colors.hairline),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("tx_detail_delete_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Delete", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete this entry?") },
            text = { Text("${tx.merchant} (${MoneyFormatter.format(tx.amountSen, currency)}) will be removed and balances recalculated.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", color = SakuTheme.colors.negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SakuTheme.colors.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onBackground)
    }
}
