package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.BudgetStatus
import com.example.domain.CurrencyRegistry
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.BulletPaceGauge
import com.example.ui.components.EditorialCalloutBlock
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuIcons
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.components.SpendingPaceChart
import com.example.ui.theme.FiraCode
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuTheme
import kotlin.math.abs

/**
 * 04. Main Dashboard — Warm Minimalism with soul, depth, and effortless hierarchy.
 * One hero balance, compact income/expense split, one tactile spending pace chart card,
 * four clean recent rows with tinted category badges, and an expandable More drawer.
 */
@Composable
fun DashboardScreen(
    state: SakuUiState,
    onOpenAccounts: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenBills: () -> Unit = {},
    onOpenSubs: () -> Unit = {},
    onOpenNetWorth: () -> Unit = {},
    onOpenForecast: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenTransaction: (Long) -> Unit,
    onSetDensity: (Boolean) -> Unit,
    onToggleWidget: (
        balance: Boolean?,
        pace: Boolean?,
        insight: Boolean?,
        budgets: Boolean?,
        recent: Boolean?,
        upcomingBills: Boolean?,
        subscriptions: Boolean?,
        netWorth: Boolean?,
        forecast: Boolean?,
        milestones: Boolean?
    ) -> Unit,
    onResetLayout: () -> Unit,
    onLoadSampleWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomise by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var scrubbedLabel by remember { mutableStateOf<String?>(null) }
    var backupBannerDismissed by remember { mutableStateOf(false) }

    val isBackupOverdue = remember(state.prefs.backupReminderDays, state.prefs.lastBackupTimestamp, state.transactions) {
        val days = state.prefs.backupReminderDays
        if (days <= 0 || state.transactions.isEmpty()) {
            false
        } else {
            val refTs = if (state.prefs.lastBackupTimestamp > 0L) {
                state.prefs.lastBackupTimestamp
            } else {
                state.transactions.minOfOrNull { it.createdAt } ?: 0L
            }
            refTs > 0L && (System.currentTimeMillis() - refTs) >= days.toLong() * 86_400_000L
        }
    }

    val currency = state.prefs.currencyCode
    val symbol = CurrencyRegistry.symbolFor(currency)
    val verticalGap = if (state.prefs.compactDensity) 22.dp else 28.dp
    val firstName = state.prefs.displayName.substringBefore(" ").ifBlank { "there" }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val acctMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val c = SakuTheme.colors

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPad = if (maxWidth < 380.dp) 18.dp else 22.dp
        val heroFontSize = if (maxWidth < 360.dp) 40.sp else 48.sp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = 14.dp,
                bottom = 144.dp
            ),
            verticalArrangement = Arrangement.spacedBy(verticalGap)
        ) {
            // Warm Minimalist Header + collapsible layout panel (inside one item to avoid phantom gap when collapsed)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = DateHelpers.formatHeaderToday(),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            Text(
                                text = "${DateHelpers.greetingForHour()}, $firstName",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { showCustomise = !showCustomise },
                                shape = CircleShape,
                                color = if (showCustomise) c.accentTint else MaterialTheme.colorScheme.surface,
                                contentColor = if (showCustomise) MaterialTheme.colorScheme.primary else c.textSecondary,
                                border = BorderStroke(0.8.dp, if (showCustomise) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else c.hairline),
                                shadowElevation = 1.dp,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("dashboard_customise_btn")
                            ) {
                                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = "Customise dashboard",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = onOpenSettings,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                contentColor = c.textSecondary,
                                border = BorderStroke(0.8.dp, c.hairline),
                                shadowElevation = 1.dp,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("dashboard_settings_btn")
                            ) {
                                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showCustomise,
                        enter = expandVertically(spring(dampingRatio = 0.85f)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(14.dp))
                            SakuSurfaceCard(cornerRadius = 20.dp, contentPadding = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EditorialSectionLabel(text = "Layout")
                                    TextButton(onClick = onResetLayout) {
                                        Text("Reset", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Density", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        DensityTextToggle("Balanced", !state.prefs.compactDensity) { onSetDensity(false) }
                                        DensityTextToggle("Compact", state.prefs.compactDensity) { onSetDensity(true) }
                                    }
                                }
                                HorizontalDivider(color = c.hairline, modifier = Modifier.padding(vertical = 6.dp))
                                WidgetToggleRow("Total balance", state.prefs.showBalanceWidget) { onToggleWidget(it, null, null, null, null, null, null, null, null, null) }
                                WidgetToggleRow("Spending pace", state.prefs.showPaceWidget) { onToggleWidget(null, it, null, null, null, null, null, null, null, null) }
                                WidgetToggleRow("Recent activity", state.prefs.showRecentWidget) { onToggleWidget(null, null, null, null, it, null, null, null, null, null) }
                            }
                        }
                    }
                }
            }

            // Overdue backup alert (only shown when genuinely overdue)
            if (isBackupOverdue && !backupBannerDismissed) {
                item {
                    EditorialCalloutBlock(accentColor = c.warning) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Encrypted backup overdue",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                Text(
                                    text = "Back up now",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.warning,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(onClick = onOpenBackup)
                                        .padding(vertical = 8.dp)
                                        .testTag("dashboard_backup_now_btn")
                                )
                                Text(
                                    text = "Later",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textSecondary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { backupBannerDismissed = true }
                                        .padding(vertical = 8.dp)
                                        .testTag("dashboard_backup_later_btn")
                                )
                            }
                        }
                    }
                }
            }

            // 1. Hero Total Balance (open canvas) + 2. Tactile Income / Expense Split
            if (state.prefs.showBalanceWidget) {
                item {
                    val (whole, frac) = MoneyFormatter.splitParts(state.totalBalanceSen)
                    val totalFlow = (state.monthIncomeSen + state.monthExpenseSen).coerceAtLeast(1L)
                    val inRatio = if (state.monthIncomeSen == 0L && state.monthExpenseSen == 0L) 0.5f
                    else (state.monthIncomeSen.toFloat() / totalFlow.toFloat()).coerceIn(0.06f, 0.94f)

                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorialSectionLabel(text = "Total balance")
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenAccounts)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("dashboard_accounts_link"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${state.accountSummaries.size} account${if (state.accountSummaries.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                        contentDescription = "View accounts",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = symbol,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                Text(
                                    text = (if (state.totalBalanceSen < 0L) "-" else "") + whole,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = heroFontSize,
                                        lineHeight = (heroFontSize.value + 4f).sp
                                    ),
                                    color = if (state.totalBalanceSen < 0L) c.negative else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = frac,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
                                    color = c.textSecondary,
                                    modifier = Modifier.padding(bottom = 7.dp)
                                )
                            }
                        }

                        // Compact Income / Expense pair with rounded dual-tone split bar
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FlowMetricChip(
                                    label = "Income",
                                    amount = MoneyFormatter.format(state.monthIncomeSen, currency, includeDecimals = false),
                                    icon = Icons.Outlined.ArrowDownward,
                                    accent = c.positive,
                                    tint = c.accentTint,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                FlowMetricChip(
                                    label = "Expenses",
                                    amount = MoneyFormatter.format(state.monthExpenseSen, currency, includeDecimals = false),
                                    icon = Icons.Outlined.ArrowUpward,
                                    accent = c.negative,
                                    tint = c.negativeTint,
                                    alignEnd = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(c.surfaceElevated),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(inRatio)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(if (state.monthIncomeSen > 0L) c.positive else c.surfaceElevated)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f - inRatio)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(if (state.monthExpenseSen > 0L) c.negative else c.surfaceElevated)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Signature Focal Surface — Tactile Spending Pace Chart Card
            if (state.prefs.showPaceWidget && state.spendingPace != null) {
                item {
                    val pace = state.spendingPace
                    val deltaPct = pace.deltaVsPreviousPercent
                    val isBetter = deltaPct != null && deltaPct <= 0.0

                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp, contentPadding = 20.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                EditorialSectionLabel(text = "Spending pace")
                                Text(
                                    text = scrubbedLabel
                                        ?: "${MoneyFormatter.format(pace.dailyAverageSen, currency, includeDecimals = false)}/day",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (deltaPct != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isBetter) c.accentTint else c.negativeTint)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "${if (isBetter) "↓" else "↑"} ${"%.0f".format(abs(deltaPct))}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FiraCode,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (isBetter) c.onAccentTint else c.onNegativeTint
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (pace.currentSpendSen == 0L && pace.previousTotalSen == 0L) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "No spending recorded this month yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textSecondary
                                )
                                if (state.transactions.isEmpty()) {
                                    Text(
                                        "Explore with sample data →",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable(onClick = onLoadSampleWorkspace)
                                            .padding(vertical = 4.dp)
                                    )
                                }
                            }
                        } else {
                            SpendingPaceChart(
                                actualSeries = pace.actualCumulative,
                                previousSeries = pace.previousCumulative,
                                projectedEndSen = pace.projectedEndSen,
                                totalDays = pace.totalDays,
                                onDayScrub = { idx, valSen ->
                                    scrubbedLabel = "Day ${idx + 1} · ${MoneyFormatter.format(valSen, currency)}"
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ChartMiniKey(c.negative, DateHelpers.formatMonthShort(state.selectedMonthKey))
                                    if (pace.previousTotalSen > 0L) {
                                        ChartMiniKey(c.info, "Last month")
                                    }
                                }
                                pace.projectedEndSen?.let { proj ->
                                    Text(
                                        text = "Est. ${MoneyFormatter.formatCompact(proj, currency)}",
                                        style = MonoSmallStyle.copy(fontWeight = FontWeight.Medium),
                                        color = c.info,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Recent Transactions on open canvas with warm tinted category badges
            if (state.prefs.showRecentWidget) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorialSectionLabel(text = "Recent")
                            Text(
                                text = "See all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onOpenActivity)
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }

                        val recent = state.transactions.take(4)
                        if (recent.isEmpty()) {
                            Text(
                                text = "No transactions yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary,
                                modifier = Modifier.padding(vertical = 18.dp)
                            )
                        } else {
                            recent.forEachIndexed { idx, tx ->
                                TransactionLedgerRow(
                                    tx = tx,
                                    categoryName = if (tx.type == TransactionType.TRANSFER) "Transfer" else catMap[tx.categoryId]?.name ?: "Uncategorised",
                                    categoryIconKey = if (tx.type == TransactionType.TRANSFER) "transfer" else catMap[tx.categoryId]?.iconKey ?: "category",
                                    accountName = acctMap[tx.accountId]?.name ?: "Account",
                                    currencyCode = currency,
                                    onClick = { onOpenTransaction(tx.id) }
                                )
                                if (idx < recent.lastIndex) {
                                    HorizontalDivider(
                                        color = c.hairline.copy(alpha = 0.7f),
                                        thickness = 0.6.dp,
                                        modifier = Modifier.padding(start = 52.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Progressive disclosure: calm expandable "More" section
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = c.hairline.copy(alpha = 0.8f), thickness = 0.7.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { showMore = !showMore }
                            .padding(vertical = 14.dp)
                            .testTag("dashboard_more_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorialSectionLabel(text = "More")
                        Icon(
                            imageVector = if (showMore) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (showMore) "Collapse more" else "Expand more",
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = showMore,
                        enter = expandVertically(spring(dampingRatio = 0.85f)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        SakuSurfaceCard(
                            cornerRadius = 20.dp,
                            elevation = 1.dp,
                            contentPadding = 14.dp,
                            modifier = Modifier.testTag("dashboard_quick_links")
                        ) {
                            val topBudget = state.budgetProgress.firstOrNull()
                            if (topBudget != null) {
                                val barColor = when (topBudget.status) {
                                    BudgetStatus.OVER -> c.negative
                                    BudgetStatus.WARNING -> c.warning
                                    BudgetStatus.HEALTHY -> c.positive
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable(onClick = onOpenBudgets)
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            topBudget.categoryName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text(
                                            text = "${MoneyFormatter.format(topBudget.spentSen, currency, includeDecimals = false)} / ${MoneyFormatter.format(topBudget.budget.limitSen, currency, includeDecimals = false)}",
                                            style = MonoSmallStyle,
                                            color = barColor
                                        )
                                    }
                                    BulletPaceGauge(
                                        progress = topBudget.usedFraction,
                                        expectedPace = topBudget.expectedPaceFraction,
                                        barColor = barColor,
                                        height = 5.dp
                                    )
                                }
                                HorizontalDivider(color = c.hairline.copy(alpha = 0.7f))
                            }

                            QuickModuleRow(
                                icon = Icons.Outlined.AccountBalance,
                                iconTint = c.info,
                                badgeBg = c.infoTint,
                                title = "Accounts",
                                subtitle = "${state.accountSummaries.size} active",
                                value = MoneyFormatter.formatCompact(state.totalBalanceSen, currency),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                onClick = onOpenAccounts,
                                testTag = "dashboard_quick_accounts"
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.6f))

                            val nw = state.netWorthSummary?.netWorthSen ?: 0L
                            QuickModuleRow(
                                icon = Icons.Outlined.ShowChart,
                                iconTint = c.positive,
                                badgeBg = c.accentTint,
                                title = "Net worth",
                                subtitle = "Assets minus debts",
                                value = MoneyFormatter.formatCompact(nw, currency),
                                valueColor = if (nw >= 0L) c.positive else c.negative,
                                onClick = onOpenNetWorth,
                                testTag = "dashboard_quick_net_worth"
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.6f))

                            val unpaid = state.billsSummary?.unpaidRemainingSen ?: 0L
                            val overdue = state.billsSummary?.overdueCount ?: 0
                            QuickModuleRow(
                                icon = Icons.Outlined.Receipt,
                                iconTint = if (overdue > 0) c.negative else c.warning,
                                badgeBg = if (overdue > 0) c.negativeTint else c.warningTint,
                                title = "Bills",
                                subtitle = if (overdue > 0) "$overdue overdue" else "Unpaid this month",
                                value = MoneyFormatter.formatCompact(unpaid, currency),
                                valueColor = if (overdue > 0) c.negative else MaterialTheme.colorScheme.onSurface,
                                onClick = onOpenBills,
                                testTag = "dashboard_quick_bills"
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.6f))

                            val monthlySubs = state.subscriptionSummary?.monthlyTotalSen ?: 0L
                            val activeSubs = state.subscriptionSummary?.activeCount ?: 0
                            QuickModuleRow(
                                icon = Icons.Outlined.Repeat,
                                iconTint = c.negative,
                                badgeBg = c.negativeTint,
                                title = "Subscriptions",
                                subtitle = "$activeSubs active",
                                value = "${MoneyFormatter.formatCompact(monthlySubs, currency)}/mo",
                                valueColor = if (monthlySubs > 0L) c.negative else MaterialTheme.colorScheme.onSurface,
                                onClick = onOpenSubs,
                                testTag = "dashboard_quick_subs"
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.6f))

                            val fc = state.forecast
                            QuickModuleRow(
                                icon = Icons.Outlined.TrendingUp,
                                iconTint = c.info,
                                badgeBg = c.infoTint,
                                title = "Forecast",
                                subtitle = fc?.confidence?.label ?: "Month-end estimate",
                                value = if (fc != null && fc.hasEnoughData) MoneyFormatter.formatCompact(fc.expectedEndBalanceSen, currency) else "—",
                                valueColor = if (fc?.cashFlowPressureWarning == true) c.warning else c.info,
                                onClick = onOpenForecast,
                                testTag = "dashboard_quick_forecast"
                            )
                            HorizontalDivider(color = c.hairline.copy(alpha = 0.6f))

                            val funded = state.goalProgress.count { it.percentComplete >= 100 }
                            QuickModuleRow(
                                icon = Icons.Outlined.Savings,
                                iconTint = c.positive,
                                badgeBg = c.accentTint,
                                title = "Savings goals",
                                subtitle = "${state.goalProgress.size} active · $funded reached",
                                value = MoneyFormatter.formatCompact(state.totalAllocatedGoalsSen, currency),
                                valueColor = c.positive,
                                onClick = onOpenGoals,
                                testTag = "dashboard_priority_goal"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowMetricChip(
    label: String,
    amount: String,
    icon: ImageVector,
    accent: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        if (!alignEnd) {
            SakuCategoryBadge(
                icon = icon,
                tint = accent,
                containerColor = tint,
                contentDescription = label,
                size = 34.dp,
                iconSize = 16.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SakuTheme.colors.textSecondary
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FiraCode,
                    fontWeight = FontWeight.SemiBold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (alignEnd) {
            Spacer(modifier = Modifier.width(10.dp))
            SakuCategoryBadge(
                icon = icon,
                tint = accent,
                containerColor = tint,
                contentDescription = label,
                size = 34.dp,
                iconSize = 16.dp
            )
        }
    }
}

@Composable
private fun ChartMiniKey(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
    }
}

/**
 * Shared warm minimalist ledger row: soft-tinted squircle category badge,
 * merchant primary, category secondary, right-aligned semantic amount.
 */
@Composable
fun TransactionLedgerRow(
    tx: TransactionEntity,
    categoryName: String,
    categoryIconKey: String,
    accountName: String,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAccount: Boolean = false
) {
    val c = SakuTheme.colors
    val isIncome = tx.type == TransactionType.INCOME
    val isTransfer = tx.type == TransactionType.TRANSFER
    val amountColor = when {
        isIncome -> c.positive
        isTransfer -> c.info
        else -> c.negative
    }
    val (badgeTint, badgeBg) = when {
        isIncome -> c.positive to c.accentTint
        isTransfer -> c.info to c.infoTint
        else -> SakuIcons.categoryStyle(categoryIconKey)
    }
    val signedAmount = when {
        isIncome -> tx.amountSen
        isTransfer -> tx.amountSen
        else -> -tx.amountSen
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SakuCategoryBadge(
                icon = SakuIcons.forCategory(categoryIconKey),
                tint = badgeTint,
                containerColor = badgeBg,
                contentDescription = categoryName,
                size = 40.dp,
                iconSize = 19.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tx.merchant,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (showAccount) "$categoryName · $accountName" else categoryName,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = if (isTransfer) MoneyFormatter.format(signedAmount, currencyCode)
            else MoneyFormatter.format(signedAmount, currencyCode, showSign = true),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FiraCode,
                fontWeight = FontWeight.SemiBold
            ),
            color = amountColor,
            maxLines = 1
        )
    }
}

@Composable
private fun DensityTextToggle(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = SakuTheme.colors
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        ),
        color = if (selected) MaterialTheme.colorScheme.primary else c.textSecondary,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (selected) c.accentTint else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun WidgetToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun QuickModuleRow(
    icon: ImageVector,
    iconTint: Color,
    badgeBg: Color,
    title: String,
    subtitle: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SakuCategoryBadge(
                icon = icon,
                tint = iconTint,
                containerColor = badgeBg,
                contentDescription = title,
                size = 36.dp,
                iconSize = 18.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FiraCode, fontWeight = FontWeight.Medium), color = valueColor)
            Icon(Icons.Outlined.ChevronRight, contentDescription = title, tint = SakuTheme.colors.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}
