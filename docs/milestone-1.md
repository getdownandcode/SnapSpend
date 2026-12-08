# Milestone 1 — Foundation, manual expense entry, expense list

## Goal

Create a buildable, tested Android app foundation. A user can add a manual expense and immediately
see it in a newest-first list. Later milestones add receipt scanning, parsing, dashboards, and
settings; do not implement those now.

## Non-goals

No camera, OCR, WorkManager jobs, DataStore settings, image storage, categories, editing, deleting,
search, filters, dashboard totals, charts, currency conversion, or multi-currency selector. The
only currency in this milestone is INR.

## Required project structure

```text
SnapSpend/
├── AGENTS.md
├── README.md                      (existing; leave unchanged in this milestone)
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/*
├── gradle/libs.versions.toml
├── local.properties              (already present; gitignored)
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    ├── schemas/                  (generated Room schema, committed)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/values/strings.xml
        │   ├── res/values/colors.xml
        │   ├── res/values/themes.xml
        │   ├── res/values-night/themes.xml
        │   ├── res/drawable/ic_launcher_foreground.xml
        │   ├── res/mipmap-anydpi-v26/ic_launcher.xml
        │   ├── res/mipmap-anydpi-v26/ic_launcher_round.xml
        │   └── java/com/getdownandcode/snapspend/
        │       ├── SnapSpendApplication.kt
        │       ├── MainActivity.kt
        │       ├── SnapSpendApp.kt
        │       ├── di/DatabaseModule.kt
        │       ├── di/RepositoryModule.kt
        │       ├── domain/model/Expense.kt
        │       ├── domain/model/NewExpense.kt
        │       ├── domain/money/MoneyParser.kt
        │       ├── domain/money/MoneyFormatter.kt
        │       ├── domain/repository/ExpenseRepository.kt
        │       ├── domain/usecase/AddExpenseUseCase.kt
        │       ├── domain/usecase/ObserveExpensesUseCase.kt
        │       ├── data/local/ExpenseEntity.kt
        │       ├── data/local/ExpenseDao.kt
        │       ├── data/local/SnapSpendDatabase.kt
        │       ├── data/repository/ExpenseMappers.kt
        │       ├── data/repository/RoomExpenseRepository.kt
        │       ├── ui/theme/Color.kt
        │       ├── ui/theme/Theme.kt
        │       ├── ui/theme/Type.kt
        │       ├── ui/navigation/SnapSpendDestinations.kt
        │       ├── ui/components/SnapSpendTestTags.kt
        │       ├── ui/expenses/ExpenseListUiState.kt
        │       ├── ui/expenses/ExpenseListViewModel.kt
        │       ├── ui/expenses/ExpenseListScreen.kt
        │       ├── ui/addexpense/AddExpenseUiState.kt
        │       ├── ui/addexpense/AddExpenseViewModel.kt
        │       └── ui/addexpense/AddExpenseScreen.kt
        ├── test/java/com/getdownandcode/snapspend/
        │   ├── domain/money/MoneyParserTest.kt
        │   └── ui/addexpense/AddExpenseViewModelTest.kt
        └── androidTest/java/com/getdownandcode/snapspend/
            ├── ui/expenses/ExpenseListScreenTest.kt
            └── ui/addexpense/AddExpenseScreenTest.kt
```

Small supporting files are allowed only when strictly needed. Do not add extra screens, modules,
or dependencies.

## Build configuration

- `settings.gradle.kts`: `pluginManagement` with `google()` + `mavenCentral()` +
  `gradlePluginPortal()`; `dependencyResolutionManagement` with `google()` + `mavenCentral()` and
  `FAIL_ON_PROJECT_REPOS`; `rootProject.name = "SnapSpend"`; `include(":app")`.
- Root `build.gradle.kts`: declare the `android.application`, `compose.compiler`, `ksp`, and
  `hilt` plugins with `apply false`, using aliases from the version catalog.
- `app/build.gradle.kts`: apply those four plugins, configure `namespace`, SDK levels, app ID,
  version `1` / `"0.1.0"`, Java 17, Kotlin toolchain 17, Compose, KSP schema location, packaging
  excludes, and test instrumentation runner. Set `compileSdk = 37` plus `compileSdkMinor = 1`;
  Compose 1.13.1 refuses to build against API 37.0. Keep `targetSdk = 37`.
