# Architecture

A **Kotlin Multiplatform** architecture for Android and iOS apps that share their business core and choose, per app,
how much of the presentation layer to share. This document describes the architecture only: module tiers, dependency
rules, data flow, testing and enforcement. What a concrete app does and how its features are built is specced
separately in `docs/features/<feature>/`.

The rules are illustrated with a generic **shop** example (section 3) so that they can be judged independently of any
one product.

---

## 1. Goals

- **One business core, two ways to consume it.** The same `core/*` and `service/*` modules back an app inside the
  Kotlin Multiplatform build and standalone native apps that use the core as a published SDK (section 14):

  | App | How it gets the core | Network, local, business logic | ViewModel | UI |
  |---|---|---|---|---|
  | `cmp/` | modules of the KMP build | shared | **shared** (KMP ViewModel) | **shared** (Compose Multiplatform) |
  | `native-android/` | published Android libraries (AAR) | shared | Android ViewModel | Jetpack Compose |
  | `native-ios/` | published XCFramework (local Swift Package) | shared | Swift `ObservableObject` | SwiftUI |

- **Scales with the team.** Modules follow the patterns large Android codebases use (Airbnb: feature + nav modules;
  Square: public / impl / fake; Slack: Features / Services / Libraries), so the structure holds as contexts and
  features grow (sources in section 15).
- **Rules are checked by the build, not by review.** A forbidden dependency or import fails the build (section 9).
- **Offline-first.** The local database is the single source of truth; the network only refreshes it.
- **Fast feedback.** Almost every test runs on the developer's machine (Android host tests), without an emulator or
  Xcode.

---

## 2. Repository layout

Everything lives on `main`, in directories:

```
build-logic/convention/   # tmdb.module (type from path + dependency rules), tmdb.detekt
architecture-test/        # Konsist rules for imports and packages (JVM only)
core/                     # Libraries tier
service/<context>/        # Services tier: domain, data, fake
cmp/                      # Compose Multiplatform app: designsystem, feature/*, app shells
native-android/           # Standalone Gradle project: native Android app on the published core
native-ios/               # Standalone Xcode project: native iOS app on the published core
docs/
```

- The Kotlin Multiplatform build (root `settings.gradle.kts`) contains the shared core and `cmp/` only. It
  never includes or references a `native-*` project.
- `cmp/` uses `core/` and `service/` as modules, so a change there is visible to it immediately.
- `native-android/` has its own settings, wrapper, version catalog and Detekt config. It reaches the core only
  through the libraries published to `build/maven-repo` (section 14), so it sees a core change after the core is
  published again.
- `native-ios/` has its own committed Xcode project. It reaches the core only through the Swift Package
  `build/swift-package/TmdbCore` (section 14), so it also sees a core change after the core is published again.
- `native-*` never depends on `cmp/`, and the shared core never depends on an app.
- An app directory is created when its first screen is built.

---

## 3. Worked example: a shop

A small shopping app, chosen because it exercises every rule in this document:

| Tier | Module | Role in the example |
|---|---|---|
| Libraries | `core:model` | `ProductId`, `Money`: used by two contexts and by an `api` module |
| Services | `service/catalog/{domain,data,fake}` | Products, categories, search. Remote + cached |
| | `service/cart/{domain,data,fake}` | Cart lines. Local only |
| | `service/account/{domain,data}` | Signed-in user, preferences (encrypted settings) |
| | `service/checkout/domain` | Combines cart, catalog and account (see 5.3 rule 4) |
| Features | `feature/product-list/impl` | Browse and search products |
| | `feature/product-details/{api,impl}` | One product; navigated to from the list |
| | `feature/cart/{api,impl}` | Cart screen; exposes `CartBadge` and `AddToCartButton` entries used inside other screens |

How the example uses each rule:

