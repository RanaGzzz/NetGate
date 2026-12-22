---
name: android-testing
description: Android testing with JUnit, Robolectric, instrumented tests, coroutine testing with TestDispatchers, code coverage, and regression prevention. Use when writing, running, or reviewing Android tests.
---

# Android Testing

## When to Use

Use this skill when you:
- Write unit, Robolectric, or instrumented tests.
- Test coroutines, Flow, or ViewModel.
- Set up coverage reporting.
- Prevent regressions in critical paths.

## Test Types

- Local (host JVM) tests: fast, run on the build machine. Include Robolectric tests that simulate Android.
- Instrumented tests: run on a device/emulator; use for real device behavior.
- Prefer local tests; use instrumented tests only when device fidelity is required.
  - Source: https://developer.android.com/training/testing/instrumented-tests

## JUnit

- Use JUnit 4 or JUnit 5. AndroidX Test provides JUnit4 rules and extensions.
- Name tests clearly: `methodName_condition_expectedResult`.
- Use `@Before`/`@After` for setup and teardown.

## Robolectric

- Robolectric runs Android framework code on the JVM without an emulator.
- Move an instrumented test to `test/` and add Robolectric dependencies to convert it.
- Use `@Config(sdk = [...])` to target specific API levels.
  - Source: https://developer.android.com/training/testing/local-tests/robolectric

## Instrumented Tests

- Use `AndroidJUnitRunner` as the test runner.
- Use AndroidX Test libraries: `androidx.test:core`, `runner`, `rules`, `ext:junit`, `espresso-core`.
- Keep instrumented tests focused; they are slow.
  - Source: https://developer.android.com/training/testing/instrumented-tests/androidx-test-libraries/test-setup

## Coroutine Testing

- Use `runTest` from `kotlinx-coroutines-test` to run suspending tests.
- Inject `TestDispatcher` and share one `TestCoroutineScheduler` for deterministic execution.
- Replace `Dispatchers.Main` in tests using `Dispatchers.setMain`/`resetMain`.
- Use `advanceUntilIdle()` or `runCurrent()` to control virtual time.
  - Source: https://developer.android.com/kotlin/coroutines/coroutines-best-practices
  - Source: https://developer.android.com/codelabs/advanced-android-kotlin-training-testing-survey

## Flow and State Testing

- Use Turbine or `test` operator to assert emissions.
- Assert initial, intermediate, and terminal states.
- Test error and cancellation paths.

## Code Coverage

- Enable `enableUnitTestCoverage` and `enableAndroidTestCoverage` in build types.
- Generate reports with `createVariantNameUnitTestCoverageReport` / `createVariantNameAndroidTestCoverageReport`.
- Use coverage as a guide, not the only quality metric.
  - Source: https://developer.android.com/studio/test/coverage-report

## Regression Prevention

- Add tests for every fixed bug.
- Use deterministic signals (gates, latches, observers) instead of `Thread.sleep`.
- Test concurrency and interleaving scenarios with controlled dispatchers.
- Run tests in CI on every change.

## Checklist

- [ ] Tests are deterministic (no Thread.sleep).
- [ ] Coroutines tested with runTest and TestDispatcher.
- [ ] Critical paths have regression tests.
- [ ] Coverage enabled and reviewed.
- [ ] Instrumented tests reserved for device-specific behavior.