- `buildFeatures`: `compose = true`, `buildConfig = false`, `aidl = false`, `shaders = false`.
- `gradle.properties`: AndroidX, non-transitive R classes, Kotlin official style, caching,
  configuration cache, JVM args, no `android.builtInKotlin=false`.
- Release build type: minify disabled for now. No signing config.
- Dependencies for this milestone only: core-ktx, lifecycle-runtime-ktx,
  lifecycle-runtime-compose, lifecycle-viewmodel-compose, activity-compose, Compose BOM,
  compose ui, ui-tooling-preview, material3, material-icons-core, navigation-compose,
  Hilt Android + KSP compiler, Hilt Navigation Compose, Room runtime/ktx + KSP compiler,
  coroutines-android; tests as listed in `AGENTS.md`.
- Add the remaining approved versions (WorkManager, DataStore, CameraX, ML Kit, Hilt Work,
  Room testing) to the version catalog as commented future entries only if needed. Unused
  dependencies must not appear in `app/build.gradle.kts`.

## Data layer

`ExpenseEntity` — table `expenses`:

| Column | Type | Notes |
| --- | --- | --- |
| `id` | INTEGER | primary key, autoGenerate |
| `amountMinor` | INTEGER | not null, > 0 enforced by use case |
| `currencyCode` | TEXT | not null, ISO 4217, `INR` |
| `merchant` | TEXT | not null, trimmed, non-blank |
| `note` | TEXT | nullable |
| `occurredAtEpochMillis` | INTEGER | not null |
| `createdAtEpochMillis` | INTEGER | not null |

Add an index on `occurredAtEpochMillis`.

`ExpenseDao`:

- `@Query("SELECT * FROM expenses ORDER BY occurredAtEpochMillis DESC, id DESC")`
  `fun observeAll(): Flow<List<ExpenseEntity>>`
- `@Insert suspend fun insert(entity: ExpenseEntity): Long`

`SnapSpendDatabase`: version 1, `exportSchema = true`, exposes `expenseDao()`.
`DatabaseModule`: `@Provides @Singleton` database named `"snapspend"`, no destructive migration.
`RepositoryModule`: `@Binds @Singleton` repository implementation.

`RoomExpenseRepository` maps entity ⇄ domain, sets `createdAtEpochMillis` once at insert time, and
sorts are left to SQL. Map malformed/unknown currency codes defensively only if needed.

## Domain

```kotlin
data class Expense(
    val id: Long,
    val amountMinor: Long,
    val currencyCode: String,
    val merchant: String,
    val note: String?,
    val occurredAt: Instant,
)

data class NewExpense(
    val amountMinor: Long,
    val currencyCode: String,
    val merchant: String,
    val note: String?,
    val occurredAt: Instant,
)

interface ExpenseRepository {
    fun observeExpenses(): Flow<List<Expense>>
    suspend fun addExpense(expense: NewExpense): Long
}
```

Use cases are thin classes with `@Inject constructor` and `operator fun invoke`.

### MoneyParser

Pure Kotlin/JVM. No Android, no `Double`, no `BigDecimal`.

```kotlin
object MoneyParser {
    fun parseToMinorUnits(raw: String, currencyCode: String): Long?
}
```

Behavior:

- Trim surrounding whitespace. Blank/null-like input returns `null`.
- Accept digits with optional single `.` decimal separator.
- Accept commas only between digits (strip valid grouping commas). Do not accept a leading,
  trailing, or doubled comma; do not accept currency symbols, spaces inside the number, signs,
  or exponent notation.
- Require at least one digit before the decimal separator. `.50` is invalid; `0.50` is valid.
- Use the currency's default fraction digits (`INR` 2, `JPY` 0, `USD` 2). More fractional digits
  than the currency allows returns `null`; never round silently.
- Compute minor units with exact integer/string arithmetic and return `null` on `Long` overflow.
- `"0"` parses to `0`; the Add Expense form rejects non-positive amounts.

Examples: `"1,234.5"` → `123450`; `"1234.50"` → `123450`; `"12.345"` → `null`;
`"₹100"` → `null`; `"100.5"` for JPY → `null`.

