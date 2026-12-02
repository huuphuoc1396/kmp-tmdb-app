# Feature modules: api and impl

Status: Confirmed
Source: chat (2026-11-29)

## Goal
Feature modules in `cmp/` use the standard pair of names `api` and `impl` (Android Developers Navigation 3,
Square's public / impl), instead of `ui` and `nav` with a later rename of `nav` to `api`. `api` is the only name
for a feature's public module: it starts with the route and gains entry interfaces when another feature needs
the feature's stateful UI. `impl` holds the ViewModel and UI. Developers and reviewers get one naming rule with no
rename step, and the build keeps enforcing the same boundaries.

## Scope
### In scope
- Rename the six existing feature modules:
  - `onboarding/ui` → `onboarding/impl`
  - `home/ui` → `home/impl`
  - `favorites/nav` → `favorites/api`, `favorites/ui` → `favorites/impl`
  - `title-details/nav` → `title-details/api`, `title-details/ui` → `title-details/impl`
- Module directories, `settings.gradle.kts`, type-safe accessors and dependencies in `cmp/composeApp` and
  `cmp/feature/*`.
- Packages follow the path (`com.banhmilabs.tmdb.cmp.feature.<x>.ui` → `.impl`, `.nav` → `.api`), including the
  Compose resources `Res`.
- Build-logic module types and dependency rules: only `api` and `impl` remain as feature module types; `Rule:`
  messages use the new names.
- Konsist rules that name feature `ui` or `nav`; the framework import ban moves from `nav` to `api`, allowing the
  Compose runtime.
- Living docs: `docs/architecture.md` (sections 5.1–5.5 and 11), `CLAUDE.md` (Modules, Conventions, Reuse table),
  `README.md`, `.claude/rules/`.

### Out of scope
- `native-android/` and `native-ios/` (they don't use `cmp/`).
- Published artifacts (`cmp/` is not published).
- Service modules (`domain`, `data`, `fake` keep their names).
- Completed specs in `docs/features/*` that mention `ui` / `nav`: kept as history.
- Any change to app behavior.

## User flow
1. A developer adds a feature: its screen goes in `cmp/feature/<x>/impl`.
2. When another feature navigates to it, the developer creates `cmp/feature/<x>/api` with the route.
3. When another feature needs a stateful component of it, the developer adds an entry interface to the same `api`
   module; no module is renamed.

## UI states
Not applicable: no screen changes. Every existing screen looks and behaves as before.

## Acceptance criteria
- **AC-1** No `ui` or `nav` feature modules
  - Given the repository after the change
  - When listing `cmp/feature/*/`
  - Then the only feature modules are `onboarding/impl`, `home/impl`, `favorites/api`, `favorites/impl`,
    `title-details/api`, `title-details/impl`.
- **AC-2** Packages match the path
  - Given any source file or generated `Res` in a feature module
  - When reading its package
  - Then it is `com.banhmilabs.tmdb.cmp.feature.<x>.impl` or `.api` (sub-packages allowed), never `.ui` or `.nav`.
- **AC-3** Dependency rules keep their meaning
  - Given a feature module declaring a project dependency
  - When the build is configured
  - Then `impl → impl` and `impl → service data` fail; `impl` may depend on other features' `api`, service
    `domain`, the app's designsystem and the kernel; `api` may depend only on `core:model`; failure messages
    (`Rule: …`) use the names `api` and `impl`.
- **AC-4** Old paths are rejected
  - Given a new module at `cmp/feature/<x>/ui` or `cmp/feature/<x>/nav`
  - When the build is configured
  - Then it fails with "Unknown module type", like any other unrecognised path.
- **AC-5** Architecture tests use the new names
  - Given a feature `impl` file importing another feature's `impl` or a service `data` package
  - When `:architecture-test:test` runs
  - Then it fails with a rule message naming `impl`.
  - And given an `api` file importing a framework (Ktor, SQLDelight, Koin, `androidx.` other than
    `androidx.compose.runtime`, `org.jetbrains.compose`, `android.`, `platform.`), the test fails with a rule
    message naming `api`; importing `androidx.compose.runtime` (for `@Composable` entry interfaces) or
    `kotlinx.serialization` (for routes) passes.
- **AC-6** Docs describe one naming rule
  - Given the living docs listed in scope
  - When reading them
  - Then feature modules are `api` and `impl`, and no step renames `nav` to `api` (sections 5.4 and 5.5);
    statements that `nav` imports no frameworks now name `api`, with the Compose runtime as its only exception.
- **AC-7** Nothing else changes
  - Given the renamed modules
  - When running host tests and Detekt of the renamed modules, `:architecture-test:test`, the `build-logic` tests
    and `./gradlew assemble`
  - Then all pass, and the `cmp` app on Android and iOS behaves as before.

## Edge cases
- **EC-1** A feature with only an `impl` module (onboarding, home) → it stays without `api` until another feature
  navigates to it.
- **EC-2** An `api` module that later needs a `@Composable` entry interface → added in place; no rename, and the import
  rule allows the Compose runtime but no other framework.
- **EC-3** Stale build outputs or IDE caches that still reference old module names → a clean build of the renamed
  modules succeeds; nothing under version control references the old names outside historical specs.

## Constraints
- Start on a new branch from `main` after PR 67 (`merge-feature-entry-rules`, which updates section 5.4 with entry
  interfaces in `api`) is merged.
- `docs/architecture.md` 5.2 / 5.3 changes come first, then build logic and its tests
  (`.claude/rules/build-logic.md`).
- `api` modules keep the framework ban that `nav` modules have today, with the Compose runtime as the only
  exception; the rule is no looser than before for the existing `favorites` and `title-details` modules.

## Open questions
- None.

## Change log
- 2026-11-29: Initial version.
- 2026-11-29: `api` imports no frameworks except the Compose runtime (AC-5, AC-6, EC-2, Constraints changed).
