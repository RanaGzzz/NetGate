---
name: kotlin-architecture
description: Kotlin best practices, MVVM, Clean Architecture, coroutines, Flow, StateFlow, and dependency injection for Android. Use when designing app layers, data flow, state management, or concurrency.
---

# Kotlin Architecture

## When to Use

Use this skill when you:
- Design app layers (UI, domain, data).
- Manage UI state with Flow/StateFlow.
- Use coroutines for async work.
- Set up dependency injection.
- Apply MVVM or Clean Architecture.

## Architecture Layers

- Follow the recommended Android architecture: UI layer, domain layer (optional), data layer.
- UI layer: ViewModel exposes UI state; Composables/Activities render state and send events.
- Data layer: repositories aggregate data sources.
- Use a single-activity app with Navigation where possible.
  - Source: https://developer.android.com/topic/architecture/recommendations

## MVVM

- ViewModel holds UI state and business logic. It survives configuration changes.
- Expose state as `StateFlow<UiState>`; collect with `collectAsStateWithLifecycle`.
- Do not send one-off events from ViewModel to UI; process events in ViewModel and update state.
- Use `SavedStateHandle` for state that must survive process death.

## Clean Architecture

- Keep domain logic in use cases (interactors) independent of Android framework.
- Repositories define interfaces in domain; implementations live in data.
- Map between data models and domain models at boundaries.

## Coroutines

- Use structured concurrency: coroutines form a parent-child tree; cancellation propagates.
- Use `viewModelScope` in ViewModel, `lifecycleScope` in UI.
- Inject dispatchers (`Dispatchers.IO`, `Dispatchers.Default`, `Dispatchers.Main`) instead of hard-coding, to enable testing.
- Never block the main thread; use suspending functions.
  - Source: https://kotlinlang.org/docs/coroutines-overview.html
  - Source: https://developer.android.com/kotlin/coroutines/coroutines-best-practices

## Flow and StateFlow

- `Flow` is a cold stream; use it for sequences of values.
- `StateFlow` is a hot flow that always holds the latest state; use it for UI state.
- Use `stateIn(scope, SharingStarted.WhileSubscribed(5000), initialValue)` to convert cold flows to StateFlow.
- Use `combine`, `map`, `flatMapLatest` to build pipelines.
- Respect context preservation and exception transparency.
  - Source: https://kotlinlang.org/docs/coroutines-flow.html

## Dependency Injection

- Use Hilt or manual constructor injection. Inject interfaces, not concrete classes.
- Inject dispatchers and scopes for testability.
- Scope instances appropriately (Singleton, ViewModelScoped, ActivityScoped).

## Checklist

- [ ] Layers separated; domain independent of framework.
- [ ] ViewModel exposes StateFlow; UI collects lifecycle-aware.
- [ ] Coroutines use structured concurrency and injected dispatchers.
- [ ] Flow operators used correctly; StateFlow for state.
- [ ] DI provides testable seams (dispatchers, repositories).
- [ ] No business logic in Composables or Activities.