| Rule | In the shop |
|---|---|
| Shared kernel (6.1) | `ProductId` lives in `core:model` because `catalog`, `cart` and `product-details/api` all need it. `Category` stays in `catalog/domain`. |
| `domain → domain` (5.3) | `cart/domain → catalog/domain`: a cart line shows the current price and stock. `catalog/domain` depends on no other domain, so the chain is one level. |
| Three or more domains | Checkout needs cart, catalog and account, so it gets its own context `service/checkout/domain` instead of a third dependency from `cart`. |
| Use cases (6.2) | `ObserveCart` would only forward, so the ViewModel calls `CartRepository.observe()` directly. `AddToCart` checks stock and quantity limits, so it is a use case. `CalculateCartTotal` applies discounts, so it is a use case. |
| Repository surface (6.2) | `CatalogRepository` exposes `observeProducts`, `refresh`, `search`. `upsertProducts` stays inside `catalog/data`. |
| Offline-first (7) | Product lists are read from the database and refreshed by TTL; the cart is local only and works offline. |
| Feature to feature (5.4) | `PriceTag` (stateless, used by list and details) goes to the design system. The cart badge on the details screen and the `AddToCartButton` inside each product-list row both come from `feature/cart/api`. |
| Navigation | `product-list/impl` navigates through `product-details/api` (`ProductDetailsRoute(productId: ProductId)`), never through `product-details/impl`. |
| Fakes (8) | `FakeCatalogRepository` and `CatalogRepositoryContract` in `catalog/fake`; `CatalogRepositoryImplTest` and `FakeCatalogRepositoryTest` both extend the contract. |

---

## 4. Targets

All shared modules target `androidTarget`, `iosArm64` and `iosSimulatorArm64`. There is no JVM or desktop target:
the product ships on Android and iOS only.

Fast unit tests run as **Android host tests** (section 8): they run on the developer's JVM, without an emulator.

---

## 5. Modules

### 5.1 Tiers

| Tier | Directory | Contains |
|---|---|---|
| Libraries | `core/` | Infrastructure and a small shared kernel; no business features |
| Services | `service/<context>/` | One business capability (bounded context): `domain`, `data`, `fake` |
| Features | `cmp/feature/<feature>/` | Screens: `impl` (ViewModel + screen) and, when needed, `api` |

`core:di` and each app shell are the **composition roots**: the only modules that see every implementation.

```
core/
├── common/      # AppResult, AppError, DispatcherProvider
├── model/       # Shared kernel: IDs and models used by two or more contexts
├── network/     # HTTP client factory, auth, error mapping (no endpoints)
├── database/    # SQLDelight driver factory (expect/actual), passphrase handling; no tables
├── datastore/   # DataStore KMP with an encrypted serializer
├── security/    # Master key: Android Keystore / iOS Keychain; AES-GCM
├── testing/     # Test dispatchers
├── di/          # initKoin(); collects the Koin module of every service/*/data
└── ios/         # iOS entry point SharedCore; builds the TmdbCore XCFramework
service/<context>/
├── domain/      # Models, repository interfaces, use cases
├── data/        # Repository implementations, endpoints + DTOs, mappers, queries, refresh policy, Koin module
└── fake/        # In-memory repository fakes + repository contract tests
```

Layout of one context (shop `catalog`):

```
service/catalog/
├── domain/src/commonMain/kotlin/<root>/service/catalog/domain/
│   ├── model/        Product.kt, Category.kt
│   ├── CatalogRepository.kt
│   └── usecase/      SearchProducts.kt
├── data/src/
│   ├── commonMain/kotlin/<root>/service/catalog/data/
│   │   ├── remote/   CatalogApi.kt, dto/
│   │   ├── local/    CatalogLocalDataSource.kt
│   │   ├── mapper/   ProductMapper.kt
│   │   ├── RefreshPolicy.kt
│   │   ├── CatalogRepositoryImpl.kt
│   │   └── di/CatalogDataModule.kt
│   └── androidHostTest/  CatalogRepositoryImplTest.kt (extends the contract), resources/fixtures/*.json
└── fake/src/
    ├── commonMain/kotlin/<root>/service/catalog/fake/
    │   ├── FakeCatalogRepository.kt
    │   └── CatalogRepositoryContract.kt
    └── androidHostTest/  FakeCatalogRepositoryTest.kt (extends the contract)
```

Gradle paths, accessors and packages follow the directory: `service/catalog/domain` → `:service:catalog:domain` →
`projects.service.catalog.domain` → package `<root>.service.catalog.domain`, where `<root>` is
`com.banhmilabs.tmdb`. Several modules share a leaf name (`domain`, `data`, `impl`), so the convention plugin gives each
a unique name from its path so Kotlin/Native klibs don't clash.

The **public API of the shared core** is the set of `service/*/domain` modules. Apps never see `data`, `network` or
`database`.

### 5.2 Module types

