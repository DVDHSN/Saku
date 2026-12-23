# Saku

**A calm, offline-first personal finance ledger for Android.**

Built with Kotlin, Jetpack Compose, Material Design 3, and Room — designed around *Warm Minimalism* to make daily expense logging fast, financial insights effortless to scan, and your data strictly private on your device.

<p>
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%20(API%2024--37)-438B59?style=flat-square" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.21-638FA9?style=flat-square" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Compose%20BOM-2026.06.01-37875A?style=flat-square" />
  <img alt="Room" src="https://img.shields.io/badge/Room-2.7.0%20(v2)-B98735?style=flat-square" />
  <img alt="Offline First" src="https://img.shields.io/badge/Network-Zero%20INTERNET%20Permission-252B25?style=flat-square" />
</p>

---

## Table of Contents

- [Overview & Philosophy](#overview--philosophy)
- [Key Features](#key-features)
- [Design System: Warm Minimalism](#design-system-warm-minimalism)
- [Architecture & Navigation](#architecture--navigation)
- [Project Structure](#project-structure)
- [Database Schema (Room v2)](#database-schema-room-v2)
- [Security, Encryption & Privacy](#security-encryption--privacy)
- [Permissions & Android Components](#permissions--android-components)
- [Tech Stack & Dependencies](#tech-stack--dependencies)
- [Getting Started & Commands](#getting-started--commands)
- [Testing & Verification](#testing--verification)
- [Scope & Non-Goals](#scope--non-goals)

---

## Overview & Philosophy

Saku is built around three non-negotiable engineering and product principles:

1. **Show less. Communicate more.** Every screen centres on a single clear purpose and focal point, avoiding cluttered card walls, redundant metrics, and visual noise.
2. **Strictly offline & zero-trust by design.** Saku does not even declare the `android.permission.INTERNET` permission. No accounts, no cloud sync, no ads, no analytics, and no third-party servers.
3. **Exact integer arithmetic.** Every monetary value is stored and computed as a `Long` in **sen** (minor currency units), eliminating floating-point rounding drift across balances, transfers, budgets, goals, and forecasts.

MYR (`RM`) is the default currency, with customizable currency code, monthly cycle start day (`1–28`), compact display density, and optional dashboard modules.

---

## Key Features

### Core Ledger & Fast Daily Logging
- **Home Dashboard (`DashboardScreen`)** — Displays total balance, monthly income vs. expenditure comparison, a spending pace chart with projected month-end estimate, compact recent transactions, and optional toggleable modules (`Upcoming Bills`, `Subscriptions`, `Net Worth`, `Forecast`, `Milestones`) tucked under the header **Customise** control. Top-right actions provide instant access to **Customise** and **Settings**.
- **Speed-First Add / Edit Transaction (`AddTransactionScreen`)** — Built for one-handed speed:
  - Semantic animated segmented selector: **Expense** (terracotta), **Income** (sage), **Transfer** (slate mist).
  - Hero amount display with live **`Available`** / **`Exceeds available`** validation pill and inline arithmetic expression evaluation (e.g., `12.50+8.00`).
  - **Quick repeat** template pills for frequent transactions.
  - 4-column category grid with tinted icons, automatically remembering the **last used account & category**.
  - Dedicated `From → Swap → To` transfer card with one-tap account swap.
  - Grouped details panel with account balance, merchant input, recent merchant chips, and compact date/note controls.
  - Elevated rounded-top numeric keypad tray with custom expression keys and receipt scan shortcut.
- **Activity Ledger (`ActivityScreens`)** — Clean date-grouped transaction list with aligned tabular amounts, search, expandable filter panels, month summary strip, and full transaction detail views (including attached receipt summaries and edit/delete flows).
- **Transfers Never Double-Count** — Internal transfers move funds between accounts accurately while remaining strictly excluded from monthly income and expense totals.

### Planning, Accounts & Wealth
- **Accounts (`AccountsScreen`)** — Multi-account management (bank, cash, e-wallet, savings, cards, etc.) with archive support, custom icons/colours, optional last-4 digits, and live balance calculation derived from starting balance + ledger history.
- **Net Worth (`NetWorthScreen`)** — Separates calculated ledger accounts from manually tracked **Assets** and **Liabilities**, recording historical snapshots in `balance_history`.
- **Budgets & Savings Goals (`PlanningScreens`)** — Monthly category or overall budgets with configurable alert thresholds (`50%–100%`), plus priority savings goals with contribution logs and target-date tracking.
- **Subscriptions & Recurring Bills (`RecurringScreens`)** — Tracks active/paused recurring services and bills with custom frequencies and reminder lead times. Includes **double-count prevention** by linking paid bills to ledger transactions and excluding already-paid bills from remaining monthly obligations.

### Insights & Deterministic Forecasting
- **Insights (`InsightsScreens`)** — Category breakdowns, spending pace comparisons against the previous month, and multi-month trend visualizations.
- **Forecast (`ForecastScreen`)** — Deterministic cashflow projection powered by `AdvancedFinanceCalculators`. Automatically refuses to speculate when historical data is insufficient rather than showing fabricated predictions.

### On-Device Capture, Import & Export
- **On-Device Receipt OCR (`ReceiptScanDialog` & `ReceiptOcrEngine`)** — Powered locally by **ML Kit Text Recognition** (`16.0.1`). Scans receipt photos to extract merchant name, date, total, and line-item summaries — saved right onto the transaction without leaving the device.
- **Statement Import & Export (`ImportCentreScreen`, `CsvEngine`, `PdfStatementEngine`)** — Parses multi-bank CSV and PDF statements with preview, duplicate detection, error flagging, merchant-to-category rules (`MerchantRuleEntity`), and import history logging.
- **Encrypted Vault Backup & Restore (`BackupCrypto`)** — Exports and restores the entire v2 ledger snapshot inside a password-protected **PBKDF2-HMAC-SHA256 + AES-256-GCM** JSON envelope (`SAKU_BACKUP_V1`).
- **Smart Auto-Backup Reminders** — Periodically reminds you to export a fresh encrypted backup after a configurable interval (default `30` days, range `0–90` days) with a 7-day cooldown so reminders stay helpful, never spammy.

### System Polish & Convenience
- **Home Screen Quick-Add Widget (`SakuQuickAddWidget`)** — Displays your current total balance (or `"Locked"` when Vault Lock is enabled) with one-tap deep links directly into **Expense**, **Income**, or **Transfer** entry.
- **Offline Smart Alerts (`SmartNotificationScheduler`)** — Uses `WorkManager` on a 12-hour periodic schedule to check upcoming subscriptions, upcoming/overdue bills, budget thresholds, savings milestones, unusual spending pace (`≥ 25%` higher than last month), and overdue encrypted backups. Respects a **hide amounts** privacy toggle and marks notifications `VISIBILITY_PRIVATE`.
- **Vault Lock (`VaultLockScreen`)** — Optional PIN-protected app lock screen with tactile keypad, shake/error feedback, and Android Keystore integrity initialization.
- **Onboarding & Sample Workspace (`OnboardingScreens`)** — Custom botanical hero artwork (`img_welcome_hero`), guided currency/cycle preferences, first-account creation, backup restore entry point, and an optional **Try sample data** workspace so you can explore every screen immediately.

---

## Design System: Warm Minimalism

Saku balances minimalist restraint with warmth, depth, and clear semantic colour cues. All theme tokens are centralized in `ui/theme/Color.kt`, `ui/theme/Theme.kt`, and `ui/theme/Type.kt` — never hardcoded inside composables.

### Dark Theme — *Forest Dusk & Sage Leaf* (Default)

| Role | Token | Hex | Usage |
| :--- | :--- | :--- | :--- |
| Background | `DarkBackground` | `#121612` | Primary canvas |
| Surface | `DarkSurface` | `#1C231D` | Cards, bottom bar, dialogs |
| Surface Elevated | `DarkSurfaceElevated` | `#252E26` | Keypad tray, raised controls |
| Surface Secondary | `DarkSurfaceSecondary` | `#212922` | Grouped containers, chips |
| Primary Text | `DarkOnBackground` / `DarkOnSurface` | `#F3F4ED` | Headlines, amounts, primary rows |
| Secondary Text | `DarkTextSecondary` | `#A0AA9F` | Metadata, dates (~7.0:1 on bg) |
| Outline / Subtle | `DarkOutline` / `DarkOutlineVariant` | `#3E493F` / `#2B352C` | Restrained borders & hairlines |
| Primary Accent | `DarkAccent` *(tint)* | `#83BD91` *(`#1E3123`)* | Active state, primary actions |
| Positive | `DarkPositive` | `#65B985` | Income, healthy pacing, surplus |
| Negative | `DarkNegative` *(tint)* | `#E58A82` *(`#32211F`)* | Expense, overdue, exceeds balance |
| Warning | `DarkWarning` *(tint)* | `#E8BE70` *(`#302718`)* | Approaching budget limit |
| Info / Transfer | `DarkInfo` *(tint)* | `#86AFC7` *(`#1C2830`)* | Transfers, projections, neutral info |

### Light Theme — *Washi Paper & Botanical Sage*

| Role | Token | Hex | Usage |
| :--- | :--- | :--- | :--- |
| Background | `LightBackground` | `#F5F5EF` | Warm paper canvas |
| Surface | `LightSurface` | `#FFFFFF` | Cards, sheets, dialogs |
| Surface Elevated / Secondary | `LightSurfaceElevated` / `Secondary` | `#ECEFE7` | Keypad tray, pills, chips |
| Primary Text | `LightOnBackground` / `LightOnSurface` | `#252B25` | Headlines, amounts, primary rows |
| Secondary Text | `LightTextSecondary` | `#5B635A` | Metadata, dates (~6.1:1 on white) |
| Outline / Subtle | `LightOutline` / `LightOutlineVariant` | `#BFC6B9` / `#DFE4D9` | Restrained borders & hairlines |
| Primary Accent | `LightAccent` *(tint)* | `#438B59` *(`#E5EFE6`)* | Active state, primary actions |
| Positive | `LightPositive` | `#37875A` | Income, healthy pacing, surplus |
| Negative | `LightNegative` *(tint)* | `#B85A52` *(`#F7EAE8`)* | Expense, overdue, exceeds balance |
| Warning | `LightWarning` *(tint)* | `#9B6D21` *(`#F6EFE0`)* | Approaching budget limit |
| Info / Transfer | `LightInfo` *(tint)* | `#4C7691` *(`#E8EFF4`)* | Transfers, projections, neutral info |

### Typography & Accessibility
- **UI & Headings**: `Plus Jakarta Sans` (`res/font/plus_jakarta_sans.ttf`) — bundled locally, zero network font fetching.
- **Numeric & Monetary Values**: `Fira Code` (`res/font/fira_code.ttf`) — tabular alignment so amounts stack cleanly in lists, charts, and keypad inputs.
- **Accessibility**: Minimum `48.dp × 48.dp` interactive touch targets, meaningful `contentDescription` labels, AA contrast-tuned light-mode text/warning/negative hues, and edge-to-edge inset handling.

---

## Architecture & Navigation

Saku follows a clean **MVVM + Unidirectional StateFlow** architecture backed by a single local repository:

```
┌─────────────────────────────────────────────────────────────┐
│                    Jetpack Compose UI                       │
│  Screens · SakuComponents · SakuCharts · SakuIcons · Theme  │
└───────────────────────────┬─────────────────────────────────┘
                            │ StateFlow / Events
┌───────────────────────────▼─────────────────────────────────┐
│                       SakuViewModel                         │
│        UI state · Navigation orchestration · Actions        │
└─────────────┬───────────────────────────────┬───────────────┘
              │                               │
┌─────────────▼──────────────┐  ┌─────────────▼───────────────┐
│        Domain Layer        │  │         Data Layer          │
│  MoneyAndDate (Long sen)   │  │  SakuRepository             │
│  FinanceCalculators        │  │  SakuDatabase (Room v2)     │
│  AdvancedFinanceCalculators│  │  UserPreferences (DataStore)│
└────────────────────────────┘  │  BackupCrypto (AES-256-GCM) │
                                │  CsvEngine / PdfStatement   │
                                │  ReceiptOcrEngine (ML Kit)  │
                                └─────────────────────────────┘
```

### Navigation Structure (`SakuRoutes` in `MainActivity.kt`)
- **Primary Bottom Navigation (4 Tabs)** + floating Quick-Add FAB:
  - `home` — Dashboard
  - `activity` — Transactions ledger
  - `insights` — Spending breakdowns & trends
  - `planning` — Budgets & goals hub
- **Top-Right Header Action**:
  - `profile` — **Settings** (bottom nav & FAB hidden for focused configuration)
- **Secondary Destinations**:
  - Onboarding: `welcome`, `onboarding_prefs`, `onboarding_create`
  - Transactions: `add_tx`, `add_tx?type={type}`, `add_tx/{txId}`, `tx_detail/{txId}`
  - Accounts & Wealth: `accounts`, `create_account`, `net_worth`
  - Insights & Forecasting: `spending`, `trends`, `forecast`
  - Planning & Recurring: `goals`, `bills`, `subs`
  - Data & Diagnostics: `import`, `states`

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Edge-to-edge host, NavHost, SakuRoutes, FAB & bottom nav
├── data/
│   ├── csv/
│   │   └── CsvEngine.kt                 # CSV statement parser, duplicate detection & export
│   ├── local/
│   │   ├── SakuDao.kt                   # Room queries and reactive Flow streams
│   │   ├── SakuDatabase.kt              # Room v2 DB, MIGRATION_1_2, 15 seeded categories
│   │   ├── SakuEntities.kt              # All 15 Room entities & status/type constants
│   │   └── UserPreferences.kt           # DataStore prefs (theme, density, alerts, backup cycle)
│   ├── ocr/
│   │   └── ReceiptOcrEngine.kt          # On-device ML Kit OCR receipt parser
│   ├── pdf/
│   │   └── PdfStatementEngine.kt        # Multi-bank PDF statement parser
│   ├── repository/
│   │   └── SakuRepository.kt            # Single source of truth wrapping DAO & engines
│   └── security/
│       └── BackupCrypto.kt              # Android Keystore helper, PIN hash, AES-256-GCM snapshots
├── domain/
│   ├── AdvancedFinanceCalculators.kt    # Subscriptions, bills, net worth & forecasting math
│   ├── FinanceCalculators.kt            # Account balances, budgets, goals, spending pace
│   └── MoneyAndDate.kt                  # Long sen formatting, parsing & expression evaluator
├── notifications/
│   └── SmartNotificationScheduler.kt    # WorkManager 12-hour offline alert & backup reminder worker
├── widget/
│   └── SakuQuickAddWidget.kt            # AppWidgetProvider showing balance & quick-add shortcuts
└── ui/
    ├── SakuViewModel.kt                 # Shared state holder & business actions
    ├── components/
    │   ├── SakuCharts.kt                # Restrained spending pace, trend & breakdown charts
    │   ├── SakuComponents.kt            # SakuSurfaceCard, SakuCategoryBadge, SakuBottomNav, etc.
    │   └── SakuIcons.kt                 # Consistent Material icon & tint mappings
    ├── screens/
    │   ├── AccountsScreen.kt            # Account list, balances & creation
    │   ├── ActivityScreens.kt           # Date-grouped ledger, filters & transaction details
    │   ├── AddTransactionScreen.kt      # Speed-first entry, templates, keypad & transfer swap
    │   ├── DashboardScreen.kt           # Minimal home, spending pace & customise drawer
    │   ├── ForecastScreen.kt            # Deterministic cashflow projection
    │   ├── ImportCentreScreen.kt        # Encrypted backup/restore & CSV/PDF statement import
    │   ├── InsightsScreens.kt           # Spending breakdown & trend analytics
    │   ├── NetWorthScreen.kt            # Calculated accounts + manual assets & liabilities
    │   ├── OnboardingScreens.kt         # Botanical hero welcome, preferences & first account
    │   ├── PlanningScreens.kt           # Monthly budgets & savings goals
    │   ├── ProfileAndStatesScreens.kt   # Settings, vault identity & empty/state diagnostics
    │   ├── ReceiptScanDialog.kt         # Camera/image receipt OCR capture dialog
    │   ├── RecurringScreens.kt          # Subscriptions & recurring bills management
    │   └── VaultLockScreen.kt           # PIN unlock screen
    └── theme/
        ├── Color.kt                     # Warm Minimalist Dark & Light palettes
        ├── Theme.kt                     # Material 3 color schemes & AppThemeMode
        └── Type.kt                      # Plus Jakarta Sans + Fira Code typography scale

app/src/main/res/
├── drawable/img_welcome_hero_*.jpg      # Custom botanical welcome artwork
└── font/                                # Local plus_jakarta_sans.ttf & fira_code.ttf

app/src/test/java/com/example/
├── ExampleRobolectricTest.kt            # Context resource smoke test
├── ExampleUnitTest.kt                   # Baseline JUnit sanity test
├── SakuAdvancedTests.kt                 # Subscriptions, bills, net worth, forecast, OCR, PDF, v2 backup, Room migration
└── SakuCoreTests.kt                     # Sen formatting, expressions, transfers, budgets, CSV, crypto, validation
```

---

## Database Schema (Room v2)

Database file: **`saku_local_ledger.db`** (`version = 2`) with non-destructive **`MIGRATION_1_2`**.

| Entity Table | Purpose |
| :--- | :--- |
| `AccountEntity` | Bank, cash, e-wallet, and savings accounts with `startingBalanceSen`, currency, icon, colour, archive flag |
| `CategoryEntity` | Expense & income categories with sort order, icon, colour, and archive flag |
| `TagEntity` | User-defined tags for flexible transaction grouping |
| `TransactionEntity` | Core ledger entries (`amountSen`, type, account, optional `toAccountId`, merchant, notes, `receiptPath`, `receiptItemsSummary`) |
| `TransactionTagCrossRef` | Many-to-many link between transactions and tags |
| `BudgetEntity` | Monthly limits (`limitSen`) overall or per category, with custom `alertThresholdPercent` |
| `SavingsGoalEntity` | Target savings goals with optional monthly target, target date, and priority flag |
| `GoalContributionEntity` | Individual deposits/contributions linked to a savings goal |
| `ImportHistoryEntity` | Audit trail of CSV/PDF imports (imported, skipped, and failed row counts) |
| `MerchantRuleEntity` | Auto-categorization rules mapping merchant patterns to categories |
| `SubscriptionEntity` *(v2)* | Recurring subscriptions with frequency, status (`ACTIVE`/etc.), next payment date, and reminders |
| `RecurringBillEntity` *(v2)* | Scheduled bills with due dates, reminder settings, and optional `linkedTransactionId` to prevent double counting |
| `ManualAssetEntity` *(v2)* | Off-ledger assets (property, investments, etc.) for Net Worth |
| `ManualLiabilityEntity` *(v2)* | Off-ledger liabilities (loans, balances, monthly payments) for Net Worth |
| `BalanceHistoryEntity` *(v2)* | Timestamped snapshots for net worth and historical tracking |

### `MIGRATION_1_2` Highlights
- Adds nullable `receiptPath` and `receiptItemsSummary` columns to `transactions`.
- Creates `subscriptions`, `recurring_bills`, `manual_assets`, `manual_liabilities`, and `balance_history` tables plus lookup indexes on payment/due dates, linked transactions, and timestamps.
- Preserves 100% of existing v1 accounts, transactions, budgets, goals, tags, and merchant rules.

### Default Seeded Categories (15)
- **Expense (11):** `Food & Dining`, `Groceries`, `Transport`, `Bills & Utilities`, `Subscriptions`, `Shopping & Personal`, `Health`, `Entertainment`, `Coffee & Snacks`, `Education`, `Home & Rent`
- **Income (4):** `Salary`, `Freelance`, `Investments`, `Other Income`

---

## Security, Encryption & Privacy

- **Zero Network Footprint**: `AndroidManifest.xml` intentionally omits `android.permission.INTERNET`. All ledger reads, writes, OCR parsing, PDF/CSV imports, alerts, and backups run entirely on-device.
- **Encrypted Backups (`SAKU_BACKUP_V1`)**:
  - Key derivation: `PBKDF2WithHmacSHA256` with **100,000 iterations**, random **16-byte salt**, **256-bit key**.
  - Cipher: **`AES/GCM/NoPadding`** with random **12-byte IV** and **128-bit authentication tag**.
  - Requires a password of at least 6 characters; serializes all 14 logical collections in snapshot `version = 2`.
- **Vault PIN Lock**: Stores a salted `SHA-256` hash (`saku_vault_pin_salt_v1`) in DataStore and compares digests in constant time using `MessageDigest.isEqual`.
- **Android Keystore**: Provisions an AES-256-GCM key (`saku_local_vault_master`) in `AndroidKeyStore` for local cryptographic integrity checks.
- **Private Notifications & Widget**: Notifications default to hiding monetary amounts (`notifyHideAmounts = true`) and use `VISIBILITY_PRIVATE`. The home widget displays `"Locked"` whenever Vault Lock is enabled.
- **Scoped File Sharing**: Exports use `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`, `exported="false"`).

---

## Permissions & Android Components

| Item | Type | Required | Purpose |
| :--- | :--- | :--- | :--- |
| `android.hardware.camera` | Hardware feature | `false` | Optional receipt photo capture |
| `android.permission.CAMERA` | Runtime permission | Optional | Capture receipts for on-device ML Kit OCR |
| `android.permission.POST_NOTIFICATIONS` | Runtime permission (API 33+) | Optional | Offline reminders for bills, subscriptions, budgets, goals & backups |
| `android.permission.INTERNET` | — | **Not declared** | Strictly offline architecture |
| `.MainActivity` | Activity (Launcher) | Yes | Single-activity Compose host |
| `FileProvider` | ContentProvider | Yes | Scoped sharing of backup/export files |
| `.widget.SakuQuickAddWidget` | AppWidgetProvider | Optional | Home screen balance & quick-add widget |

---

## Tech Stack & Dependencies

Configured in `gradle/libs.versions.toml` and `app/build.gradle.kts` (`namespace = "com.example"`, `applicationId = "com.aistudio.saku.mzkpqr"`).

| Category | Library / Tool | Version |
| :--- | :--- | :--- |
| Language & JVM | Kotlin / Java Compatibility | `2.4.21` / Java `11` |
| Build | Android Gradle Plugin (AGP) / KSP | `9.1.1` / `2.3.14` |
| Android SDK | `minSdk` / `compileSdk` / `targetSdk` | `24` / `37` / `37` |
| UI Framework | Jetpack Compose BOM | `2026.06.01` |
| Components | Material 3, Material Icons (`core` & `extended`), Activity Compose | `1.10.1` (Activity) |
| Navigation | Navigation Compose | `2.8.9` |
| Lifecycle | Runtime KTX, Runtime Compose, ViewModel Compose | `2.8.7` |
| Persistence | Room (`runtime`, `ktx`, KSP `compiler`) | `2.7.0` |
| Preferences | DataStore Preferences | `1.1.7` |
| Background Work | WorkManager (`work-runtime-ktx`) | `2.10.0` |
| On-Device OCR | ML Kit Text Recognition | `16.0.1` |
| Concurrency | Kotlinx Coroutines (`core`, `android`) | `1.10.2` |
| Testing | JUnit / Robolectric / Coroutines Test | `4.13.2` / `4.16.1` / `1.10.2` |

---

## Getting Started & Commands

No API keys, cloud accounts, or external backends are required to build or run Saku.

### Prerequisites
- JDK 11+ (or JDK bundled with Android Studio)
- Android SDK with API 37 installed (`ANDROID_SDK_ROOT` configured)

### Common Gradle Commands

```bash
# Build a debug APK
./gradlew assembleDebug

# Run all local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest

# Build a release APK (supply signing credentials via environment variables)
KEYSTORE_PATH=/path/to/upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew assembleRelease
```

---

## Testing & Verification

Local unit and Robolectric tests run entirely on the JVM without requiring an emulator (`isIncludeAndroidResources = true`):

| Test Suite | Tests | Coverage |
| :--- | :---: | :--- |
| **`SakuCoreTests.kt`** | 8 | Exact `Long` sen parsing/formatting, expression evaluation, transfer exclusion from income/expense, budgets & goals, CSV parsing with duplicate/error flagging, PIN hash & AES-256-GCM round-trip, available balance computation, outgoing balance validation |
| **`SakuAdvancedTests.kt`** | 8 | Subscription frequency normalization & summary, paid-bill double-count prevention, net worth separation (ledger vs. manual assets/liabilities), forecast insufficient-history guardrail, ML Kit receipt OCR line-item parser, multi-bank PDF statement parser, v2 backup round-trip for all 14 snapshot collections, Room `MIGRATION_1_2` data preservation |
| **`ExampleRobolectricTest.kt`** | 1 | Android resource context sanity check |
| **`ExampleUnitTest.kt`** | 1 | Baseline JUnit check |

Run the suite anytime with:

```bash
./gradlew :app:testDebugUnitTest
```

---

## Scope & Non-Goals

Saku intentionally does **not** include:
- Cloud sync, user accounts, or remote database storage
- Automated bank credential scraping or live open-banking connections
- Advertising, telemetry, crash-reporting SDKs, or subscription paywalls
- Speculative AI financial advice or fabricated cashflow predictions
