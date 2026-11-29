# Plan: Feature navigation

Requirement: [task.md](task.md)
Status: Done

## Summary
Move the Title details and My favorites routes into new `nav` modules
(`:cmp:feature:title-details:nav`, `:cmp:feature:favorites:nav`). Home, My favorites and Title details then build
their destination route in the ViewModel and emit a single `Navigate(route)` effect. Each screen forwards it
through one `onNavigate: (Any) -> Unit`, and `AppNavHost` passes `navController.navigate` to all of them. Onboarding
and Home routes stay in `ui`, and the onboarding → Home step stays in the shell. The work goes one feature at a time
(target first), so the project compiles after every step. Navigation stays on Navigation Compose (Nav2).

## Decisions
- Two `nav` modules only: `title-details` (reached from Home, My favorites, itself) and `favorites` (reached from
  Home). Onboarding and Home keep their routes in `ui`, since no feature navigates to them (task.md, 5.5 unchanged).
- One `Navigate(val route: Any)` effect per feature replaces the `Open*` navigation effects (user's choice). The
  rejected alternative was named `Open*` effects carrying a typed route: clearer names, but every screen would still
  list each effect.
- The screen's shared exit is `onNavigate: (Any) -> Unit` (user's choice). It matches Nav2's
  `NavController.navigate(route: T : Any)` and needs no shared route type in the core. The rejected alternative was
  one typed callback per destination, which would make the shell wire every link again (against AC-2). The lost
  compile-time check is covered by ViewModel tests on exact routes and the manual run.
- The ViewModel builds the route (`title.id.toDetailsRoute()`, `FavoritesRoute`) so AC-3 can assert it in host
  tests.
- `TitleDetailsEffect.NavigateBack`, `TitleDetailsEffect.OpenTrailer` and the `onBack` callbacks stay as they are:
  they are not destinations of another feature.
- `TitleDetailsRoute` keeps its shape (`tmdbId: Long`, `type: String`) and its `titleId` / `toDetailsRoute()`
  conversions: routes stay plain data, so a later Nav3 move only adds `: NavKey`.
- `nav` packages follow the path rule: `com.banhmilabs.tmdb.cmp.feature.titledetails.nav`,
  `com.banhmilabs.tmdb.cmp.feature.favorites.nav` (files at the package root, no `navigation/` sub-package).
- `nav` build files use `api(libs.kotlinx.serialization.core)` (the generated `serializer()` is public API of the
  route); `title-details:nav` also uses `api(projects.core.model)` because its route exposes `TitleId`.
- No new build-logic or Konsist change: `ModuleType.kt` already maps `:cmp:feature:<x>:nav` to `NAV`,
  `DependencyRules` already allows `ui → nav` and `nav → model`, and `DependencyRulesTest` already checks
  `cmp/feature/*/nav` for frameworks.

## Reuse
| Need | Existing component | Location |
|---|---|---|
| Module setup, type from path, dependency check | `tmdb.module` (`NAV` kind) | `build-logic/convention/.../buildlogic/ModuleType.kt`, `DependencyRules.kt` |
| Route ↔ `TitleId` conversion and its test | `TitleDetailsRoute`, `TitleId.toDetailsRoute()`, `TitleDetailsRouteTest` | `cmp/feature/title-details/ui/.../navigation/` (moved) |
| Favorites route | `FavoritesRoute` | `cmp/feature/favorites/ui/.../navigation/FavoritesRoute.kt` (moved) |
| Shared IDs | `TitleId`, `TitleType`, `Title` | `core:model` |
| "No frameworks in nav" and package rules | `DependencyRulesTest`, `PackageRulesTest` | `architecture-test/` |
| Effect tests | Turbine `effects.test { awaitItem() }`, `MainDispatcherTest`, service fakes | existing `*ViewModel*Test` in each `ui` |

