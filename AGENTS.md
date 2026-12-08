# SnapSpend Engineering Rules

SnapSpend is an Android receipt scanner and expense tracker. This file is binding for every
agent that changes this repository. Read it together with the active scope document.

## Source of truth

- Active scope: the local `docs/milestone-*.md` file. Scope documents are gitignored and never
  pushed; keep them updated locally.
- Do not invent product features, screens, dependencies, or versions.
- If the spec is unclear or a tool/API is not available, stop and report the exact problem
  instead of guessing.
- Keep `README.md` current for setup, architecture, schema, data flow, and features. Do not add
  milestones, process history, or development journals to the README or `docs/`.
- `docs/` is reserved for architecture, schema, and data-flow documentation. It is not a place
  for planning or status notes.

## Fixed stack and versions

Use exactly the versions declared in `gradle/libs.versions.toml`. Do not upgrade, downgrade, or
add a library without an explicit instruction.

- Android Gradle Plugin 9.5.3, Gradle 9.6.0, built-in Kotlin 2.3.20
- KSP 2.3.15 (no kapt anywhere)
- Compose BOM 2026.12.00, Material 3, single activity, Navigation Compose 2.10.2
- Hilt 2.61 + Hilt Navigation Compose 1.4.0
- Room 2.8.5 with exported schemas committed under `app/schemas/`
- Coroutines/Flow 1.11.0, DataStore Preferences 1.3.0, WorkManager 2.12.0,
  CameraX 1.7.0, bundled ML Kit Latin text recognition 16.0.1
- Core KTX 1.19.1, Lifecycle 2.11.1, Activity Compose 1.13.0
- JUnit 4.13.2, AndroidX Test Core 1.7.0, Ext JUnit 1.3.0, Runner 1.7.0,
  Espresso 3.7.0, Compose UI Test via the BOM
- `minSdk = 26`, `compileSdk = 37` with `compileSdkMinor = 1` (Compose 1.13.1 requires
  API 37.1), `targetSdk = 37`, Java/Kotlin target 17
- Application ID and namespace: `com.getdownandcode.snapspend`

Only stable releases are allowed. Never add `-alpha`, `-beta`, `-rc`, snapshot, or nightly
artifacts. Only these dependency families are approved:

- AndroidX and Google Android artifacts (including Hilt, Dagger, ML Kit)
- Kotlin/JetBrains standard library and `kotlinx-coroutines`
- JUnit 4 and the AndroidX test artifacts listed above

Nothing else: no Retrofit, no Moshi, no Gson, no Koin, no Timber, no Turbine, no MockK,
no Truth, no Robolectric, no Navigation 3, no kotlinx.serialization.

`android.builtInKotlin` is not disabled. Do not apply `org.jetbrains.kotlin.android`; AGP provides
Kotlin. The `org.jetbrains.kotlin.plugin.compose` plugin is required. KSP is the only annotation
processor.

## Architecture

Single Gradle module `:app`, one Activity, strict package layering:

- `ui/` — Compose screens, navigation, theme, ViewModels. May depend on `domain/`.
- `domain/` — models, repository interfaces, use cases, pure money logic. No Android imports.
- `data/` — Room entities/DAO/database, repository implementations, mappers, DI modules for data.
  May depend on `domain/`.

Rules:

- ViewModels are `@HiltViewModel`, constructor-injected, expose immutable `StateFlow` UI state,
  and never reference Android `Context`, resources, or Compose types.
- Screens are stateless composables that receive state and callbacks. Route composables wire
  ViewModels and navigation only.
- All user-visible text comes from `res/values/strings.xml`. No hardcoded UI strings or
  content descriptions in Kotlin.
- Dependency injection uses Hilt. Do not construct repositories, databases, or use cases inside
  composables or ViewModels.
- Use `collectAsStateWithLifecycle()` for UI state.
- Use Material 3 components and the app theme. Do not add XML layouts.
- Edge-to-edge is enabled once in `MainActivity`.

## Money and time

- Money is stored and passed as `Long` minor units. Never store or compute money with `Double`,
  `Float`, or platform currency formatting.
- The parser is pure Kotlin/JVM, testable with plain JUnit, and never uses Android APIs.
- Amounts are formatted for display only; grouping and decimal digits must follow the currency's
  default fraction digits.
- Timestamps are `java.time.Instant` in the domain and epoch milliseconds in Room. Time zones are
  applied only when formatting for display.

## Room

- Export schemas (`exportSchema = true`) to `app/schemas/` via the KSP `room.schemaLocation` arg.
- Never use `fallbackToDestructiveMigration`. Migrations must be explicit once version 1 ships.
- Queries are sorted deterministically (newest expense first).
- DAO methods that write are `suspend`; reads that the UI observes return `Flow`.

## Build and test gates

Use Android Studio's JDK for every Gradle invocation:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin
```

Definition of done for a scope document:

1. The commands above pass from a clean checkout state.
2. Unit tests cover the money parser and Add Expense validation.
3. Compose UI tests compile and cover the empty list, populated list, and validation states.
4. `:app:lintDebug` reports no errors.
5. No TODO/FIXME placeholders, unused dependencies, or dead code remain.
6. The build produces an installable debug APK.

If a command fails, read the full error, fix the root cause, and rerun. Never silence a build
failure by deleting the failing test, weakening an assertion, or disabling a plugin.

## Git

- The orchestrator owns git. Do not run `git commit`, `git push`, `git tag`, or change branches.
- Do not create milestone-numbered identifiers in commit messages or code (no `m1`, `M2`).
- Keep generated artifacts out of the worktree unless the spec requires them (Room schemas are
  required; build outputs are not).

## Reporting

When finished, report:

- Every file created or modified
- Every command run and its result
- Any deviation from the spec and why
- Any unresolved error, warning, or uncertain API
