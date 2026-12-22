---
name: android-ui-ux
description: Android UI and UX with Material Design 3, Jetpack Compose, accessibility, responsive and adaptive layouts, design systems, and animations. Use when building or reviewing Android screens, components, themes, or motion.
---

# Android UI/UX

## When to Use

Use this skill when you:
- Build or review screens, components, or themes.
- Apply Material Design 3 styling.
- Improve accessibility, responsiveness, or motion.
- Adapt layouts for tablets, foldables, or large screens.

## Material Design 3

- Material 3 is the latest Material Design iteration. Use it as the design system baseline.
  - Source: https://developer.android.com/design/ui/mobile/guides/components/material-overview
- In Compose, use `MaterialTheme` with color schemes, typography, and shapes. Prefer dynamic color on Android 12+ (API 31+).
- Use tonal palettes and color roles (primary, on-primary, primary-container, etc.) to meet contrast by default.
  - Source: https://developer.android.com/develop/ui/compose/designsystems/material3
- Components come in five groups: action, containment, navigation, selection, text input.

## Jetpack Compose

- Compose is the recommended UI toolkit for new apps.
- Keep composables stateless where possible; hoist state up.
- Use `remember`, `rememberSaveable`, and `derivedStateOf` correctly.
- Avoid heavy work inside composition; move to ViewModel or use `LaunchedEffect`/`DisposableEffect`.

## Accessibility

- Target WCAG contrast: 4.5:1 for body text, 3:1 for large text and non-text elements.
- Specify font sizes in `sp` so users can scale text. Do not make body text smaller than 12 sp.
- Use built-in components (`Button`, `Switch`, `Checkbox`) which carry semantics by default.
- Add `semantics { }` modifiers for custom components: `role`, `stateDescription`, `contentDescription`.
- Provide cues beyond color (icons, position, patterns).
- Add descriptions to media content.
  - Source: https://developer.android.com/guide/topics/ui/accessibility/principles

## Responsive and Adaptive Layouts

- Design for window size classes (compact, medium, expanded) rather than device types.
- Use adaptive methods: reflow, reveal, presentation change.
- Avoid locking to portrait-only; letterboxing occurs on resize.
- Use canonical layouts (list-detail, feed, supporting pane) for large screens.
  - Sources: https://developer.android.com/design/ui/mobile/guides/layout-and-content/adapt-layout
  - https://developer.android.com/develop/ui/views/layout/canonical-layouts

## Animations

- Animate visibility and motion to make state changes clear and polished.
- In Compose, use `animateContentSize`, `AnimatedVisibility`, `animateColorAsState`, and `Transition`.
- Keep animations short (150–300 ms) and respect reduced-motion preferences.
- Use property animation (`android.animation`) for View-based UI.
  - Source: https://developer.android.com/develop/ui/views/animations/overview

## Checklist

- [ ] Material 3 theme with color roles and typography.
- [ ] Dynamic color where supported.
- [ ] Accessibility: contrast, sp units, semantics, cues beyond color.
- [ ] Layouts adapt to window size classes; no portrait lock.
- [ ] Motion is purposeful, short, and reduced-motion aware.
- [ ] Components use built-in accessible primitives.