## Changes overview
| Module | Files (new / modified) | Why |
|---|---|---|
| `settings.gradle.kts` | modified | Include the two `nav` modules |
| `:cmp:feature:title-details:nav` | `build.gradle.kts`, `TitleDetailsRoute.kt` (new), `TitleDetailsRouteTest.kt` (moved) | Public route of Title details |
| `:cmp:feature:favorites:nav` | `build.gradle.kts`, `FavoritesRoute.kt` (new) | Public route of My favorites |
| `:cmp:feature:title-details:ui` | `build.gradle.kts`, `TitleDetailsContract.kt`, `TitleDetailsViewModel.kt`, `TitleDetailsScreen.kt`, `navigation/TitleDetailsNavigation.kt`, `TitleDetailsViewModelTest.kt`; delete `navigation/TitleDetailsRoute.kt` and the old route test | Use own `nav`, emit `Navigate` |
| `:cmp:feature:favorites:ui` | `build.gradle.kts`, `FavoritesContract.kt`, `FavoritesViewModel.kt`, `FavoritesScreen.kt`, `navigation/FavoritesNavigation.kt`, `FavoritesViewModelTest.kt`; delete `navigation/FavoritesRoute.kt` | Use own and title-details `nav`, emit `Navigate` |
| `:cmp:feature:home:ui` | `build.gradle.kts`, `HomeContract.kt`, `HomeViewModel.kt`, `HomeScreen.kt`, `navigation/HomeNavigation.kt`, `HomeViewModelTest.kt`, `HomeViewModelFavoritesTest.kt` | Use title-details and favorites `nav`, emit `Navigate` |
| `:cmp:composeApp` | `build.gradle.kts`, `AppNavHost.kt` | One `navigate` exit; drop domain-to-route mapping |
| docs | `docs/architecture.md` (5.4, 11), `CLAUDE.md` | Describe the new way features navigate |

## Steps

### Step 1: Create the two nav modules and move the routes  (AC-4, AC-5, AC-6) ✅
- Files:
  - `settings.gradle.kts` (modify)
  - `cmp/feature/title-details/nav/build.gradle.kts` (new)
  - `cmp/feature/title-details/nav/src/commonMain/kotlin/com/banhmilabs/tmdb/cmp/feature/titledetails/nav/TitleDetailsRoute.kt` (new)
  - `cmp/feature/title-details/nav/src/androidHostTest/kotlin/com/banhmilabs/tmdb/cmp/feature/titledetails/nav/TitleDetailsRouteTest.kt` (moved)
  - `cmp/feature/favorites/nav/build.gradle.kts` (new)
  - `cmp/feature/favorites/nav/src/commonMain/kotlin/com/banhmilabs/tmdb/cmp/feature/favorites/nav/FavoritesRoute.kt` (new)
  - delete `cmp/feature/title-details/ui/.../navigation/TitleDetailsRoute.kt`,
    `cmp/feature/title-details/ui/src/androidHostTest/.../navigation/TitleDetailsRouteTest.kt` and
    `cmp/feature/favorites/ui/.../navigation/FavoritesRoute.kt`
  - `cmp/feature/title-details/ui/build.gradle.kts`, `cmp/feature/favorites/ui/build.gradle.kts` and
    `cmp/composeApp/build.gradle.kts` (modify)
  - `TitleDetailsNavigation.kt`, `FavoritesNavigation.kt` and `AppNavHost.kt` (modify imports)
- What:
  - `settings.gradle.kts`: add `":cmp:feature:favorites:nav"` and `":cmp:feature:title-details:nav"`, each right
    before its `ui` entry.
  - Both `nav` build files: `plugins { alias(libs.plugins.tmdb.module) }`.
    - `title-details:nav`: `commonMain.dependencies { api(projects.core.model); api(libs.kotlinx.serialization.core) }`.
    - `favorites:nav`: `commonMain.dependencies { api(libs.kotlinx.serialization.core) }`, since it uses no model.
  - `TitleDetailsRoute.kt`: same content as today, new package `...cmp.feature.titledetails.nav`:
    `@Serializable data class TitleDetailsRoute(val tmdbId: Long, val type: String)` with
    `val titleId: TitleId`, and `fun TitleId.toDetailsRoute(): TitleDetailsRoute`.
  - `FavoritesRoute.kt`: `@Serializable data object FavoritesRoute`, package `...cmp.feature.favorites.nav`.
  - `title-details:ui` and `favorites:ui` add `implementation(projects.cmp.feature.titleDetails.nav)` and
    `implementation(projects.cmp.feature.favorites.nav)` respectively.
  - `composeApp` adds both `nav` modules for now; Step 4 removes them.
  - Fix the imports in the two `*Navigation.kt` files and `AppNavHost.kt`.
