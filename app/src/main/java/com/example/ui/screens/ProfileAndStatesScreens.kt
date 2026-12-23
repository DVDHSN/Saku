package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.notifications.SmartNotificationScheduler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryKind
import com.example.data.local.TagEntity
import com.example.domain.CurrencyRegistry
import com.example.domain.DateHelpers
import com.example.ui.SakuUiState
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuHairlineButton
import com.example.ui.components.SakuIcons
import com.example.ui.components.SakuPrimaryButton
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme

/**
 * Screen 15 — Profile & Settings
 */
@Composable
fun ProfileSettingsScreen(
    state: SakuUiState,
    onBack: () -> Unit = {},
    onOpenImportCentre: () -> Unit,
    onOpenSupportingStates: () -> Unit,
    onSetDisplayName: (String) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetBudgetAlertPercent: (Int) -> Unit,
    onSetMonthStartDay: (Int) -> Unit,
    onSetBackupReminderDays: (Int) -> Unit = {},
    onUpdateNotificationPrefs: (
        enabled: Boolean?,
        subscriptions: Boolean?,
        bills: Boolean?,
        budgets: Boolean?,
        goals: Boolean?,
        unusualSpend: Boolean?,
        hideAmounts: Boolean?
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onCheckAlertsNow: () -> Unit = {},
    onEnablePinLock: (String) -> Unit,
    onDisablePinLock: () -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onAddTag: (String) -> Unit,
    onDeleteTag: (TagEntity) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onLoadDemoWorkspace: () -> Unit,
    onClearAllData: () -> Unit
) {
    val context = LocalContext.current
    val c = SakuTheme.colors
    val prefs = state.prefs

    var showNameDialog by remember { mutableStateOf(false) }
    var showCategoriesDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAlertThresholdDialog by remember { mutableStateOf(false) }
    var showSmartAlertsDialog by remember { mutableStateOf(false) }
    var showMonthStartDialog by remember { mutableStateOf(false) }
    var showBackupReminderDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showSampleConfirm by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateNotificationPrefs(true, null, null, null, null, null, null)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsv(uri)
    }

    val initials = prefs.displayName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "SK" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Vault Identity Card
            item {
                SakuSurfaceCard(cornerRadius = 22.dp, elevation = 2.dp, contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showNameDialog = true }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(c.accentTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FiraCode,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = prefs.displayName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Local vault · No cloud sync",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (state.keystoreAvailable) c.accentTint else c.warningTint
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (state.keystoreAvailable) c.positive else c.warning)
                                    )
                                    Text(
                                        text = if (state.keystoreAvailable) "Keystore encrypted" else "Local storage active",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (state.keystoreAvailable) c.positive else c.warning
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = c.surfaceElevated
                        ) {
                            Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit display name",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Organisation section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorialSectionLabel("Organisation", modifier = Modifier.padding(start = 4.dp))
                    SakuSurfaceCard(cornerRadius = 22.dp, elevation = 1.dp, contentPadding = 12.dp) {
                        SettingsRow(
                            icon = Icons.Outlined.Category,
                            title = "Categories",
                            value = "${state.categories.size}",
                            iconTint = c.warning,
                            iconContainer = c.warningTint,
                            onClick = { showCategoriesDialog = true },
                            testTag = "settings_categories"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Label,
                            title = "Tags",
                            value = "${state.tags.size}",
                            iconTint = c.info,
                            iconContainer = c.infoTint,
                            onClick = { showTagsDialog = true },
                            testTag = "settings_tags"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        val lastBackupText = if (prefs.lastBackupTimestamp > 0L) {
                            DateHelpers.formatFullDate(prefs.lastBackupTimestamp)
                        } else "Never"
                        SettingsRow(
                            icon = Icons.Outlined.Backup,
                            title = "Backup & import centre",
                            value = lastBackupText,
                            iconTint = c.positive,
                            iconContainer = c.accentTint,
                            onClick = onOpenImportCentre,
                            testTag = "settings_backup"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Schedule,
                            title = "Backup reminder",
                            value = if (prefs.backupReminderDays <= 0) "Off" else "Every ${prefs.backupReminderDays}d",
                            iconTint = c.info,
                            iconContainer = c.infoTint,
                            onClick = { showBackupReminderDialog = true },
                            testTag = "settings_backup_reminder"
                        )
                    }
                }
            }

            // Security & preferences section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorialSectionLabel("Security & preferences", modifier = Modifier.padding(start = 4.dp))
                    SakuSurfaceCard(cornerRadius = 22.dp, elevation = 1.dp, contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    if (prefs.vaultLockEnabled) onDisablePinLock() else showPinSetupDialog = true
                                }
                                .testTag("settings_pin_lock")
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SakuCategoryBadge(
                                icon = Icons.Outlined.Lock,
                                contentDescription = "Vault PIN lock",
                                tint = c.positive,
                                containerColor = c.accentTint,
                                size = 34.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Vault PIN lock",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (prefs.vaultLockEnabled) "4-digit PIN required on open" else "Off · Tap to secure",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                            Switch(
                                checked = prefs.vaultLockEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) showPinSetupDialog = true else onDisablePinLock()
                                }
                            )
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Payments,
                            title = "Primary currency",
                            value = "${prefs.currencyCode} (${CurrencyRegistry.symbolFor(prefs.currencyCode)})",
                            iconTint = c.positive,
                            iconContainer = c.accentTint,
                            onClick = { showCurrencyDialog = true },
                            testTag = "settings_currency"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.DarkMode,
                            title = "Appearance",
                            value = prefs.themeMode.label,
                            iconTint = c.info,
                            iconContainer = c.infoTint,
                            onClick = { showThemeDialog = true },
                            testTag = "settings_theme"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Smart local alerts",
                            value = if (prefs.notificationsEnabled) "On" else "Off",
                            iconTint = c.warning,
                            iconContainer = c.warningTint,
                            onClick = { showSmartAlertsDialog = true },
                            testTag = "settings_smart_alerts"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Budget alert threshold",
                            value = "${prefs.budgetAlertPercent}%",
                            iconTint = c.warning,
                            iconContainer = c.warningTint,
                            onClick = { showAlertThresholdDialog = true }
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Event,
                            title = "Month start day",
                            value = "Day ${prefs.monthStartDay}",
                            iconTint = c.info,
                            iconContainer = c.infoTint,
                            onClick = { showMonthStartDialog = true }
                        )
                    }
                }
            }

            // Data tools section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorialSectionLabel("Local data tools", modifier = Modifier.padding(start = 4.dp))
                    SakuSurfaceCard(cornerRadius = 22.dp, elevation = 1.dp, contentPadding = 12.dp) {
                        SettingsRow(
                            icon = Icons.Outlined.Download,
                            title = "Export ledger as CSV",
                            value = "${state.transactions.size} rows",
                            iconTint = c.positive,
                            iconContainer = c.accentTint,
                            onClick = { exportCsvLauncher.launch("saku_ledger_${DateHelpers.currentMonthKey()}.csv") },
                            testTag = "settings_export_csv"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Science,
                            title = if (prefs.isSampleWorkspace) "Reload sample workspace" else "Try sample workspace",
                            value = if (prefs.isSampleWorkspace) "Active" else "MYR demo",
                            iconTint = c.info,
                            iconContainer = c.infoTint,
                            onClick = { showSampleConfirm = true },
                            testTag = "settings_sample_workspace"
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.ViewAgenda,
                            title = "System states & dialogs",
                            value = "Reference",
                            iconTint = c.textSecondary,
                            iconContainer = c.surfaceElevated,
                            onClick = onOpenSupportingStates
                        )
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.55f), modifier = Modifier.padding(start = 48.dp))
                        SettingsRow(
                            icon = Icons.Outlined.DeleteSweep,
                            title = "Clear all local data",
                            value = "",
                            titleColor = c.negative,
                            iconTint = c.negative,
                            iconContainer = c.negativeTint,
                            onClick = { showClearConfirm = true },
                            testTag = "settings_clear_data"
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Saku v1.0 · Strictly offline · Zero telemetry, ads, or cloud requests.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        }
    }

    if (showNameDialog) {
        var nameInput by remember { mutableStateOf(prefs.displayName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Display name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetDisplayName(nameInput)
                    showNameDialog = false
                }) { Text("Save", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Primary currency") },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(CurrencyRegistry.supported) { info ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onSetCurrency(info.code)
                                    showCurrencyDialog = false
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${info.name} (${info.code})")
                            Text(
                                text = info.symbol,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FiraCode),
                                color = if (prefs.currencyCode == info.code) MaterialTheme.colorScheme.primary else c.textSecondary
                            )
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.5f))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCurrencyDialog = false }) { Text("Close") } }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Appearance") },
            text = {
                Column {
                    AppThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onSetThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.bodyLarge)
                            if (prefs.themeMode == mode) {
                                Text("Active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.5f))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    if (showAlertThresholdDialog) {
        AlertDialog(
            onDismissRequest = { showAlertThresholdDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Budget alert threshold") },
            text = {
                Column {
                    listOf(70, 75, 80, 85, 90, 95).forEach { pct ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onSetBudgetAlertPercent(pct)
                                    showAlertThresholdDialog = false
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Warn at $pct% used")
                            if (prefs.budgetAlertPercent == pct) {
                                Text("Active", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAlertThresholdDialog = false }) { Text("Close") } }
        )
    }

    if (showSmartAlertsDialog) {
        AlertDialog(
            onDismissRequest = { showSmartAlertsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Smart local alerts") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Runs privately on this device. No cloud push or external servers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    AlertSwitchRow("Enable reminders", prefs.notificationsEnabled) { checked ->
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !SmartNotificationScheduler.hasPermission(context)) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onUpdateNotificationPrefs(checked, null, null, null, null, null, null)
                        }
                    }
                    HorizontalDivider(color = c.hairline)
                    AlertSwitchRow("Hide amounts in previews", prefs.notifyHideAmounts) {
                        onUpdateNotificationPrefs(null, null, null, null, null, null, it)
                    }
                    AlertSwitchRow("Subscriptions due", prefs.notifySubscriptions) {
                        onUpdateNotificationPrefs(null, it, null, null, null, null, null)
                    }
                    AlertSwitchRow("Bills & overdue", prefs.notifyBills) {
                        onUpdateNotificationPrefs(null, null, it, null, null, null, null)
                    }
                    AlertSwitchRow("Budget limits", prefs.notifyBudgets) {
                        onUpdateNotificationPrefs(null, null, null, it, null, null, null)
                    }
                    AlertSwitchRow("Goal milestones", prefs.notifyGoals) {
                        onUpdateNotificationPrefs(null, null, null, null, it, null, null)
                    }
                    AlertSwitchRow("Unusual spending pace", prefs.notifyUnusualSpend) {
                        onUpdateNotificationPrefs(null, null, null, null, null, it, null)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prefs.notificationsEnabled) {
                        TextButton(onClick = { onCheckAlertsNow() }) {
                            Text("Check now", color = c.positive)
                        }
                    }
                    TextButton(onClick = { showSmartAlertsDialog = false }) {
                        Text("Done", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )
    }

    if (showMonthStartDialog) {
        AlertDialog(
            onDismissRequest = { showMonthStartDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Month start day") },
            text = {
                Column {
                    listOf(1, 5, 10, 15, 20, 25, 28).forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onSetMonthStartDay(d)
                                    showMonthStartDialog = false
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Day $d of each month")
                            if (prefs.monthStartDay == d) {
                                Text("Active", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMonthStartDialog = false }) { Text("Close") } }
        )
    }

    if (showBackupReminderDialog) {
        val options = listOf(0 to "Off", 7 to "Every 7 days", 14 to "Every 14 days", 30 to "Every 30 days")
        AlertDialog(
            onDismissRequest = { showBackupReminderDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Backup reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Get a calm nudge on Home and via local alert when your encrypted backup is overdue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    options.forEach { (days, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onSetBackupReminderDays(days)
                                    showBackupReminderDialog = false
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = MaterialTheme.colorScheme.onSurface)
                            if (prefs.backupReminderDays == days) {
                                Text("Active", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBackupReminderDialog = false }) { Text("Close") } }
        )
    }

    if (showPinSetupDialog) {
        var pin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Set 4-digit vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your PIN is hashed locally with SHA-256 and never leaves this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4) pin = it.filter { ch -> ch.isDigit() } },
                        label = { Text("4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pin_setup_input")
                    )
                    err?.let { Text(it, color = c.negative, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pin.length != 4) {
                        err = "Enter exactly 4 digits."
                        return@TextButton
                    }
                    onEnablePinLock(pin)
                    showPinSetupDialog = false
                }) { Text("Enable lock", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = { TextButton(onClick = { showPinSetupDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCategoriesDialog) {
        var newCatName by remember { mutableStateOf("") }
        var isIncome by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCategoriesDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Manage categories") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newCatName,
                            onValueChange = { newCatName = it },
                            placeholder = { Text("New category") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (newCatName.isNotBlank()) {
                                onSaveCategory(
                                    CategoryEntity(
                                        name = newCatName.trim(),
                                        kind = if (isIncome) CategoryKind.INCOME else CategoryKind.EXPENSE,
                                        iconKey = if (isIncome) "payments" else "category",
                                        colorKey = if (isIncome) "emerald" else "slate"
                                    )
                                )
                                newCatName = ""
                            }
                        }) { Text("Add", color = MaterialTheme.colorScheme.primary) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { isIncome = false }) {
                            Text("Expense", color = if (!isIncome) MaterialTheme.colorScheme.primary else c.textSecondary)
                        }
                        TextButton(onClick = { isIncome = true }) {
                            Text("Income", color = if (isIncome) MaterialTheme.colorScheme.primary else c.textSecondary)
                        }
                    }
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(state.categories, key = { it.id }) { cat ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = SakuIcons.forCategory(cat.iconKey),
                                        contentDescription = cat.name,
                                        tint = SakuIcons.accentForKey(cat.colorKey),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("${cat.name} (${cat.kind.lowercase()})", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onDeleteCategory(cat) }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete category", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCategoriesDialog = false }) { Text("Done") } }
        )
    }

    if (showTagsDialog) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTagsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Manage tags") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newTag,
                            onValueChange = { newTag = it },
                            placeholder = { Text("e.g. Work, Trip") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (newTag.isNotBlank()) {
                                onAddTag(newTag.trim())
                                newTag = ""
                            }
                        }) { Text("Add", color = MaterialTheme.colorScheme.primary) }
                    }
                    LazyColumn(modifier = Modifier.height(180.dp)) {
                        items(state.tags, key = { it.id }) { tag ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("#${tag.name}", style = MaterialTheme.typography.bodyMedium)
                                IconButton(onClick = { onDeleteTag(tag) }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete tag", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTagsDialog = false }) { Text("Done") } }
        )
    }

    if (showSampleConfirm) {
        AlertDialog(
            onDismissRequest = { showSampleConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Load sample workspace?") },
            text = {
                Text("This populates your local ledger with realistic Malaysian Ringgit demo accounts, transactions, budgets, and goals. Existing records will be replaced.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onLoadDemoWorkspace()
                    showSampleConfirm = false
                }) { Text("Load demo", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = { TextButton(onClick = { showSampleConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Clear all local data?") },
            text = {
                Text("This permanently removes all accounts, transactions, budgets, goals, and import history stored on this device. Export a backup first if needed.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllData()
                    showClearConfirm = false
                }) { Text("Delete everything", color = c.negative) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    value: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = SakuTheme.colors.textSecondary,
    iconContainer: Color = SakuTheme.colors.surfaceElevated,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SakuCategoryBadge(
            icon = icon,
            contentDescription = title,
            tint = iconTint,
            containerColor = iconContainer,
            size = 34.dp
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = titleColor,
            modifier = Modifier.weight(1f)
        )
        if (value.isNotEmpty()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FiraCode),
                color = SakuTheme.colors.textSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = SakuTheme.colors.textSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Screen 16 — Supporting States & Dialogs Reference
 */
@Composable
fun SupportingStatesScreen(
    onBack: () -> Unit,
    onOpenImportCentre: () -> Unit,
    onOpenAddTransaction: () -> Unit
) {
    BackHandler { onBack() }
    val c = SakuTheme.colors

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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("states_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "System states & dialogs",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            HorizontalDivider(color = c.hairline)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Empty State
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialSectionLabel("Empty ledger state")
                        Icon(
                            imageVector = Icons.Outlined.Inbox,
                            contentDescription = "Empty state",
                            tint = c.textSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No transactions recorded yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Add your first income or expense, or import a bank statement CSV.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        SakuHairlineButton(onClick = onOpenAddTransaction) {
                            Text("Record entry")
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline) }

                // Error Callout
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorialSectionLabel("Inline validation error")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(1.5.dp)
                                    .fillMaxHeight()
                                    .background(c.negative)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = "CSV Error",
                                        tint = c.negative,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "CSV parsing error",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.negative
                                    )
                                }
                                Text(
                                    text = "Row 14 has an unrecognised date format. Use DD/MM/YYYY or YYYY-MM-DD and re-import via the Import Centre.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline) }

                // Loading Skeleton (open, no card border)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionLabel("Loading skeleton")
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.surfaceSecondary)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.8f)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.surfaceSecondary)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.surfaceSecondary)
                            )
                        }
                    }
                }

                item { HorizontalDivider(color = c.hairline) }

                // Conflict Resolution Preview (open, no card border)
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Restore, "Conflict dialog", tint = c.warning, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Resolve import conflict",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "Duplicate records matched by account, exact amount, and calendar day are flagged before committing to Room.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        SakuPrimaryButton(onClick = onOpenImportCentre) {
                            Text("Open Import Centre", style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
