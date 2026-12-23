package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryKind
import com.example.data.local.SavingsGoalEntity
import com.example.domain.BudgetProgressItem
import com.example.domain.BudgetStatus
import com.example.domain.DateHelpers
import com.example.domain.FinanceCalculators
import com.example.domain.GoalProgressItem
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.BulletPaceGauge
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuHairlineButton
import com.example.ui.components.SakuIcons
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme

@Composable
private fun PlanningHeader(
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

/**
 * Screen 13 — Planning & Budget Management
 */
@Composable
fun BudgetManagementScreen(
    state: SakuUiState,
    onShiftMonth: (Int) -> Unit,
    onSelectTab: (Int) -> Unit,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit
) {
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var expandedBudgetId by remember { mutableStateOf<Long?>(null) }
    var showPastMonths by remember { mutableStateOf(false) }

    val totalDays = DateHelpers.daysInMonth(state.selectedMonthKey).coerceAtLeast(1)
    val elapsed = DateHelpers.elapsedDaysInMonth(state.selectedMonthKey).coerceAtLeast(1)
    val remainingDays = (totalDays - elapsed).coerceAtLeast(1)
    val expectedFraction = (elapsed.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
    val overallRemaining = state.overallBudgetLimitSen - state.overallBudgetSpentSen
    val safeDailyPace = if (overallRemaining > 0L) overallRemaining / remainingDays.toLong() else 0L
    val overallFraction = if (state.overallBudgetLimitSen > 0L) {
        state.overallBudgetSpentSen.toFloat() / state.overallBudgetLimitSen.toFloat()
    } else 0f

    // Past 3 months summary computed from actual budgets + transactions
    val pastMonths = remember(state.budgets, state.transactions, state.selectedMonthKey) {
        (1..3).map { offset ->
            val mk = DateHelpers.shiftMonthKey(state.selectedMonthKey, -offset)
            val (spent, limit) = FinanceCalculators.calculateOverallBudget(state.budgets, state.transactions, mk)
            Triple(mk, spent, limit)
        }.filter { it.second > 0L || it.third > 0L }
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
            PlanningHeader(
                activeTab = 0,
                onTabSelected = onSelectTab,
                onAddClick = {
                    editingBudget = null
                    showBudgetDialog = true
                },
                addButtonTag = "add_budget_button"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Month stepper
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier.testTag("budget_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                                tint = c.textSecondary
                            )
                        }
                        Text(
                            text = DateHelpers.formatMonthLabel(state.selectedMonthKey, long = true),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            modifier = Modifier.testTag("budget_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Next month",
                                tint = c.textSecondary
                            )
                        }
                    }
                }

                // Warm Monthly Budget Hero Card
                item {
                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp, contentPadding = 20.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                EditorialSectionLabel("Monthly spent")
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormatter.format(state.overallBudgetSpentSen, currency),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (state.overallBudgetLimitSen > 0L && overallRemaining < 0L) c.negative else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (state.overallBudgetLimitSen > 0L) {
                                Box(
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(if (overallRemaining >= 0L) c.accentTint else c.negativeTint)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (overallRemaining >= 0L) {
                                            "${MoneyFormatter.formatCompact(overallRemaining, currency)} left"
                                        } else {
                                            "${MoneyFormatter.formatCompact(-overallRemaining, currency)} over"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                        color = if (overallRemaining >= 0L) c.onAccentTint else c.onNegativeTint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        if (state.overallBudgetLimitSen > 0L) {
                            val barColor = when {
                                overallFraction > 1f -> c.negative
                                overallFraction >= (state.prefs.budgetAlertPercent / 100f) -> c.warning
                                else -> c.positive
                            }
                            BulletPaceGauge(
                                progress = overallFraction,
                                expectedPace = expectedFraction,
                                barColor = barColor,
                                height = 8.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Safe pace: ${MoneyFormatter.format(safeDailyPace, currency, includeDecimals = false)}/day",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                    color = c.info,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "Day $elapsed/$totalDays",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                    color = c.textSecondary,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = "Set an overall or category limit to track safe daily spending pace.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline) }

                // Category limits
                item {
                    EditorialSectionLabel("Category limits")
                }

                if (state.budgetProgress.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TrackChanges,
                                contentDescription = "No budgets",
                                tint = c.textSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No category budgets for ${DateHelpers.formatMonthLabel(state.selectedMonthKey)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = {
                                editingBudget = null
                                showBudgetDialog = true
                            }) {
                                Text("Create your first budget", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else {
                    items(state.budgetProgress, key = { it.budget.id }) { item ->
                        val isExpanded = expandedBudgetId == item.budget.id
                        BudgetRow(
                            item = item,
                            currency = currency,
                            expanded = isExpanded,
                            onToggleExpand = {
                                expandedBudgetId = if (isExpanded) null else item.budget.id
                            },
                            onEdit = {
                                editingBudget = item.budget
                                showBudgetDialog = true
                            }
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.65f))
                    }
                }

                // Past months history (collapsed by default)
                if (pastMonths.isNotEmpty()) {
                    item {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showPastMonths = !showPastMonths }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorialSectionLabel("History")
                                Icon(
                                    imageVector = if (showPastMonths) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (showPastMonths) "Collapse history" else "Expand history",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            AnimatedVisibility(visible = showPastMonths) {
                                Column {
                                    pastMonths.forEach { (mk, spent, limit) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = DateHelpers.formatMonthLabel(mk, long = true),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            val statusColor = if (limit > 0L && spent > limit) c.negative else c.positive
                                            Text(
                                                text = if (limit > 0L) {
                                                    "${MoneyFormatter.formatCompact(spent, currency)} / ${MoneyFormatter.formatCompact(limit, currency)}"
                                                } else {
                                                    "${MoneyFormatter.formatCompact(spent, currency)} spent"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FiraCode),
                                                color = if (limit > 0L) statusColor else c.textSecondary
                                            )
                                        }
                                        HorizontalDivider(color = c.hairline.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            monthKey = state.selectedMonthKey,
            currency = currency,
            defaultAlertPct = state.prefs.budgetAlertPercent,
            expenseCategories = state.categories.filter { it.kind == CategoryKind.EXPENSE && !it.isArchived },
            existing = editingBudget,
            onDismiss = { showBudgetDialog = false },
            onSave = {
                onSaveBudget(it)
                showBudgetDialog = false
            },
            onDelete = {
                onDeleteBudget(it)
                showBudgetDialog = false
            }
        )
    }
}

@Composable
private fun BudgetRow(
    item: BudgetProgressItem,
    currency: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit
) {
    val c = SakuTheme.colors
    val statusColor = when (item.status) {
        BudgetStatus.OVER -> c.negative
        BudgetStatus.WARNING -> c.warning
        BudgetStatus.HEALTHY -> c.positive
    }
    val statusBg = when (item.status) {
        BudgetStatus.OVER -> c.negativeTint
        BudgetStatus.WARNING -> c.warningTint
        BudgetStatus.HEALTHY -> c.accentTint
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleExpand)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SakuCategoryBadge(
                    icon = SakuIcons.forCategory(item.iconKey),
                    tint = statusColor,
                    containerColor = statusBg,
                    contentDescription = item.categoryName,
                    size = 36.dp,
                    iconSize = 18.dp
                )
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${MoneyFormatter.format(item.spentSen, currency, includeDecimals = false)} / ${MoneyFormatter.format(item.budget.limitSen, currency, includeDecimals = false)}",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                color = if (item.status == BudgetStatus.HEALTHY) MaterialTheme.colorScheme.onBackground else statusColor,
                maxLines = 1
            )
        }
        BulletPaceGauge(
            progress = item.usedFraction,
            expectedPace = item.expectedPaceFraction,
            barColor = statusColor,
            height = 6.dp
        )
        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (item.remainingSen >= 0L) {
                            "${MoneyFormatter.format(item.remainingSen, currency)} left · ${item.percentUsed}% used"
                        } else {
                            "${MoneyFormatter.format(-item.remainingSen, currency)} over · ${item.percentUsed}% used"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                        color = statusColor
                    )
                    Text(
                        text = "Projected ${MoneyFormatter.formatCompact(item.projectedSen, currency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                        color = c.textSecondary
                    )
                }
                TextButton(onClick = onEdit) {
                    Text("Edit", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun BudgetEditorDialog(
    monthKey: String,
    currency: String,
    defaultAlertPct: Int,
    expenseCategories: List<com.example.data.local.CategoryEntity>,
    existing: BudgetEntity?,
    onDismiss: () -> Unit,
    onSave: (BudgetEntity) -> Unit,
    onDelete: (BudgetEntity) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId ?: expenseCategories.firstOrNull()?.id) }
    var limitInput by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.limitSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var alertInput by remember { mutableStateOf((existing?.alertThresholdPercent ?: defaultAlertPct).toString()) }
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
                Text(if (existing == null) "New budget" else "Edit budget")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete budget",
                            tint = SakuTheme.colors.negative
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionLabel("Scope")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        val isOverall = selectedCategoryId == null
                        FilterPill(
                            label = "Overall month",
                            selected = isOverall,
                            onClick = { selectedCategoryId = null }
                        )
                    }
                    items(expenseCategories, key = { it.id }) { cat ->
                        FilterPill(
                            label = cat.name,
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id }
                        )
                    }
                }
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { limitInput = it },
                    label = { Text("Monthly limit ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("budget_limit_input")
                )
                OutlinedTextField(
                    value = alertInput,
                    onValueChange = { alertInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Alert threshold (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                    val limitSen = MoneyFormatter.parseToSen(limitInput)
                    if (limitSen == null || limitSen <= 0L) {
                        error = "Enter a valid positive limit."
                        return@TextButton
                    }
                    val alertPct = (alertInput.toIntOrNull() ?: defaultAlertPct).coerceIn(50, 100)
                    onSave(
                        BudgetEntity(
                            id = existing?.id ?: 0L,
                            categoryId = selectedCategoryId,
                            monthKey = existing?.monthKey ?: monthKey,
                            limitSen = limitSen,
                            alertThresholdPercent = alertPct
                        )
                    )
                },
                modifier = Modifier.testTag("save_budget_button")
            ) {
                Text("Save", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Screen 14 — Savings Goals & Milestones
 */
@Composable
fun SavingsGoalsScreen(
    state: SakuUiState,
    onSelectTab: (Int) -> Unit,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onAddContribution: (goalId: Long, amountSen: Long, note: String) -> Unit
) {
    BackHandler { onSelectTab(0) }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var contributingGoal by remember { mutableStateOf<GoalProgressItem?>(null) }
    var expandedGoalId by remember { mutableStateOf<Long?>(null) }

    val orderedGoals = remember(state.goalProgress) {
        state.goalProgress.sortedByDescending { it.goal.isPriority }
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
            PlanningHeader(
                activeTab = 1,
                onTabSelected = onSelectTab,
                onAddClick = {
                    editingGoal = null
                    showGoalEditor = true
                },
                addButtonTag = "add_goal_button"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Warm Total Saved Hero Card with overall ring
                item {
                    val totalTarget = orderedGoals.sumOf { it.goal.targetSen }.coerceAtLeast(1L)
                    val overallPct = (state.totalAllocatedGoalsSen.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f)
                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp, contentPadding = 20.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                EditorialSectionLabel("Total saved")
                                Text(
                                    text = MoneyFormatter.format(state.totalAllocatedGoalsSen, currency),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (state.totalAllocatedGoalsSen > 0L) c.positive else MaterialTheme.colorScheme.onSurface
                                )
                                if (orderedGoals.isNotEmpty()) {
                                    Text(
                                        text = "${orderedGoals.size} active goal${if (orderedGoals.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.textSecondary
                                    )
                                }
                            }
                            if (orderedGoals.isNotEmpty()) {
                                CircularProgressRing(
                                    progress = overallPct,
                                    ringColor = c.positive,
                                    label = "${(overallPct * 100).toInt()}%",
                                    size = 62.dp,
                                    strokeWidth = 6.dp
                                )
                            }
                        }
                    }
                }

                if (orderedGoals.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Savings,
                                contentDescription = "No goals yet",
                                tint = c.textSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No savings goals yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = {
                                editingGoal = null
                                showGoalEditor = true
                            }) {
                                Text("Create your first goal", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else {
                    items(orderedGoals, key = { it.goal.id }) { item ->
                        val isExpanded = expandedGoalId == item.goal.id
                        val accent = SakuIcons.accentForKey(item.goal.colorKey)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { expandedGoalId = if (isExpanded) null else item.goal.id }
                                .padding(vertical = 12.dp, horizontal = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SakuCategoryBadge(
                                        icon = SakuIcons.forGoal(item.goal.iconKey),
                                        tint = accent,
                                        containerColor = accent.copy(alpha = 0.14f),
                                        contentDescription = item.goal.name,
                                        size = 38.dp,
                                        iconSize = 18.dp
                                    )
                                    Text(
                                        text = item.goal.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${MoneyFormatter.formatCompact(item.savedSen, currency)} / ${MoneyFormatter.formatCompact(item.goal.targetSen, currency)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                    color = if (item.percentComplete >= 100) c.positive else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(c.surfaceElevated)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(item.progressFraction.coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(c.positive)
                                )
                            }
                            AnimatedVisibility(visible = isExpanded) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${item.percentComplete}% · ETA ${item.estimatedCompletionLabel}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                            color = c.positive
                                        )
                                        if (item.goal.monthlyTargetSen > 0L) {
                                            Text(
                                                text = "${MoneyFormatter.formatCompact(item.goal.monthlyTargetSen, currency)}/mo target",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                                color = c.textSecondary
                                            )
                                        }
                                    }
                                    Row {
                                        TextButton(
                                            onClick = { contributingGoal = item },
                                            modifier = Modifier.testTag(if (item.goal.isPriority) "priority_contribute_button" else "goal_contribute_${item.goal.id}")
                                        ) {
                                            Text("Add", color = c.positive)
                                        }
                                        TextButton(onClick = {
                                            editingGoal = item.goal
                                            showGoalEditor = true
                                        }) {
                                            Text("Edit", color = c.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }

    if (showGoalEditor) {
        GoalEditorDialog(
            currency = currency,
            existing = editingGoal,
            onDismiss = { showGoalEditor = false },
            onSave = {
                onSaveGoal(it)
                showGoalEditor = false
            },
            onDelete = {
                onDeleteGoal(it)
                showGoalEditor = false
            }
        )
    }

    contributingGoal?.let { item ->
        ContributionDialog(
            item = item,
            currency = currency,
            onDismiss = { contributingGoal = null },
            onSubmit = { amountSen, note ->
                onAddContribution(item.goal.id, amountSen, note)
                contributingGoal = null
            }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    currency: String,
    existing: SavingsGoalEntity?,
    onDismiss: () -> Unit,
    onSave: (SavingsGoalEntity) -> Unit,
    onDelete: (SavingsGoalEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var target by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.targetSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var monthly by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.monthlyTargetSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: "savings") }
    var colorKey by remember { mutableStateOf(existing?.colorKey ?: "emerald") }
    var isPriority by remember { mutableStateOf(existing?.isPriority ?: false) }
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
                Text(if (existing == null) "New savings goal" else "Edit goal")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete goal", tint = SakuTheme.colors.negative)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_name_input")
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Target amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_target_input")
                )
                OutlinedTextField(
                    value = monthly,
                    onValueChange = { monthly = it },
                    label = { Text("Monthly target ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SakuIcons.goalIconKeys.forEach { key ->
                        val active = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) SakuTheme.colors.accentTint else SakuTheme.colors.surfaceSecondary)
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SakuIcons.forGoal(key),
                                contentDescription = key,
                                tint = if (active) MaterialTheme.colorScheme.primary else SakuTheme.colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SakuIcons.colorKeys.forEach { key ->
                        val active = colorKey == key
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else SakuTheme.colors.hairline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { colorKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SakuIcons.accentForKey(key))
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { isPriority = !isPriority }
                ) {
                    Checkbox(checked = isPriority, onCheckedChange = { isPriority = it })
                    Text("Pin as priority goal", style = MaterialTheme.typography.bodyMedium)
                }
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = SakuTheme.colors.negative)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val targetSen = MoneyFormatter.parseToSen(target)
                    val monthlySen = MoneyFormatter.parseToSen(monthly) ?: 0L
                    if (name.trim().isEmpty()) {
                        error = "Enter a goal name."
                        return@TextButton
                    }
                    if (targetSen == null || targetSen <= 0L) {
                        error = "Enter a valid positive target."
                        return@TextButton
                    }
                    onSave(
                        SavingsGoalEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            targetSen = targetSen,
                            monthlyTargetSen = monthlySen.coerceAtLeast(0L),
                            iconKey = iconKey,
                            colorKey = colorKey,
                            isPriority = isPriority
                        )
                    )
                },
                modifier = Modifier.testTag("save_goal_button")
            ) {
                Text("Save", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ContributionDialog(
    item: GoalProgressItem,
    currency: String,
    onDismiss: () -> Unit,
    onSubmit: (Long, String) -> Unit
) {
    val c = SakuTheme.colors
    var isWithdraw by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(item.goal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Contribute", !isWithdraw) { isWithdraw = false }
                    FilterPill("Withdraw", isWithdraw) { isWithdraw = true }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_contribution_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = c.negative)
                }
                if (item.contributions.isNotEmpty()) {
                    HorizontalDivider(color = c.hairline)
                    EditorialSectionLabel("Recent activity")
                    item.contributions.take(4).forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = entry.note.ifBlank { DateHelpers.formatFullDate(entry.timestamp) },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = MoneyFormatter.format(entry.amountSen, currency, showSign = true),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FiraCode),
                                color = if (entry.amountSen >= 0L) c.positive else c.negative
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val sen = MoneyFormatter.parseToSen(amount)
                    if (sen == null || sen <= 0L) {
                        error = "Enter a valid positive amount."
                        return@TextButton
                    }
                    onSubmit(if (isWithdraw) -sen else sen, note.trim())
                },
                modifier = Modifier.testTag("confirm_contribution_button")
            ) {
                Text(if (isWithdraw) "Withdraw" else "Add", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = SakuTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.onBackground else c.hairline
        ),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) MaterialTheme.colorScheme.onBackground else c.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
