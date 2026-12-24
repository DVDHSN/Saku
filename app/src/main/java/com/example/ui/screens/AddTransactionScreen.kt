package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.data.local.QuickTemplate
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.CurrencyRegistry
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuIcons
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme
import kotlinx.coroutines.launch

/**
 * 06. Add / Edit Transaction — Warm Minimalist, tactile, speed-first entry flow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    currencyCode: String,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    existingTransaction: TransactionEntity? = null,
    initialType: String? = null,
    defaultAccountId: Long = 0L,
    defaultCategoryId: Long? = null,
    recentTransactions: List<TransactionEntity> = emptyList(),
    savedTemplates: List<QuickTemplate> = emptyList(),
    onSaveTemplate: (QuickTemplate) -> Unit = {},
    onDeleteTemplate: (String) -> Unit = {},
    availableBalanceFor: (accountId: Long) -> Long? = { null },
    suggestCategory: (merchant: String, type: String) -> Long?,
    checkDuplicate: suspend (accountId: Long, amountSen: Long, timestamp: Long, excludeId: Long) -> TransactionEntity?,
    onSave: (TransactionEntity) -> Unit,
    onSaveSplit: (List<TransactionEntity>) -> Unit = {},
    onClose: () -> Unit
) {
    val c = SakuTheme.colors
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val symbol = CurrencyRegistry.symbolFor(currencyCode)

    val typeOptions = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
    var typeIdx by remember {
        mutableStateOf(
            when (existingTransaction?.type ?: initialType) {
                TransactionType.INCOME -> 1
                TransactionType.TRANSFER -> 2
                else -> 0
            }
        )
    }
    val selectedType = typeOptions[typeIdx]

    val modeAccent by animateColorAsState(
        targetValue = when (selectedType) {
            TransactionType.INCOME -> c.positive
            TransactionType.TRANSFER -> c.info
            else -> c.negative
        },
        label = "entryModeAccent"
    )
    val modeTint by animateColorAsState(
        targetValue = when (selectedType) {
            TransactionType.INCOME -> c.accentTint
            TransactionType.TRANSFER -> c.infoTint
            else -> c.negativeTint
        },
        label = "entryModeTint"
    )

    var expression by remember {
        mutableStateOf(
            existingTransaction?.let {
                val (w, f) = MoneyFormatter.splitParts(it.amountSen)
                w.replace(",", "") + f
            } ?: "0"
        )
    }
    var selectedAccountId by remember(activeAccounts) {
        mutableLongStateOf(
            existingTransaction?.accountId
                ?: defaultAccountId.takeIf { id -> activeAccounts.any { it.id == id } }
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    var toAccountId by remember(activeAccounts) {
        mutableLongStateOf(
            existingTransaction?.toAccountId
                ?: activeAccounts.firstOrNull { it.id != selectedAccountId }?.id
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    val filteredCategories = remember(categories, selectedType) {
        categories.filter { !it.isArchived && it.kind == selectedType }
    }
    var selectedCategoryId by remember(existingTransaction, filteredCategories) {
        mutableStateOf(
            existingTransaction?.categoryId
                ?: defaultCategoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
                ?: filteredCategories.firstOrNull()?.id
        )
    }
    var merchant by remember { mutableStateOf(existingTransaction?.merchant ?: "") }
    var timestamp by remember { mutableLongStateOf(existingTransaction?.timestamp ?: System.currentTimeMillis()) }
    var tagsText by remember { mutableStateOf(existingTransaction?.tagsCsv ?: "") }
    var notes by remember { mutableStateOf(existingTransaction?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var showToAccountSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showReceiptScanner by remember { mutableStateOf(false) }
    var receiptPath by remember { mutableStateOf(existingTransaction?.receiptPath) }
    var receiptItemsSummary by remember { mutableStateOf(existingTransaction?.receiptItemsSummary) }
    var duplicateCandidate by remember { mutableStateOf<TransactionEntity?>(null) }
    var splitMode by remember { mutableStateOf(false) }
    var splitDrafts by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var pickingSplitCatIdx by remember { mutableStateOf<Int?>(null) }
    var manageTemplatesMode by remember { mutableStateOf(false) }

    val pinnedForType = remember(savedTemplates, selectedType, existingTransaction, activeAccounts) {
        if (existingTransaction != null) emptyList()
        else {
            val activeIds = activeAccounts.map { it.id }.toSet()
            savedTemplates.filter { it.type == selectedType && (it.accountId == 0L || it.accountId in activeIds) }
        }
    }

    val quickTemplates = remember(recentTransactions, selectedType, existingTransaction, activeAccounts, pinnedForType) {
        if (existingTransaction != null || recentTransactions.isEmpty()) {
            emptyList()
        } else {
            val activeIds = activeAccounts.map { it.id }.toSet()
            val pinnedKeys = pinnedForType.map { "${it.merchant.trim().lowercase()}|${it.amountSen}" }.toSet()
            recentTransactions
                .filter { it.type == selectedType && it.accountId in activeIds && it.merchant.isNotBlank() && it.amountSen > 0L }
                .filter { "${it.merchant.trim().lowercase()}|${it.amountSen}" !in pinnedKeys }
                .groupBy { "${it.merchant.trim().lowercase()}|${it.amountSen}|${it.categoryId ?: -1L}|${it.accountId}|${it.toAccountId ?: -1L}" }
                .values
                .sortedWith(
                    compareByDescending<List<TransactionEntity>> { it.size }
                        .thenByDescending { group -> group.maxOf { it.timestamp } }
                )
                .map { group -> group.maxBy { it.timestamp } }
                .take(4)
        }
    }

    val recentMerchants = remember(recentTransactions, selectedType, merchant, existingTransaction) {
        if (existingTransaction != null || recentTransactions.isEmpty()) {
            emptyList()
        } else {
            val query = merchant.trim().lowercase()
            recentTransactions
                .asSequence()
                .filter { it.type == selectedType && it.merchant.isNotBlank() }
                .sortedByDescending { it.timestamp }
                .map { it.merchant.trim() }
                .distinctBy { it.lowercase() }
                .filter { name ->
                    if (query.isEmpty()) true
                    else name.lowercase().contains(query) && name.lowercase() != query
                }
                .take(4)
                .toList()
        }
    }

    LaunchedEffect(selectedType) {
        if (selectedType == TransactionType.TRANSFER) {
            splitMode = false
            if (toAccountId == selectedAccountId) {
                activeAccounts.firstOrNull { it.id != selectedAccountId }?.let { toAccountId = it.id }
            }
        } else if (filteredCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = defaultCategoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
                ?: filteredCategories.firstOrNull()?.id
        }
    }

    val evaluatedSen = remember(expression) { MoneyFormatter.evaluateExpression(expression) ?: 0L }
    val (heroWhole, heroFrac) = MoneyFormatter.splitParts(evaluatedSen)
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
    val selectedAccount = activeAccounts.firstOrNull { it.id == selectedAccountId }
    val toAccount = activeAccounts.firstOrNull { it.id == toAccountId }
    val enforceBalanceLimit = selectedAccount != null &&
        selectedType != TransactionType.INCOME &&
        !(selectedType == TransactionType.EXPENSE && selectedAccount.type == AccountType.CREDIT_CARD)
    val accountInlineBalanceSen = remember(selectedAccountId, recentTransactions, accounts) {
        if (selectedAccountId > 0L) availableBalanceFor(selectedAccountId) else null
    }
    val toAccountInlineBalanceSen = remember(toAccountId, recentTransactions, accounts) {
        if (toAccountId > 0L) availableBalanceFor(toAccountId) else null
    }
    val availableSen = if (enforceBalanceLimit) accountInlineBalanceSen else null
    val isOverBalance = availableSen != null && evaluatedSen > availableSen

    fun performSave(bypassDuplicate: Boolean) {
        val amountSen = MoneyFormatter.evaluateExpression(expression) ?: 0L
        if (amountSen <= 0L) {
            errorMsg = "Enter an amount greater than zero."
            return
        }
        if (selectedAccountId == 0L) {
            errorMsg = "Create an account first."
            return
        }
        if (selectedType == TransactionType.TRANSFER && selectedAccountId == toAccountId) {
            errorMsg = "Choose two different accounts."
            return
        }
        if (enforceBalanceLimit && availableSen != null && amountSen > availableSen) {
            errorMsg = "Exceeds available (${MoneyFormatter.format(availableSen.coerceAtLeast(0L), currencyCode)})."
            return
        }
        val finalMerchant = merchant.trim().ifEmpty {
            when (selectedType) {
                TransactionType.TRANSFER -> "Transfer to ${toAccount?.name ?: "Account"}"
                TransactionType.INCOME -> selectedCategory?.name ?: "Income"
                else -> selectedCategory?.name ?: "Expense"
            }
        }

        if (splitMode && selectedType != TransactionType.TRANSFER && existingTransaction == null) {
            val parsedParts = splitDrafts.mapNotNull { (catId, amtStr) ->
                val sen = MoneyFormatter.parseToSen(amtStr) ?: 0L
                if (sen > 0L) catId to sen else null
            }
            if (parsedParts.size < 2) {
                errorMsg = "Enter amounts for at least 2 split rows."
                return
            }
            val splitSum = parsedParts.sumOf { it.second }
            if (splitSum != amountSen) {
                val diff = amountSen - splitSum
                errorMsg = if (diff > 0L) "Splits short by ${MoneyFormatter.format(diff, currencyCode)}."
                else "Splits exceed total by ${MoneyFormatter.format(-diff, currencyCode)}."
                return
            }
            val splitTag = if (tagsText.isBlank()) "split" else "${tagsText.trim()}, split"
            val parts = parsedParts.mapIndexed { idx, (catId, partSen) ->
                val catName = filteredCategories.firstOrNull { it.id == catId }?.name ?: "Split"
                TransactionEntity(
                    id = 0L,
                    amountSen = partSen,
                    currency = currencyCode,
                    type = selectedType,
                    categoryId = catId,
                    accountId = selectedAccountId,
                    toAccountId = null,
                    merchant = "$finalMerchant · $catName",
                    description = notes.trim(),
                    timestamp = timestamp,
                    notes = buildString {
                        if (notes.isNotBlank()) append(notes.trim()).append(" · ")
                        append("Split ${idx + 1}/${parsedParts.size} of ${MoneyFormatter.format(amountSen, currencyCode)}")
                    },
                    tagsCsv = splitTag,
                    createdAt = System.currentTimeMillis(),
                    receiptPath = if (idx == 0) receiptPath else null,
                    receiptItemsSummary = if (idx == 0) receiptItemsSummary else null
                )
            }
            onSaveSplit(parts)
            return
        }

        val tx = TransactionEntity(
            id = existingTransaction?.id ?: 0L,
            amountSen = amountSen,
            currency = currencyCode,
            type = selectedType,
            categoryId = if (selectedType == TransactionType.TRANSFER) null else selectedCategoryId,
            accountId = selectedAccountId,
            toAccountId = if (selectedType == TransactionType.TRANSFER) toAccountId else null,
            merchant = finalMerchant,
            description = notes.trim(),
            timestamp = timestamp,
            notes = notes.trim(),
            tagsCsv = tagsText.trim(),
            createdAt = existingTransaction?.createdAt ?: System.currentTimeMillis(),
            receiptPath = receiptPath,
            receiptItemsSummary = receiptItemsSummary
        )

        if (!bypassDuplicate) {
            scope.launch {
                val dup = checkDuplicate(selectedAccountId, amountSen, timestamp, existingTransaction?.id ?: 0L)
                if (dup != null) {
                    duplicateCandidate = dup
                } else {
                    onSave(tx)
                }
            }
        } else {
            onSave(tx)
        }
    }

    fun appendKey(k: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMsg = null
        expression = when {
            k == "BACK" -> if (expression.length <= 1) "0" else expression.dropLast(1)
            k == "C" -> "0"
            k in listOf("÷", "×") -> {
                if (expression.lastOrNull() in listOf('÷', '×', '.')) expression.dropLast(1) + k
                else expression + k
            }
            k == "." -> {
                val tail = expression.substringAfterLast('×').substringAfterLast('÷')
                if (tail.contains(".")) expression else expression + "."
            }
            else -> {
                if (expression == "0") k else if (expression.length < 16) expression + k else expression
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Scrollable Form Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Minimal Ghost Header: Close · Title · Scan Receipt
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("add_tx_close")
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Text(
                        text = if (existingTransaction == null) "New entry" else "Edit entry",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    androidx.compose.material3.IconButton(
                        onClick = { showReceiptScanner = true },
                        modifier = Modifier.testTag("add_tx_scan_receipt_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DocumentScanner,
                            contentDescription = "Scan receipt",
                            tint = if (receiptPath != null) MaterialTheme.colorScheme.primary else c.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Hairline Semantic Mode Tabs (Expense / Income / Transfer)
                HairlineUnderlineTabs(
                    tabs = listOf("Expense", "Income", "Transfer"),
                    selectedIndex = typeIdx,
                    onSelect = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        typeIdx = idx
                        errorMsg = null
                    },
                    accentForIndex = { idx ->
                        when (idx) {
                            1 -> c.positive
                            2 -> c.info
                            else -> c.negative
                        }
                    }
                )

                // Open-Canvas Hero Amount (no box!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = symbol,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                            color = c.textSecondary,
                            modifier = Modifier.padding(bottom = 9.dp, end = 6.dp)
                        )
                        Text(
                            text = heroWhole,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 52.sp,
                                lineHeight = 56.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-2.0).sp
                            ),
                            color = if (evaluatedSen == 0L) c.textSecondary.copy(alpha = 0.45f) else modeAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = heroFrac,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
                            color = c.textSecondary.copy(alpha = 0.65f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    if (expression.contains("×") || expression.contains("÷")) {
                        Text(
                            text = expression,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FiraCode,
                                fontWeight = FontWeight.Medium
                            ),
                            color = modeAccent
                        )
                    }

                    val statusText = when {
                        errorMsg != null -> errorMsg!!
                        availableSen != null -> {
                            val availLabel = MoneyFormatter.format(availableSen.coerceAtLeast(0L), currencyCode)
                            if (isOverBalance) "Exceeds available · $availLabel" else "Available · $availLabel"
                        }
                        else -> null
                    }
                    if (statusText != null) {
                        val isAlert = errorMsg != null || isOverBalance
                        if (isAlert) {
                            Surface(
                                shape = CircleShape,
                                color = c.negativeTint,
                                modifier = if (availableSen != null && errorMsg == null) {
                                    Modifier.testTag("add_tx_available_balance")
                                } else Modifier
                            ) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FiraCode,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = c.negative,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = if (availableSen != null && errorMsg == null) {
                                    Modifier.testTag("add_tx_available_balance")
                                } else Modifier
                            )
                        }
                    }
                }

                // Quick Repeat & Saved Templates
                if (existingTransaction == null && (pinnedForType.isNotEmpty() || quickTemplates.isNotEmpty() || (evaluatedSen > 0L && merchant.isNotBlank()))) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                                EditorialSectionLabel(text = "Templates")
                            }
                            if (pinnedForType.isNotEmpty()) {
                                Text(
                                    text = if (manageTemplatesMode) "Done" else "Edit",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { manageTemplatesMode = !manageTemplatesMode }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("add_tx_quick_templates"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            pinnedForType.forEachIndexed { idx, tpl ->
                                Surface(
                                    onClick = {
                                        if (manageTemplatesMode) {
                                            onDeleteTemplate(tpl.id)
                                        } else {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val (w, f) = MoneyFormatter.splitParts(tpl.amountSen)
                                            expression = w.replace(",", "") + f
                                            merchant = tpl.merchant
                                            if (tpl.accountId > 0L && activeAccounts.any { it.id == tpl.accountId }) {
                                                selectedAccountId = tpl.accountId
                                            }
                                            if (tpl.notes.isNotBlank()) notes = tpl.notes
                                            if (selectedType == TransactionType.TRANSFER) {
                                                tpl.toAccountId?.takeIf { id -> activeAccounts.any { it.id == id } }?.let {
                                                    toAccountId = it
                                                }
                                            } else {
                                                tpl.categoryId?.takeIf { id -> filteredCategories.any { it.id == id } }?.let {
                                                    selectedCategoryId = it
                                                }
                                            }
                                            splitMode = false
                                            errorMsg = null
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (manageTemplatesMode) c.negativeTint else c.accentTint.copy(alpha = 0.55f),
                                    border = BorderStroke(0.8.dp, if (manageTemplatesMode) c.negative.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("add_tx_pinned_template_$idx")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (manageTemplatesMode) Icons.Outlined.Close else Icons.Outlined.BookmarkAdded,
                                            contentDescription = if (manageTemplatesMode) "Remove template" else "Pinned template",
                                            tint = if (manageTemplatesMode) c.negative else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = tpl.merchant,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = MoneyFormatter.formatCompact(tpl.amountSen, currencyCode),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                            color = if (manageTemplatesMode) c.negative else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            quickTemplates.forEachIndexed { idx, tpl ->
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val (w, f) = MoneyFormatter.splitParts(tpl.amountSen)
                                        expression = w.replace(",", "") + f
                                        merchant = tpl.merchant
                                        selectedAccountId = tpl.accountId
                                        if (selectedType == TransactionType.TRANSFER) {
                                            tpl.toAccountId?.takeIf { id -> activeAccounts.any { it.id == id } }?.let {
                                                toAccountId = it
                                            }
                                        } else {
                                            tpl.categoryId?.takeIf { id -> filteredCategories.any { it.id == id } }?.let {
                                                selectedCategoryId = it
                                            }
                                        }
                                        splitMode = false
                                        errorMsg = null
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(0.8.dp, c.hairline),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("add_tx_template_$idx")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(modeAccent)
                                        )
                                        Text(
                                            text = tpl.merchant,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = MoneyFormatter.formatCompact(tpl.amountSen, currencyCode),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                            color = modeAccent
                                        )
                                    }
                                }
                            }
                            if (evaluatedSen > 0L && merchant.isNotBlank() && !splitMode) {
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSaveTemplate(
                                            QuickTemplate(
                                                id = "tpl_${System.currentTimeMillis()}",
                                                type = selectedType,
                                                merchant = merchant.trim(),
                                                amountSen = evaluatedSen,
                                                categoryId = if (selectedType == TransactionType.TRANSFER) null else selectedCategoryId,
                                                accountId = selectedAccountId,
                                                toAccountId = if (selectedType == TransactionType.TRANSFER) toAccountId else null,
                                                notes = notes.trim()
                                            )
                                        )
                                    },
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("add_tx_pin_template_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save template", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "Save template",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Minimal Category Grid OR Split Mode (Expense / Income) OR Open From/To Transfer Row
                if (selectedType != TransactionType.TRANSFER) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.6f), thickness = 0.6.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorialSectionLabel(text = if (splitMode) "Split categories" else "Category")
                            if (existingTransaction == null && filteredCategories.size >= 2) {
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (!splitMode) {
                                                val firstCat = selectedCategoryId ?: filteredCategories.first().id
                                                val secondCat = filteredCategories.firstOrNull { it.id != firstCat }?.id ?: firstCat
                                                val half1 = evaluatedSen / 2L
                                                val half2 = evaluatedSen - half1
                                                val fmt = { sen: Long ->
                                                    if (sen <= 0L) ""
                                                    else MoneyFormatter.splitParts(sen).let { "${it.first.replace(",", "")}${it.second}" }
                                                }
                                                splitDrafts = listOf(firstCat to fmt(half1), secondCat to fmt(half2))
                                            }
                                            splitMode = !splitMode
                                            errorMsg = null
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("add_tx_split_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.CallSplit,
                                        contentDescription = "Split across categories",
                                        tint = if (splitMode) MaterialTheme.colorScheme.primary else c.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (splitMode) "Single" else "Split",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (splitMode) MaterialTheme.colorScheme.primary else c.textSecondary
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = splitMode) {
                            val assignedSen = splitDrafts.sumOf { MoneyFormatter.parseToSen(it.second) ?: 0L }
                            val remainingSen = evaluatedSen - assignedSen
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                splitDrafts.forEachIndexed { idx, (catId, amtStr) ->
                                    val cat = filteredCategories.firstOrNull { it.id == catId }
                                    val (catTint, _) = SakuIcons.categoryStyle(cat?.iconKey ?: "category")
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { pickingSplitCatIdx = idx }
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = SakuIcons.forCategory(cat?.iconKey ?: "category"),
                                                contentDescription = null,
                                                tint = catTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = cat?.name ?: "Category",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                                        }
                                        OutlinedTextField(
                                            value = amtStr,
                                            onValueChange = { v ->
                                                val clean = v.filter { it.isDigit() || it == '.' }
                                                splitDrafts = splitDrafts.toMutableList().also { it[idx] = catId to clean }
                                                errorMsg = null
                                            },
                                            placeholder = { Text("0.00", style = MaterialTheme.typography.bodySmall.copy(fontFamily = FiraCode)) },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FiraCode, textAlign = TextAlign.End),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.width(104.dp)
                                        )
                                        if (splitDrafts.size > 2) {
                                            androidx.compose.material3.IconButton(
                                                onClick = {
                                                    splitDrafts = splitDrafts.toMutableList().also { it.removeAt(idx) }
                                                }
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove split", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            val usedIds = splitDrafts.map { it.first }.toSet()
                                            val nextCat = filteredCategories.firstOrNull { it.id !in usedIds }?.id ?: filteredCategories.first().id
                                            val rem = (evaluatedSen - assignedSen).coerceAtLeast(0L)
                                            val prefill = if (rem > 0L) MoneyFormatter.splitParts(rem).let { "${it.first.replace(",", "")}${it.second}" } else ""
                                            splitDrafts = splitDrafts + (nextCat to prefill)
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add split", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Text(
                                        text = when {
                                            remainingSen == 0L && evaluatedSen > 0L -> "Balanced"
                                            remainingSen > 0L -> "Left: ${MoneyFormatter.format(remainingSen, currencyCode)}"
                                            else -> "Over: ${MoneyFormatter.format(-remainingSen, currencyCode)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode, fontWeight = FontWeight.Medium),
                                        color = if (remainingSen == 0L && evaluatedSen > 0L) c.positive else c.warning
                                    )
                                }
                            }
                        }

                        if (!splitMode) {
                            val rows = filteredCategories.chunked(4)
                            rows.forEach { rowCats ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowCats.forEach { cat ->
                                        val isSelected = cat.id == selectedCategoryId
                                        val (catTint, catContainer) = SakuIcons.categoryStyle(cat.iconKey)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedCategoryId = cat.id
                                                }
                                                .padding(vertical = 8.dp, horizontal = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) catContainer else Color.Transparent),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = SakuIcons.forCategory(cat.iconKey),
                                                    contentDescription = cat.name,
                                                    tint = if (isSelected) catTint else c.textSecondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Text(
                                                text = cat.name.substringBefore(" "),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else c.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    repeat(4 - rowCats.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Open Transfer From -> Swap -> To Row
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.6f), thickness = 0.6.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransferAccountCell(
                                label = "From",
                                name = selectedAccount?.name ?: "Choose",
                                balanceText = accountInlineBalanceSen?.let { MoneyFormatter.formatCompact(it, currencyCode) },
                                accentColor = c.negative,
                                onClick = { showAccountSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = {
                                    if (activeAccounts.size >= 2 && selectedAccountId != toAccountId) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val tmp = selectedAccountId
                                        selectedAccountId = toAccountId
                                        toAccountId = tmp
                                        errorMsg = null
                                    }
                                },
                                shape = CircleShape,
                                color = c.infoTint.copy(alpha = 0.7f),
                                contentColor = c.info,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.SwapHoriz,
                                        contentDescription = "Swap accounts",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            TransferAccountCell(
                                label = "To",
                                name = toAccount?.name ?: "Choose",
                                balanceText = toAccountInlineBalanceSen?.let { MoneyFormatter.formatCompact(it, currencyCode) },
                                accentColor = c.positive,
                                onClick = { showToAccountSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Open-Canvas Details Rows (hairline-separated, zero box clutter)
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = c.hairline.copy(alpha = 0.6f), thickness = 0.6.dp)
                    if (selectedType != TransactionType.TRANSFER) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { showAccountSheet = true }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = SakuIcons.forAccount(selectedAccount?.type ?: AccountType.BANK),
                                    contentDescription = "Account",
                                    tint = modeAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    selectedAccount?.name ?: "Choose account",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (accountInlineBalanceSen != null) {
                                    Text(
                                        text = MoneyFormatter.formatCompact(accountInlineBalanceSen, currencyCode),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                        color = c.textSecondary,
                                        modifier = Modifier.testTag("add_tx_account_inline_balance")
                                    )
                                }
                                Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.5f), thickness = 0.6.dp)
                    }

                    // Merchant Input
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Storefront,
                            contentDescription = "Merchant",
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        BasicTextField(
                            value = merchant,
                            onValueChange = { txt ->
                                merchant = txt
                                if (existingTransaction == null && selectedType != TransactionType.TRANSFER) {
                                    suggestCategory(txt, selectedType)?.let { selectedCategoryId = it }
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_tx_merchant_input"),
                            decorationBox = { inner ->
                                if (merchant.isEmpty()) {
                                    Text(
                                        if (selectedType == TransactionType.TRANSFER) "Description (optional)" else "Merchant (optional)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.textSecondary
                                    )
                                }
                                inner()
                            }
                        )
                    }

                    if (recentMerchants.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .horizontalScroll(rememberScrollState())
                                .testTag("add_tx_recent_merchants"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            recentMerchants.forEachIndexed { idx, name ->
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.surfaceElevated.copy(alpha = 0.7f))
                                        .clickable {
                                            merchant = name
                                            if (existingTransaction == null && selectedType != TransactionType.TRANSFER) {
                                                suggestCategory(name, selectedType)?.let { selectedCategoryId = it }
                                            }
                                            errorMsg = null
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("add_tx_recent_merchant_$idx")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = c.hairline.copy(alpha = 0.5f), thickness = 0.6.dp)

                    // Quiet Inline Date & Note Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.CalendarToday, contentDescription = "Pick date", tint = c.textSecondary, modifier = Modifier.size(15.dp))
                            Text(
                                DateHelpers.formatFullDate(timestamp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showNoteDialog = true }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val hasMeta = notes.isNotBlank() || tagsText.isNotBlank()
                            val tagPreview = tagsText.split(",").firstOrNull { it.isNotBlank() }?.let { "#${it.trim().removePrefix("#")}" }
                            Icon(
                                Icons.Outlined.EditNote,
                                contentDescription = "Tags and note",
                                tint = if (hasMeta) MaterialTheme.colorScheme.primary else c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tagPreview ?: if (notes.isBlank()) "Add note" else "Note added",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasMeta) MaterialTheme.colorScheme.primary else c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Quiet Flat Hairline Keypad Tray (zero shadow, borderless typographic keys)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                    HorizontalDivider(color = c.hairline.copy(alpha = 0.7f), thickness = 0.6.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        KeypadRow(keys = listOf("1", "2", "3", "BACK"), onKey = ::appendKey)
                        KeypadRow(keys = listOf("4", "5", "6", "÷"), onKey = ::appendKey)
                        KeypadRow(keys = listOf("7", "8", "9", "×"), onKey = ::appendKey)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KeypadKey(".", modifier = Modifier.weight(1f)) { appendKey(".") }
                            KeypadKey("0", modifier = Modifier.weight(1f)) { appendKey("0") }
                            Surface(
                                onClick = { performSave(false) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(2f)
                                    .height(48.dp)
                                    .testTag("add_tx_save_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val actionLabel = when (selectedType) {
                                        TransactionType.INCOME -> "Save income"
                                        TransactionType.TRANSFER -> "Transfer"
                                        else -> "Save"
                                    }
                                    Text(
                                        actionLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAccountSheet || showToAccountSheet) {
        val pickingTo = showToAccountSheet
        AlertDialog(
            onDismissRequest = { showAccountSheet = false; showToAccountSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (pickingTo) "Destination account" else "Select account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    activeAccounts.forEach { acct ->
                        val bal = availableBalanceFor(acct.id)
                        val current = if (pickingTo) toAccountId else selectedAccountId
                        val isCurrent = acct.id == current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) c.accentTint else Color.Transparent)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    if (pickingTo) toAccountId = acct.id else selectedAccountId = acct.id
                                    showAccountSheet = false
                                    showToAccountSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SakuCategoryBadge(
                                icon = SakuIcons.forAccount(acct.type),
                                contentDescription = null,
                                tint = if (isCurrent) MaterialTheme.colorScheme.primary else c.textSecondary,
                                containerColor = if (isCurrent) MaterialTheme.colorScheme.surface else c.surfaceElevated,
                                size = 34.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acct.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                                if (bal != null) {
                                    Text(
                                        MoneyFormatter.format(bal, currencyCode),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                                        color = c.textSecondary
                                    )
                                }
                            }
                            if (isCurrent) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAccountSheet = false; showToAccountSheet = false }) { Text("Close") } }
        )
    }

    pickingSplitCatIdx?.let { splitIdx ->
        AlertDialog(
            onDismissRequest = { pickingSplitCatIdx = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Choose category") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    filteredCategories.forEach { cat ->
                        val (catTint, _) = SakuIcons.categoryStyle(cat.iconKey)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    splitDrafts = splitDrafts.toMutableList().also { list ->
                                        val old = list[splitIdx]
                                        list[splitIdx] = cat.id to old.second
                                    }
                                    pickingSplitCatIdx = null
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(SakuIcons.forCategory(cat.iconKey), contentDescription = null, tint = catTint, modifier = Modifier.size(18.dp))
                            Text(cat.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingSplitCatIdx = null }) { Text("Close") } }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { timestamp = it }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Tags & note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it },
                        label = { Text("Tags (comma separated)") },
                        placeholder = { Text("lunch, travel") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Note") },
                        placeholder = { Text("Optional details") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Done", color = MaterialTheme.colorScheme.primary) } }
        )
    }

    duplicateCandidate?.let { dup ->
        AlertDialog(
            onDismissRequest = { duplicateCandidate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Possible duplicate") },
            text = {
                Text(
                    "${dup.merchant} (${MoneyFormatter.format(dup.amountSen, currencyCode)}) on ${DateHelpers.formatFullDate(dup.timestamp)} is already recorded. Save anyway?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    duplicateCandidate = null
                    performSave(true)
                }) { Text("Save anyway", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { duplicateCandidate = null }) { Text("Cancel") }
            }
        )
    }

    if (showReceiptScanner) {
        ReceiptScanDialog(
            currencyCode = currencyCode,
            onDismiss = { showReceiptScanner = false },
            onConfirm = { scanned ->
                if (scanned.merchant.isNotBlank()) {
                    merchant = scanned.merchant
                    if (selectedType != TransactionType.TRANSFER) {
                        suggestCategory(scanned.merchant, selectedType)?.let { selectedCategoryId = it }
                    }
                }
                scanned.totalSen?.let { sen ->
                    val (w, f) = MoneyFormatter.splitParts(sen)
                    expression = w.replace(",", "") + f
                }
                scanned.dateMillis?.let { timestamp = it }
                receiptPath = scanned.savedImagePath
                receiptItemsSummary = scanned.lineItemsSummary
                errorMsg = null
                showReceiptScanner = false
            }
        )
    }
}

@Composable
private fun TransferAccountCell(
    label: String,
    name: String,
    balanceText: String?,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SakuTheme.colors.surfaceElevated)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accentColor))
            EditorialSectionLabel(text = label)
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (balanceText != null) {
            Text(
                text = balanceText,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FiraCode),
                color = SakuTheme.colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun KeypadRow(keys: List<String>, onKey: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keys.forEach { k ->
            KeypadKey(k, modifier = Modifier.weight(1f)) { onKey(k) }
        }
    }
}

@Composable
private fun KeypadKey(
    key: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = SakuTheme.colors
    val isOperator = key in listOf("BACK", "÷", "×")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        contentColor = if (isOperator) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        modifier = modifier.height(50.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (key == "BACK") {
                Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Backspace", modifier = Modifier.size(20.dp))
            } else {
                Text(
                    text = key,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FiraCode,
                        fontWeight = if (isOperator) FontWeight.Medium else FontWeight.Normal,
                        fontSize = if (isOperator) 22.sp else 21.sp
                    )
                )
            }
        }
    }
}