| Path | Type | Contains |
|---|---|---|
| `core/common`, `core/model` | kernel | Technical primitives; models shared by two or more contexts |
| `core/network`, `core/database`, `core/datastore` | infra | Infrastructure, `expect`/`actual` |
| `core/security` | infra (security) | Bottom layer of the infrastructure: master key, encryption, database passphrases; used by the other infra modules and by `data` |
| `core/testing` | testing | Shared test utilities |
| `core/di` | root | Wiring of the shared core (`initKoin()`) |
| `core/ios` | ios-sdk | `SharedCore` (start, repositories); exports its `api` dependencies (kernel, service domains) in the XCFramework |
| `cmp/composeApp` | root (app) | `App()`, navigation graph, Koin modules of the features; KMP library that also builds the iOS framework |
| `cmp/androidApp` | root (android-app) | Android application: `Application`, `Activity`, Koin start |
| `service/<ctx>/domain` | domain | Context models, repository interfaces, use cases |
| `service/<ctx>/data` | data | Repository implementations, endpoints + DTOs, mappers, queries, Koin module |
| `service/<ctx>/fake` | fake | In-memory repository fakes + the repository contract test |
| `cmp/designsystem` | designsystem | Theme and design tokens (Material 3 color scheme, typography, shapes, `TmdbSpacing`, `TmdbSize`), stateless components used by two or more features, image loading, string resources |
| `…/feature/<x>/api` | api | Route, Args, Result; entry interfaces (for example a `@Composable` entry) when another feature needs this feature's UI |
| `…/feature/<x>/impl` | impl | ViewModel, screen, implementations of the feature's entries |

### 5.3 Dependency rules

```mermaid
graph TD
  ROOT[app shell + core:di] --> IMPL[feature/x/impl]
  ROOT --> DATA[service/ctx/data]
  IMPL --> API[feature/y/api]
  IMPL --> DOMAIN[service/ctx/domain]
  IMPL --> DS[designsystem]
  DOMAIN -.->|one level, registered| DOMAIN2[service/other/domain]
  DATA --> DOMAIN
  FAKE[service/ctx/fake] --> DOMAIN
  DOMAIN --> KERNEL[core:common + core:model]
  DATA --> INFRA[core:network / database / datastore]
  INFRA --> SECURITY[core:security]
  API --> MODEL[core:model]
  DS --> MODEL
```

Allowed dependencies (everything not listed is forbidden; "infra" includes `core:security`, the layer under the
other infra modules):

| Type | May depend on |
|---|---|
| kernel | nothing |
| infra (`network`, `database`, `datastore`) | kernel, `core:security` |
| security | kernel |
| designsystem | `core:model` |
| domain | kernel, another context's `domain` (one level, see below) |
| data | its own context's `domain`, kernel, infra |
| fake | its own context's `domain`, kernel |
| api | `core:model` |
| impl | its own and other features' `api` in the same app, `service/*/domain`, its app's designsystem, kernel |
| testing | kernel |
| root | everything in its app and the shared core |
| ios-sdk | everything in the shared core; no module depends on it |
| test source sets | additionally `service/*/fake`, `core:testing` |

Forbidden in particular: `impl → impl`, `impl → data`, `impl → infra`, `data → data`, `fake → data`, `domain → data` /
`fake`, `fake` outside test source sets (or a demo app), anything → `core:ios`, and anything from the shared core
to an app.

**`domain → domain`:**

1. Only to another context's `domain`, never to its `data` or `fake`.
2. One level only: a `domain` that another context depends on depends on no other `domain`.
3. Every pair is registered in `DependencyRules.domainAllowlist` with its reason. Current pairs:
   `title → favorites` (home lists carry the favorite flag).
4. When one context would depend on three or more other domains, the combining logic moves to its own context (shop:
   `service/checkout/domain`).

`domain` and `core:model` import no frameworks (HTTP client, SQLDelight, Compose, `androidx.`, Koin, `android.`,
`platform.`). `api` imports none either, except the Compose runtime (`androidx.compose.runtime`) and
`androidx.compose.ui.Modifier` for `@Composable` entry interfaces. `api` holds only contracts: its classes are data
classes or enums (routes, args, results), its objects are data objects, and its `@Composable` functions are abstract
interface members; small route builders such as `TitleId.toDetailsRoute()` are allowed.

### 5.4 When feature A needs something from feature B

Never `impl → impl`. By what A needs:

1. Open B's screen: B's route from its `api` module (below).
2. Data or logic: use `service/*/domain` directly.
3. A stateless component: move it to the app's designsystem.
4. A stateful component owned by B, wherever it sits in A (a section of A's screen or a badge on every row): declare
   an entry interface in B's `api` next to the route, implement it in `B/impl` and bind it with Koin. A's stateful screen gets the entry from Koin and passes it to its stateless `Content` as a `@Composable`
   lambda, so previews and UI tests need no Koin. `api` holds only routes and interfaces; the implementation, its
   ViewModel and its `domain` stay in `B/impl`, so a feature that only navigates to B doesn't depend on B's `domain`.
   Example: Home shows the favorites section through `FavoritesSectionEntry` (`cmp/feature/favorites/api`), which
   `favorites/impl` implements with its own ViewModel and binds in `favoritesModule`. The entry takes
   `onNavigate` and a `Modifier` and draws nothing when it has nothing to show, so the host spaces it with the
   modifier.

Navigation between features goes through the target feature's `api` module. The source ViewModel builds the
target's route from that module (`title.id.toDetailsRoute()`, `FavoritesRoute`) and emits a `Navigate(route)` effect;
its screen forwards it through `onNavigate: (Any) -> Unit`. The app shell builds the navigation graph, passes
`navController.navigate` to every screen, and keeps the special back-stack rules (for example removing onboarding
once it is finished).

### 5.5 Creating modules on demand

The target structure is fixed, but a module is created only when it is needed:

| Module | Create when |
|---|---|
| A service context | It has its own repository; until then the capability stays in the nearest context |
| `service/<ctx>/fake` | Tests or a demo of another module need that context's fake repository |
| `feature/<x>/api` | Another feature navigates to this feature or needs one of its entries (5.4 rule 4); until then the route lives in `impl` |
| `cmp/designsystem` | The first stateless component is used by two features |
| An app directory | Its first screen is built |
| A per-feature demo app | Building the full app slows down feature development |

---

## 6. Models and use cases

### 6.1 Where a model lives

A model goes in `core:model` only when **two or more contexts** need it, or an `api` module does. Modules of
the same context and features that reach it through a `domain` don't count. Everything else stays in its context's
`domain`. Keep `core:model` small: IDs and value types first, full models only when unavoidable.

### 6.2 Use cases and repositories

- **Use cases are optional.** A ViewModel may call a repository interface directly when it only forwards
  (`observe…`, `refresh…`, `toggle…`). Create a use case only when it:
  1. combines two or more repositories,
  2. applies business rules (filtering, sorting, merging, validation, aggregating refresh errors),
  3. shapes data for a screen that both platforms need, or
  4. is reused by two or more features.

  Reason: in the native apps the ViewModel exists per platform (Kotlin on Android, Swift on iOS), so logic outside
  the core is written twice.
- A use case is a class with `operator fun invoke`, with no interface. Never create a use case that only forwards.
- Repository interfaces expose only what consumers need (`observe`, `refresh`, `toggle`, `set`). Internal operations
  such as `upsert` stay in `data`.
- Time comes from an injected `kotlin.time.Clock`; dispatchers from `DispatcherProvider`.

---

## 7. Data flow (offline-first)

```
UI ◄── ViewModel ◄── (UseCase) ◄── Repository.observe()  ◄── local database (single source of truth)
                                   Repository.refresh() ──► network ──► upsert into the database
```

- **Reads** always come from the database as a `Flow`. The network never feeds the UI directly; data that must be
  fetched on demand (search) is upserted first and then observed.
- **Refresh** is stale-while-revalidate: each cached set stores `fetchedAt`, and a refresh runs when it is older than
  its TTL or the user asks for it. TTLs are set per data type by the context's `RefreshPolicy`.
- **Local-only data** (shop: the cart) has no `refresh` and works fully offline.
- **Errors** map to `AppError` (Network, Unauthorized, NotFound, Unknown) inside `AppResult`. An error never clears
  cached data.
- **Locale-dependent content** is cached per locale; the cache key includes the locale.
- **Connectivity** is observed per platform behind an `expect`/`actual` interface; the UI keeps showing cached
  content while offline.
- **Schema ownership:** each context's `data` module owns its own SQLDelight database (its `.sq` files and database
  file); `core:database` provides only the driver factory. A context reads another context's data through that
  context's `domain`, never through a SQL join, so `data → data` stays impossible even at the schema level.

---

## 8. Testing strategy