- Unit tests: `TitleDetailsRouteTest.routeRoundTripsTitleId`, moved to the `nav` package unchanged.
- Compile: `./gradlew :cmp:feature:title-details:nav:compileAndroidHostTest :cmp:feature:favorites:nav:compileAndroidHostTest :cmp:composeApp:compileAndroidHostTest`

### Step 2: Title details emits Navigate  (AC-1, AC-2, AC-3) ✅
- Files: `TitleDetailsContract.kt`, `TitleDetailsViewModel.kt`, `TitleDetailsScreen.kt`,
  `navigation/TitleDetailsNavigation.kt`, `androidHostTest/.../TitleDetailsViewModelTest.kt`,
  `cmp/composeApp/.../AppNavHost.kt` (all modify)
- What:
  - `TitleDetailsEffect.OpenTitle(title: Title)` becomes `data class Navigate(val route: Any) : TitleDetailsEffect`.
    `NavigateBack` and `OpenTrailer` stay.
  - ViewModel: `private fun openTitle(title: Title) = send(TitleDetailsEffect.Navigate(title.id.toDetailsRoute()))`.
  - `TitleDetailsScreen(titleId, onBack, onNavigate: (Any) -> Unit, viewModel)`: `rememberUpdatedState(onNavigate)`
    and `is TitleDetailsEffect.Navigate -> currentOnNavigate(effect.route)`.
  - `fun NavGraphBuilder.titleDetailsScreen(onBack: () -> Unit, onNavigate: (Any) -> Unit)`.
  - `AppNavHost`: add `val navigate: (Any) -> Unit = { route -> navController.navigate(route) }` and pass
    `titleDetailsScreen(onBack = navController::navigateUp, onNavigate = navigate)`.
- Unit tests (`TitleDetailsViewModelTest`): the recommendation-click case now expects
  `TitleDetailsEffect.Navigate(TitleDetailsRoute(<recommendation tmdbId>, "<type name>"))`, written as literal values
  so the test checks the ID and type, not the helper.
- Compile: `./gradlew :cmp:feature:title-details:ui:compileAndroidHostTest :cmp:composeApp:compileAndroidHostTest`

### Step 3: My favorites emits Navigate  (AC-1, AC-2, AC-3) ✅
- Files: `cmp/feature/favorites/ui/build.gradle.kts`, `FavoritesContract.kt`, `FavoritesViewModel.kt`,
  `FavoritesScreen.kt`, `navigation/FavoritesNavigation.kt`,
  `androidHostTest/.../FavoritesViewModelTest.kt`, `AppNavHost.kt` (all modify)
- What:
  - Add `implementation(projects.cmp.feature.titleDetails.nav)` to `favorites:ui`.
  - `FavoritesEffect.OpenTitle(id)` becomes `data class Navigate(val route: Any) : FavoritesEffect`.
  - ViewModel line 47: `_effects.send(FavoritesEffect.Navigate(intent.id.toDetailsRoute()))`.
  - `FavoritesScreen(onBack, onNavigate: (Any) -> Unit, viewModel)` forwards `Navigate` to `onNavigate`.
  - `fun NavGraphBuilder.favoritesScreen(onBack: () -> Unit, onNavigate: (Any) -> Unit)`.
  - `AppNavHost`: `favoritesScreen(onBack = navController::navigateUp, onNavigate = navigate)`.
- Unit tests (`FavoritesViewModelTest`): the title-click case expects
  `FavoritesEffect.Navigate(TitleDetailsRoute(MOVIE.tmdbId, "MOVIE"))`. Series conversion is covered by
  `TitleDetailsRouteTest`.
- Compile: `./gradlew :cmp:feature:favorites:ui:compileAndroidHostTest :cmp:composeApp:compileAndroidHostTest`

