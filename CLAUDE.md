# RegAssist

MVP Android app (Kotlin, Jetpack Compose, Material 3) that helps two-wheeler dealers and showroom staff fill Form 20 (vehicle registration) without errors.

The Gradle project and package are named `RegAssist` / `com.theloop.regassist`.

## Architecture

- Single `app` module.
- MVVM with unidirectional data flow: the ViewModel exposes a `UiState`; the UI sends events back.
- Kotlin Coroutines/Flow, Hilt for DI, Room for local storage, Navigation Compose.
- Nothing more unless a feature needs it.

## Principles

- DRY, KISS, YAGNI.
- No speculative abstractions and no unused code.
- No base classes or interfaces with only one implementation, unless needed for testing.

## Structure

- Package by feature: e.g. `feature/form`, `feature/drafts`, `core/ui`, `core/data`.
- Reusable UI components live in `core/ui`. Screens compose them, never duplicate them.

## Code style

- Short, clear comments, only where the intent isn't obvious.

## Testing

- Every validation rule has a unit test.

## Build

- Declare all dependencies and versions in `gradle/libs.versions.toml`.
- Build and test: `./gradlew assembleDebug testDebugUnitTest`
