# Copilot / AI agent instructions — Subliminal Healing

Summary
- Small single-module Android app using **Jetpack Compose (Material3)**. Minimal codebase; UI lives in `app/src/main/java/com/example/subliminalhealing/ui/` and entry point is `MainActivity.kt`.

Quick facts
- Build: Gradle (use the included wrapper) — `./gradlew build`, `./gradlew :app:assembleDebug`
- Tests: unit tests `./gradlew test`, instrumented tests (device/emulator) `./gradlew connectedAndroidTest`
- Compose previews are available via `@Preview` annotated composables (see `MainActivity.kt`) and can be opened in Android Studio.
- Dependency versions and plugin aliases live in `gradle/libs.versions.toml` (add new libraries there and reference via `libs` when possible).

What to know about project structure
- Single module: `:app` (see `settings.gradle.kts`).
- UI is small and organized under `ui.theme` (colors, typography, theme helper functions). Keep composables near UI/feature code.
- No network, DI (Hilt/Dagger), or repository layers present — changes that introduce them should add clear tests and update `libs.versions.toml`.

Conventions & patterns (discoverable)
- Use the Compose BOM (`platform(libs.androidx.compose.bom)`) to keep Compose versions consistent.
- Kotlin jvmTarget is `11` (set in `app/build.gradle.kts`). Respect Java 11 compatibility when adding libraries or code.
- Keep UI logic in composables; small, previewable building blocks are preferred (see `Greeting()` in `MainActivity.kt`).
- Centralize new dependency versions in `gradle/libs.versions.toml` instead of hardcoding in module build files.

Common tasks and useful examples
- Add a dependency: edit `gradle/libs.versions.toml` then reference it in `app/build.gradle.kts` via `implementation(libs.some.lib)`.
- Add a small composable and preview:
  - Add file under `app/src/main/java/com/example/subliminalhealing/ui/`.
  - Annotate with `@Composable` and if helpful add `@Preview(showBackground = true)` to enable Studio preview.
- Run locally: `./gradlew :app:installDebug` (device/emulator attached) then open app.

Testing and CI notes
- This repo uses JUnit 4 and AndroidX test runner (see `testInstrumentationRunner` in `app/build.gradle.kts`).
- Instrumented tests require an emulator or device; use `./gradlew connectedAndroidTest`.

When making changes
- Keep PRs small and focused. If you add new features that expand architecture (networking, new modules, DI), update this doc and `gradle/libs.versions.toml`.
- Document any added AOSP/AGP or Kotlin plugin requirements (AGP and Kotlin versions are in `gradle/libs.versions.toml`).

What I could not find (ask maintainers if needed)
- Contribution or PR policy (branch naming, review rules, linters). If there are non-obvious rules, ask the repo owner and add a short section here.

If something is unclear, ask which target (device API, minSdk/backwards compatibility) or whether to follow any unstated team norms before implementing larger architectural changes.

— End
