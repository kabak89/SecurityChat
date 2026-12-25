# AGENTS.md

Guidance for AI agents working in the SecurityChat repository.

## About the project

SecurityChat is a secure messenger built with **Kotlin Multiplatform** and **Compose Multiplatform
**.
Targets: Android (`androidApp`) and iOS (`iosApp`), with shared code in `shared` and the
`common/*` /
`features/*` modules. Navigation and component lifecycle use **Decompose**; dependency injection
uses **Koin**.

## Repository structure

- `androidApp/`, `iosApp/` — platform entry points.
- `shared/` — app assembly: wires features and navigation together.
- `common/*` — reusable modules (`core-ui`, `core-domain`, `core-component`, `core-db`,
  `core-network`, `ui-kit`, `icons-kit`, `localization`, `settings`, `log`, etc.).
- `features/*` — product features, each split into layered modules (see below).
- `build-logic/` — Gradle convention plugin `securitychat.convention.base`.

Module list is defined in [settings.gradle.kts](settings.gradle.kts).

## Code navigation

- Run `ast-index` from this repository's root. Each worktree has its own index.
- In a macOS sandbox that blocks the default cache, prefix every `ast-index` command with
  `AST_INDEX_CACHE_DIR="${TMPDIR%/}/ast-index"` to use the private temporary directory.
- Run `ast-index update` before the first lookup in a task and after source edits, pulls,
  rebases or branch switches. If the index is missing, run `ast-index rebuild` first.
- Start structural searches with `ast-index symbol <name>` or `ast-index refs <name>`
  (e.g. `ast-index refs BaseComponentImpl`). Use `ast-index outline <path>` to locate relevant
  sections of large files. Verify matches in the source before editing.
- Use `rg` for string literals, resource IDs and Gradle configuration. Fall back to `rg` when
  `ast-index` is unavailable or results are incomplete.

## Feature architecture

Each feature is split into layered modules with the Gradle path
`:features:<name>:<name>-<layer>`:

| Module                 | Responsibility                                               |
|------------------------|--------------------------------------------------------------|
| `{name}-domain`        | Repository interfaces, domain entities, `ScopedModel`        |
| `{name}-data`          | `RepoImpl`, data mappers                                     |
| `{name}-data-common`   | Shared data logic, helpers (must NOT depend on `domain`)     |
| `{name}-data-network`  | Network requests, transport entities and network mappers     |
| `{name}-data-storage`  | Storage, `*SM` entities, storage mappers                     |
| `{name}-ui`            | Compose screens, `State`/`Event`/`ViewModel` (`viewModelOf`) |
| `{name}-component-api` | Decompose root contract + `Child` (sealed)                   |
| `{name}-component`     | Decompose navigation and component-scoped Koin dependencies  |

Reference feature: `features/settings`. For the full skeleton, naming rules, dependency graph and
checklist, see `.cursor/skills/feature-template/SKILL.md` (and `reference.md` next to it).

## Module dependency rules

`securitychat.convention.base` automatically applies the dependency validation plugin. It rejects
forbidden direct project dependencies during Gradle configuration, including unused configurations,
platform source sets, and test source sets. External libraries and transitive dependencies are
outside this check.

| Source module type | Allowed target module types                                                                                   |
|--------------------|---------------------------------------------------------------------------------------------------------------|
| `domain`           | `common`                                                                                                      |
| `ui`               | `common`, `domain`, `component-api`, `ui`                                                                     |
| `data`             | `common`, `domain`, `data-network`, `data-storage`, `data-common`                                             |
| `data-network`     | `common`                                                                                                      |
| `data-storage`     | `common`                                                                                                      |
| `data-common`      | `common`, `data-network`, `data-storage`                                                                      |
| `component`        | `common`, `component`, `component-api`, `ui`, `domain`, `data`, `data-network`, `data-storage`, `data-common` |
| `component-api`    | `common`, `component-api`                                                                                     |
| `common`           | `common`                                                                                                      |

The allowed target type may belong to another feature. Module types are inferred from full paths:
`:common:*` always means `common`, and feature paths must follow
`:features:<feature>:<feature>-<layer>`. Unknown module types fail validation.

Exceptions use exact paths:

- `:shared` and `:androidApp` assemble the application and have unrestricted outgoing dependencies.
- `:common:platform-specific` has unrestricted outgoing dependencies; it remains a `common` target.
- `:features:push:push-navigation-api` and `:features:push:push-navigation-impl` are excluded in
  both
  directions.

The matrix and exceptions live in `build-logic` `ModuleDependencyRules.kt`. Run
`./gradlew -p build-logic test` to verify the policy and its Gradle integration. Normal Gradle Sync
and build commands enforce the rule automatically.

