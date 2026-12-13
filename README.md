# SnapSpend

SnapSpend is an Android app for capturing receipts and tracking expenses. The current release
supports manual expense entry, receipt capture with structured on-device OCR, a dashboard with
per-currency totals, a newest-first expense list, and formatted receipt details, backed by local
Room storage.

## Features

- [x] Manual expense entry with inline validation
- [x] Exact amount parsing, including grouped input such as `1,234.50`
- [x] Receipt capture with runtime camera permission handling
- [x] Upload a receipt photo from the gallery (same OCR review flow; no camera permission needed)
- [x] On-device OCR (bundled ML Kit Latin) with a structured, editable review screen
- [x] Automatic merchant and total detection, prefilled into manual entry for confirmation
- [x] Structured receipt details: merchant address/phone/tax ID, line items (quantity, unit
      price, discount), subtotal, discount, service charge, tax breakdown (name/rate/amount),
      tip, round-off, transaction/order/bill numbers, table, cashier, payment method, card
      last-4, amount tendered/change, and date — with non-blocking validator warnings when
      items or components do not add up
- [x] Tap an expense to view formatted receipt details, with the original scanned text collapsed
      by default, and export the receipt as CSV or PDF via the system share sheet
- [x] Edit or delete an expense from its details screen (delete asks for confirmation)
- [x] Dashboard with all-time and this-month totals grouped by currency (never converted), plus
      recent expenses; a currency selector appears only when more than one currency is in use
- [x] Choose the expense currency when adding an expense (default INR)
- [x] Existing expenses preserved across database upgrades
- [x] Newest-first expense list with localized dates, formatted amounts, and search by merchant or note
- [x] Optional single-select category on expenses (`Food & Dining`, `Groceries`, `Transport`,
      `Shopping`, `Bills & Utilities`, `Health`, `Entertainment`, `Travel`, `Other`) with category
      filter chips on the expense list and CSV export
- [x] Export all expenses to one tidy CSV (one row per expense) via the system share sheet for AI or spreadsheet analysis
- [x] Offline persistence with Room
- [x] Light and dark Material 3 themes with edge-to-edge layout

## Tech stack

| Area       | Choice                          |
| ---------- | ------------------------------- |
| Language   | Kotlin                          |
| UI         | Jetpack Compose, Material 3     |
| Navigation | Navigation Compose              |
| DI         | Hilt                            |
| Storage    | Room                            |
| Camera     | CameraX                         |
| OCR        | ML Kit (bundled Latin model)    |
| Async      | Coroutines and Flow             |
| Build      | Gradle with a version catalog   |

Versions are pinned in `gradle/libs.versions.toml`.

## Architecture

```text
app/src/main/java/com/getdownandcode/snapspend/
├── ui/       Compose screens, navigation, theme, ViewModels
├── domain/   models, repository interfaces, use cases, money and receipt parsing
├── data/     Room storage, receipt image store and OCR implementations
└── di/       Hilt modules
```

Dependencies point inward: `ui` and `data` may depend on `domain`, while `domain` has no Android
imports. The app uses a single activity and a single `:app` module.

### Data flow

```text
Compose screen
   │  user events (amount change, save, back)
   ▼
ViewModel  ── StateFlow<UiState> ──▶  Compose screen
   │
   ▼
Use case
   │
   ▼
ExpenseRepository (domain interface)
   │
   ▼
RoomExpenseRepository → ExpenseDao → SQLite
```

- ViewModels are `@HiltViewModel`, constructor-injected, expose immutable `StateFlow`, and never
  reference Android `Context`, resources, or Compose types.
- Screens are stateless composables that receive state and callbacks. Route composables wire
  ViewModels and navigation.
- UI state is collected with `collectAsStateWithLifecycle()`.
- All user-visible text lives in `app/src/main/res/values/strings.xml`.
- Dashboard totals are computed in `domain/dashboard/` from the same expense Flow, grouped by
  currency code; amounts are summed per currency in minor units and never converted.

### Receipt capture flow

```text
Expense list → Scan receipt → CameraX capture (temporary JPEG in app cache)
             → ML Kit OCR (data layer) → structured review (fields, items, tax lines;
             validator warnings never block Continue) → Add expense (fields prefilled,
             note left empty for the user)
```

- Camera permission is requested at runtime. Denying it shows an explanation with the option to
  retry; if permission is permanently denied, the button opens system app settings instead.
  Manual entry remains available.
- Receipt images are temporary working files and are deleted after use. Only expense data saved
  through Add expense is stored in Room.
