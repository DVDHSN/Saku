package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionType
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.ImportUiState
import com.example.ui.SakuUiState
import com.example.ui.components.EditorialCalloutBlock
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuHairlineButton
import com.example.ui.components.SakuPrimaryButton
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.SakuTheme

/**
 * 09. Import Centre — CSV import/export + AES-256-GCM Encrypted Backup & Restore
 */
@Composable
fun ImportCentreScreen(
    state: SakuUiState,
    importState: ImportUiState,
    onBack: () -> Unit,
    onLoadCsv: (Uri, String) -> Unit,
    onLoadPdf: (Uri, String) -> Unit,
    onSelectAccount: (Long) -> Unit,
    onToggleIncludeDuplicate: (Int, Boolean) -> Unit,
    onCommitImport: () -> Unit,
    onExportCsv: (Uri) -> Unit,
    onExportEncryptedBackup: (Uri, String) -> Unit,
    onRestoreEncryptedBackup: (Uri, String) -> Unit
) {
    val context = LocalContext.current
    val currency = state.prefs.currencyCode
    var showAccountPicker by remember { mutableStateOf(false) }
    var conflictRowIndex by remember { mutableStateOf<Int?>(null) }

    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryFileName(context, uri) ?: "statement.csv"
            onLoadCsv(uri, name)
        }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryFileName(context, uri) ?: "statement.pdf"
            onLoadPdf(uri, name)
        }
    }
    val csvExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv(uri)
    }
    val backupCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            pendingBackupUri = uri
            backupPassword = ""
            passwordError = null
        }
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            backupPassword = ""
            passwordError = null
        }
    }

    val validToImport = importState.previewRows.filter { it.error == null && (!it.isDuplicate || it.includeDuplicate) }
    val duplicatesCount = importState.previewRows.count { it.isDuplicate && !it.includeDuplicate }
    val errorsCount = importState.previewRows.count { it.error != null }
    val selectedAcct = state.accounts.firstOrNull { it.id == importState.targetAccountId }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                            }
                            Column {
                                EditorialSectionLabel(text = "Ledger sync")
                                Text("Import & backup", style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                        TextButton(onClick = { csvExporter.launch("saku_export_${DateHelpers.currentMonthKey()}.csv") }) {
                            Text("Export CSV", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Encrypted Local Backup Section (open canvas)
                item {
                    val c = SakuTheme.colors
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.7f), thickness = 0.6.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Encrypted vault backup",
                                tint = c.positive,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text("Encrypted vault backup", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "AES-256-GCM · ${if (state.prefs.lastBackupTimestamp > 0L) "Last: ${DateHelpers.formatFullDate(state.prefs.lastBackupTimestamp)}" else "Not backed up yet"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SakuPrimaryButton(
                                onClick = { backupCreator.launch("saku_backup_${DateHelpers.currentMonthKey()}.saku") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Create backup", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                            SakuHairlineButton(
                                onClick = { backupPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Restore", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Statement Import Section (open canvas)
                item {
                    val c = SakuTheme.colors
                    val doc = importState.document
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.7f), thickness = 0.6.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (doc == null) Icons.Outlined.UploadFile else Icons.Outlined.Description,
                                contentDescription = "Import statement",
                                tint = c.info,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = doc?.fileName ?: "Import bank statement",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (doc != null) "${doc.rows.size} rows detected · ${(doc.sizeBytes / 1024L).coerceAtLeast(1L)} KB"
                                    else "CSV or PDF · parsed offline with duplicate check",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SakuHairlineButton(
                                onClick = { csvPicker.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (doc == null) "Choose CSV" else "Change CSV", style = MaterialTheme.typography.labelMedium)
                            }
                            SakuHairlineButton(
                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Choose PDF", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                if (importState.error != null) {
                    item {
                        EditorialCalloutBlock(accentColor = SakuTheme.colors.negative) {
                            Text("Statement parsing failed", style = MaterialTheme.typography.labelLarge, color = SakuTheme.colors.negative)
                            Text(importState.error, style = MaterialTheme.typography.bodyMedium, color = SakuTheme.colors.textSecondary)
                        }
                    }
                }

                if (importState.message != null) {
                    item {
                        EditorialCalloutBlock(accentColor = SakuTheme.colors.positive) {
                            Text(importState.message, style = MaterialTheme.typography.bodyMedium, color = SakuTheme.colors.positive)
                        }
                    }
                }

                val doc = importState.document
                if (doc != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorialSectionLabel(text = "Column mapping")
                            HorizontalDivider(color = SakuTheme.colors.hairline)
                            MappingRow(doc.headers.getOrElse(doc.mapping.dateCol) { "col 1" }, "→ Date (auto-detected)")
                            HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.6f))
                            MappingRow(doc.headers.getOrElse(doc.mapping.merchantCol) { "col 2" }, "→ Merchant")
                            HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.6f))
                            MappingRow(doc.headers.getOrElse(doc.mapping.amountCol) { "col 3" }, "→ Amount ($currency)")
                            HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showAccountPicker = true }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("target_account", style = MonoSmallStyle, color = SakuTheme.colors.textSecondary)
                                Text("→ ${selectedAcct?.name ?: "Select account"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = SakuTheme.colors.hairline)
                        }
                    }

                    if (duplicatesCount > 0 || errorsCount > 0) {
                        item {
                            EditorialCalloutBlock(accentColor = if (errorsCount > 0) SakuTheme.colors.negative else SakuTheme.colors.warning) {
                                val msg = buildString {
                                    if (duplicatesCount > 0) append("$duplicatesCount potential duplicate${if (duplicatesCount == 1) "" else "s"} found")
                                    if (duplicatesCount > 0 && errorsCount > 0) append(" · ")
                                    if (errorsCount > 0) append("$errorsCount invalid row${if (errorsCount == 1) "" else "s"} skipped")
                                }
                                Text(msg, style = MaterialTheme.typography.labelLarge, color = if (errorsCount > 0) SakuTheme.colors.negative else SakuTheme.colors.warning)
                                Text(
                                    "Tap any duplicate row below to resolve whether to skip or import both.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SakuTheme.colors.textSecondary
                                )
                            }
                        }
                    }

                    item {
                        Column {
                            EditorialSectionLabel(text = "Preview · ${validToImport.size} new entries")
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = SakuTheme.colors.hairline)
                            importState.previewRows.take(25).forEach { row ->
                                val skippedDup = row.isDuplicate && !row.includeDuplicate
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = row.isDuplicate) { conflictRowIndex = row.rowIndex }
                                        .padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = row.merchant,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (skippedDup || row.error != null) SakuTheme.colors.textSecondary else MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                row.error != null -> row.error
                                                skippedDup -> "${row.timestamp?.let { DateHelpers.formatDayMonth(it) } ?: ""} · Skipped (duplicate)"
                                                else -> "${row.timestamp?.let { DateHelpers.formatDayMonth(it) } ?: ""} · Auto: ${row.suggestedCategoryName}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                row.error != null -> SakuTheme.colors.negative
                                                skippedDup -> SakuTheme.colors.warning
                                                else -> SakuTheme.colors.textSecondary
                                            }
                                        )
                                    }
                                    row.amountSen?.let { amt ->
                                        val isInc = row.type == TransactionType.INCOME
                                        Text(
                                            text = MoneyFormatter.format(if (isInc) amt else -amt, currency, showSign = true),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                textDecoration = if (skippedDup) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = when {
                                                skippedDup -> SakuTheme.colors.textSecondary
                                                isInc -> SakuTheme.colors.positive
                                                else -> SakuTheme.colors.negative
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.55f))
                            }
                        }
                    }
                }

                // Import History
                if (state.importHistory.isNotEmpty()) {
                    item {
                        Column {
                            EditorialSectionLabel(text = "Import history")
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = SakuTheme.colors.hairline)
                            state.importHistory.take(5).forEach { h ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(h.fileName, style = MaterialTheme.typography.bodyMedium)
                                        Text(DateHelpers.formatFullDate(h.timestamp), style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
                                    }
                                    Text("${h.rowsImported} imported", style = MaterialTheme.typography.labelMedium, color = SakuTheme.colors.positive)
                                }
                                HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            if (importState.document != null && validToImport.isNotEmpty()) {
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    SakuPrimaryButton(onClick = onCommitImport) {
                        Text("Import ${validToImport.size} transactions", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showAccountPicker) {
        AlertDialog(
            onDismissRequest = { showAccountPicker = false },
            title = { Text("Import destination account") },
            text = {
                Column {
                    state.accounts.filter { !it.isArchived }.forEach { a ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectAccount(a.id); showAccountPicker = false }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(a.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAccountPicker = false }) { Text("Close") } }
        )
    }

    conflictRowIndex?.let { rIdx ->
        val row = importState.previewRows.firstOrNull { it.rowIndex == rIdx }
        if (row != null) {
            AlertDialog(
                onDismissRequest = { conflictRowIndex = null },
                title = { Text("Resolve import conflict") },
                text = {
                    Text("${row.merchant} (${row.amountSen?.let { MoneyFormatter.format(it, currency) } ?: ""}) matches an existing entry.")
                },
                confirmButton = {
                    TextButton(onClick = { onToggleIncludeDuplicate(rIdx, true); conflictRowIndex = null }) {
                        Text("Import both")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onToggleIncludeDuplicate(rIdx, false); conflictRowIndex = null }) {
                        Text("Keep existing")
                    }
                }
            )
        }
    }

    pendingBackupUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingBackupUri = null },
            title = { Text("Encrypt backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a passphrase (at least 6 characters) to encrypt your local ledger with AES-256-GCM.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it; passwordError = null },
                        label = { Text("Backup passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (passwordError != null) Text(passwordError!!, color = SakuTheme.colors.negative, style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (backupPassword.length < 6) {
                        passwordError = "Use at least 6 characters."
                    } else {
                        onExportEncryptedBackup(uri, backupPassword)
                        pendingBackupUri = null
                    }
                }) { Text("Save backup") }
            },
            dismissButton = { TextButton(onClick = { pendingBackupUri = null }) { Text("Cancel") } }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Decrypt & restore backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the passphrase used when creating this encrypted backup. Current local records will be replaced.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it; passwordError = null },
                        label = { Text("Backup passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRestoreEncryptedBackup(uri, backupPassword)
                    pendingRestoreUri = null
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MappingRow(colName: String, target: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(colName, style = MonoSmallStyle, color = SakuTheme.colors.textSecondary)
        Text(target, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

private fun queryFileName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    } catch (_: Exception) {
        null
    }
}