## Dependency injection (Koin)

The Koin scope hierarchy follows the Decompose component tree.

- Each child implementation requires a `parentScope: Scope` constructor parameter. Its parent
  passes `parentScope = getDiScope()` in the child factory. Only `RootComponentImpl` passes
  `parentScope = null` to `BaseComponentImpl`.
- `BaseComponentImpl` creates a unique scope per instance, links it to its parent, and closes it
  on destruction. Keep scope linking and module loading in the base class.
- Register dependencies in the nearest component that owns all their consumers. Define feature
  modules as `ScopeDSL` extensions and call them in `scopeDefinitions`. Use `scopedOf` or `scoped`
  for shared instances and `viewModelOf` for ViewModels. See
  [SettingsComponentImpl.kt](features/settings/settings-component/src/commonMain/kotlin/com/security/chat/multiplatform/features/settings/component/SettingsComponentImpl.kt).
- Resolve dependencies through `getDiScope().get<T>()`. Children can use dependencies from their
  ancestors. Sibling branches keep their own dependencies private.
- Keep application-wide dependencies in `commonAppDiModules` in
  [CommonAppDiModules.kt](shared/src/commonMain/kotlin/com/security/chat/multiplatform/di/CommonAppDiModules.kt).

## Conventions

- **Namespace / packages:** `com.security.chat.multiplatform.<area>.<feature>.<layer>`.
- **Gradle paths and directories:** kebab-case (e.g. `features/settings/settings-ui`).
- **Type-safe accessors:** camelCase segments (e.g. `projects.features.settings.settingsDomain`).
- Every module applies `id("securitychat.convention.base")` and sets
  `conventionBasePlugin { namespace = "..." }`.
- Decompose child-component contracts live in the `...component.api` package.
- **Domain entities with value semantics** in `{name}-domain` packages under `entity` use Kotlin
  `value class` when the primary constructor's `val` properties fully define the value. Examples
  include `MessageAuthor`, `CommentSummary` and `CallPeerConnection`. Keep `data class` for state
  updated through `copy()`. Use a regular class for objects with mutable state or reference
  identity. Before migrating a type, check its consumers for `copy()`, positional destructuring
  and reference comparisons. A `val` property does not make the contents of a collection immutable.
- **Server requests and responses** use regular Kotlin `class` declarations with `@Serializable`
  and `val` properties for concrete `*Request` and `*Response` DTOs. Avoid `data class` and
  `value class` for these types. In tests, compare fields or serialized JSON and use factory
  functions to create variants.
- **Serialization:** Apply `kotlinxSerialization` plugin in `build.gradle.kts` of every module that
  contains classes annotated with `@Serializable` or performs serialization/deserialization (e.g.,
  using `NetworkManager` with typed responses).
- Do not cross layer boundaries (e.g. `ui` must not depend on `data`; `domain` depends on neither).
- **Common data modules:** `*-data-common` modules provide helpers and logic shared between features
  or consumed by `shared`. They **must NOT depend on any `{feature}-domain` module** to avoid
  circular dependencies and domain logic leakage. If they need to return data that corresponds to
  domain entities, they must use their own simple data classes (e.g. `SearchResult`) and let the
  consumer (`RepoImpl`) map them to domain types.
- **Shared UI code** belongs in the feature's `ui.screens.common` package (`screens/common/`)
  when multiple screens in that feature use it. Use subpackages such as `component`, `entity`,
  and `mapper` as needed. Mirror the package structure in tests.
- **UI state stability:** in `{name}-ui` modules the screen `State` and every class it references
  (nested entities, list element types) must be annotated with `@Immutable`
  (`androidx.compose.runtime.Immutable`) so Compose can skip recompositions. Keep screen-specific
  entities in the screen's `entity` package and shared entities in `screens.common.entity`.
  Use `@Stable` instead only when the class exposes observable mutable state.
- **ViewModel State:** The default state for a screen is defined by overriding `createInitialState`
  in its `ViewModel`.
- **String resources:** Prefix screen-specific string resource IDs with the screen name in
  snake_case, without the `Screen` suffix (e.g., `permissions_*` for `PermissionsScreen` and
  `call_*` for `CallScreen`). Keep each screen's strings in one contiguous block and separate blocks
  for different screens with a blank line. Use the same IDs, grouping, and order in every localized
  `strings.xml` file. Update all code and test references when renaming IDs.
- **DB access:** in SQLDelight-backed `{name}-data-storage` modules use a single
  `DatabaseCreator<T>`
  instance per database (never create more than one for the same DB). Obtain the DB via
  `dbCreator.getDb()` and wrap every read/write query execution in
  `withContext(dispatcherProvider.IO)`; expose reactive queries through `dbCreator.dbFlow` with
  `.flowOn(dispatcherProvider.IO)`.