- OCR runs on-device with the bundled ML Kit Latin model, so recognition works offline. Lines
  are reconstructed into visual rows from ML Kit bounding-box geometry (merging label and
  amount columns), capture supports a framing guide and flash toggle, and gallery uploads use
  the same pipeline. The pure-Kotlin
  parser in `domain/receipt/` detects merchant (with address, phone, and tax ID), line items
  (name, quantity — including decimals stored as exact milli-units, unit price, line total,
  per-item discount), subtotal, discount, service charge, tax lines and tax total, tip,
  round-off, payable total, transaction/order/bill/table/cashier identifiers, payment method,
  card last-4, amount tendered/change, and date, and reconciles the payable total from its
  components when the printed total misreads. The user reviews and edits every structured field
  (adding or removing items and tax lines) before saving; validation warnings highlight
  mismatches but never block saving. The raw OCR text is kept separately and only shown in the
  collapsed "Scanned text" section; the note field stays user-typed only.
- Structured receipt data is saved with the expense. Tapping an expense opens its formatted
  details — merchant, transaction, items, totals including the tax breakdown, payment, and the
  original scanned text collapsed at the bottom — and the receipt can be exported as CSV
  (a flat table: one row per line item, plain numeric amounts, ready to upload to or paste
  into ChatGPT/Claude/Gemini/WhatsApp) or PDF through the system share sheet.

### Money

Money is stored and passed as `Long` minor units. No `Double`, `Float`, or platform currency
formatting is used.

- `MoneyParser` accepts digits, a single decimal separator, and grouping commas only between
  digits. Currency symbols, signs, spaces, and exponent notation are rejected.
- Fraction digits follow the currency's ISO 4217 default (INR: 2, JPY: 0). Excess fraction digits
  are rejected, never rounded.
- Overflow is detected with exact integer arithmetic and returns `null`.
- `MoneyFormatter` groups the integer part and pads or trims the fraction for display. The ISO
  currency code is shown separately from the amount.

### Persistence

The `expenses` table stores `amountMinor`, `currencyCode`, `merchant`, `note`, `category` (nullable),
`occurredAtEpochMillis`, and `createdAtEpochMillis`. `occurredAtEpochMillis` is indexed, and
queries return newest first. Room schemas are exported to `app/schemas/` and committed.
Destructive migrations are disabled. Structured receipt fields live in separate `receipts`,
`receipt_items`, and `tax_lines` tables linked to each expense (money as `Long` minor units,
quantities as exact milli-units, tax rates as basis points); explicit migrations (currently
schema v5) add tables/columns and rebuild `receipt_items` without touching existing expense
rows.

## Build and run

Requirements:

- Android Studio with its bundled JDK 25
- Android SDK 37.1 (`compileSdk = 37`, `compileSdkMinor = 1`)
- JDK 17 toolchain, resolved by Gradle

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Open the project in
Android Studio and run the `app` configuration on an API 26+ device or emulator.

### Release build

Release builds run R8 minification and resource shrinking. To sign the release APK with your
release key, create a gitignored `keystore.properties` file in the repository root:

```properties
storeFile=app/snapspend-release.jks
storePassword=<your-store-password>
keyAlias=<your-key-alias>
keyPassword=<your-key-password>
```

If `keystore.properties` is absent, `:app:assembleRelease` falls back to the debug signing
config. Build the release APK with:

```bash
./gradlew :app:assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

### Tests and checks

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:compileDebugAndroidTestKotlin
./gradlew :app:lintDebug
./gradlew :app:connectedDebugAndroidTest   # requires a running device or emulator
```

JVM tests cover amount parsing and formatting, structured receipt parsing (merchant, items,
tax/totals, identifiers, dates, geometry row reconstruction, total reconciliation), dashboard
totals by currency, currency selection, and add/edit/delete/scan/details validation. Compose UI
tests cover the dashboard (empty, single- and multi-currency states), the empty and populated
lists, form input, validation, scan/upload permission/capture/review states, and the expense details
screen. Instrumented migration tests verify that upgrading the database from schema v1/v2/v4 to v5 preserves
existing expenses and receipts and transforms stored line items, while DAO tests verify receipt,
category, and tax-line persistence and cascade deletes.

## Project layout

```text
SnapSpend/
├── app/                    application module
│   ├── schemas/            exported Room schemas
│   └── src/
│       ├── main/           production code and resources
│       ├── test/           JVM unit tests
│       └── androidTest/    Compose UI tests
├── docs/                   architecture and data notes
├── gradle/libs.versions.toml
└── AGENTS.md               engineering rules
```
