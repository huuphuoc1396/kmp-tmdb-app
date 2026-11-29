# kmp-tmdb-app

[![CI](https://github.com/huuphuoc1396/kmp-tmdb-app/actions/workflows/ci.yml/badge.svg)](https://github.com/huuphuoc1396/kmp-tmdb-app/actions/workflows/ci.yml)
![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?logo=kotlin&logoColor=white)
![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS-3DDC84)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

![Onboarding, Home, Title details and My favorites on iOS](docs/images/screenshots.webp)

## Overview

Find films, series, anime and novelas to watch, in English, Brazilian Portuguese or Vietnamese.

- **Onboarding**: a welcome screen on first launch.
- **Home**: category tabs with featured and most popular rows, pull-to-refresh, works offline.
- **Title details**: artwork, rating, synopsis, cast, genres, recommendations and trailer.
- **Favorites**: save titles on the device, see them on Home and in "My favorites".

One Kotlin core (network, storage, business logic) backs three apps:

| App | UI | Gets the core as |
|---|---|---|
| [`cmp/`](cmp) | Compose Multiplatform, shared ViewModel + UI | Gradle modules |
| [`native-android/`](native-android) | Jetpack Compose | Published Android libraries |
| [`native-ios/`](native-ios) | SwiftUI | Swift Package with the `TmdbCore` XCFramework |

## Acknowledgements

- UI based on the [TMDB Figma community design](https://www.figma.com/community/file/1059842558004825230/tmdb).
- Data from the [TMDB API](https://developer.themoviedb.org/).
- Module structure inspired by:
  - [Airbnb](https://medium.com/p/fe836013a798): feature + nav.
  - [Square](https://dpe.org/files/sessions/2022/DPESummit_Isolated_Development.pdf): public / impl / fake.
  - [Slack](https://slack.engineering/stabilize-modularize-modernize-scaling-slacks-mobile-codebases-2/):
    Features / Services / Libraries.
  - The [Android modularization guide](https://developer.android.com/topic/modularization/patterns).
  - More in [`docs/architecture.md` section 15](docs/architecture.md#15-references).

## Architecture

Full design: [`docs/architecture.md`](docs/architecture.md).

### Tiers

| Tier | Directory | Contains |
|---|---|---|
| Libraries | `core/` | **Kernel**: `common`, `model` (result/error types, shared models; used by every module)<br>**Infrastructure**: `network`, `database`, `datastore`, `security` (used by `data` only)<br>**Wiring**: `di`, `ios`<br>**Tests**: `testing` |
| Services | `service/<context>/` | One business capability: `title`, `favorites`, `settings` |
| Features | `cmp/feature/<feature>/` | Screens: `onboarding`, `home`, `title-details`, `favorites` |

Each service has three modules:

- `domain`: models, repository interfaces, use cases. **The public API of the core**; apps see nothing else.
- `data`: repository implementations, TMDB endpoints, its own SQLDelight database, Koin module.
- `fake`: in-memory fakes for tests, checked by the same contract test as `data`.

Each feature has:

- `impl`: MVI ViewModel + screen.
- `api` (only when other features navigate to it or use its entries): route, arguments and entry interfaces. Today
  `title-details` and `favorites`.

`core:di` and the app shells are the only places that wire implementations together.

```mermaid
flowchart LR
  CMP["cmp/"] -->|Gradle modules| DOMAIN
  NA["native-android/"] -->|Maven libraries| DOMAIN
  NI["native-ios/"] -->|"TmdbCore XCFramework (SKIE)"| DOMAIN
  DI["core:di"] --> DATA
  subgraph Service["service/ctx"]
    DOMAIN["domain (public API)"]
    DATA["data"] --> DOMAIN
    FAKE["fake (tests)"] --> DOMAIN
  end
  DATA --> INFRA["core: network / database / datastore"] --> SEC["core:security"]
  DOMAIN --> KERNEL["kernel: core:common + core:model"]
```

### Module dependencies

Dependencies point inwards:

- `impl → domain`.
- `data → domain + infrastructure`.
- Only the composition roots see `data`.

```mermaid
graph TD
  SHELL["App shell + core:di"] --> IMPL["feature impl"]
  SHELL --> DATA["service data"]
  UI --> DOMAIN["service domain"]
  IMPL --> API["feature api"]
  UI --> DS["designsystem"]
  DATA --> DOMAIN
  DATA --> INFRA["network / database / datastore"]
  INFRA --> SEC["security"]
  DOMAIN --> KERNEL["kernel (common + model)"]
  DOMAIN -.->|"one level, allowlisted (title → favorites)"| DOMAIN2["other domain"]
```

Forbidden:

- `impl → impl`, `impl → data`, `data → data`, `domain → data/fake`.
- `fake` outside tests.
- core → app, `native-*` → `cmp/`.

How the rules are enforced:

- The `tmdb.module` convention plugin fails the build on a forbidden module dependency.
- Konsist tests (`architecture-test/`) reject framework imports in `domain` / `model` / `api` (`api` may use the
  Compose runtime) and packages that don't match the path.

### Navigation between features

Navigation Compose with type-safe routes:

- A feature opens another one through the target's `api` module, never its screen.
- The source ViewModel builds the route and emits it as an effect.
- The app shell only registers screens and navigates.

```mermaid
sequenceDiagram
  participant VM as HomeViewModel
  participant Screen as HomeScreen
  participant Shell as App shell (AppNavHost)
  participant Target as TitleDetailsScreen
  VM->>VM: title.id.toDetailsRoute() (title-details api)
  VM-->>Screen: HomeEffect.Navigate(route)
  Screen->>Shell: onNavigate(route)
  Shell->>Target: navController.navigate(route)
```

- `api` modules hold plain route data (`TitleDetailsRoute`, `FavoritesRoute`) and depend only on `core:model`.
- Onboarding and Home have no `api` module: no other feature opens them.
- The shell handles onboarding → Home itself.

### Offline-first

The UI always reads from the local database; the network only refreshes it.

```mermaid
sequenceDiagram
  participant UI as UI / ViewModel
  participant Repo as Repository
  participant DB as SQLDelight
  participant API as TMDB (Ktor)
  UI->>Repo: observe()
  Repo->>DB: query as Flow
  DB-->>UI: cached data, also offline
  UI->>Repo: refresh() when stale or pulled
  Repo->>API: GET
  API-->>Repo: response
  Repo->>DB: upsert
  DB-->>UI: updated data
```

- **Stale-while-revalidate**: TTL 6 h for home lists, 24 h for details.
- **Per language**: cache keyed by `en-US` / `pt-BR` / `vi-VN`.
- **Errors keep the cache**: failures become `AppError` (`Network`, `Unauthorized`, `NotFound`, `Unknown`) and never
  clear cached data.
- **Favorites** are local only.

## Project structure

```
.
├── build-logic/            # Convention plugin tmdb.module
├── core/                   # Libraries
│   ├── common/ model/      #   Kernel
│   ├── network/ database/ datastore/ security/
│   ├── di/ ios/            #   Wiring
│   └── testing/
├── service/                # Services
│   ├── title/              #   domain / data / fake
│   ├── favorites/
│   └── settings/
├── cmp/                    # Compose Multiplatform app
│   ├── designsystem/
│   ├── feature/            #   onboarding, home, title-details, favorites
│   ├── composeApp/         #   App(), navigation
│   ├── androidApp/
│   └── iosApp/
├── native-android/         # Standalone Android app
├── native-ios/             # Standalone iOS app
├── architecture-test/      # Konsist rules
└── docs/                   # architecture.md, feature specs, screenshots
```

## Tech stack and decisions

Versions: [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

### Local

| Choice | Why |
|---|---|
| SQLDelight, one database per service | Typed SQL on both platforms, observed as `Flow`; no cross-service joins |
| SQLCipher 4 | Encrypted databases on Android and iOS |
| DataStore + AES-GCM | Encrypted settings; `EncryptedSharedPreferences` is deprecated |

### Network

| Choice | Why |
|---|---|
| Ktor (OkHttp / Darwin) + kotlinx.serialization | One multiplatform client; `MockEngine` for tests |
| `apiCall { }` → `AppError` | Callers handle four error cases, not exceptions |
| Token injected at build time, obfuscated | Never in source; a client token can still be extracted, a backend proxy is the real fix |
| HTTPS only, no body logging in release, no pinning of TMDB | Pinning a third-party certificate breaks when it rotates |

### Security

| Choice | Why |
|---|---|
| Master key in Android Keystore / iOS Keychain | Never leaves the device |
| One random passphrase per database, encrypted with the master key | Opens the SQLCipher database; an unreadable database is recreated from TMDB |
| Databases and keys excluded from OS backups | A restored database without its key can't be opened |

```mermaid
flowchart LR
  MK["Master key (Keystore / Keychain)"] -->|encrypts| PP["DB passphrase"] -->|opens| DB["SQLCipher DB"]
  MK -->|AES-GCM| DS["DataStore settings"]
```

### Other

- **DI**: Koin.
- **UI**: Compose Multiplatform / Jetpack Compose / SwiftUI.
- **Images**: Coil 3 / Nuke.
- **iOS interop**: SKIE (Swift-friendly Kotlin API).
- **Quality**: Detekt + ktlint, Kover (80% on `domain` / `data`), Konsist.

## Getting started

Requirements:

- JDK 21.
- Android SDK (`sdk.dir` in `local.properties`).
- macOS + Xcode 16+ for iOS. Without them the iOS targets are skipped.

Add your TMDB **API Read Access Token** as `TMDB_ACCESS_TOKEN` in `secrets.properties` (or as an environment
variable). Without it, TMDB calls fail with `Unauthorized`.

```bash
cp secrets.properties.example secrets.properties
```

**cmp**

- Android: run the command below.
- iOS: open `cmp/iosApp/iosApp.xcodeproj` in Xcode.

```bash
./gradlew :cmp:androidApp:installDebug
```

**native-android / native-ios**

1. Publish the shared core with the command below.
2. Open `native-android/` in Android Studio, or `native-ios/TmdbNative.xcodeproj` in Xcode, and run.
3. Details: [`native-android/README.md`](native-android/README.md), [`native-ios/README.md`](native-ios/README.md).

```bash
./gradlew publishSharedCore
```

## Testing and CI

- Unit tests run as Android host tests (JVM) by default; `commonTest` only for code Kotlin/Native may run differently.
- No mocking library: service fakes, in-memory SQLDelight, Ktor `MockEngine`.
- Keystore, Keychain and SQLCipher drivers are tested on a device and simulator, locally.

All CI checks (Detekt, host tests, Kover, Konsist):

```bash
./gradlew detekt testAndroidHostTest koverVerify :architecture-test:test
```

One module:

```bash
./gradlew :<module>:testAndroidHostTest
```

CI ([`ci.yml`](.github/workflows/ci.yml)):

- Runs these checks on Ubuntu for pushes and pull requests to `main`.
- App builds, device / simulator tests and the native apps run locally.

## License

MIT — see [LICENSE](LICENSE).

## Disclaimer

This product uses the TMDB API but is not endorsed or certified by [TMDB](https://www.themoviedb.org/).