### MoneyFormatter

Pure Kotlin/JVM display helper: `formatAmount(minorUnits: Long, currencyCode: String): String`.
Group the integer part in threes with commas, use the currency's default fraction digits, and pad
the fraction. Example: `123450` + `INR` → `"1,234.50"`; `100` + `JPY` → `"100"`; `5` + `USD` →
`"0.05"`. No currency symbol; the UI shows the ISO code separately.

## UI

Single `MainActivity` with `@AndroidEntryPoint`, `enableEdgeToEdge()`, `setContent`, and
`SnapSpendTheme`. Root `SnapSpendApp` owns a `NavHost`.

Routes (string constants, not serialization):

- `expenses` — start destination
- `add_expense`

### Expense list

- Material 3 `Scaffold`, top app bar title "SnapSpend", FAB with Add icon.
- Loading: centered progress indicator.
- Empty: centered title "No expenses yet" and supportive body text.
- Content: `LazyColumn` of cards or list items. Each row shows merchant, expense date (localized
  medium date), optional note (single line, ellipsized), and the amount as
  `"<ISO code> <formatted amount>"`. Newest first.
- Stable test tags: `expense_list`, `empty_state`, `add_expense_fab`, `expense_item_<id>`.
- Tapping the FAB navigates to Add Expense. No row actions in this milestone.

### Add expense

- Top app bar with back navigation.
- Scrollable content with:
  - Amount: single-line, decimal keyboard, label "Amount", suffix showing `INR`.
  - Merchant: single-line, label "Merchant".
  - Note: multi-line, optional, label "Note (optional)".
  - Save button, full width, shows a progress indicator while saving.
- Validation on Save:
  - blank amount → "Enter an amount"
  - unparseable/non-positive amount → "Enter a valid amount"
  - blank merchant → "Enter a merchant"
  - errors appear as supporting text; fields are marked invalid.
- On success, insert, then navigate back exactly once. While saving, the button is disabled.
- On insert failure, show a snackbar/inline message "Could not save the expense. Try again."
  and keep the form values. Do not crash.
- The date is `Instant.now()` at save time.
- Stable test tags: `amount_field`, `merchant_field`, `note_field`, `save_expense_button`,
  `add_expense_error`.

### Strings and theme

All copy above must exist in `strings.xml` with translatable placeholders. Use a small green/teal
Material 3 palette with light and dark schemes; disable dynamic color to keep branding consistent.
The launcher icon is an adaptive receipt glyph on a solid brand background. Use edge-to-edge and
Material 3 typography defaults.

## Tests

Unit tests (JVM):

- MoneyParser: valid decimal, grouping, missing leading digit, too many decimals for INR and JPY,
  blank, symbols/letters, signs, overflow, zero.
- MoneyFormatter: grouping, padding, zero-fraction currency.
- AddExpenseViewModel: blank amount, invalid amount, blank merchant, successful save maps every
  field correctly and trims, failure path emits the error state and does not navigate.
- Use `kotlinx-coroutines-test`, `Dispatchers.setMain`, and a hand-written fake repository.

Compose UI tests (androidTest, no Hilt test runner needed):

- ExpenseListScreen: empty state, populated row content, FAB callback.
- AddExpenseScreen: typed input is reflected, validation messages render, Save callback fires,
  saving state disables the button.
- Prefer string resources and test tags over hardcoded text.

## Verification

Run, in this order, and report the exact result:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin
./gradlew :app:lintDebug
```

The emulator `SnapSpend_Pixel` may be used for `connectedDebugAndroidTest`; if it is not running,
report that instead of pretending the tests ran.

## Definition of done

- [ ] App builds and installs on API 36.1 with no compile errors.
- [ ] Manual expense can be entered, persisted in Room, and appears newest-first after returning.
- [ ] Rotating the device does not lose the list; form state survives configuration changes.
- [ ] Empty state, list state, validation states, and save error state are implemented.
- [ ] Money is stored as `Long` minor units end to end, including Room.
- [ ] Room schema JSON is generated and committed.
- [ ] All specified unit and Compose tests exist and pass.
- [ ] No hardcoded user-visible strings.
- [ ] No third-party or preview dependencies.
- [ ] README untouched.
