---
paths:
  - "build-logic/**"
  - "**/build.gradle.kts"
  - "settings.gradle.kts"
  - "gradle.properties"
  - "gradle/libs.versions.toml"
---

# Build logic

## Responsibility
- `build-logic/convention` (an included build, see `settings.gradle.kts` `pluginManagement { includeBuild("build-logic") }`) owns every shared build setting: targets, SDK levels, toolchain, test dependencies, Detekt, Kover.
- Module `build.gradle.kts` files only apply plugins and declare project/library dependencies. No `android {}`, `jvmToolchain`, targets or test setup there.
- Repositories are declared only in `settings.gradle.kts` (`RepositoriesMode.FAIL_ON_PROJECT_REPOS`); a `repositories {}` block in a module fails the build.

## Pattern
- Convention plugin: one class per file in the default package, `build-logic/convention/src/main/kotlin/<Name>ConventionPlugin.kt`:
  ```kotlin
  class XConventionPlugin : Plugin<Project> {
      override fun apply(target: Project) = with(target) {
          pluginManager.apply("<plugin id>")
          extensions.configure<XExtension> { ... }
      }
  }
  ```
- Read the catalog through `Project.libs`, `libs.findLibrary("<alias>").get()` and `libs.version("<alias>")` from `com/banhmilabs/tmdb/buildlogic/ProjectExtensions.kt`. Never hardcode a version or SDK level.
- Shared configuration lives in `internal fun Project.configureX()` functions in `com/banhmilabs/tmdb/buildlogic/` (`configureKotlinMultiplatform()`, `configureKover()`); plugins call them.
- Magic numbers go in a `private const val` (`MIN_LINE_COVERAGE` in `buildlogic/Kover.kt`).
- Gradle plugin artifacts are `compileOnly` in `build-logic/convention/build.gradle.kts`.
- References: `ModuleConventionPlugin.kt` (type from path, dependency check), `buildlogic/KotlinMultiplatform.kt` (targets + test deps), `buildlogic/Kover.kt` (extension config + constant), `core/network/build.gradle.kts` (module file shape).

