package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.BillingFrequency
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryKind
import com.example.data.local.RecurringBillEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.domain.AdvancedFinanceCalculators
import com.example.domain.BillItemSummary
import com.example.domain.BillStatus
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuHairlineButton
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme

@Composable
fun PlanningSubHeader(
    activeTab: Int,
    onTabSelected: (Int) -> Unit,
    onAddClick: () -> Unit,
    addButtonTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Planning",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            SakuHairlineButton(
                onClick = onAddClick,
                modifier = Modifier.testTag(addButtonTag)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "New",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("New", style = MaterialTheme.typography.labelLarge)
            }
        }
        HairlineUnderlineTabs(
            tabs = listOf("Budgets", "Goals", "Bills", "Subs"),
            selectedIndex = activeTab,
            onSelect = onTabSelected
        )
    }
}

// ==================== SUBSCRIPTIONS ====================

@Composable
fun SubscriptionsScreen(
    state: SakuUiState,
    onSelectTab: (Int) -> Unit,
    onSaveSubscription: (SubscriptionEntity) -> Unit,
    onDeleteSubscription: (SubscriptionEntity) -> Unit,
    onRecordPayment: (SubscriptionEntity) -> Unit
) {
    BackHandler { onSelectTab(0) }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    val summary = state.subscriptionSummary
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }

    var showEditor by remember { mutableStateOf(false) }
    var editingSub by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var detailSub by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var statusFilter by remember { mutableStateOf(SubscriptionStatus.ACTIVE) }

    val filtered = remember(state.subscriptions, statusFilter) {
        state.subscriptions
            .filter { it.status == statusFilter }
            .sortedBy { it.nextPaymentMillis }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            PlanningSubHeader(
                activeTab = 3,
                onTabSelected = onSelectTab,
                onAddClick = {
                    editingSub = null
                    showEditor = true
                },
                addButtonTag = "add_subscription_button"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Hero monthly & yearly commitment
                item {
                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                EditorialSectionLabel("Monthly cost")
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormatter.format(summary?.monthlyTotalSen ?: 0L, currency),
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                EditorialSectionLabel("Yearly")
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormatter.formatCompact(summary?.yearlyTotalSen ?: 0L, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = c.info,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${summary?.activeCount ?: 0} active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.positive,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Upcoming within 7 days (open hairline section)
                if (summary != null && summary.upcoming7Days.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(color = c.hairline, thickness = 0.8.dp)
                            Spacer(modifier = Modifier.height(2.dp))
                            EditorialSectionLabel("Due within 7 days")
                            summary.upcoming7Days.forEach { sub ->
                                val days = AdvancedFinanceCalculators.daysBetweenToday(sub.nextPaymentMillis)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { detailSub = sub },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            sub.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (days <= 0) "Today" else "In $days day(s) · ${DateHelpers.formatDayMonth(sub.nextPaymentMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (days <= 2) c.warning else c.textSecondary
                                        )
                                    }
                                    Text(
                                        MoneyFormatter.format(sub.amountSen, currency),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            HorizontalDivider(color = c.hairline, thickness = 0.8.dp)
                        }
                    }
                }

                // Minimal underline status filter row
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        SubscriptionStatus.all.forEach { status ->
                            val count = state.subscriptions.count { it.status == status }
                            val active = statusFilter == status
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { statusFilter = status }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${SubscriptionStatus.label(status)} ($count)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (active) MaterialTheme.colorScheme.onBackground else c.textSecondary,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Autorenew,
                                contentDescription = "No subscriptions",
                                tint = c.textSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No ${SubscriptionStatus.label(statusFilter).lowercase()} subscriptions",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (statusFilter == SubscriptionStatus.ACTIVE) {
                                TextButton(onClick = { editingSub = null; showEditor = true }) {
                                    Text("Add subscription", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { sub ->
                        val catName = catMap[sub.categoryId]?.name ?: "Subscriptions"
                        val monthlyEq = AdvancedFinanceCalculators.normalizeToMonthlySen(sub.amountSen, sub.frequency, sub.customIntervalDays)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { detailSub = sub }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (sub.provider.isNotBlank()) append("${sub.provider} · ")
                                        append(BillingFrequency.label(sub.frequency, sub.customIntervalDays))
                                        append(" · $catName")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sub.status == SubscriptionStatus.ACTIVE) {
                                    Text(
                                        text = "Next: ${DateHelpers.formatFullDate(sub.nextPaymentMillis)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                        color = c.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = MoneyFormatter.format(sub.amountSen, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (sub.frequency != BillingFrequency.MONTHLY) {
                                    Text(
                                        text = "${MoneyFormatter.formatCompact(monthlyEq, currency)}/mo",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                        color = c.textSecondary
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = c.hairline)
                    }
                }

                // Category breakdown
                if (summary != null && summary.categoryTotals.isNotEmpty()) {
                    item {
                        val maxTotal = (summary.categoryTotals.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            EditorialSectionLabel("Monthly breakdown")
                            val barColors = listOf(c.info, c.warning, c.negative, c.positive, c.textSecondary)
                            summary.categoryTotals.forEachIndexed { idx, (catName, amt) ->
                                val barColor = barColors[idx % barColors.size]
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(catName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                                        Text(
                                            MoneyFormatter.format(amt, currency),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                            color = c.textSecondary
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(c.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((amt.toFloat() / maxTotal.toFloat()).coerceIn(0.05f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(barColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detailSub?.let { sub ->
        val acctName = state.accounts.firstOrNull { it.id == sub.accountId }?.name ?: "Unassigned"
        val catName = catMap[sub.categoryId]?.name ?: "Subscriptions"
        AlertDialog(
            onDismissRequest = { detailSub = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(sub.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine("Amount", MoneyFormatter.format(sub.amountSen, currency))
                    InfoLine("Cycle", BillingFrequency.label(sub.frequency, sub.customIntervalDays))
                    InfoLine("Next due", DateHelpers.formatFullDate(sub.nextPaymentMillis))
                    InfoLine("Status", SubscriptionStatus.label(sub.status))
                    InfoLine("Category", catName)
                    InfoLine("Account", acctName)
                    if (sub.notes.isNotBlank()) {
                        HorizontalDivider(color = c.hairline)
                        Text(sub.notes, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sub.status == SubscriptionStatus.ACTIVE) {
                        TextButton(onClick = {
                            onRecordPayment(sub)
                            detailSub = null
                        }) {
                            Text("Log payment", color = c.positive)
                        }
                    }
                    TextButton(onClick = {
                        editingSub = sub
                        detailSub = null
                        showEditor = true
                    }) {
                        Text("Edit", color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailSub = null }) { Text("Close") }
            }
        )
    }

    if (showEditor) {
        SubscriptionEditorDialog(
            currency = currency,
            categories = state.categories.filter { it.kind == CategoryKind.EXPENSE && !it.isArchived },
            accounts = state.accounts.filter { !it.isArchived },
            existing = editingSub,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveSubscription(it)
                showEditor = false
            },
            onDelete = {
                onDeleteSubscription(it)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionEditorDialog(
    currency: String,
    categories: List<CategoryEntity>,
    accounts: List<AccountEntity>,
    existing: SubscriptionEntity?,
    onDismiss: () -> Unit,
    onSave: (SubscriptionEntity) -> Unit,
    onDelete: (SubscriptionEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var provider by remember { mutableStateOf(existing?.provider ?: "") }
    var amount by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.amountSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var frequency by remember { mutableStateOf(existing?.frequency ?: BillingFrequency.MONTHLY) }
    var customDays by remember { mutableStateOf((existing?.customIntervalDays ?: 30).toString()) }
    var status by remember { mutableStateOf(existing?.status ?: SubscriptionStatus.ACTIVE) }
    var nextMillis by remember { mutableLongStateOf(existing?.nextPaymentMillis ?: System.currentTimeMillis()) }
    var categoryId by remember {
        mutableStateOf(existing?.categoryId ?: categories.firstOrNull { it.name.contains("Sub", true) }?.id ?: categories.firstOrNull()?.id)
    }
    var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (existing == null) "New subscription" else "Edit subscription")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete subscription", tint = SakuTheme.colors.negative)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sub_name_input")
                )
                OutlinedTextField(
                    value = provider,
                    onValueChange = { provider = it },
                    label = { Text("Provider (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sub_amount_input")
                )
                EditorialSectionLabel("Cycle")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BillingFrequency.all) { f ->
                        CompactPill(
                            label = if (f == BillingFrequency.CUSTOM) "Custom" else BillingFrequency.label(f),
                            selected = frequency == f,
                            onClick = { frequency = f }
                        )
                    }
                }
                if (frequency == BillingFrequency.CUSTOM) {
                    OutlinedTextField(
                        value = customDays,
                        onValueChange = { customDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Interval (days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                EditorialSectionLabel("Status")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SubscriptionStatus.all) { s ->
                        CompactPill(
                            label = SubscriptionStatus.label(s),
                            selected = status == s,
                            onClick = { status = s }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showDatePicker = true },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Next payment", style = MaterialTheme.typography.bodyMedium)
                    Text(DateHelpers.formatFullDate(nextMillis), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (categories.isNotEmpty()) {
                    EditorialSectionLabel("Category")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            CompactPill(cat.name, categoryId == cat.id) { categoryId = cat.id }
                        }
                    }
                }
                if (accounts.isNotEmpty()) {
                    EditorialSectionLabel("Account")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts, key = { it.id }) { acct ->
                            CompactPill(acct.name, accountId == acct.id) { accountId = acct.id }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Payment reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = SakuTheme.colors.negative)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val sen = MoneyFormatter.parseToSen(amount)
                    if (name.isBlank()) { error = "Enter a subscription name."; return@TextButton }
                    if (sen == null || sen <= 0L) { error = "Enter a valid amount."; return@TextButton }
                    onSave(
                        SubscriptionEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            provider = provider.trim(),
                            amountSen = sen,
                            frequency = frequency,
                            customIntervalDays = (customDays.toIntOrNull() ?: 30).coerceAtLeast(1),
                            nextPaymentMillis = nextMillis,
                            categoryId = categoryId,
                            accountId = accountId,
                            status = status,
                            reminderEnabled = reminderEnabled,
                            reminderDaysBefore = existing?.reminderDaysBefore ?: 2,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_subscription_button")
            ) {
                Text("Save", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = nextMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { nextMillis = it }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dpState) }
    }
}

// ==================== RECURRING BILLS ====================

@Composable
fun BillsScreen(
    state: SakuUiState,
    onSelectTab: (Int) -> Unit,
    onSaveBill: (RecurringBillEntity) -> Unit,
    onDeleteBill: (RecurringBillEntity) -> Unit,
    onMarkBillPaid: (RecurringBillEntity, Long, Boolean, Boolean) -> Unit
) {
    BackHandler { onSelectTab(0) }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    val summary = state.billsSummary
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }

    var showEditor by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var payingBill by remember { mutableStateOf<BillItemSummary?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            PlanningSubHeader(
                activeTab = 2,
                onTabSelected = onSelectTab,
                onAddClick = {
                    editingBill = null
                    showEditor = true
                },
                addButtonTag = "add_bill_button"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Hero monthly commitments
                item {
                    val paidSen = summary?.paidThisMonthSen ?: 0L
                    val totalSen = (summary?.monthlyCommitmentSen ?: 0L).coerceAtLeast(1L)
                    val paidFraction = (paidSen.toFloat() / totalSen.toFloat()).coerceIn(0f, 1f)
                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    EditorialSectionLabel("Unpaid this month")
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = MoneyFormatter.format(summary?.unpaidRemainingSen ?: 0L, currency),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = FiraCode,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if ((summary?.overdueCount ?: 0) > 0) c.negative else MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    EditorialSectionLabel("Monthly total")
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = MoneyFormatter.formatCompact(summary?.monthlyCommitmentSen ?: 0L, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = FiraCode,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = c.info
                                    )
                                    Text(
                                        text = "${MoneyFormatter.formatCompact(paidSen, currency)} paid",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.positive
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(c.surfaceElevated)
                            ) {
                                if (paidFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(paidFraction)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(c.positive)
                                    )
                                }
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline) }

                val items = summary?.items.orEmpty()
                if (items.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = "No bills",
                                tint = c.textSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No recurring bills yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Track rent, utilities, and loan payments without double-counting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = { editingBill = null; showEditor = true }) {
                                Text("Add bill", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else {
                    items(items, key = { it.bill.id }) { item ->
                        val statusColor = when (item.status) {
                            BillStatus.PAID -> c.positive
                            BillStatus.OVERDUE -> c.negative
                            BillStatus.DUE_SOON -> c.warning
                            BillStatus.UPCOMING -> c.textSecondary
                        }
                        val statusLabel = when (item.status) {
                            BillStatus.PAID -> if (item.isLinkedToTransaction) "Paid · Linked" else "Paid"
                            BillStatus.OVERDUE -> "${-item.daysUntilDue}d overdue"
                            BillStatus.DUE_SOON -> if (item.daysUntilDue == 0) "Due today" else "In ${item.daysUntilDue}d"
                            BillStatus.UPCOMING -> DateHelpers.formatDayMonth(item.bill.dueDateMillis)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    editingBill = item.bill
                                    showEditor = true
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val statusContainer = when (item.status) {
                                    BillStatus.PAID -> c.accentTint
                                    BillStatus.OVERDUE -> c.negativeTint
                                    BillStatus.DUE_SOON -> c.warningTint
                                    BillStatus.UPCOMING -> c.infoTint
                                }
                                SakuCategoryBadge(
                                    icon = if (item.status == BillStatus.PAID) Icons.Outlined.CheckCircle else Icons.Outlined.ReceiptLong,
                                    contentDescription = statusLabel,
                                    tint = if (item.status == BillStatus.UPCOMING) c.info else statusColor,
                                    containerColor = statusContainer,
                                    size = 36.dp
                                )
                                Column {
                                    Text(
                                        text = item.bill.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "$statusLabel · ${BillingFrequency.label(item.bill.frequency, item.bill.customIntervalDays)} · ${catMap[item.bill.categoryId]?.name ?: "Bill"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = MoneyFormatter.format(item.bill.amountSen, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (item.status != BillStatus.PAID) {
                                    TextButton(onClick = { payingBill = item }) {
                                        Text("Pay", color = MaterialTheme.colorScheme.primary)
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Paid",
                                        tint = c.positive,
                                        modifier = Modifier.padding(horizontal = 8.dp).size(18.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = c.hairline)
                    }
                }
            }
        }
    }

    payingBill?.let { item ->
        var amtInput by remember {
            mutableStateOf(MoneyFormatter.splitParts(item.bill.amountSen).let { p -> "${p.first.replace(",", "")}${p.second}" })
        }
        var alsoRecordTx by remember { mutableStateOf(true) }
        var advanceCycle by remember { mutableStateOf(true) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { payingBill = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Mark ${item.bill.name} paid") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amtInput,
                        onValueChange = { amtInput = it },
                        label = { Text("Paid amount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { alsoRecordTx = !alsoRecordTx },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = alsoRecordTx, onCheckedChange = { alsoRecordTx = it })
                        Column {
                            Text("Also log as transaction", style = MaterialTheme.typography.bodyMedium)
                            Text("Links entry so it is never counted twice", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { advanceCycle = !advanceCycle },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = advanceCycle, onCheckedChange = { advanceCycle = it })
                        Text("Advance due date to next cycle", style = MaterialTheme.typography.bodyMedium)
                    }
                    err?.let { Text(it, color = c.negative, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sen = MoneyFormatter.parseToSen(amtInput)
                        if (sen == null || sen <= 0L) { err = "Enter a valid amount."; return@TextButton }
                        onMarkBillPaid(item.bill, sen, alsoRecordTx, advanceCycle)
                        payingBill = null
                    },
                    modifier = Modifier.testTag("confirm_pay_bill_button")
                ) {
                    Text("Confirm paid", color = c.positive)
                }
            },
            dismissButton = { TextButton(onClick = { payingBill = null }) { Text("Cancel") } }
        )
    }

    if (showEditor) {
        BillEditorDialog(
            currency = currency,
            categories = state.categories.filter { it.kind == CategoryKind.EXPENSE && !it.isArchived },
            accounts = state.accounts.filter { !it.isArchived },
            existing = editingBill,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveBill(it)
                showEditor = false
            },
            onDelete = {
                onDeleteBill(it)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillEditorDialog(
    currency: String,
    categories: List<CategoryEntity>,
    accounts: List<AccountEntity>,
    existing: RecurringBillEntity?,
    onDismiss: () -> Unit,
    onSave: (RecurringBillEntity) -> Unit,
    onDelete: (RecurringBillEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amount by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.amountSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var frequency by remember { mutableStateOf(existing?.frequency ?: BillingFrequency.MONTHLY) }
    var customDays by remember { mutableStateOf((existing?.customIntervalDays ?: 30).toString()) }
    var dueMillis by remember { mutableLongStateOf(existing?.dueDateMillis ?: System.currentTimeMillis()) }
    var categoryId by remember {
        mutableStateOf(existing?.categoryId ?: categories.firstOrNull { it.name.contains("Bill", true) }?.id ?: categories.firstOrNull()?.id)
    }
    var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (existing == null) "New bill" else "Edit bill")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete bill", tint = SakuTheme.colors.negative)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bill name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bill_name_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bill_amount_input")
                )
                EditorialSectionLabel("Frequency")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BillingFrequency.all) { f ->
                        CompactPill(
                            label = if (f == BillingFrequency.CUSTOM) "Custom" else BillingFrequency.label(f),
                            selected = frequency == f,
                            onClick = { frequency = f }
                        )
                    }
                }
                if (frequency == BillingFrequency.CUSTOM) {
                    OutlinedTextField(
                        value = customDays,
                        onValueChange = { customDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Interval (days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showDatePicker = true },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Due date", style = MaterialTheme.typography.bodyMedium)
                    Text(DateHelpers.formatFullDate(dueMillis), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (categories.isNotEmpty()) {
                    EditorialSectionLabel("Category")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            CompactPill(cat.name, categoryId == cat.id) { categoryId = cat.id }
                        }
                    }
                }
                if (accounts.isNotEmpty()) {
                    EditorialSectionLabel("Account")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts, key = { it.id }) { acct ->
                            CompactPill(acct.name, accountId == acct.id) { accountId = acct.id }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Local reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = SakuTheme.colors.negative) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val sen = MoneyFormatter.parseToSen(amount)
                    if (name.isBlank()) { error = "Enter a bill name."; return@TextButton }
                    if (sen == null || sen <= 0L) { error = "Enter a valid amount."; return@TextButton }
                    onSave(
                        RecurringBillEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            amountSen = sen,
                            dueDateMillis = dueMillis,
                            frequency = frequency,
                            customIntervalDays = (customDays.toIntOrNull() ?: 30).coerceAtLeast(1),
                            categoryId = categoryId,
                            accountId = accountId,
                            lastPaidMillis = existing?.lastPaidMillis,
                            lastPaidAmountSen = existing?.lastPaidAmountSen,
                            linkedTransactionId = existing?.linkedTransactionId,
                            reminderEnabled = reminderEnabled,
                            reminderDaysBefore = existing?.reminderDaysBefore ?: 3,
                            notes = existing?.notes ?: ""
                        )
                    )
                },
                modifier = Modifier.testTag("save_bill_button")
            ) {
                Text("Save", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = dueMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { dueMillis = it }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dpState) }
    }
}

@Composable
internal fun CompactPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = SakuTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onBackground else c.hairline),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) MaterialTheme.colorScheme.onBackground else c.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SakuTheme.colors.textSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FiraCode), color = MaterialTheme.colorScheme.onSurface)
    }
}