- **Test naming:** test methods must not start with the "test" prefix. Use descriptive names
  enclosed in backticks, e.g. `` `compression works correctly` ``.
- **String mapping fallbacks:** when mapping a type to/from its string representation (enum or
  sealed-type discriminators, `*SM` storage mappers, etc.), any unknown or unrecognized value must
  be logged via `Log.e` before returning `null`. Never swallow it silently — an unmapped value means
  data is dropped, and the log is the only trace of it. See `JoinedMessageRow.toSM` in
  [ChatDataStorageMapper.kt](features/chat/chat-data-storage/src/commonMain/kotlin/com/security/chat/multiplatform/features/chat/data/storage/mapper/ChatDataStorageMapper.kt),
  which logs the unknown `type` before returning `null`.
- **UI Testing (Screenshots):** Every UI component or screen MUST have a corresponding screenshot
  test.
    - Tests are located in the `jvmTest` source set of the UI module.
    - Test class naming: `<ComponentName>Test.kt` (mirrors the component's file name).
    - Test method: Use existing `internal fun ...Preview()` functions as the content for
      `runScreenshotTest`.
    - Every new UI module must apply `id("securitychat.convention.screenshot")` and include
      `projects.common.coreTest` in its `jvmTest` dependencies.
- **App UI scenarios** tagged with `@Tag("ui")` must record a video. Pass a unique `videoName`
  to `runAppUiTest` for each scenario. Use `pauseForVideo` to keep important states visible.
  See [App UI tests](shared/src/jvmTest/README.md).

## Error handling

We use a multi-layered approach to handle and display errors, keeping the business logic separated
from the UI presentation:

- **Domain Errors:** Define feature-specific errors in the `{name}-domain` module (under
  `entity/errors`). They must inherit from `AppError`.
- **Detection in Model:** In `{name}-domain` `ModelImpl`, use `task { ... }` blocks. Throw custom
  errors when business rules are violated. `remo` will wrap them into `LceState.Error`.
- **UI Mapping:** In the `{name}-ui` module, create an error mapper (e.g.,
  `mapper/FeatureErrorMapper.kt`). It should map `Throwable` (including custom errors and
  `NetworkError`) to `UiError` using localized strings from `StringRes`.
- **ViewModel Orchestration:**
    - Observe the task's `jobFlow`.
    - Use `asLceState().map { it.toUiLceState(::featureErrorMapper) }`.
    - On `UiLceState.Error`, update the screen's `State` with an `AlertDialogDescriptor`.
- **Display:** The screen Composable observes the `alertDialogDescriptor` and shows the
  `AlertDialogComponent`.

## Code style

Code style is enforced by ktlint using [.editorconfig](.editorconfig), with the following additional
project conventions:

- **Class member order:** declare all properties (`val` / `var`), including overridden and delegated
  properties, at the top of the class body, before any methods. Do not interleave properties and
  methods.
- **Deferred initialization.** Do not use `lateinit`. Declare the property with an explicit nullable
  type and initialize it to `null`, for example `private var chatId: String? = null`.
- **Function order:** declare non-private functions before private functions in each class,
  interface, and file. Preserve the existing order within each group and append new functions
  to the end of their group.
- **Function bodies:** use an expression body only when the implementation fits on the same line
  as `=`. For a multiline implementation, use a block body with curly braces and an explicit
  `return` when the function returns a value.
- **Named arguments:** when calling a function with more than two arguments, specify the names of
  all arguments.
- **Constructor defaults** are allowed for data classes only when they represent state inside
  subclasses of `BaseModel`. Omit defaults for all other data classes (including screen states)
  and server request and response DTOs. Pass every argument explicitly, including `null` for
  nullable parameters.
- **Multiline `if`:** use curly braces around each branch when the `if` spans more than one line.
  Braces may be omitted only when the entire `if`, including its body, fits on one line.
- **Long-lived Flow subscriptions.** Use `onEach { ... }.launchIn(scope)` when starting a
  long-lived subscription in a coroutine scope. This keeps subsequent code from waiting for
  `collect` to complete inside the subscription coroutine.

## Comments

Add explanatory comments only when necessary. When added, they must use the `/** */` block form and
be
written in English only.

## Definition of Done

Before completing any task that changes code, tests, or build configuration, run
[`./scripts/verify.sh`](scripts/verify.sh) from the repository root. Documentation-only changes
are exempt.

The script runs JVM unit tests, screenshot comparisons, UI scenarios, the Android debug APK build,
and Kotlin compilation for the iOS simulator. Keep the Gradle invocations separate because
`checkScreenshots` changes the test filters for the entire invocation.

The script also runs build-logic tests when it detects uncommitted changes under `build-logic/`.
Use `./scripts/verify.sh --build-logic` if those changes are already committed.

- Fix failures caused by your changes and rerun verification after the final edits.
- Never disable tests, weaken assertions, or regenerate screenshot references just to pass a check.
- Report the result of each check in the final response. Explain any failure or skipped check.
- Only report full verification when all required checks pass.

## Build commands

Build behavior is controlled by Gradle properties (defaults from
[build-logic/src/main/kotlin/com/securitychat/gradle/ConventionBasePluginExtension.kt](build-logic/src/main/kotlin/com/securitychat/gradle/ConventionBasePluginExtension.kt)):

- `-PserverEnv=dev|prod` (default `dev`)
- `-PisDebug=true|false` (default `true`)
- `-PenableLogs=true|false` (default `true`)

Defaults are declared in [gradle.properties](gradle.properties); `-P` on the command line overrides
them. The values reach every target through BuildKonfig `defaultConfigs`, which generates into
commonMain (`common/log` for `ENABLE_LOGS`, `common/core-network` for `IS_DEBUG` and `baseHost`), so
no per-platform wiring is needed — only the Gradle invocation that produces the binary must carry
the properties.

```bash
# Release bundle, prod environment, no logs, no debug
./gradlew :androidApp:bundleRelease -PserverEnv=prod -PenableLogs=false -PisDebug=false

# Release APK, prod
./gradlew :androidApp:assembleRelease -PserverEnv=prod -PenableLogs=false -PisDebug=false

# Debug build for development, dev environment, with logs
./gradlew :androidApp:assembleDebug -PserverEnv=dev -PenableLogs=true -PisDebug=true
```

iOS targets are built from `iosApp` via Xcode. For fast Kotlin-side feedback without Xcode (catches
interop/compile errors), use:

```bash
# Compile the shared framework for the iOS simulator target
./gradlew :shared:compileKotlinIosSimulatorArm64
```

The JVM desktop app lives in `:shared` (Compose Desktop) and takes the properties directly, e.g.
`./gradlew :shared:run -PserverEnv=prod -PisDebug=false -PenableLogs=false`.

## iOS specifics

- **Entry point flow:** `iosApp/iosApp/iOSApp.swift` (`@main`, SwiftUI `WindowGroup`) →
  `ContentView.swift` (a `UIViewControllerRepresentable`) → `shared` `RootViewController.kt`
  `rootViewController()`, which returns the `ComposeUIViewController` hosting `RootContent`.
- **Edge-to-edge / safe area:** SwiftUI lays a `UIViewControllerRepresentable` *inside* the safe
  area by default, which crops the Compose content under the status bar / home indicator.
  `ContentView`
  must use `.ignoresSafeArea()` so Compose draws full-screen; insets are then handled inside Compose
  via `WindowInsets` (e.g. `Modifier.systemBarsPadding()`). New top-level screens must apply that
  padding themselves.
- **System bars:** per-platform appearance lives in `common/ui-kit` `theme/SystemBarsEffect.*.kt`
  (`expect`/`actual`, driven by the app theme from `AppTheme`). On Android it uses
  `enableEdgeToEdge`;
  on iOS the status bar style is set globally via `UIApplication.setStatusBarStyle`, which requires
  `UIViewControllerBasedStatusBarAppearance = false` in `iosApp/iosApp/Info.plist`.
- **Build parameters:** the `Compile Kotlin Framework` build phase passes `-PserverEnv`, `-PisDebug`
  and `-PenableLogs` to Gradle, taking their values from the user-defined settings `SERVER_ENV`,
  `IS_DEBUG` and `ENABLE_LOGS` in `iosApp/Configuration/Debug.xcconfig` and `Release.xcconfig`
  (attached as base configurations of the project). Change the environment of an Xcode build there,
  not in the shell script. Switching values invalidates the Gradle configuration cache and
  regenerates BuildKonfig, so the framework is rebuilt from scratch.
- **Kotlin/Native UIKit gotchas:** many `UIViewController` members (e.g. `preferredStatusBarStyle`)
  are `final` in the bindings and cannot be overridden by subclassing — prefer the global
  `UIApplication`/`UIWindow` APIs. Read-only Obj-C properties map to Kotlin `val`s; CGRect/struct
  interop needs `@OptIn(ExperimentalForeignApi::class)`.

## Do not

- Break layer boundaries between feature modules.
- Wire a new feature's navigation into existing modules as part of scaffolding it (separate task).
- Add dependencies outside the version catalog.
- Add a library without first checking its version.