## Module build file
- `plugins { alias(libs.plugins.tmdb.module) }` and nothing else: the type (from the path) decides KMP targets, Detekt, and Kover for `domain` / `data`.
- Dependencies go in `kotlin { sourceSets { commonMain.dependencies { ... } } }` with type-safe accessors (`projects.core.security`).
- Use `api(...)` only when the module exposes the dependency's types (`service/*/domain` → `core:model`, `core:common`, and an allowlisted `domain`); otherwise `implementation(...)`.
- Allowed project dependencies per type are in `docs/architecture.md` 5.3 and enforced by `tmdb.module`: a forbidden one fails configuration with `Rule: <from> -> <to>: …`. `service/*/fake` and `core:testing` only in test source sets (source-set name contains `Test`). Only the configurations behind Kotlin source-set dependencies are checked; plugin- and IDE-created configurations (for example the Kotlin plugin's SwiftPM lock-file classpath) are not.
- `tmdb.module` already applies `tmdb.detekt` and the kotlinx.serialization compiler plugin; don't apply them again in KMP modules.

## Module types and dependency rules
- `buildlogic/ModuleType.kt`: `moduleTypeOf(path)` maps `:core:<name>` (`:core:ios` → `IOS_SDK`), `:service:<ctx>:domain|data|fake`, `:cmp:designsystem`, `:cmp:composeApp` (`APP`), `:cmp:androidApp` (`ANDROID_APP`), `:cmp:feature:<x>:api|impl` to a `ModuleType(kind, owner, app)`; any other path returns `null` and `tmdb.module` fails with "Unknown module type".
- Per type: `ANDROID_APP` gets `configureAndroidApplication()` (`buildlogic/AndroidApplication.kt`, not KMP); every other type gets `configureKotlinMultiplatform()` (`APP` also builds the static iOS framework `ComposeApp`); `cmp` modules of kind `DESIGNSYSTEM`, `FEATURE_IMPL`, `APP` also get `configureComposeMultiplatform()` (`buildlogic/Compose.kt`: Compose libraries and resources, Android resources enabled, `Res` in `<namespace>.generated.resources`); `FEATURE_API` gets only `configureComposeEntries()` (Compose compiler, `api` Compose runtime and UI, no resources). App shells (`APP`, `ANDROID_APP`) are roots: they may depend on their own app and the shared core. `ANDROID_APP` dependencies are not checked (a thin shell; keep `fake` out of it in review).
- `buildlogic/DependencyRules.kt`: `violation(from, to, testScope)` is the 5.3 table; `domainAllowlist` holds the allowed `domain → domain` pairs (`title` → `favorites`), and `allowlistViolation()` rejects chains deeper than one level. `appViolation()` rejects shared core → app before the table is consulted.
- `tmdb.module` sets `group` to the parent package of the path so klib names stay unique when leaf names repeat.
- Publishing (`buildlogic/Publishing.kt`): `configurePublishing()` is applied when `isPublished(type)` (shared-core kinds including `FAKE`; never `TESTING`, `IOS_SDK` or `cmp/*`) and `hasProductionSources()` (skeletons without code are skipped). It publishes every KMP publication to the `local` repository `build/maven-repo` with groupId `com.banhmilabs.tmdb`, artifactId from `artifactIdOf(path)` (`:core:di` → `core-di`, target suffixes kept) and version `shared-core` from the catalog; `project.group` is unchanged. `publishSharedCore` in each published module runs `publishAllPublicationsToLocalRepository`.
- iOS SDK (`buildlogic/IosSdk.kt`): `configureIosSdk()` is applied to `IOS_SDK` (`:core:ios`). It applies SKIE (analytics and their upload off), builds a dynamic XCFramework `TmdbCore` (`iosArm64`, `iosSimulatorArm64`, bundle ID `com.banhmilabs.tmdb.TmdbCore`; dynamic so Xcode previews of the app do not JIT-link the Kotlin code) whose export configurations extend `commonMainApi` (exports = the module's `api` dependencies), and registers `publishSharedCore`, which on macOS syncs the release XCFramework and the generated `Package.swift` (`swiftPackageManifest`, iOS major from `ios-deploymentTarget`) into `build/swift-package/TmdbCore`. No module may depend on `core:ios`, and it is never published to Maven (`UNPUBLISHED_KINDS`).
- SQLCipher (`buildlogic/SqlCipher.kt`): only `:core:database` registers `unpackSqlCipher`, which checks the SHA-256 and unpacks the two iOS slices once into the root `build/sqlcipher` (`isolated.rootProject`, no cross-project model access); every KMP module's iOS binaries link `-framework SQLCipher` from there and depend on that task by path (`SQLCIPHER_UNPACK_TASK_PATH`).
- Changing the architecture: update `docs/architecture.md` 5.2 / 5.3 first (with the user's agreement), then `moduleTypeOf` / `DependencyRules` and their tests in `build-logic/convention/src/test/` (JUnit Jupiter; `kotlin-test` doesn't match the `kotlin-dsl` compiler).

## Adding a convention plugin
1. If it wraps a third-party Gradle plugin: add the version, a `<name>-gradlePlugin` library and the plugin id to `gradle/libs.versions.toml`; add `compileOnly(libs.<name>.gradlePlugin)` to `build-logic/convention/build.gradle.kts`; declare the plugin with `apply false` in the root `build.gradle.kts`.
2. Write `<Name>ConventionPlugin.kt`.
3. Register it in `gradlePlugin { plugins { register("<name>") { id = libs.plugins.tmdb.<name>.get().pluginId; implementationClass = "<Name>ConventionPlugin" } } }`.
4. Add `tmdb-<name> = { id = "tmdb.<name>" }` (no version) under `[plugins]`.
5. Apply it from `tmdb.module` for the types that need it, or in non-shared modules with `alias(libs.plugins.tmdb.<name>)`.

## Adding a library
1. `[versions]` entry (latest stable on Maven Central; check it compiles with the project's Kotlin and JDK 21).
2. `[libraries]` entry with `version.ref`.
3. Use `libs.<alias>` in a module, or `libs.findLibrary("<alias>")` in a convention plugin when every module needs it.

## Do / Don't
- Keep build logic configuration-cache safe (`org.gradle.configuration-cache=true`): no `project` access inside task actions; declare extra inputs explicitly, like `inputs.files(...)` in `architecture-test/build.gradle.kts`.
- Unit test deps are set in `configureKotlinMultiplatform()`: `commonTest` has `kotlin-test` and `kotlinx-coroutines-test` (other multiplatform test libraries such as Turbine and Kotest assertions go there once a module needs them); `androidHostTest` has `kotlin-test` (JVM-only test libraries only there; no mocking library); `androidDeviceTest` has the AndroidX test runner. Targets are Android (host and device tests) and iOS; there is no JVM target.
- Root `build.gradle.kts` applies Kover with no rules (so `koverVerify` exists with no gated module) and registers a root `testAndroidHostTest` that depends on `build-logic`'s `:convention:test`, so `./gradlew testAndroidHostTest` runs every module's host tests and the build-logic tests.

## Testing
- `./gradlew testAndroidHostTest` after any build-logic change (runs the `build-logic` unit tests too); `./gradlew compileAndroidHostTest` after module build changes; `./gradlew assemble` (macOS + Xcode) when targets, Android config or plugins change.
- When adding or removing tasks, confirm with `./gradlew :core:common:tasks --all | grep <task>`.
