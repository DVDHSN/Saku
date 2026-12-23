package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AssetCategory
import com.example.data.local.LiabilityCategory
import com.example.data.local.ManualAssetEntity
import com.example.data.local.ManualLiabilityEntity
import com.example.domain.BalanceSource
import com.example.domain.CurrencyRegistry
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.SakuUiState
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.HairlineUnderlineTabs
import com.example.ui.components.SakuHairlineButton
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme

@Composable
fun NetWorthScreen(
    state: SakuUiState,
    onBack: () -> Unit,
    onOpenAccounts: () -> Unit,
    onSaveAsset: (ManualAssetEntity) -> Unit,
    onDeleteAsset: (ManualAssetEntity) -> Unit,
    onSaveLiability: (ManualLiabilityEntity) -> Unit,
    onDeleteLiability: (ManualLiabilityEntity) -> Unit,
    onRecordRepayment: (ManualLiabilityEntity, Long) -> Unit,
    onRecordSnapshot: () -> Unit
) {
    BackHandler { onOpenAccounts() }
    val c = SakuTheme.colors
    val currency = state.prefs.currencyCode
    val nw = state.netWorthSummary

    var editingAsset by remember { mutableStateOf<ManualAssetEntity?>(null) }
    var showAssetDialog by remember { mutableStateOf(false) }
    var editingLiability by remember { mutableStateOf<ManualLiabilityEntity?>(null) }
    var showLiabilityDialog by remember { mutableStateOf(false) }
    var repayingLiability by remember { mutableStateOf<ManualLiabilityEntity?>(null) }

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
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        "Net worth",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
                TextButton(
                    onClick = onRecordSnapshot,
                    modifier = Modifier.testTag("record_nw_snapshot_btn")
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Snapshot", color = MaterialTheme.colorScheme.primary)
                }
            }

            HairlineUnderlineTabs(
                tabs = listOf("Accounts", "Net worth"),
                selectedIndex = 1,
                onSelect = { if (it == 0) onOpenAccounts() },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Hero Net Worth
                item {
                    val netSen = nw?.netWorthSen ?: 0L
                    val assetsSen = (nw?.totalAssetsSen ?: 0L).coerceAtLeast(0L)
                    val liabSen = (nw?.totalLiabilitiesSen ?: 0L).coerceAtLeast(0L)
                    val totalGross = (assetsSen + liabSen).coerceAtLeast(1L)
                    val (whole, frac) = MoneyFormatter.splitParts(netSen)
                    SakuSurfaceCard(cornerRadius = 24.dp, elevation = 3.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                EditorialSectionLabel("Assets minus liabilities")
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${if (netSen < 0L) "-" else ""}${CurrencyRegistry.symbolFor(currency)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                        color = if (netSen >= 0L) MaterialTheme.colorScheme.primary else c.negative,
                                        modifier = Modifier.padding(bottom = 5.dp, end = 4.dp)
                                    )
                                    Text(
                                        text = whole,
                                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                                        color = if (netSen >= 0L) MaterialTheme.colorScheme.onBackground else c.negative,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = frac,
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
                                if (assetsSen > 0L) {
                                    Box(
                                        Modifier
                                            .weight(assetsSen.toFloat() / totalGross)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(c.positive)
                                    )
                                }
                                if (liabSen > 0L) {
                                    Box(
                                        Modifier
                                            .weight(liabSen.toFloat() / totalGross)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(c.negative)
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    EditorialSectionLabel("Total assets")
                                    Text(
                                        MoneyFormatter.format(nw?.totalAssetsSen ?: 0L, currency, includeDecimals = false),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                        color = c.positive,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    EditorialSectionLabel("Total liabilities")
                                    Text(
                                        MoneyFormatter.format(nw?.totalLiabilitiesSen ?: 0L, currency, includeDecimals = false),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode, fontWeight = FontWeight.SemiBold),
                                        color = c.negative,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // History Chart
                val historyPts = nw?.historyPoints.orEmpty()
                if (historyPts.size >= 2) {
                    item {
                        SakuSurfaceCard(cornerRadius = 22.dp, elevation = 2.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                EditorialSectionLabel("Net worth history")
                                NetWorthLineChart(
                                    values = historyPts.map { it.second },
                                    lineColor = if ((nw?.netWorthSen ?: 0L) >= 0L) c.positive else c.negative
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(DateHelpers.formatDayMonth(historyPts.first().first), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                    Text(DateHelpers.formatDayMonth(historyPts.last().first), style = MaterialTheme.typography.labelSmall, color = c.info)
                                }
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline) }

                // Assets Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorialSectionLabel("Assets")
                        TextButton(
                            onClick = { editingAsset = null; showAssetDialog = true },
                            modifier = Modifier.testTag("add_asset_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add asset", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                items(nw?.assets.orEmpty().filter { it.source == BalanceSource.CALCULATED }) { item ->
                    NetWorthLineRow(item.name, item.categoryLabel, item.amountSen, currency, "Calculated", c.positive)
                    HorizontalDivider(color = c.hairline)
                }

                items(state.manualAssets, key = { "asset_${it.id}" }) { asset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { editingAsset = asset; showAssetDialog = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(asset.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(AssetCategory.label(asset.category), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                SourcePill("Manual")
                            }
                        }
                        Text(
                            MoneyFormatter.format(asset.currentValueSen, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode),
                            color = c.positive
                        )
                    }
                    HorizontalDivider(color = c.hairline)
                }

                // Liabilities Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorialSectionLabel("Liabilities & debt")
                        TextButton(
                            onClick = { editingLiability = null; showLiabilityDialog = true },
                            modifier = Modifier.testTag("add_liability_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add debt", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                items(nw?.liabilities.orEmpty().filter { it.source == BalanceSource.CALCULATED }) { item ->
                    NetWorthLineRow(item.name, item.categoryLabel, item.amountSen, currency, "Calculated", c.negative)
                    HorizontalDivider(color = c.hairline)
                }

                if (state.manualLiabilities.isEmpty() && nw?.liabilities.orEmpty().isEmpty()) {
                    item {
                        Text(
                            "No debts recorded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(state.manualLiabilities, key = { "liab_${it.id}" }) { liab ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { editingLiability = liab; showLiabilityDialog = true }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(liab.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(LiabilityCategory.label(liab.category), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                    SourcePill("Manual")
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    MoneyFormatter.format(liab.balanceSen, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode),
                                    color = c.negative
                                )
                                TextButton(onClick = { repayingLiability = liab }) {
                                    Text("Repay", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        HorizontalDivider(color = c.hairline)
                    }
                }
            }
        }
    }

    if (showAssetDialog) {
        AssetEditorDialog(
            currency = currency,
            existing = editingAsset,
            onDismiss = { showAssetDialog = false },
            onSave = { onSaveAsset(it); showAssetDialog = false },
            onDelete = { onDeleteAsset(it); showAssetDialog = false }
        )
    }

    if (showLiabilityDialog) {
        LiabilityEditorDialog(
            currency = currency,
            existing = editingLiability,
            onDismiss = { showLiabilityDialog = false },
            onSave = { onSaveLiability(it); showLiabilityDialog = false },
            onDelete = { onDeleteLiability(it); showLiabilityDialog = false }
        )
    }

    repayingLiability?.let { liab ->
        var repayInput by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { repayingLiability = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Record repayment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${liab.name} · Current balance ${MoneyFormatter.format(liab.balanceSen, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    OutlinedTextField(
                        value = repayInput,
                        onValueChange = { repayInput = it },
                        label = { Text("Repayment amount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    err?.let { Text(it, color = c.negative, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sen = MoneyFormatter.parseToSen(repayInput)
                    if (sen == null || sen <= 0L) { err = "Enter a valid positive amount."; return@TextButton }
                    onRecordRepayment(liab, sen)
                    repayingLiability = null
                }) { Text("Apply", color = c.positive) }
            },
            dismissButton = { TextButton(onClick = { repayingLiability = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun NetWorthLineRow(
    name: String,
    category: String,
    amountSen: Long,
    currency: String,
    sourceLabel: String,
    amountColor: androidx.compose.ui.graphics.Color
) {
    val c = SakuTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(category, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                SourcePill(sourceLabel)
            }
        }
        Text(
            MoneyFormatter.format(amountSen, currency),
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode),
            color = amountColor
        )
    }
}

@Composable
private fun SourcePill(label: String) {
    val isCalculated = label.equals("Calculated", ignoreCase = true)
    Text(
        text = "· ${label.uppercase()}",
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            letterSpacing = androidx.compose.ui.unit.TextUnit(0.6f, androidx.compose.ui.unit.TextUnitType.Sp)
        ),
        color = if (isCalculated) SakuTheme.colors.info else SakuTheme.colors.textSecondary
    )
}

@Composable
private fun NetWorthLineChart(
    values: List<Long>,
    lineColor: androidx.compose.ui.graphics.Color
) {
    val hairline = SakuTheme.colors.hairline
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
    ) {
        if (values.size < 2) return@Canvas
        val minV = values.minOrNull() ?: 0L
        val maxV = values.maxOrNull() ?: 1L
        val range = (maxV - minV).coerceAtLeast(1L).toFloat()
        val padY = 14f
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).toFloat()

        drawLine(hairline, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1f)

        val points = values.mapIndexed { idx, v ->
            Offset(idx * stepX, padY + usableH * (1f - ((v - minV).toFloat() / range)))
        }
        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.20f), lineColor.copy(alpha = 0.0f)),
                startY = 0f,
                endY = size.height
            )
        )
        drawPath(linePath, color = lineColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
        points.forEach { p ->
            drawCircle(lineColor.copy(alpha = 0.22f), radius = 4.dp.toPx(), center = p)
            drawCircle(lineColor, radius = 2.2.dp.toPx(), center = p)
        }
    }
}

@Composable
private fun AssetEditorDialog(
    currency: String,
    existing: ManualAssetEntity?,
    onDismiss: () -> Unit,
    onSave: (ManualAssetEntity) -> Unit,
    onDelete: (ManualAssetEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var valueInput by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.currentValueSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var category by remember { mutableStateOf(existing?.category ?: AssetCategory.INVESTMENT) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "Add manual asset" else "Edit asset")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete asset", tint = SakuTheme.colors.negative)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Asset name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = valueInput,
                    onValueChange = { valueInput = it },
                    label = { Text("Current value ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                EditorialSectionLabel("Type")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AssetCategory.all) { cat ->
                        CompactPill(AssetCategory.label(cat), category == cat) { category = cat }
                    }
                }
                err?.let { Text(it, color = SakuTheme.colors.negative, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val sen = MoneyFormatter.parseToSen(valueInput)
                if (name.isBlank()) { err = "Enter an asset name."; return@TextButton }
                if (sen == null || sen < 0L) { err = "Enter a valid value."; return@TextButton }
                onSave(ManualAssetEntity(id = existing?.id ?: 0L, name = name.trim(), category = category, currentValueSen = sen))
            }) { Text("Save", color = MaterialTheme.colorScheme.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LiabilityEditorDialog(
    currency: String,
    existing: ManualLiabilityEntity?,
    onDismiss: () -> Unit,
    onSave: (ManualLiabilityEntity) -> Unit,
    onDelete: (ManualLiabilityEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var balanceInput by remember {
        mutableStateOf(existing?.let { MoneyFormatter.splitParts(it.balanceSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var monthlyInput by remember {
        mutableStateOf(existing?.takeIf { it.monthlyPaymentSen > 0L }?.let { MoneyFormatter.splitParts(it.monthlyPaymentSen).let { p -> "${p.first.replace(",", "")}${p.second}" } } ?: "")
    }
    var category by remember { mutableStateOf(existing?.category ?: LiabilityCategory.LOAN) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "Add liability" else "Edit liability")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete liability", tint = SakuTheme.colors.negative)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Debt name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = balanceInput,
                    onValueChange = { balanceInput = it },
                    label = { Text("Remaining balance ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = monthlyInput,
                    onValueChange = { monthlyInput = it },
                    label = { Text("Monthly payment (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                EditorialSectionLabel("Type")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LiabilityCategory.all) { cat ->
                        CompactPill(LiabilityCategory.label(cat), category == cat) { category = cat }
                    }
                }
                err?.let { Text(it, color = SakuTheme.colors.negative, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val bal = MoneyFormatter.parseToSen(balanceInput)
                if (name.isBlank()) { err = "Enter a liability name."; return@TextButton }
                if (bal == null || bal < 0L) { err = "Enter a valid balance."; return@TextButton }
                val monthly = MoneyFormatter.parseToSen(monthlyInput) ?: 0L
                onSave(
                    ManualLiabilityEntity(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        category = category,
                        balanceSen = bal,
                        originalAmountSen = existing?.originalAmountSen?.takeIf { it > 0L } ?: bal,
                        monthlyPaymentSen = monthly
                    )
                )
            }) { Text("Save", color = MaterialTheme.colorScheme.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
