---
name: android-development
description: Modern Android development with Kotlin, the Android SDK, Jetpack libraries, Activity and Fragment lifecycles, runtime permissions, and Gradle builds. Use when starting, configuring, or maintaining an Android app project.
---

# Android Development

## When to Use

Use this skill when you:
- Create or configure an Android app module.
- Add or upgrade Jetpack libraries.
- Work with Activity, Fragment, Service, or Application lifecycles.
- Request runtime permissions.
- Configure Gradle build files, variants, or signing.

## Project Setup

- Use Kotlin as the primary language. Android has been Kotlin-first since 2019; Jetpack samples and documentation target Kotlin.
  - Source: https://developer.android.com/kotlin/first
- Use Android Studio with the latest stable Android Gradle Plugin (AGP). AGP 9.0+ enables built-in Kotlin support, so you no longer apply `org.jetbrains.kotlin.android`.
  - Source: https://developer.android.com/build/migrate-to-built-in-kotlin
- Keep `compileSdk` at the latest stable API level. Set `minSdk` to the lowest API level you support. Set `targetSdk` to the latest stable level.
  - Source: https://developer.android.com/build/gradle-build-overview

## Gradle Structure

- Top-level `build.gradle.kts` declares plugins with `apply false`.
- Module `build.gradle.kts` applies plugins and configures `android { }`.
- Use Version Catalogs (`libs.versions.toml`) for dependency versions.
- Use `dependencyResolutionManagement` with `repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)` and `google()` + `mavenCentral()`.
  - Source: https://developer.android.com/build/gradle-build-overview

## Lifecycle

- Activities expose six core callbacks: `onCreate`, `onStart`, `onResume`, `onPause`, `onStop`, `onDestroy`. Move work to the right callback; do not block the main thread.
  - Source: https://developer.android.com/guide/components/activities/activity-lifecycle
- Prefer lifecycle-aware components: `LifecycleObserver`, `repeatOnLifecycle`, `flowWithLifecycle`. Avoid manual observer setup in activity callbacks.
- Use `ViewModel` to hold UI state across configuration changes. Use `SavedStateHandle` for process death survival.
- Use `LifecycleService` for services that need lifecycle awareness.
  - Source: https://developer.android.com/jetpack/androidx/releases/lifecycle

## Permissions

- Declare permissions in `AndroidManifest.xml`. Dangerous permissions require runtime requests on Android 6.0+ (API 23+).
- Group related permissions and request them at the moment of need, with rationale.
- Use `ActivityResultContracts.RequestPermission()` / `RequestMultiplePermissions()` instead of the deprecated `onRequestPermissionsResult`.
- Handle the "Don't ask again" case gracefully.
  - Source: https://developer.android.com/guide/topics/manifest/permission-element

## Jetpack Libraries

- Add dependencies from Google Maven: `google()` repository.
- Common libraries: `androidx.core:core-ktx`, `androidx.lifecycle:lifecycle-runtime-ktx`, `androidx.activity:activity-compose`, `androidx.room`, `androidx.work:work-runtime-ktx`.
- Keep versions aligned with a BOM where available (Compose BOM).
  - Source: https://developer.android.com/jetpack/getting-started

## Kotlin and AGP Compatibility

- Check the AGP/Kotlin/D8/R8 compatibility table before upgrading Kotlin.
  - Source: https://developer.android.com/build/kotlin-support

## Checklist

- [ ] Kotlin-first, no Java unless required.
- [ ] Latest stable AGP and compileSdk.
- [ ] Version catalog for dependencies.
- [ ] Lifecycle-aware code, no heavy work in callbacks.
- [ ] Runtime permissions requested at point of use with rationale.
- [ ] ProGuard/R8 rules verified for release builds.