### Step 4: Home emits Navigate; shell keeps one exit  (AC-1, AC-2, AC-3, AC-6, EC-2, EC-3) ✅
- Files: `cmp/feature/home/ui/build.gradle.kts`, `HomeContract.kt`, `HomeViewModel.kt`, `HomeScreen.kt`,
  `navigation/HomeNavigation.kt`, `androidHostTest/.../HomeViewModelTest.kt`,
  `androidHostTest/.../HomeViewModelFavoritesTest.kt`, `cmp/composeApp/build.gradle.kts`, `AppNavHost.kt` (all modify)
- What:
  - `home:ui` adds `implementation(projects.cmp.feature.titleDetails.nav)` and
    `implementation(projects.cmp.feature.favorites.nav)`.
  - `HomeEffect` becomes a single `data class Navigate(val route: Any) : HomeEffect`, replacing `OpenTitle`,
    `OpenFavorite` and `OpenFavorites`.
  - ViewModel:
    - `openTitle(title)` sends `Navigate(title.id.toDetailsRoute())`.
    - `FavoriteClicked` sends `Navigate(intent.id.toDetailsRoute())`.
    - `SeeAllFavoritesClicked` sends `Navigate(FavoritesRoute)`.
  - `HomeScreen(onNavigate: (Any) -> Unit, viewModel)` forwards `Navigate` to `onNavigate`.
  - `fun NavGraphBuilder.homeScreen(onNavigate: (Any) -> Unit)`.
  - `AppNavHost`:
    - Remove `openTitle`, `openTitleId`, the `Title`/`TitleId`/`FavoritesRoute`/`toDetailsRoute` imports.
    - Call `homeScreen(onNavigate = navigate)`.
    - The onboarding block (`navigate(HomeRoute) { popUpTo<OnboardingRoute> { inclusive = true } }`) is unchanged.
  - `composeApp/build.gradle.kts`: remove the two temporary `nav` dependencies from Step 1, since `AppNavHost` no
    longer imports them.
- Unit tests:
  - `HomeViewModelTest`: title click expects `HomeEffect.Navigate(TitleDetailsRoute(<featured first tmdbId>, "<type>"))`.
  - `HomeViewModelFavoritesTest`: favorite click expects `Navigate(TitleDetailsRoute(MOVIE.tmdbId, "MOVIE"))`; "See
    all" expects `Navigate(FavoritesRoute)`.
- Compile: `./gradlew :cmp:feature:home:ui:compileAndroidHostTest :cmp:composeApp:compileAndroidHostTest`

### Step 5: Update docs  (AC-7) ✅
- Files: `docs/architecture.md`, `CLAUDE.md` (modify)
- What:
  - `docs/architecture.md` 5.4, last paragraph:
    - A source feature navigates by building the target's route from the target's `nav` module in its ViewModel
      and emitting a `Navigate(route)` effect.
    - Its screen forwards that effect through `onNavigate: (Any) -> Unit`.
    - The app shell registers screens, passes `navController.navigate`, and keeps special back-stack rules (for
      example removing onboarding).
  - `docs/architecture.md` 11:
    - Change "turns effects into callbacks for the app shell" to say navigation effects go to `onNavigate` and
      other effects (back, open URL) to their own callbacks.
    - In the package tree, mark `navigation/` as "`NavGraphBuilder.<x>Screen(...)`; `<X>Route` here only until a
      `nav` module exists".
  - `CLAUDE.md`:
    - Current-state paragraph: add the `nav` modules of `title-details` and `favorites`.
    - MVI convention line: add the `Navigate(route)` effect and `onNavigate`.
    - "Reuse before you create": add a row "Navigate to a title's details / My favorites:
      `TitleId.toDetailsRoute()`, `FavoritesRoute`", in `cmp/feature/title-details/nav` and `cmp/feature/favorites/nav`.
- Unit tests: none (docs).
- Compile: none.

