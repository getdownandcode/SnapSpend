# SnapSpend

SnapSpend is an Android app for capturing receipts and tracking expenses. The current release
supports manual expense entry, receipt photo capture with on-device OCR, and a newest-first
expense list, backed by local Room storage.

## Features

- [x] Manual expense entry with inline validation
- [x] Exact amount parsing, including grouped input such as `1,234.50`
- [x] Receipt capture with runtime camera permission handling
- [x] On-device OCR (bundled ML Kit Latin) with editable review text
- [x] Automatic merchant and total detection, prefilled into manual entry for confirmation
- [x] Newest-first expense list with localized dates and formatted amounts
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

### Receipt capture flow

```text
Expense list → Scan receipt → CameraX capture (temporary JPEG in app cache)
             → ML Kit OCR (data layer) → review and edit recognized text
             → parsed Merchant / Total preview → Add expense (fields prefilled)
```

- Camera permission is requested at runtime. Denying it shows an explanation with the option to
  retry; manual entry remains available.
- Receipt images are temporary working files and are deleted after use. Only expense data saved
  through Add expense is stored in Room.
- OCR runs on-device with the bundled ML Kit Latin model, so recognition works offline. The
  pure-Kotlin parser in `domain/receipt/` detects the merchant and payable total from the
  recognized text. The user reviews and edits the prefilled merchant, amount, and note before
  saving.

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

The `expenses` table stores `amountMinor`, `currencyCode`, `merchant`, `note`,
`occurredAtEpochMillis`, and `createdAtEpochMillis`. `occurredAtEpochMillis` is indexed, and
queries return newest first. Room schemas are exported to `app/schemas/` and committed.
Destructive migrations are disabled.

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

### Tests and checks

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:compileDebugAndroidTestKotlin
./gradlew :app:lintDebug
./gradlew :app:connectedDebugAndroidTest   # requires a running device or emulator
```

JVM tests cover amount parsing and formatting, receipt text parsing, and add-expense/scan
validation. Compose UI tests cover the empty and populated lists, form input, validation, and
scan permission, capture, review, and parsed-preview states.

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
