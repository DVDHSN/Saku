package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.QrCode2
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccountType
import com.example.domain.CurrencyRegistry
import com.example.domain.MoneyFormatter
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.components.SakuIcons
import com.example.ui.components.SakuOfflineBadge
import com.example.ui.components.SakuPrimaryButton
import com.example.ui.components.SakuSurfaceCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SakuTheme

/**
 * 01. Welcome (Onboarding)
 */
@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onRestoreBackup: () -> Unit,
    onLoadDemoWorkspace: () -> Unit
) {
    val c = SakuTheme.colors
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val compactHeight = maxHeight < 680.dp
        val horizontalPad = if (maxWidth < 380.dp) 20.dp else 24.dp
        val headlineSize = if (maxWidth < 360.dp || compactHeight) 30.sp else 35.sp
        val heroMaxHeight = if (compactHeight) 190.dp else 270.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = horizontalPad, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(c.accentTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = "Saku logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Saku",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                SakuOfflineBadge()
            }

            // Scrollable Hero Artwork + Typography + Value Pillars
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = if (compactHeight) 10.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(if (compactHeight) 18.dp else 24.dp, Alignment.CenterVertically)
            ) {
                // Warm Botanical Hero Art Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = heroMaxHeight)
                        .aspectRatio(4f / 3f),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, c.hairline.copy(alpha = 0.9f)),
                    shadowElevation = 6.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_hero_1798025919707),
                        contentDescription = "Balanced stones and botanical leaf representing calm personal finance",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Editorial Two-Tone Headline
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
                                append("Your money,\n")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                append("calm and private.")
                            }
                        },
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = headlineSize,
                            lineHeight = headlineSize * 1.12f,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Track daily spending, budgets, and goals entirely offline — no sign-up or bank logins.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.textSecondary
                    )
                }

                // Compact 3-Pillar Warm Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WelcomePillarBadge(
                        icon = Icons.Outlined.PhonelinkLock,
                        title = "On-device",
                        subtitle = "100% private",
                        tint = c.positive,
                        containerColor = c.accentTint,
                        modifier = Modifier.weight(1f)
                    )
                    WelcomePillarBadge(
                        icon = Icons.Outlined.PersonOff,
                        title = "No sign-up",
                        subtitle = "Zero cloud",
                        tint = c.info,
                        containerColor = c.infoTint,
                        modifier = Modifier.weight(1f)
                    )
                    WelcomePillarBadge(
                        icon = Icons.Outlined.Insights,
                        title = "Clear pace",
                        subtitle = "Live insights",
                        tint = c.warning,
                        containerColor = c.warningTint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Confident Bottom Action Stack
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SakuPrimaryButton(
                    onClick = onGetStarted,
                    modifier = Modifier.testTag("onboarding_get_started")
                ) {
                    Text(
                        text = "Get started",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onRestoreBackup,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(0.8.dp, c.hairline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_restore_backup")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Restore backup",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = onLoadDemoWorkspace,
                        shape = RoundedCornerShape(14.dp),
                        color = c.accentTint,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_demo_workspace")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Try sample data",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePillarBadge(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        SakuCategoryBadge(
            icon = icon,
            contentDescription = title,
            tint = tint,
            containerColor = containerColor,
            size = 38.dp
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SakuTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 02. Financial Preferences (Step 01 / 03)
 */
@Composable
fun FinancialPreferencesScreen(
    selectedCurrency: String,
    monthStartDay: Int,
    themeMode: AppThemeMode,
    onCurrencyChange: (String) -> Unit,
    onMonthStartDayChange: (Int) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showCyclePicker by remember { mutableStateOf(false) }

    val curInfo = CurrencyRegistry.infoFor(selectedCurrency)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                OnboardingStepHeader(step = 1, total = 3, onBack = onBack)

                Column(
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditorialSectionLabel(text = "Setup")
                    Text(
                        text = "Financial preferences",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Set your default currency, cycle start, and appearance.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SakuTheme.colors.textSecondary
                    )
                }

                SakuSurfaceCard(cornerRadius = 22.dp, elevation = 1.dp, contentPadding = 16.dp) {
                    PreferenceSelectRow(
                        label = "Primary currency",
                        value = "${curInfo.code} — ${curInfo.name} (${curInfo.symbol})",
                        trailingIcon = Icons.Outlined.ExpandMore,
                        onClick = { showCurrencyPicker = true },
                        testTag = "pref_currency_row"
                    )
                    HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.55f))
                    PreferenceSelectRow(
                        label = "Language",
                        value = "English (Malaysia)",
                        trailingIcon = Icons.Outlined.ExpandMore,
                        onClick = {},
                        testTag = "pref_language_row"
                    )
                    HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.55f))
                    PreferenceSelectRow(
                        label = "Financial month starts on",
                        value = "${ordinal(monthStartDay)} of every month",
                        trailingIcon = Icons.Outlined.CalendarToday,
                        onClick = { showCyclePicker = true },
                        testTag = "pref_cycle_row"
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))
                EditorialSectionLabel(text = "Appearance")
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeOptionCard(
                        label = "Dark",
                        icon = Icons.Outlined.DarkMode,
                        selected = themeMode == AppThemeMode.DARK,
                        onClick = { onThemeModeChange(AppThemeMode.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_dark")
                    )
                    ThemeOptionCard(
                        label = "Light",
                        icon = Icons.Outlined.LightMode,
                        selected = themeMode == AppThemeMode.LIGHT,
                        onClick = { onThemeModeChange(AppThemeMode.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_light")
                    )
                    ThemeOptionCard(
                        label = "System",
                        icon = Icons.Outlined.Contrast,
                        selected = themeMode == AppThemeMode.SYSTEM,
                        onClick = { onThemeModeChange(AppThemeMode.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_system")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            SakuPrimaryButton(
                onClick = onContinue,
                modifier = Modifier.testTag("prefs_continue_btn")
            ) {
                Text("Continue", style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showCurrencyPicker) {
        AlertDialog(
            onDismissRequest = { showCurrencyPicker = false },
            title = { Text("Primary currency") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CurrencyRegistry.supported.forEach { info ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onCurrencyChange(info.code)
                                    showCurrencyPicker = false
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${info.code} — ${info.name}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                info.symbol,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (info.code == selectedCurrency) MaterialTheme.colorScheme.primary else SakuTheme.colors.textSecondary
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCurrencyPicker = false }) { Text("Close") } }
        )
    }

    if (showCyclePicker) {
        AlertDialog(
            onDismissRequest = { showCyclePicker = false },
            title = { Text("Financial month start day") },
            text = {
                Column {
                    listOf(1, 5, 15, 25, 28).forEach { day ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onMonthStartDayChange(day)
                                    showCyclePicker = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${ordinal(day)} of every month", style = MaterialTheme.typography.bodyMedium)
                            if (day == monthStartDay) {
                                Text("Selected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCyclePicker = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun PreferenceSelectRow(
    label: String,
    value: String,
    trailingIcon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EditorialSectionLabel(text = label)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = label,
            tint = SakuTheme.colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ThemeOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(88.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) SakuTheme.colors.accentTint else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.8.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else SakuTheme.colors.hairline
        ),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else SakuTheme.colors.textSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else SakuTheme.colors.textSecondary
            )
        }
    }
}

/**
 * 03. Create Account & Setup (Step 03 / 03)
 */
@Composable
fun CreateAccountScreen(
    currencyCode: String,
    isStandaloneCreate: Boolean = false,
    onBack: () -> Unit,
    onCreate: (
        name: String,
        type: String,
        startingBalanceSen: Long,
        colorKey: String,
        monthlyIncomeSen: Long?,
        firstBudgetSen: Long?,
        savingsGoalTargetSen: Long?,
        includeBaselines: Boolean
    ) -> Unit
) {
    val symbol = CurrencyRegistry.symbolFor(currencyCode)
    var name by remember { mutableStateOf(if (isStandaloneCreate) "" else "Maybank Savings") }
    var accountType by remember { mutableStateOf(AccountType.BANK) }
    var startingText by remember { mutableStateOf(if (isStandaloneCreate) "0.00" else "12,450.00") }
    var colorKey by remember { mutableStateOf("emerald") }
    var incomeBaseline by remember { mutableStateOf("4,000.00") }
    var firstBudget by remember { mutableStateOf("500.00") }
    var goalTarget by remember { mutableStateOf("3,000.00") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                if (isStandaloneCreate) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                        Text("New account", style = MaterialTheme.typography.titleLarge)
                    }
                } else {
                    OnboardingStepHeader(step = 3, total = 3, onBack = onBack)
                }

                Column(
                    modifier = Modifier.padding(top = 8.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditorialSectionLabel(text = if (isStandaloneCreate) "Local account" else "First account & baselines")
                    Text(
                        text = if (isStandaloneCreate) "Add an account" else "Add your first account",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isStandaloneCreate) "Balances stay strictly on your device."
                        else "Create a local account and optionally set your monthly baselines.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SakuTheme.colors.textSecondary
                    )
                }

                // Account Identity + Balance Card
                SakuSurfaceCard(cornerRadius = 22.dp, elevation = 2.dp, contentPadding = 16.dp) {
                    EditorialSectionLabel(text = "Account name")
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it; errorMsg = null },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("create_account_name_input"),
                        decorationBox = { inner ->
                            if (name.isEmpty()) Text("e.g. Maybank Savings", style = MaterialTheme.typography.titleLarge, color = SakuTheme.colors.textSecondary.copy(alpha = 0.5f))
                            inner()
                        }
                    )
                    HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(6.dp))
                    EditorialSectionLabel(text = "Starting balance ($currencyCode)")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(symbol, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.primary)
                        BasicTextField(
                            value = startingText,
                            onValueChange = { startingText = it; errorMsg = null },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.headlineLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_account_balance_input")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                EditorialSectionLabel(text = "Account type")
                Spacer(modifier = Modifier.height(10.dp))
                val types = listOf(
                    Triple(AccountType.BANK, "Bank", Icons.Outlined.AccountBalance),
                    Triple(AccountType.EWALLET, "eWallet", Icons.Outlined.QrCode2),
                    Triple(AccountType.CASH, "Cash", Icons.Outlined.Payments),
                    Triple(AccountType.CREDIT_CARD, "Credit card", Icons.Outlined.CreditCard)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (code, label, icon) ->
                                val selected = accountType == code
                                Surface(
                                    onClick = { accountType = code },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) SakuTheme.colors.accentTint else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 0.8.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else SakuTheme.colors.hairline
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else SakuTheme.colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else SakuTheme.colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialSectionLabel(text = "Colour mark")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SakuIcons.colorKeys.forEach { key ->
                            val swatch = SakuIcons.accentForKey(key)
                            val selected = colorKey == key
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .clickable { colorKey = key }
                            )
                        }
                    }
                }

                if (!isStandaloneCreate) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        EditorialSectionLabel(text = "Optional baselines")
                        Text("Editable anytime", style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SakuSurfaceCard(cornerRadius = 22.dp, elevation = 1.dp, contentPadding = 16.dp) {
                        BaselineAmountRow("Monthly income", "Cash-flow baseline", symbol, incomeBaseline) { incomeBaseline = it }
                        HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.55f))
                        BaselineAmountRow("First budget", "Food & Dining", symbol, firstBudget) { firstBudget = it }
                        HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.55f))
                        BaselineAmountRow("Savings goal", "Emergency fund", symbol, goalTarget) { goalTarget = it }
                    }
                }

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(errorMsg!!, style = MaterialTheme.typography.labelMedium, color = SakuTheme.colors.negative)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SakuPrimaryButton(
                    onClick = {
                        val trimmed = name.trim()
                        val balSen = MoneyFormatter.parseToSen(startingText)
                        if (trimmed.isEmpty()) {
                            errorMsg = "Please enter an account name."
                            return@SakuPrimaryButton
                        }
                        if (balSen == null) {
                            errorMsg = "Please enter a valid starting balance."
                            return@SakuPrimaryButton
                        }
                        onCreate(
                            trimmed,
                            accountType,
                            balSen,
                            colorKey,
                            MoneyFormatter.parseToSen(incomeBaseline),
                            MoneyFormatter.parseToSen(firstBudget),
                            MoneyFormatter.parseToSen(goalTarget),
                            !isStandaloneCreate
                        )
                    },
                    modifier = Modifier.testTag("create_account_submit_btn")
                ) {
                    Text(
                        if (isStandaloneCreate) "Save account" else "Create account & enter",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                if (!isStandaloneCreate) {
                    TextButton(
                        onClick = {
                            val trimmed = name.trim().ifEmpty { "Main Account" }
                            val balSen = MoneyFormatter.parseToSen(startingText) ?: 0L
                            onCreate(trimmed, accountType, balSen, colorKey, null, null, null, false)
                        }
                    ) {
                        Text(
                            "Skip baselines for now",
                            style = MaterialTheme.typography.labelMedium,
                            color = SakuTheme.colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BaselineAmountRow(
    title: String,
    subtitle: String,
    symbol: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(symbol, style = MaterialTheme.typography.labelSmall, color = SakuTheme.colors.textSecondary)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.width(100.dp)
            )
        }
    }
}

@Composable
private fun OnboardingStepHeader(step: Int, total: Int, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.8.dp, SakuTheme.colors.hairline),
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (i in 1..total) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (i <= step) MaterialTheme.colorScheme.primary else SakuTheme.colors.surfaceElevated
                        )
                )
            }
        }
        Text(
            text = "0$step / 0$total",
            style = MaterialTheme.typography.labelSmall,
            color = SakuTheme.colors.textSecondary
        )
    }
}

private fun ordinal(n: Int): String = when {
    n in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}