| Level | Tools | Source set |
|---|---|---|
| Domain and data unit tests | `kotlin.test`, Turbine, Kotest assertions, service fakes, private stubs | `androidHostTest` (default) |
| Pure multiplatform logic that should also run on Kotlin/Native | `kotlin.test`, Turbine, Kotest assertions, service fakes | `commonTest` (allowed; Android host, device, iOS simulator) |
| Network | HTTP client mock engine + fixture JSON (each `data` module's test resources) | `androidHostTest` |
| Database | SQLDelight in-memory driver, real database, not mocked | `androidHostTest` |
| Encrypted storage on the host | A private stub cipher that returns its input; the real cipher is never called on the host | `androidHostTest` |
| Platform code (`actual`) | Android: device tests (real Keystore). iOS: `kotlin.test`, no mocks; the Keychain path through the `native-ios` tests | `androidDeviceTest` / `iosTest`, local |
| Repository fakes | Contract test shared by `data` and `fake` | `androidHostTest` |
| Shared ViewModels (`cmp/`) | `kotlinx-coroutines-test`, Turbine, service fakes | `androidHostTest` |
| Compose UI (`cmp/`) | Checked manually on device and simulator | — |
| Native Android (`native-android/`) | JUnit 4 ViewModel tests against the published domain API with the published service fakes; UI checked manually on device | JVM, run locally |
| Native iOS (`native-ios/`) | XCTest: ViewModels against small Swift protocols with Swift test doubles; the adapters over `SharedCore` in the app's test host against the real shared core (Swift can't implement a Kotlin `Flow`); UI checked manually on the simulator | simulator, run locally |
| Architecture | Konsist | JVM |
| Coverage and static analysis | Kover (80% line on `domain` and `data`), Detekt | CI |

Rules:

- **`androidHostTest` is the default** for unit tests: Android host tests run on the developer's JVM and on CI, are
  fast. They never reach the real Keystore or Keychain: code that needs a cipher gets a stub cipher that returns
  its input.
- **`commonTest` only when it pays off.** A test goes there when the code under test runs on iOS, touches something
  Kotlin/Native can run differently from the JVM (file I/O, encryption, number/date/string formatting, concurrency
  and `Flow` timing, a platform driver), and the test needs no JVM-only API. Pure logic and fakes stay in
  `androidHostTest`. A JVM-bound suite with a real iOS risk (SQLDelight native driver + SQLCipher) gets a small
  targeted `iosTest` instead of moving. `commonTest` tests run on the Android host (so on CI), in Android device
  tests and on the iOS simulator, so each one also slows device tests.
- **Test doubles across modules are the service fakes.** Each `service/<ctx>/fake` holds an in-memory, controllable
  fake per repository interface. ViewModel and use case tests run the real use cases on top of a fake repository.
- **Fakes are kept honest by contract tests.** An abstract `<Repository>Contract` in the `fake` module describes the
  behavior; both `<Repository>ImplTest` (in `data`) and `Fake<Repository>Test` (in `fake`) extend it.
- **No mocking library.** Inside a module, tests use the real collaborator; when it is platform-bound or a test must
  inject a failure, a small `private` stub in the test class stands in (a pass-through cipher, a `DataStore` that
  fails to read). Commands are checked through state or the fake's recorded calls, not by verifying calls.
- The HTTP mock engine and the in-memory database driver are test engines, not fakes; the database and HTTP client
  are never mocked.
- **Platform code is tested on its platform**, locally: Android `actual` code with device tests (`androidDeviceTest`,
  for example the real Keystore cipher), iOS `actual` code on the simulator with `kotlin.test`. Kotlin iOS tests run
  without an app bundle, so they can't reach the Keychain; that path is covered by the `native-ios` Swift tests in the
  app's test host. No test doubles there.

---

## 9. Enforcement

| Rule | Checked by |
|---|---|
| Module type from path; unknown paths rejected | `tmdb.module` (`moduleTypeOf` in `build-logic`) |
| Allowed dependencies (5.3 table), the `domain → domain` allowlist and its one-level depth | `tmdb.module` (`DependencyRules`): a forbidden `project(...)` dependency fails configuration with `Rule: <from> -> <to>: …` |
| No framework imports; package matches the path; import rules; feature `api` holds only contracts | Konsist (`architecture-test`) |
| Unique module names per path | `tmdb.module` sets `group` from the path |

Every shared module applies only `alias(libs.plugins.tmdb.module)`; KMP targets, Detekt and (for `domain` / `data`)
Kover come from its type. The rule table and type parsing have unit tests in `build-logic`.

Module paths recognised by `moduleTypeOf`: `:core:<name>`, `:service:<ctx>:domain|data|fake`,
`:cmp:designsystem`, `:cmp:composeApp`, `:cmp:androidApp` and
`:cmp:feature:<x>:api|impl`. The shared core (`core/`, `service/`) never depends on an app.

`tmdb.module` configures `cmp/`: `composeApp` as a KMP library with the iOS framework, `androidApp` as an Android
application, Compose Multiplatform on its `designsystem`, `impl` and `composeApp` modules, and on `api` modules only
the Compose compiler with the Compose runtime and UI (for entry interfaces).

