---
name: droidlab-ui-ux
description: Use when building or refining DroidLab Jetpack Compose screens, Material 3 theming, navigation routes, accessibility semantics, or responsive layouts.
---

# DroidLab UI/UX

## Overview

DroidLab uses a clean, dark-first Material 3 Compose UI with honest states and accessible semantics. Keep UI refinement scoped—do not redesign unrelated screens when broader UI polish is deferred (`docs/ROADMAP.md`).

## Design System & Primitives

Reuse `core/designsystem/` and `core/navigation/` instead of ad-hoc styling (`Theme.kt`, `Components.kt`, `LabShell.kt`):

- **Theme (`LabTheme`):**
  - Dark: background `#101418`, surface `#1B222B`, primary `#34D399`, surfaceVariant `#26313A`.
  - Light: background `#F4F7F6`, surface `#FFFFFF`, primary `#006B50`, surfaceVariant `#E2EBE8`.
  - Respect `ThemeMode` (`Dark`, `Light`, `System`).
- **Layout Primitives:**
  - Wrap screens in `Page(title)` (`widthIn(max = 760.dp)`, `verticalScroll`, `20.dp` horizontal / `24.dp` vertical padding, `16.dp` spacing, heading semantics).
  - Use `Section(title)` for subheadings (applies `semantics { heading() }`).
  - Use `ChoiceMenu(...)` for single-choice dropdown controls.
  - Responsive grids use `BoxWithConstraints` (e.g., `Dashboard.kt` switches 1 vs 2 columns at `500.dp`).
- **Navigation (`LabShell`):**
  - Bottom `NavigationBar` (`Home`, `Automation`, `Settings`) appears only on top-level tabs; module routes show `TopAppBar` back navigation and `BackHandler`.
  - Preserve per-route state with `rememberSaveable` and `rememberSaveableStateHolder`.

## Accessibility & Honesty Rules

- **String resources:** All visible text and `contentDescription` values use `R.string.*` (`@StringRes`, `stringResource(...)`). Avoid hardcoded UI prose.
- **Semantics & touch targets:** Apply `Role.Switch` / `toggleable` on custom switch rows, `min = 56.dp` (at least `48.dp`) touch targets, `heading()` on titles/sections, `null` contentDescription for decorative icons, explicit descriptions for interactive icons.
- **No fake state:** Unimplemented modules/features must stay visibly marked (`ModuleDetails`, `availability`); never render simulated live battery, notifications, or telemetry.
- **Verification checks:** Test light/dark/system themes, narrow width (`< 500.dp`), rotation, large font scaling, and TalkBack traversal on any modified screen.
