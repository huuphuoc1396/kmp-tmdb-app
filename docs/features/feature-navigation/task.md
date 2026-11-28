# Feature navigation

Status: Confirmed
Source: chat (2026-11-28), based on the navigation patterns in `docs/architecture.md` section 15 (Airbnb Trio,
Android "Modularize navigation code")

## Goal
In the `cmp/` app only the app shell knows the routes today: every screen raises domain callbacks (`Title`,
`TitleId`) and the shell turns them into routes. As the graph grows, every new link between features means editing
the shell. Source features should pick their destination themselves through the target feature's `nav` module
(the route key), knowing the key but never the target's screen. The shell then only registers screens and handles
special back-stack rules. Users see no change. Navigation stays on Navigation Compose (Nav2).

## Scope
### In scope
- A `nav` module for `title-details` (route and args, including conversion to and from `TitleId`) and for
  `favorites`: the two features other features navigate to.
- Home, My favorites and Title details choose their destination through those `nav` modules.
- The app shell receives those navigation requests through one shared exit instead of one callback per link.
- `docs/architecture.md` (5.4 and section 11) and `CLAUDE.md` describe the new way features navigate.

### Out of scope
- Moving to Navigation 3 (a later, separate task).
- Result types (a destination returning a value).
- `nav` modules for onboarding and Home: no other feature navigates to them, so their routes stay in `ui`.
- Changing the on-demand rule in `docs/architecture.md` 5.5.
- `native-android/` and `native-ios/`.
- Any change users can see.

## User flow
Unchanged from today:
1. Finishing onboarding opens Home; Back does not return to onboarding.
2. On Home, tapping a title (featured, popular or a favorite) opens its Title details; "See all" opens My favorites.
3. On My favorites, tapping a title opens its Title details.
4. On Title details, tapping a related title opens another Title details on top; Back returns to the previous screen.

## UI states
| State | When | What the user sees / can do |
|---|---|---|
| Unchanged | Every screen | Same states as today; this task only changes how destinations are chosen |

## Acceptance criteria
- **AC-1** Existing flows unchanged
  - Given the app on Android or iOS
  - When the user goes through each step of the user flow, including Back
  - Then the screens shown and the back stack are the same as before this change
- **AC-2** Source features choose their destination
  - Given Home, My favorites and Title details
  - When the user taps something that leads to another feature
  - Then that feature builds the destination route from the target's `nav` module, and the app shell no longer
    turns domain values into routes for those flows
- **AC-3** Destinations are tested
  - Given the ViewModel tests of each source feature
  - When a title or "See all" is tapped
  - Then the test checks the exact destination route, including the title's ID and type (movie or series)
- **AC-4** Title details route round-trips
  - Given a movie ID and a series ID
  - When each is turned into the Title details route and back
  - Then the same ID and type come back (covered by a test)
- **AC-5** Architecture rules hold
  - Given the build and the architecture tests
  - When they run
  - Then no `ui` depends on another `ui`, each `nav` depends only on `core:model` and imports no framework, and
    all checks pass
- **AC-6** Onboarding and Home stay as they are
  - Given the onboarding and Home routes
  - When this change is done
  - Then both routes are still in their `ui` modules and the app shell still handles onboarding → Home, removing
    onboarding from the back stack
- **AC-7** Docs match
  - Given `docs/architecture.md` and `CLAUDE.md`
  - When a developer reads how features navigate
  - Then they describe source features using the target's `nav` and the shell's role, with no stale callback-only
    wording

## Edge cases
- **EC-1** Process death while on nested Title details -> reopening restores the same back stack with the same
  titles, on Android and iOS.
- **EC-2** A title tapped twice quickly -> same behavior as today.
- **EC-3** iOS swipe-back and Android system Back -> same behavior as today.

## Constraints
- `cmp/` only; Navigation Compose (Nav2) as today, Android and iOS.
- `nav` modules follow the existing rules: only `core:model`, no frameworks (Konsist), created on demand (5.5).
- Navigation 3 is left for later because its multiplatform support is still alpha on iOS; routes should stay
  plain data so that move stays small.
- Existing behavior must not change.

## Open questions
- None.

## Change log
- 2026-11-28: Initial version.
