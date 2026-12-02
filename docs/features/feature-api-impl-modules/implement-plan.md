# Plan: Feature modules api and impl

Requirement: [task.md](task.md)
Status: Done

## Summary
Feature modules in `cmp/` move to the standard `api` / `impl` names. Build logic first gets two feature kinds,
`API` and `IMPL`: `NAV` is removed and `UI` is renamed. Then the six modules are moved with `git mv`, their
packages are rewritten (`Res` included), and the Konsist rules are updated. The framework ban moves from `nav` to
`api`, with `androidx.compose.runtime` allowed. The living docs are updated last. The app's behavior does not
change; only names, paths and packages do.

## Decisions
- Start on a new branch from `main` after PR 67 (`merge-feature-entry-rules`) is merged — from task.md
  Constraints; stacking on PR 67 or committing into it was rejected.
- `ModuleKind.UI` → `IMPL`; `ModuleKind.NAV` is removed and `API` is kept. `FEATURE_KINDS` = `api`, `impl` only, so
  `:cmp:feature:<x>:ui` / `:nav` return `null` and fail with "Unknown module type" (AC-4). No special message for
  the old names (user's choice; a "use impl instead of ui" hint was rejected).
- Koin modules lose the layer word: `homeUiModule` → `homeModule` (file `HomeModule.kt`), likewise
  `onboardingModule`, `favoritesModule`, `titleDetailsModule` (user's choice; `homeImplModule` and keeping
  `homeUiModule` were rejected).
- The Konsist framework rule splits into two tests: `model and domain use no frameworks` (unchanged list) and
  `feature api uses no frameworks but the Compose runtime` (same list, an import starting with
  `androidx.compose.runtime.` passes). This keeps one exception in one place rather than adding a path
  condition to the shared test.
- Completed specs in `docs/features/*` are not edited (task.md out of scope). Section 15 references in
  `docs/architecture.md` that describe the sources (Airbnb's `nav`) keep the source's wording, but the mapping to this
  repo uses `{api,impl}`.
- Old untracked `build/` directories left at `cmp/feature/<x>/ui|nav` after `git mv` are deleted, so the old
  directories disappear (AC-1, EC-3). They hold only generated outputs.

## Reuse
| Need | Existing component | Location |
|---|---|---|
| Module type from path | `moduleTypeOf`, `FEATURE_KINDS` | `build-logic/convention/src/main/kotlin/com/banhmilabs/tmdb/buildlogic/ModuleType.kt` |
| Dependency table and `Rule:` messages | `DependencyRules.violation`, `ruleFor` | `build-logic/.../buildlogic/DependencyRules.kt` |
| Compose setup per kind | `configureComposeMultiplatform()` call | `build-logic/convention/src/main/kotlin/ModuleConventionPlugin.kt:53` |
| Namespace and `Res` package from path | `derivedNamespace()`, `packageOfResClass` | `build-logic/.../buildlogic/Compose.kt:17` (no change; follows the path) |
| Konsist file selection and import helpers | `filesMatching`, `importsAnyOf`, `packageOf` | `architecture-test/src/test/kotlin/com/banhmilabs/tmdb/architecture/ModulePaths.kt` |
| Package-matches-path rule | `PackageRulesTest` | `architecture-test/.../PackageRulesTest.kt` (no change; covers new paths automatically) |

## Changes overview
| Module | Files (new / modified) | Why |
|---|---|---|
| `build-logic/convention` | `ModuleType.kt`, `DependencyRules.kt`, `ModuleConventionPlugin.kt` (modify); tests `ModuleTypeTest.kt`, `DependencyRulesTest.kt`, `PublishingTest.kt` (modify) | Kinds `API` / `IMPL` only (AC-3, AC-4) |
| root | `settings.gradle.kts` (modify) | New module paths (AC-1) |
| `cmp/feature/onboarding/ui` → `impl` | all sources moved; package `…onboarding.impl`; `OnboardingUiModule.kt` → `OnboardingModule.kt` | Rename (AC-1, AC-2) |
| `cmp/feature/home/ui` → `impl` | all sources moved; `build.gradle.kts` accessors `…favorites.api`, `…titleDetails.api`; `HomeUiModule.kt` → `HomeModule.kt` | Rename |
| `cmp/feature/favorites/nav` → `api` | `FavoritesRoute` file moved; package `…favorites.api` | Rename |
| `cmp/feature/favorites/ui` → `impl` | all sources moved; accessors to `api`; `FavoritesUiModule.kt` → `FavoritesModule.kt` | Rename |
| `cmp/feature/title-details/nav` → `api` | route + `TitleDetailsRouteTest` moved; package `…titledetails.api` | Rename |
| `cmp/feature/title-details/ui` → `impl` | all sources (commonMain, commonTest, androidHostTest) moved; accessor to `api`; `TitleDetailsUiModule.kt` → `TitleDetailsModule.kt` | Rename |
| `cmp/composeApp` (affected) | `build.gradle.kts`, `App.kt`, `AppNavHost.kt`, `di/CmpAppModule.kt` (modify) | New accessors, imports and Koin module names |
| `architecture-test` | `DependencyRulesTest.kt` (modify) | `impl` / `api` rules (AC-5) |
| docs | `docs/architecture.md`, `CLAUDE.md`, `README.md`, `.claude/rules/build-logic.md`, `.claude/rules/architecture-test.md` (modify) | One naming rule (AC-6) |

## Steps

### Step 1: Build logic knows only api and impl  (AC-3, AC-4) ✅
- Files: `build-logic/convention/src/main/kotlin/com/banhmilabs/tmdb/buildlogic/ModuleType.kt`,
  `.../buildlogic/DependencyRules.kt`, `build-logic/convention/src/main/kotlin/ModuleConventionPlugin.kt`;
  tests `build-logic/convention/src/test/kotlin/com/banhmilabs/tmdb/buildlogic/{ModuleTypeTest,DependencyRulesTest,PublishingTest}.kt`
  (modify)
- What:
  - `ModuleKind`: remove `NAV`, rename `UI` → `IMPL` (keep `API`).
  - `FEATURE_KINDS = mapOf("api" to API, "impl" to IMPL)`.
  - `DependencyRules.violation`: `DESIGNSYSTEM, API -> to.kind == MODEL`;
    `IMPL -> to.kind in KERNEL || to.kind in setOf(API, DOMAIN, DESIGNSYSTEM)`.
  - `ruleFor`: `DESIGNSYSTEM, API -> "${kind.label} depends only on core:model"`;
    `IMPL -> "impl depends only on api, the designsystem, service domains and the kernel"`.
  - `ModuleConventionPlugin`: `ModuleKind.DESIGNSYSTEM, ModuleKind.IMPL, ModuleKind.APP -> configureComposeMultiplatform()`.
  - Imports in `DependencyRules.kt`: drop `NAV`, `UI`; add `IMPL`.
- Unit tests:
  - `ModuleTypeTest`: `:cmp:feature:cart:api` → `API`, `:cmp:feature:home:impl` → `IMPL`; remove the `NAV`/`UI` cases.
    New test `old feature module names are unknown`: `moduleTypeOf(":cmp:feature:home:ui")` and
    `moduleTypeOf(":cmp:feature:details:nav")` are `null`. Update the other invalid-path cases (`:feature:home:ui`,
    `:cmp:android:feature:home:ui`) to `impl` so they still test what they were meant to (wrong prefix).
  - `DependencyRulesTest`: every `:cmp:feature:<x>:ui` → `:impl`, `:nav` → `:api`. Keep each case's intent:
    `impl → impl` rejected, `impl → data` and `impl → core:network` rejected, `impl → fake` only in test scope,
    `impl → api` / `domain` / `designsystem` allowed, `api → core:model` allowed, `api → core:common` and
    `api → service domain` rejected, `core:di → impl` and `domain → api` rejected, `composeApp → impl` allowed.
    Where a test asserts a message, expect the new `impl` / `api` text.
  - `PublishingTest`: the unpublished example `:cmp:feature:onboarding:ui` → `:cmp:feature:onboarding:impl`.
- Compile: `./gradlew -p build-logic :convention:compileTestKotlin` (the root build does not configure until Step 2,
  because the existing `ui` / `nav` paths are now unknown).

### Step 2: Move the six modules and rewrite packages  (AC-1, AC-2, AC-3) ✅
- Files: `settings.gradle.kts`, every `cmp/feature/*/{ui,nav}/**` (move), `cmp/feature/*/impl/build.gradle.kts`,
  `cmp/composeApp/build.gradle.kts`, `cmp/composeApp/src/commonMain/kotlin/com/banhmilabs/tmdb/cmp/composeApp/{App,AppNavHost}.kt`,
  `.../composeApp/di/CmpAppModule.kt` (modify)
- What:
  - `git mv` module directories: `onboarding/ui`→`impl`, `home/ui`→`impl`, `favorites/nav`→`api`,
    `favorites/ui`→`impl`, `title-details/nav`→`api`, `title-details/ui`→`impl`.
  - Inside each moved module, `git mv` the package directory in every source set
    (`src/{commonMain,commonTest,androidHostTest}/kotlin/com/banhmilabs/tmdb/cmp/feature/<pkg>/{ui→impl,nav→api}`;
    `<pkg>` is `onboarding`, `home`, `favorites`, `titledetails`).
  - Rewrite in all `*.kt` under `cmp/` (excluding `build/`): `com.banhmilabs.tmdb.cmp.feature.<pkg>.ui` →
    `.impl` and `.nav` → `.api` when followed by `.` or end of line. This covers `package` lines, imports
    and `…generated.resources.Res` imports.
  - Rename Koin modules and their files: `OnboardingUiModule.kt`/`onboardingUiModule` → `OnboardingModule.kt`/
    `onboardingModule`; same for `home`, `favorites`, `titleDetails`; update `CmpAppModule.kt`.
  - `settings.gradle.kts`: `:cmp:feature:onboarding:impl`, `:cmp:feature:home:impl`, `:cmp:feature:favorites:api`,
    `:cmp:feature:favorites:impl`, `:cmp:feature:title-details:api`, `:cmp:feature:title-details:impl`.
  - Accessors: `projects.cmp.feature.<x>.nav` → `.api` (home, favorites, title-details impl build files);
    `projects.cmp.feature.<x>.ui` → `.impl` (composeApp).
  - Delete the leftover old directories `cmp/feature/*/ui` and `cmp/feature/*/nav` after checking with
    `git status` / `find` that they contain only the untracked `build/` output.
- Check: `grep -rnE 'cmp\.feature\.[a-z]+\.(ui|nav)\b|feature\.[a-zA-Z]+\.(ui|nav)\)' cmp settings.gradle.kts --include='*.kt' --include='*.kts'`
  (excluding `build/`) returns nothing; `ls cmp/feature/*/` shows only `api` / `impl`.
- Compile: `./gradlew compileAndroidHostTest` (all modules, main and host tests).

### Step 3: Konsist rules for impl and api  (AC-5) ✅
- Files: `architecture-test/src/test/kotlin/com/banhmilabs/tmdb/architecture/DependencyRulesTest.kt` (modify)
- What:
  - Move the framework list to a `private val frameworks` in the class.
  - `` `model and domain use no frameworks` ``: `filesMatching(Regex("core/model|service/[^/]+/domain"))`,
    `assertFalse { it.importsAnyOf(frameworks) }`, message `"Rule: model and domain use no frameworks"`.
  - New `` `feature api uses no frameworks but the Compose runtime` ``: `filesMatching(Regex("cmp/feature/[^/]+/api"))`,
    `assertFalse { file -> file.imports.any { i -> frameworks.any(i.name::startsWith) && !i.name.startsWith(COMPOSE_RUNTIME) } }`
    with `private const val COMPOSE_RUNTIME = "androidx.compose.runtime."`, message
    `"Rule: feature api uses no frameworks but the Compose runtime"`.
  - `forbiddenInUi` → `forbiddenInImpl` with `cmp\.feature\.[^.]+\.impl`; test
    `` `feature impl imports no other feature impl and no service data` `` on `cmp/feature/[^/]+/impl`, message to match.
- Manual check (per `.claude/rules/architecture-test.md`): temporarily add
  `import org.koin.core.module.Module` to a file in `cmp/feature/favorites/api` and see the api test fail; replace it
  with `import androidx.compose.runtime.Composable` and see it pass; add an import of
  `com.banhmilabs.tmdb.cmp.feature.home.impl.…` to a `favorites/impl` file and see the impl test fail; revert all.
- Compile: `./gradlew :architecture-test:compileTestKotlin`

### Step 4: Living docs  (AC-6) ✅
- Files: `docs/architecture.md`, `CLAUDE.md`, `README.md`, `.claude/rules/build-logic.md`,
  `.claude/rules/architecture-test.md` (modify)
- What:
  - `docs/architecture.md`:
    - 3 (shop): `feature/product-list/impl`, `feature/product-details/{api,impl}`, `feature/cart/{api,impl}`;
      "navigates through `product-details/api`, never through `product-details/impl`".
    - 5.1: Features tier "`impl` (ViewModel + screen) and, when needed, `api`".
    - 5.2: one `…/feature/<x>/api` row ("Route, Args, Result, and entry interfaces when another feature needs this
      feature's UI"), `…/feature/<x>/impl` row; Compose note mentions `impl`.
    - 5.3: diagram and table use `impl` / `api`; forbidden list `impl → impl`, `impl → data`, `impl → infra`;
      "`domain` and `core:model` import no frameworks; `api` imports none except the Compose runtime for
      `@Composable` entry interfaces".
    - 5.4: no rename; rule 4 adds the entry interface to B's `api` next to the route, implemented in `B/impl`.
    - 5.5: `feature/<x>/api` row "Another feature navigates to this feature or needs one of its entries; until then
      the route lives in `impl`"; remove the "rename of `nav`" row.
    - 9: recognised paths `:cmp:feature:<x>:api|impl`; Compose on `designsystem`, `impl`, `composeApp`.
    - 11: tree `feature/<x>/{api,impl}/`, package tree `…/cmp/feature/<x>/impl/`, "Reference: `cmp/feature/onboarding/impl`",
      "`<X>Route` here only until an `api` module exists".
    - 15: Airbnb row maps to `cmp/feature/<x>/{api,impl}`; Android Developers row "`api` / `impl` split for
      navigation keys (section 5.4)".
  - `CLAUDE.md`: Current state paths; Architecture tiers `cmp/feature/<x>/{api,impl}`; Modules table (one `api`
    row, `impl` row); Forbidden and 5.4 summary; Konsist summary (`api` exception); Conventions MVI bullet
    ("target's route from its `api` module", "Reference: `cmp/feature/onboarding/impl`"); Reuse table
    (`cmp/feature/title-details/api`, `cmp/feature/favorites/api`).
  - `README.md`: Tiers and "Each feature has" (`impl`, `api`), diagrams, forbidden list, navigation section
    ("`api` modules hold plain route data… depend only on `core:model`"; "Onboarding and Home have no `api` module").
  - `.claude/rules/build-logic.md`: `moduleTypeOf` paths `:cmp:feature:<x>:api|impl`; Compose kinds
    `DESIGNSYSTEM`, `IMPL`, `APP`.
  - `.claude/rules/architecture-test.md`: Current rules — no frameworks in `core/model`, `service/*/domain`;
    `cmp/feature/*/api` none but the Compose runtime; `cmp/feature/*/impl` imports no other `impl` and no data.
- Check: ``grep -nE '\bnav\b|/ui\b|`ui`|\bui →' docs/architecture.md CLAUDE.md README.md .claude/rules/*.md`` leaves only
  source wording in section 15 and words like "UI" that mean the user interface.
- Compile: none (docs only).

### Verification (after Step 4) ✅
- `./gradlew testAndroidHostTest` (every module's host tests and the `build-logic` tests).
- `./gradlew :cmp:feature:onboarding:impl:detekt :cmp:feature:home:impl:detekt :cmp:feature:favorites:api:detekt :cmp:feature:favorites:impl:detekt :cmp:feature:title-details:api:detekt :cmp:feature:title-details:impl:detekt :cmp:composeApp:detekt`
  (add `--auto-correct` first if ktlint fails).
- `./gradlew :architecture-test:test`.
- `./gradlew assemble` (macOS + Xcode; build-logic changed).
- `cmp/feature/title-details/impl` has a `commonTest`: `./gradlew :cmp:feature:title-details:impl:iosSimulatorArm64Test`.
- Manual: `./gradlew :cmp:androidApp:installDebug` and the `cmp/iosApp` simulator build; onboarding, Home,
  My favorites and title details open and navigate as before.

## Traceability
| AC / EC | Step(s) | Test(s) |
|---|---|---|
| AC-1 | 2 | `ls cmp/feature/*/` check; `./gradlew compileAndroidHostTest` |
| AC-2 | 2 | `PackageRulesTest` (Konsist); grep check in Step 2 |
| AC-3 | 1, 2 | `DependencyRulesTest` (build-logic); root build configures |
| AC-4 | 1 | `ModuleTypeTest.old feature module names are unknown` |
| AC-5 | 3 | `DependencyRulesTest` (Konsist) api and impl tests; manual violation check in Step 3 |
| AC-6 | 4 | grep check in Step 4; review |
| AC-7 | 1–4 | Verification commands; manual app run on Android and iOS |
| EC-1 | 2 | onboarding and home have only `impl` after the move (`ls` check) |
| EC-2 | 3 | manual check: `androidx.compose.runtime.Composable` import in an `api` file passes |
| EC-3 | 2 | old `build/` directories deleted; `./gradlew compileAndroidHostTest` and `assemble` from the renamed paths |

## Out of scope
- `native-android/`, `native-ios/`, published artifacts, service modules (task.md).
- Completed specs in `docs/features/*`.
- Identifier names other than the Koin modules (`*UiState`, `*Screen` etc. keep their names: "Ui" there means
  the UI state, not the module).

## Risks
- Stale Gradle or IDE state still points at old project paths — delete the old `build/` dirs (Step 2); if the
  configuration cache complains, rerun once with `--no-configuration-cache`. Android Studio needs a Gradle sync.
- The regex rewrite could touch a package-like string that isn't a feature package — the rewrite targets only
  `com.banhmilabs.tmdb.cmp.feature.<pkg>.(ui|nav)`, and the Step 2 grep plus `PackageRulesTest` catch leftovers.
- `cmp/iosApp` Xcode project embeds the `ComposeApp` framework only — no path to a feature module is expected;
  the `assemble` and iOS simulator build in Verification confirm it.
- PR 67 changes the same docs (section 5.4) — this plan starts only after it is merged (Decisions).

## Deviations
- Step 1: `ModuleTypeTest.unknownPathsReturnNull` listed `:cmp:feature:home:impl` as unknown; removed it, since
  `impl` is now a valid feature kind.
- Step 2: `git mv` of a module directory also moved its untracked `build/`, so no old directories were left; the
  moved `cmp/feature/*/*/build` outputs (built under the old names) were deleted instead.
- Verification: the manual app run on Android and iOS was not done; `./gradlew assemble` built both apps' code
  (including the `ComposeApp` iOS framework).
- Review on PR 68: the kinds are `FEATURE_API` / `FEATURE_IMPL` (not `API` / `IMPL`), so the enum says they are
  feature modules and `API` is not read as Gradle's `api(...)`; the `Rule:` messages say "feature api" and
  "feature impl". Paths stay `api` / `impl`.