### Final checks (after Step 5)
- `./gradlew :cmp:feature:title-details:nav:testAndroidHostTest :cmp:feature:favorites:nav:testAndroidHostTest :cmp:feature:title-details:ui:testAndroidHostTest :cmp:feature:favorites:ui:testAndroidHostTest :cmp:feature:home:ui:testAndroidHostTest :cmp:composeApp:testAndroidHostTest`
- `./gradlew :cmp:feature:title-details:nav:detekt :cmp:feature:favorites:nav:detekt :cmp:feature:title-details:ui:detekt :cmp:feature:favorites:ui:detekt :cmp:feature:home:ui:detekt :cmp:composeApp:detekt` (`--auto-correct` first if ktlint fails)
- `./gradlew :architecture-test:test` (module dependencies and imports changed)
- `./gradlew assemble` (macOS + Xcode; new modules compile for iOS)
- Manual run, Android (`./gradlew :cmp:androidApp:installDebug`) and iOS (`cmp/iosApp` in Xcode, iPhone 17
  simulator):
  - Walk through every step of the user flow in task.md, using Back and iOS swipe-back.
  - On Android, with "Don't keep activities" on, background and reopen on a nested Title details.

## Traceability
| AC / EC | Step(s) | Test(s) |
|---|---|---|
| AC-1 Existing flows unchanged | 2, 3, 4 | Manual run, Android and iOS (final checks) |
| AC-2 Source features choose their destination | 2, 3, 4 | ViewModel tests emit `Navigate(route)`; review: `AppNavHost` has no domain-to-route mapping |
| AC-3 Destinations are tested | 2, 3, 4 | `TitleDetailsViewModelTest`, `FavoritesViewModelTest`, `HomeViewModelTest`, `HomeViewModelFavoritesTest` |
| AC-4 Title details route round-trips | 1 | `TitleDetailsRouteTest.routeRoundTripsTitleId` |
| AC-5 Architecture rules hold | 1–4 | `tmdb.module` dependency check at configuration; `:architecture-test:test` (`DependencyRulesTest`, `PackageRulesTest`) |
| AC-6 Onboarding and Home stay as they are | 1, 4 | Review: `OnboardingRoute`/`HomeRoute` still in `ui`; manual: Back after onboarding does not return to it |
| AC-7 Docs match | 5 | Review of `docs/architecture.md` and `CLAUDE.md` |
| EC-1 Process death on nested details | 2 | Manual on Android, "Don't keep activities" (iOS has no process-death restore today; unchanged) |
| EC-2 Double tap | 4 | Manual: same as before (same `navigate` call, no added guard) |
| EC-3 Swipe-back / system Back | 4 | Manual run, Android and iOS |

## Out of scope
- Navigation 3 (a later task); Result types; `nav` for onboarding and Home; `native-android/` and `native-ios/`;
  changing 5.5.
- Guarding against double taps: today there is none, and behavior must not change (EC-2).

## Risks
- `onNavigate: (Any) -> Unit` accepts any object, and a non-route fails only at runtime. Mitigation: each `Navigate`
  is created in a ViewModel and asserted in host tests; the manual run covers every link.
- Nav2 resolves the route serializer from `route::class` at runtime, also on iOS. That's the same path as today's
  `navigate(title.id.toDetailsRoute())`, so the risk is low; `./gradlew assemble` and the iOS manual run confirm it.
- The routes' serial names change with the package move. They aren't persisted across app versions (back-stack
  state is per process), so there's no impact.

## Deviations
- The effect tests were renamed to match the new effect: `recommendationClickNavigatesToItsDetails`,
  `titleClickNavigatesToItsDetails`, `titleClickedNavigatesToItsDetails`, `favoriteClickNavigatesToItsDetails` and
  `seeAllNavigatesToFavorites`.
- `HomeScreen`'s signature now fits on one line, so ktlint (`detekt --auto-correct`) put it on one line.
- Manual run (AC-1, AC-6, EC-3): every user-flow step and Back behaves as before on Android (Pixel 8 emulator,
  system Back) and iOS (iPhone 13 simulator, Back button and swipe-back). EC-1 checked on Android only: after the
  process is killed on nested Title details, reopening shows the same titles and Back order, as on `main`. EC-2
  (double tap) not checked by hand.