The standalone `native-*` projects are outside the KMP build, so neither `tmdb.module` nor Konsist checks them. Their
boundary is the published API: they compile only against what the core publishes. Each runs its own Detekt and unit
tests.

---

## 10. Security

- **Secrets** (API tokens) never live in source or committed files: a git-ignored `secrets.properties` locally,
  CI secrets on CI. At build time they are injected obfuscated (XOR with a per-build salt), never as a plaintext
  string. Any key shipped in a client can still be extracted; the real fix is a backend proxy that keeps it
  server-side.
- **Network hardening:** HTTPS only, no request or response body logging in release builds. Certificate pinning only
  for hosts the project controls, or against CA keys with backup pins; pinning a third-party leaf certificate breaks
  the app when that party rotates it.
- **Encrypted settings:** `core:security` provides AES-256-GCM with a per-device master key: on Android a
  non-exportable Android Keystore key used through `javax.crypto` (the key never leaves the Keystore); on iOS a key in
  the Keychain with `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, through `cryptography-kotlin`. `core:datastore` stores `@Serializable` values as JSON encrypted with it. If the key is
  lost (backup restore, device reset), decryption fails and the store is reset to defaults instead of crashing. `EncryptedSharedPreferences` is not used (deprecated).
- **Database encryption:** each `service/*/data` passes `DatabaseKeys.passphrase(name)` (`core:security`) to
  `DatabaseDriverFactory.create`. The passphrase is an envelope key: 32 random bytes per database, encrypted with the
  `"database"` master key (Keystore / Keychain) and kept in `noBackupFilesDir` on Android and in
  `Application Support/database-keys` on iOS. Both platforms open the database with SQLCipher 4 (Android:
  `sqlcipher-android`; iOS: the official dynamic `SQLCipher.xcframework`, linked in place of the system sqlite3 and
  shipped to apps through Swift Package Manager). A file that is "not a database" for that key (an unencrypted
  database from an earlier version, or a lost key) is deleted and created again, while other open errors are thrown.
  `data` modules open their database lazily, on the first query on the IO dispatcher, so key access and SQLCipher's
  key derivation never run on the main thread or during Koin start-up.
- **Backups:** databases and their keys are never in OS backups, since a database restored without its key can't be
  opened. Each Android app's backup rules (`res/xml/data_extraction_rules.xml` for Android 12+,
  `res/xml/backup_rules.xml` for older versions) exclude the whole `database` domain from cloud backup and
  device-to-device transfer; keys are already in `noBackupFilesDir`. On iOS, `excludeFromBackup` (`core:security`)
  marks `Application Support/databases` (on every `DatabaseDriverFactory.create`) and
  `Application Support/database-keys` excluded from iCloud and Finder backups. Settings are backed up as before.

---

## 11. Presentation per app

### `cmp/`: share everything

```
cmp/
├── designsystem/         # Theme, typography, stateless components, image loading, Compose resources
├── feature/<x>/{api,impl}/
├── composeApp/           # App(), type-safe navigation graph, feature Koin modules, MainViewController()
├── androidApp/           # Activity, Application
├── iosApp/               # Hosts ComposeUIViewController only
```

ViewModels use androidx.lifecycle KMP and follow MVI:

- **State**: an immutable `data class <Feature>UiState`, exposed as `StateFlow` (`state`).
- **Intent**: a `sealed interface <Feature>Intent` of user actions, handled by a single `fun onIntent(intent)`.
- **Effect**: a `sealed interface <Feature>Effect` of one-off events such as navigation, exposed as a `Flow` (`effects`)
  backed by a buffered `Channel`.

The stateful `<Feature>Screen(callbacks, viewModel = koinViewModel())` collects `state` and `effects`: a
navigation effect to another feature is `Navigate(route)` and goes to `onNavigate`, other effects (back, open a URL)
go to their own callbacks or are handled in the screen. It draws the stateless `<Feature>Content(state, onIntent)`, which UI tests
and previews use without Koin. The navigation entry only declares the destination and calls `<Feature>Screen`. There is no shared MVI base class until a second
feature needs one. Reference: `cmp/feature/onboarding/impl`.

Packages inside a feature `impl` module are organized by screen, not by layer; the module is already the feature and
layer boundary. Only `navigation/` and `di/` are fixed packages:

```
feature/<x>/impl/src/commonMain/kotlin/<root>/cmp/feature/<x>/impl/
├── navigation/                   NavGraphBuilder.<x>Screen(callbacks); <X>Route here only until an api module exists
├── di/                           Koin module (public)
├── <X>Contract.kt                <X>UiState, <X>Intent, <X>Effect
├── <X>ViewModel.kt
├── <X>Screen.kt                  <X>Screen (stateful) + <X>Content (stateless); design values private here
└── component/                    composables and helpers used only by this feature
```

A feature with two or more screens gets one package per screen (`list/`, `detail/`), each with its own contract,
ViewModel, screen and `component/`. Tests mirror the packages.

### `native-android/`: standalone Android app

```
native-android/
├── settings.gradle.kts   # repositories: build/maven-repo (group com.banhmilabs.tmdb only), google, mavenCentral
├── gradle/libs.versions.toml, gradlew, config/detekt/
└── app/                  # Application (initKoin), Activity, NavHost, screens; theme in the designsystem package
```

- One `:app` module to start; designsystem and feature modules are split out when a second feature needs them.
- Dependencies are the published root coordinates `com.banhmilabs.tmdb:core-di` (Koin start-up, brings the data
  layer at runtime) and `com.banhmilabs.tmdb:service-<ctx>-domain` (repository interfaces, use cases, models);
  unit tests add `com.banhmilabs.tmdb:service-<ctx>-fake`. Gradle metadata selects the Android variant.
- ViewModels and UI are Android-only (Android ViewModel, Jetpack Compose). The feature rules are the same as in
  `cmp/`: a screen reads repositories through `domain`, never through `data`.
- Workflow: `./gradlew publishSharedCore` at the root, then build in `native-android/` (its `README.md`).

### `native-ios/`: standalone iOS app

```
native-ios/
├── TmdbNative.xcodeproj  # committed; file-system synchronized groups, shared scheme TmdbNative
├── TmdbNative/           # App (starts the shared core), views, Theme, Info.plist, assets
└── TmdbNativeTests/      # XCTest, hosted by the app
```

- One app target to start; feature folders are split out when a second feature needs them.
- Dependency: the local package `../build/swift-package/TmdbCore`, product `TmdbCore`. It links exactly one Kotlin
  umbrella framework (to avoid duplicating the Kotlin runtime and types), which exports the kernel and the
  `service/*/domain` modules.
- Start-up: `SharedCore.shared.start()` in the `App` init. Repositories come from `SharedCore`'s accessors; Swift
  never sees Koin.
- Interop (SKIE): `Flow<T>` becomes `SkieSwiftFlow<T>`, an `AsyncSequence` read with `for await`; `suspend` becomes
  `async throws`; sealed types get `onEnum(of:)` for an exhaustive `switch`.
- ViewModels are `@MainActor` `ObservableObject`s with `@Published` state, held with `@StateObject` (iOS 16; no
  `@Observable`, which needs iOS 17). They depend on small Swift protocols, which adapters implement over
  `SharedCore`'s repositories. The feature rules are the same as in the other apps.
- Workflow: `./gradlew publishSharedCore` at the root, then build in `native-ios/` (its `README.md`).

### Localization

| Layer | Strings |
|---|---|
| Remote content | Locale sent to the API, cached per locale |
| `cmp/` UI | Compose Multiplatform resources |
| `native-android/` UI | Android resources |
| `native-ios/` UI | String Catalog |

---

## 12. Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.x (K2), Swift 6 |
| UI | Compose Multiplatform (`cmp/`); Jetpack Compose (`native-android/`); SwiftUI (`native-ios/`) |
| Navigation | Navigation Compose (type-safe); SwiftUI `NavigationStack` |
| DI | Koin |
| Networking | Ktor Client, kotlinx.serialization |
| Database | SQLDelight (SQLCipher planned) |
| Settings | DataStore KMP + AES-GCM (Android Keystore; `cryptography-kotlin` on iOS) |
| Images | Coil 3 (Compose); a disk-caching image library on SwiftUI |
| iOS interop | SKIE (in the `TmdbCore` XCFramework) |
| Testing | Android host tests with `kotlin.test`, Turbine, Kotest assertions, service fakes; Android device tests; Konsist; Kover |
| Build | Gradle version catalog, convention plugins in `build-logic` |

---

## 13. CI

CI runs on `main` and on pull requests to it, on Ubuntu, for the KMP build: static analysis, Android host tests,
coverage and architecture tests.

```bash
./gradlew detekt testAndroidHostTest koverVerify :architecture-test:test
```

Android and iOS targets, the app builds and platform tests run locally:

```bash
# Compile every target (needs macOS + Xcode)
./gradlew assemble
```

The standalone `native-android/` is not built on CI. It is built and checked locally:

```bash
./gradlew publishSharedCore
cd native-android && ./gradlew :app:assembleDebug :app:detekt :app:testDebugUnitTest
```

The standalone `native-ios/` is not built on CI either. It is built and tested locally (macOS + Xcode):

```bash
./gradlew publishSharedCore
cd native-ios
xcodebuild -project TmdbNative.xcodeproj -scheme TmdbNative -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
xcodebuild -project TmdbNative.xcodeproj -scheme TmdbNative -destination 'platform=iOS Simulator,name=iPhone 17' test
```

---

## 14. Publishing the shared core

The KMP build publishes the shared core so that standalone apps can use it like any SDK.

- **What:** every production module of `core/` and `service/` that has code, plus the `service/*/fake` test doubles
  (for consumers' unit tests). Never `core:testing` or app modules. Each module publishes all its Kotlin Multiplatform publications: the root Gradle metadata module,
  Android (AAR) and the iOS klibs (macOS + Xcode).
- **Coordinates:** `com.banhmilabs.tmdb:<path-with-dashes>:0.1.0-SNAPSHOT`, for example `core-di` and
  `service-settings-domain`, with the platform suffixes `-android`, `-iosarm64` and `-iossimulatorarm64`. The POM and Gradle
  metadata name inter-module dependencies with the same coordinates, so a consumer declares only what it uses.
- **Where:** the git-ignored Maven repository `build/maven-repo` at the repo root, written by
  `./gradlew publishSharedCore`. Publishing again at the same SNAPSHOT version replaces the artifacts.
- **Consumer:** declares `maven("../build/maven-repo")` restricted to the group `com.banhmilabs.tmdb`, and excludes
  that group from the remote repositories. A build before publishing then fails with a clear "Could not find
  com.banhmilabs.tmdb:…". It depends on the root coordinates; Gradle metadata picks the platform variant.
- **iOS:** on macOS, `publishSharedCore` also builds `core:ios` into a dynamic release XCFramework `TmdbCore`
  (`iosArm64`, `iosSimulatorArm64`, with SKIE) and writes it with a generated `Package.swift` (iOS major version from
  the catalog) to the git-ignored `build/swift-package/TmdbCore`. `core:ios` is not published to Maven. A consumer
  adds the folder as a local Swift Package; a build before publishing fails with "the package … cannot be accessed".
- Set up by `tmdb.module` (`build-logic/.../buildlogic/Publishing.kt`, `IosSdk.kt` for iOS).

---

## 15. References

The module tiers follow how large Android codebases are modularized (section 1).

| Source | What this architecture takes from it |
|---|---|
| Airbnb, [Introducing Trio, Part II](https://medium.com/p/fe836013a798) | A `feat` module per feature plus a small `nav` module; features never depend on each other (`cmp/feature/<x>/{api,impl}`) |
| Ben Schwab (Airbnb), [Scaling your Android app with modularization](https://www.slideshare.net/slideshow/scaling-your-android-app-with-modularization/189450767) | Feature and nav modules at scale |
| Square, [Isolated Development (DPE Summit 2022)](https://dpe.org/files/sessions/2022/DPESummit_Isolated_Development.pdf) | `public` / `impl` / `fake` modules per unit (`service/<ctx>/{domain,data,fake}`) |
| Ralf Wondratschek (Square), [Android at Scale @Square](https://speakerdeck.com/vrallev/android-at-scale-at-square) | Layers hide implementation details; modules for build speed and isolation |
| Cash App, [Android Architecture for the Rocketship, Part 1: Modularisation](https://code.cash.app/android-architecture-for-the-rocketship-part1-modularisation) | Fake implementations of each module's public API for tests |
| Slack, [Stabilize, Modularize, Modernize: Scaling Slack's Mobile Codebases, Part 2](https://slack.engineering/stabilize-modularize-modernize-scaling-slacks-mobile-codebases-2/) | Features / Services / Libraries tiers (`cmp/feature`, `service/`, `core/`) |
| Slack, [Part 1](https://slack.engineering/stabilize-modularize-modernize-scaling-slacks-mobile-codebases/) and [Modernization](https://slack.engineering/scaling-slacks-mobile-codebases-modernization/) | Context for the modularization effort |
| Android Developers, [Common modularization patterns](https://developer.android.com/topic/modularization/patterns) | Official guidance on feature, data and common modules |
| Android Developers, [Modularize navigation code](https://developer.android.com/guide/navigation/navigation-3/modularize) | `api` / `impl` split for navigation keys (section 5.4) |
