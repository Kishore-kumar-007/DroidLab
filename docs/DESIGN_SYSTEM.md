# DroidLab Design System (`0.7.x` Phase C)

- **Status:** Implemented and verified on `RMX3853` in `v0.8.0-alpha` (`v0.7.2-alpha` baseline `0df3bf6`, branch `feature/design-system`)
- **Target module:** Single `:app` module (`com.nammagamingtamil.droidlab`)
- **Compatibility:** `minSdk 29` (Android 10+) through `compileSdk / targetSdk 34`, verified against offline pinned dependencies (`gradle/libs.versions.toml`).

---

## 1. `v0.7.2-alpha` Baseline Audit

Baseline capture on primary handset (`RMX3853`) and static inspection of `core/`, `app/`, and `feature/` establish the exact baseline before Phase C implementation:

- **Captured screenshots:**
  - Dashboard (`v072-dashboard.png`): `TopAppBar("DroidLab")` + `Page(R.string.home)` (`headlineLarge` `"Dashboard"`) + single-dropdown `"Selected profile"` card + uncarded helper note consume excessive upper-viewport height, clipping the bottom `SystemLab` card above the `NavigationBar`. All 6 module cards display only a `10.dp` circle dot, title, and a 1-line subtitle (`"Desktop"`, `"Audio"`, `"Files"` on inactive modules), with no module icons, passive status badges, disclosure cues, or quick actions.
  - Settings (`v072-settings.png`): `TopAppBar("DroidLab")` + `Page(R.string.settings)` + `"Appearance"` single-dropdown card + 6-row `"Dashboard shortcuts"` `Surface` + uncarded `"Privacy"` text push the `"About"` section heading halfway off the bottom edge above the `NavigationBar`.
- **Captured `gfxinfo` & memory baseline (`RMX3853`):**
  - `19` frames rendered, `1` janky (`5.26%`), `50th = 6 ms`, `90th = 14 ms`, `TOTAL PSS = 50,842 KiB`.

### Confirmed UI & Architectural Defects in `v0.7.2-alpha`

| Area | Evidence in Code & Captures | Impact | Resolution |
| --- | --- | --- | --- |
| **Duplicate header chrome** | `LabShell.kt` draws `TopAppBar("DroidLab")` on every route; `Dashboard`, `Automation`, `Settings`, and `ModuleDetails` add a second `headlineLarge` via `Page()`; `SystemLabScreen.kt` stacks `TopAppBar` + `ScrollableTabRow` + `Page(sections[section])`. | ~130–160 dp wasted vertical header budget; clips `SystemLab` and `About` at scroll=0; redundant `"DroidLab"` / `"Dashboard"` titles. | Top-level tabs surface brand mark + tab title in `TopAppBar` and set `showHeader = false` in `Page()`; `Page()` reduces top/vertical padding and uses `titleLarge` header when shown. |
| **Excessive & uneven surfaces** | `ChoiceMenu()` wraps a single `OutlinedButton` dropdown inside a full-width `Surface`; `automation_info` and `privacy_info` sit ungrounded directly on background; `Settings` 6-toggle card lacks dividers or icons. | Extra tap depth for 3–4 choice selectors; weak visual grouping and hierarchy. | Replace 3–4 option menus with 1-tap `LabSegmentedSelector`; wrap informational notes in `LabInfoBanner`; group cards consistently via `LabCard` + `HorizontalDivider`. |
| **Incomplete Material 3 tokens** | `Theme.kt` passes only 8 of ~29 `ColorScheme` roles (`primary`, `onPrimary`, `secondaryContainer`, `onSecondaryContainer`, `background`, `surface`, `surfaceVariant`, `onSurfaceVariant`) and omits `typography` and `shapes`. | Uncalibrated `error`, `outline`, `surfaceContainer*`, and `primaryContainer` defaults; default M3 `headlineLarge` (`32.sp`) inflates page headers. | Define complete light/dark `ColorScheme` matrices, `LabTypography`, `labShapes(style)`, and `LabTokens` via `CompositionLocalProvider`. |
| **Inconsistent module theme overrides** | `NotiScreen.kt` and `FocusScreen.kt` detect dark mode via `colors.background.red < 0.5f`; `FileLabScreen.kt`, `AudioScopeScreen.kt`, `ArchLinkScreen.kt`, and `SystemLabScreen.kt` check `colors.surface.luminance() < 0.4f`, each copying only `primary`/`onPrimary`. | Any style whose dark palette raises `background.red >= 0.5f` or `surface.luminance() >= 0.4f` (or light palette falls below) would invert untouched module accents. | Enforce strict threshold invariants across all 8 `(ThemeStyle, isDark)` palettes (tested in `ThemeSystemTest.kt`) while leaving module interiors untouched. |
| **Offline icon dependency gap** | `gradle/libs.versions.toml` pins `androidx.compose.material:material-icons-core` only (`material-icons-extended` and `ui-tooling-preview` are absent). | No vector icons on Dashboard cards, Settings rows, status badges, or disclosures without custom pure-Kotlin glyphs. | Use `core/designsystem/LabIcons.kt` pure-Kotlin `ImageVector` objects (`24.dp` grid) + `R.drawable.lab_mark` (`material-icons-core` remains for shell `Home`/`PlayArrow`/`Settings`/`ArrowBack`/`ArrowDropDown`). |

---

## 2. Approach A Architecture — Tokenized Compose Design System

DroidLab adopts **Approach A (Tokenized Compose System)** inside the existing `:app` module with unidirectional data flow and strict module isolation:

1. **Preference & Model Layer (`core/model/Registry.kt`, `core/preferences/ChoiceStore.kt`, `app/LabViewModel.kt`):**
   - Add `ThemeStyle` (`MaterialExpressive`, `CyberNeon`, `FrostedGlass`, `AmoledMinimal`) and `VisualEffects` (`Standard`, `Reduced`, `Minimal`).
   - Default `ThemeStyle` is `MaterialExpressive` for smooth migration from `v0.7.2-alpha`; default `ThemeMode` remains `Dark` and default `VisualEffects` is `Standard`.
   - Extend `Choices` with defaulted trailing properties (`style = ThemeStyle.MaterialExpressive`, `effects = VisualEffects.Standard`) so existing 3-argument callers continue to compile.
   - Persist `theme_style` and `visual_effects` in the `"foundation"` DataStore (`ChoiceStore`) with safe fallback on unknown/corrupt keys.

2. **Token & Theme Engine (`core/designsystem/Theme.kt`, `Typography.kt`, `LabIcons.kt`):**
   - `LabTokens` (`@Immutable`) supplies surface hierarchy, borders, translucent glass alpha, semantic status palettes, spacing/radius rhythm, and resolved motion flags via `LocalLabTokens` (`LabThemeTokens.current`).
   - `LabThemeActions` (`LocalLabThemeActions`) distributes `onMode`, `onStyle`, and `onEffects` cleanly from `MainActivity` without breaking `LabShell` or `Settings` call signatures during staged work or tests.
   - Pure JVM-testable resolvers (`resolveColorScheme`, `resolveLabTokens`, `effectiveVisualEffects`, `moduleAccent`, `onModuleAccent`, `moduleBadgeContainer`, `onModuleBadgeContainer`) decouple token verification from Android UI runtime.

3. **Source Compatibility & Boundary Rules:**
   - **Preserved signatures:** `LabTheme(isDark)`, `useDarkTheme(mode)`, `Page(title)`, `Section(title)`, `ChoiceMenu(title, selected, options, label, select)`, `ModuleDetails(module)`, and `ArchShareActivity`'s `LabTheme(useDarkTheme(ThemeMode.System))` call site remain source-compatible.
   - **Untouched internals:** Do not modify feature interiors/backends (`feature/{notiflow,focusos,filelab,audioscope,archlink,systemlab}/`), Room schemas, `AndroidManifest.xml` permissions, signing config, `gradle/libs.versions.toml`, or `res/values/strings.xml`.
   - **String isolation:** All new design-system, Dashboard, and Settings strings live exclusively in `app/src/main/res/values/design_system.xml` (`ds_*` prefix).
   - **Passive Dashboard rule:** Dashboard status chips and quick actions read only cheap passive in-memory state (`NotiAccess`, `FocusStore`, `ArchLinkService.state`, `LabApplication.audioScope.state`), `contentResolver.persistedUriPermissions`, and one-shot sticky `Intent.ACTION_BATTERY_CHANGED`. Dashboard composition must **never** invoke `ArchLinkService.startOnOpen`, `ArchLinkService.start`, `AudioScopeModel.start`, Bluetooth scans, or background polling loops.

---

## 3. Full Design Token Matrix (All 4 Styles × Light & Dark)

### 3.1 Material 3 `ColorScheme` Hex Tokens

| Token | Material Expressive Dark | Material Expressive Light | Cyber Neon Dark | Cyber Neon Light | Frosted Glass Dark | Frosted Glass Light | AMOLED Minimal Dark | AMOLED Minimal Light |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `primary` | `#34D399` | `#006B50` | `#22E6F2` | `#006B78` | `#60C5FF` | `#005F94` | `#E8EEF2` | `#14191F` |
| `onPrimary` | `#03261A` | `#FFFFFF` | `#002226` | `#FFFFFF` | `#032338` | `#FFFFFF` | `#0A0D10` | `#FFFFFF` |
| `primaryContainer` | `#0F4F3B` | `#B8F3DA` | `#08444D` | `#B8F2FA` | `#12486B` | `#C7E7FF` | `#232A31` | `#DDE3E9` |
| `onPrimaryContainer` | `#A7F3D0` | `#002117` | `#AEFAFF` | `#002025` | `#CBEBFF` | `#001E33` | `#F0F5F9` | `#0B0E11` |
| `secondary` | `#7DD3C0` | `#2B6656` | `#D97BFF` | `#7C22B8` | `#7CE8D1` | `#146657` | `#7CD4C0` | `#0E6655` |
| `onSecondary` | `#072B24` | `#FFFFFF` | `#2C043F` | `#FFFFFF` | `#042923` | `#FFFFFF` | `#052820` | `#FFFFFF` |
| `secondaryContainer` | `#19483C` | `#C6F3DE` | `#401658` | `#EEDBFF` | `#144B41` | `#BDF2E6` | `#183630` | `#C7EFE5` |
| `onSecondaryContainer` | `#BAF7DC` | `#10392B` | `#F4D6FF` | `#2A0545` | `#C2FAED` | `#02241E` | `#C3F5E8` | `#062B24` |
| `tertiary` | `#76ADFF` | `#1B5DA8` | `#4ADE80` | `#0D6E3B` | `#A5B4FC` | `#434EA8` | `#93C5FD` | `#1E559B` |
| `onTertiary` | `#0B2447` | `#FFFFFF` | `#032610` | `#FFFFFF` | `#171F4F` | `#FFFFFF` | `#0B2340` | `#FFFFFF` |
| `tertiaryContainer` | `#1D3B68` | `#D7E6FF` | `#104425` | `#C2F5D7` | `#2D3878` | `#DFE2FF` | `#1C324E` | `#D7E7FF` |
| `onTertiaryContainer` | `#D4E4FF` | `#062044` | `#BBF7D0` | `#032412` | `#E0E7FF` | `#101752` | `#DBEAFE` | `#071F40` |
| `background` | `#101418` | `#F4F7F6` | `#070B12` | `#EEF4FA` | `#0B131E` | `#E8F0F8` | `#000000` | `#FFFFFF` |
| `onBackground` | `#E8F0EE` | `#111C18` | `#EAF6FF` | `#0B1726` | `#EEF5FC` | `#0F1D2C` | `#F5F7FA` | `#0B0E11` |
| `surface` | `#171D24` | `#FFFFFF` | `#0D1422` | `#F8FBFF` | `#142030` | `#F7FAFE` | `#0A0C0E` | `#FFFFFF` |
| `onSurface` | `#E8F0EE` | `#111C18` | `#EAF6FF` | `#0B1726` | `#EEF5FC` | `#0F1D2C` | `#F5F7FA` | `#0B0E11` |
| `surfaceVariant` | `#232C36` | `#E1ECE8` | `#152036` | `#DCE7F5` | `#1E2E42` | `#D9E6F4` | `#161A1E` | `#EDF0F3` |
| `onSurfaceVariant` | `#B7C6C4` | `#3D5049` | `#A8C2E0` | `#2D4561` | `#BACCE0` | `#354B63` | `#B3BDC7` | `#434C55` |
| `surfaceContainerLowest` | `#0B0F13` | `#FFFFFF` | `#04070C` | `#FFFFFF` | `#070D16` | `#FFFFFF` | `#000000` | `#FFFFFF` |
| `surfaceContainerLow` | `#151B22` | `#EFF4F2` | `#0A101C` | `#F1F6FC` | `#101A28` | `#F1F6FC` | `#080A0C` | `#F7F9FA` |
| `surfaceContainer` | `#1B222B` | `#E8F0ED` | `#0F1829` | `#E7EFF9` | `#162436` | `#E4EDF7` | `#0F1215` | `#F0F3F6` |
| `surfaceContainerHigh` | `#222B35` | `#E0EAE6` | `#162238` | `#DCE7F5` | `#1E2F46` | `#DAE5F2` | `#171B20` | `#E7ECEF` |
| `surfaceContainerHighest` | `#2A3440` | `#D6E2DE` | `#1E2D47` | `#CFDDF0` | `#273B56` | `#CEDCEB` | `#20252B` | `#DCE2E6` |
| `outline` | `#6F8084` | `#5E716A` | `#5186AD` | `#496582` | `#6A85A0` | `#546C85` | `#6E7882` | `#636D77` |
| `outlineVariant` | `#2D3842` | `#C7D6D0` | `#1E3A54` | `#BDD0E4` | `#334A63` | `#B7CBE0` | `#242A30` | `#D1D8DF` |
| `error` | `#F87171` | `#B91C1C` | `#FF6B81` | `#C2183B` | `#FCA5A5` | `#B91C1C` | `#F87171` | `#B91C1C` |
| `onError` | `#450A0A` | `#FFFFFF` | `#3D000D` | `#FFFFFF` | `#450A0A` | `#FFFFFF` | `#450A0A` | `#FFFFFF` |
| `errorContainer` | `#69191D` | `#FEE2E2` | `#661022` | `#FFDCE3` | `#6E1B20` | `#FEE2E2` | `#5C1418` | `#FEE2E2` |
| `onErrorContainer` | `#FEE2E2` | `#450A0A` | `#FFD9E0` | `#440312` | `#FEE2E2` | `#450A0A` | `#FEE2E2` | `#450A0A` |

### 3.2 `LabTokens` Extended Surface, Border, Geometry, and Status Matrix

| Token | Material Expressive (D / L) | Cyber Neon (D / L) | Frosted Glass (D / L) | AMOLED Minimal (D / L) |
| --- | --- | --- | --- | --- |
| `surfaceCard` | `#1B222B` / `#FFFFFF` | `#0F1829` / `#F8FBFF` | `#1A293C` @ `0.74f` / `#FFFFFF` @ `0.80f` (`1.0f` when `Minimal`) | `#0F1215` / `#F7F9FA` |
| `surfaceElevated` | `#222B35` / `#EFF4F2` | `#162238` / `#F1F6FC` | `#1E2F46` @ `0.84f` / `#FFFFFF` @ `0.90f` | `#171B20` / `#FFFFFF` |
| `surfaceSubtle` | `#232C36` / `#E1ECE8` | `#152036` / `#DCE7F5` | `#1E2E42` / `#D9E6F4` | `#161A1E` / `#EDF0F3` |
| `cardBorder` | `#2D3842` / `#C7D6D0` | `#27658A` / `#7DA3C9` | `#4A6C90` @ `0.55f` / `#9CB8D6` @ `0.65f` | `#242A30` / `#D1D8DF` |
| `cardBorderHighlight` | `#3A4956` / `#DCE7E2` | `#22E6F2` @ `0.48f` / `#006B78` @ `0.38f` | `#CBEBFF` @ `0.34f` / `#FFFFFF` @ `0.92f` | `#353E47` / `#BFC8D1` |
| `borderWidth` | `1.dp` | `1.25.dp` | `1.dp` | `1.dp` |
| `cardCorner` / `badgeCorner` | `20.dp` / `12.dp` | `14.dp` / `8.dp` | `22.dp` / `12.dp` | `16.dp` / `10.dp` |
| `statusActive` / `on` | `#34D399` / `#03261A` (D) · `#006B50` / `#FFFFFF` (L) | same shared high-contrast active ramp | same shared high-contrast active ramp | same shared high-contrast active ramp |
| `statusActiveContainer` / `on` | `#0F4F3B` / `#A7F3D0` (D) · `#C6F3DE` / `#0B3325` (L) | same | same | same |
| `statusWarning` / `on` | `#FBBF24` / `#2E1C00` (D) · `#945400` / `#FFFFFF` (L) | same | same | same |
| `statusWarningContainer` / `on` | `#4A3208` / `#FDE68A` (D) · `#FDE8C4` / `#3B2000` (L) | same | same | same |
| `statusError` / `on` | `#F87171` / `#450A0A` (D) · `#B91C1C` / `#FFFFFF` (L) | same | same | same |
| `statusErrorContainer` / `on` | `#69191D` / `#FEE2E2` (D) · `#FEE2E2` / `#450A0A` (L) | same | same | same |
| `statusNeutral` / `Container` | `onSurfaceVariant` / `surfaceSubtle` | `onSurfaceVariant` / `surfaceSubtle` | `onSurfaceVariant` / `surfaceSubtle` | `onSurfaceVariant` / `surfaceSubtle` |

### 3.3 Verified WCAG 2.1 Contrast & Module-Detection Invariants

All ratios below are computed via WCAG 2.1 relative luminance (`>= 4.50:1` required for normal text, `>= 3.00:1` required for UI boundaries/outlines). Frosted Glass cards are composited over their backing `background` at active alpha (`0.74f` Dark, `0.80f` Light).

| Style & Mode | `bg.red` | `surf.lum` | `onBg/bg` | `onSurf/card` | `onSurfVar/card` | `pri/card` | `onPri/pri` | `onPriCont/priCont` | `err/card` | `outline/card` |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **Material Expressive Dark** | `0.063` | `0.0119` | `15.97` | `13.84` | `9.07` | `8.34` | `8.43` | `7.44` | `5.79` | `3.89` |
| **Material Expressive Light** | `0.957` | `1.0000` | `16.19` | `17.45` | `8.60` | `6.52` | `6.52` | `13.72` | `6.47` | `5.19` |
| **Cyber Neon Dark** | `0.027` | `0.0070` | `17.95` | `16.17` | `9.69` | `11.55` | `10.88` | `9.22` | `6.49` | `4.53` |
| **Cyber Neon Light** | `0.933` | `0.9617` | `16.27` | `17.37` | `9.48` | `6.00` | `6.22` | `13.88` | `5.80` | `5.84` |
| **Frosted Glass Dark** | `0.043` | `0.0140` | `16.96` | `14.38` | `9.64` | `8.23` | `8.40` | `7.79` | `8.33` | `4.12` |
| **Frosted Glass Light** | `0.910` | `0.9530` | `14.81` | `16.58` | `8.74` | `6.67` | `6.85` | `13.22` | `6.29` | `5.29` |
| **AMOLED Minimal Dark** | `0.000` | `0.0036` | `19.57` | `17.51` | `9.86` | `16.05` | `16.65` | `13.22` | `6.79` | `4.18` |
| **AMOLED Minimal Light** | `1.000` | `1.0000` | `19.35` | `18.33` | `8.27` | `16.73` | `17.67` | `14.96` | `6.13` | `4.99` |

- **Untouched module detection invariant:** All 4 Dark styles maintain `background.red < 0.5f` (max `0.063`) and `surface.luminance() < 0.4f` (max `0.0140`); all 4 Light styles maintain `background.red >= 0.5f` (min `0.910`) and `surface.luminance() >= 0.4f` (min `0.9530`).
- **Semantic status minimum contrast:** Across all 8 cards, `statusActive` >= `6.18:1`, `statusWarning` >= `5.64:1`, `statusError` >= `5.72:1`, and all container/onContainer pairs >= `7.44:1`.
- **Module accent contrast pairs:**

| Module | Dark Accent | Dark `onAccent` (`on/accent`) | Light Accent | Light `onAccent` (`on/accent`) |
| --- | --- | --- | --- | --- |
| `notiflow` | `#76ADFF` | `#10243B` (`6.87:1`) | `#175B9D` | `#FFFFFF` (`6.95:1`) |
| `focusos` | `#B59BFF` | `#241440` (`7.28:1`) | `#6236A5` | `#FFFFFF` (`8.11:1`) |
| `archlink` | `#65D6A8` | `#022A1C` (`8.69:1`) | `#14634B` | `#FFFFFF` (`7.20:1`) |
| `audioscope` | `#F2CB75` | `#302300` (`9.94:1`) | `#705400` | `#FFFFFF` (`7.10:1`) |
| `filelab` | `#FFA575` | `#2C1608` (`8.89:1`) | `#98400D` | `#FFFFFF` (`6.83:1`) |
| `systemlab` | `#6AD8DF` | `#00272B` (`9.43:1`) | `#006973` | `#FFFFFF` (`6.43:1`) |

### 3.4 Typography & Shapes (`Typography.kt`)

| Role | Size / LineHeight | Weight | LetterSpacing | Purpose |
| --- | --- | --- | --- | --- |
| `displayLarge` | `44.sp` / `50.sp` | `SemiBold` | `-0.5.sp` | FocusOS countdown clock |
| `headlineLarge` | `26.sp` / `32.sp` | `SemiBold` | `-0.2.sp` | Primary feature page title (compact vs M3 32.sp) |
| `headlineMedium` | `22.sp` / `28.sp` | `SemiBold` | `0.sp` | Module headers |
| `headlineSmall` | `19.sp` / `25.sp` | `SemiBold` | `0.sp` | Hero card / device name |
| `titleLarge` | `18.sp` / `24.sp` | `SemiBold` | `0.sp` | `Page()` sub-section header |
| `titleMedium` | `16.sp` / `22.sp` | `Medium` | `0.1.sp` | Card & `Section()` titles |
| `titleSmall` | `14.sp` / `20.sp` | `Medium` | `0.1.sp` | Group captions |
| `bodyLarge` | `16.sp` / `24.sp` | `Normal` | `0.15.sp` | Primary body text |
| `bodyMedium` | `14.sp` / `20.sp` | `Normal` | `0.2.sp` | Card summaries & info banners |
| `bodySmall` | `12.sp` / `16.sp` | `Normal` | `0.25.sp` | Status metadata & timestamps |
| `labelLarge` | `14.sp` / `20.sp` | `Medium` | `0.1.sp` | Buttons & segmented pills |
| `labelMedium` | `12.sp` / `16.sp` | `Medium` | `0.3.sp` | Badges & metric labels |
| `labelSmall` | `11.sp` / `14.sp` | `Medium` | `0.4.sp` | Bottom bar / rail captions |

`labShapes(style)` maps:
- `MaterialExpressive`: `extraSmall=8.dp, small=12.dp, medium=16.dp, large=20.dp, extraLarge=28.dp`
- `CyberNeon`: `extraSmall=4.dp, small=8.dp, medium=12.dp, large=14.dp, extraLarge=18.dp`
- `FrostedGlass`: `extraSmall=8.dp, small=12.dp, medium=18.dp, large=22.dp, extraLarge=28.dp`
- `AmoledMinimal`: `extraSmall=6.dp, small=10.dp, medium=14.dp, large=16.dp, extraLarge=24.dp`

---

## 4. `VisualEffects` & Power / API 29+ Performance Rules

| `VisualEffects` Mode | `enableMotion` | `enableGlowAccent` (`CyberNeon`) | `FrostedGlass` Surface Alpha | System `ANIMATOR_DURATION_SCALE <= 0f` |
| --- | --- | --- | --- | --- |
| `Standard` | `true` (event-driven `tween(180)` only) | `true` (static crisp border highlight) | `0.74f` Dark / `0.80f` Light | Coerced to `Reduced` (`enableMotion = false`, `enableGlowAccent = false`) |
| `Reduced` | `false` | `false` | `0.86f` Dark / `0.90f` Light | Preserved (`Reduced`) |
| `Minimal` | `false` | `false` | `1.0f` (opaque card surface, no hairline gradient) | Preserved (`Minimal`) |

- **API 29+ compatibility (`RMX2156` Android 11 / `RMX3853` Android 14+):** Frosted Glass uses translucent Compose layers + `Brush.linearGradient` hairline borders only. **Never** use `Modifier.blur()` or Android 12+ `RenderEffect`.
- **Idle CPU/GPU hygiene:** **Zero** `rememberInfiniteTransition`, zero continuous shimmer/glow animations, and zero periodic UI recomposition loops. Motion (`animateContentSize` / `animateColorAsState`) triggers strictly on user state changes when `enableMotion == true`.
- **Performance target:** Maintain or improve baseline `gfxinfo` (`<= 5.26%` jank, `90th <= 14 ms`, `TOTAL PSS ~ 51 MiB`).

---

## 5. Reusable Component Catalog & Iconography (`core/designsystem/`)

### 5.1 Iconography (`LabIcons.kt` + `R.drawable.lab_mark`)

- `core/designsystem/LabIcons.kt` defines pure-Kotlin `24.dp` `ImageVector` glyphs inside `object LabIcons` using `androidx.compose.ui.graphics.*` only (zero `material-icons-extended`):
  - Module glyphs: `NotiFlow`, `FocusOS`, `ArchLink`, `AudioScope`, `FileLab`, `SystemLab`, plus `fun moduleIcon(moduleId: String): ImageVector`.
  - Section & UI glyphs: `Palette`, `Effects`, `QuickAction`, `ChevronRight`, `Shield`, `CheckCircle`, `Warning`, `Pause`, `Play`, `Link`, `Inbox`, `Rules`, `Insights`, `Suggestions`, `Usage`, `History`, `Folder`, `Archive`, `Devices`, `Monitor`, `Network`, `Tune`.
- `core/navigation/LabShell.kt` keeps `material-icons-core` (`Icons.Default.Home`, `Icons.Default.PlayArrow`, `Icons.Default.Settings`, `Icons.AutoMirrored.Filled.ArrowBack`) and `Components.kt` keeps `Icons.Default.ArrowDropDown`.
- Top bar and About card use `R.drawable.lab_mark` via `LabBrandMark`.

### 5.2 Components (`Components.kt`)

- `Page(@StringRes title: Int, showHeader: Boolean = true, contentPadding: PaddingValues? = null, content: @Composable ColumnScope.() -> Unit)`: Source-compatible wrapper (`widthIn(max = 840.dp)`), responsive horizontal padding (`16.dp` `< 600.dp`, `24.dp` `>= 600.dp`), `12.dp` top / `24.dp` bottom padding, `spacedBy(12.dp)`.
- `Section(@StringRes title: Int)` & `LabSectionHeader(@StringRes title: Int, ...)`: Heading-annotated section title with optional subtitle and trailing action button (`minHeight = 48.dp`).
- `ChoiceMenu(...)`: Source-compatible single-choice control inside `LabCard`; renders `LabSegmentedSelector` when `options.size <= 4`, falling back to accessible `OutlinedButton` + `DropdownMenu` when `options.size > 4`.
- `LabCard(modifier, onClick, accentColor, highlighted, contentPadding, content)`: Tokenized surface with `BorderStroke(tokens.borderWidth, ...)` (hairline gradient in `FrostedGlass`, crisp highlight in `CyberNeon`, clean border in `MaterialExpressive`/`AmoledMinimal`) and `>= 48.dp` clickable height when interactive.
- `LabStatusBadge(text, tone, icon, accentColor, modifier)`: Accessible single-line semantic badge (`LabBadgeTone.Neutral/Active/Warning/Error/Accent`).
- `LabIconBox(icon, tint, containerColor, contentDescription, size, modifier)`: Rounded container (`tokens.badgeCorner`) holding `22.dp` vector icon.
- `LabSegmentedSelector(selected, options, label, onSelect, modifier, icon)`: `FlowRow` of `FilterChip`-style pills (`heightIn(min = 48.dp)`, `Role.RadioButton`, `selected` semantics, wraps cleanly up to 2.0x font scale on `320.dp` width).
- `LabInfoBanner(text, icon, tone, modifier, actionLabel, onAction)`: Grounded informational card replacing loose floating paragraphs.
- `LabBrandMark(modifier, size = 24.dp)` & `labContentSizeModifier()`.
- `LabModuleTabBar` (`core/designsystem/ModuleTabBar.kt`, `LabModuleTab<T>`, `ModuleTabPolicy`, `ComponentPolicy.scrollableModuleTabs`): Persistent icon-and-label tab strip for module primary section navigation (`Role.Tab`, `selectableGroup()`, `heightIn(min = 48.dp)`, keyboard focus/hover/press states, non-color indicators combining `3.dp` bottom accent pill + `1.5.dp` accent border + `SemiBold` text weight + module accent container `moduleBadgeContainer`). Adapts via `ComponentPolicy.scrollableModuleTabs` (`horizontalScroll` with selected-tab auto-centering when `tabCount > 4`, `tabCount == 4 && (widthDp < 540 || fontScale >= 1.35)`, or `tabCount <= 3 && (widthDp < 360 || fontScale >= 1.45)`, expanding proportionally otherwise). Uses `labAnimatedColor` only when `tokens.enableMotion == true` with zero blur or continuous animations.
- **NotiFlow adaptive intelligence adoption (`v0.8.1-alpha`):** Without redesigning NotiFlow's core five-tab structure, NotiFlow details (`Inbox.kt`), Smart Suggestions (`Insights.kt`), Rules (`RulesScreen.kt`, `AdvancedRuleEditor.kt`), and Intelligence settings (`NotiIntelligenceSection.kt`) adopt `LabCard`, `LabStatusBadge`, `LabSegmentedSelector`, `LabCompactAction`, `LabSecondaryButton`, `LabSectionHeader`, `LabInfoBanner`, `LabModalSheet`, `LabDialog`, and `FlowRowActions` with `>= 48.dp` touch targets, `notiflow_intelligence.xml` string resources, and zero idle animations.

---

## 6. Accessibility & Responsive Rules

- **Touch targets:** Every clickable card, pill, quick action button, icon button, and toggle row enforces `heightIn(min = 48.dp)` (`56.dp` on Settings switch rows).
- **Interactive states:** Clickable cards and pills expose pressed ripple (`Surface(onClick)`), keyboard focus highlight, hover feedback, and selected border/container + `LabIcons.CheckCircle` state so selection never relies on color alone.
- **TalkBack semantics:** Screen titles and `LabSectionHeader`/`Section` carry `semantics { heading() }`; `LabSegmentedSelector` items expose `Role.RadioButton` + `selected`; switch rows expose `Role.Switch`; decorative icons pass `contentDescription = null`; interactive icon buttons pass explicit `stringResource(...)` descriptions.
- **Responsive breakpoints:**
  - `< 500.dp` width: 1-column Dashboard & Visual Style card grids.
  - `>= 500.dp` width: 2-column grids via `BoxWithConstraints`.
  - `< 600.dp` width: bottom `NavigationBar` (`module == null`) in `LabShell`.
  - `>= 600.dp` width (landscape phones / tablets): left `NavigationRail` (`module == null`) in `LabShell` so vertical viewport stays generous.
  - `widthIn(max = 840.dp)` centered reading column; `FlowRow` wrapping prevents text clipping at `fontScale` `1.3x`–`2.0x`.

---

## 7. Dashboard & Settings Specifications

### 7.1 `LabShell` Header Consolidation
- Top-level tabs (`module == null`): `TopAppBar` shows `LabBrandMark` + tab title (`Dashboard` on Home, `Automation`, `Settings`) + compact active `Profile` badge in `actions`. `Dashboard`, `Automation`, and `Settings` pass `showHeader = false` to `Page()`, eliminating duplicate `"DroidLab"` + `"Dashboard"`/`"Settings"` headers.
- Module routes (`module != null`): `TopAppBar` displays `ArrowBack` (`48.dp` target), `stringResource(module.name)`, and `LabIcons.moduleIcon(module.id)` tinted with `moduleAccent` so module screens remove redundant inner module-title headings while preserving global `BackHandler` navigation.

### 7.1.1 Module Navigation Rules (`v0.8.2-alpha`)

Use `LabModuleTabBar` strictly for primary module section navigation; keep `ChoiceMenu` and setting/value `DropdownMenu` controls for discrete field values (profiles, categories, sensors, retention windows, rule actions). Preserve selected section via `rememberSaveable` and per-tab scroll state via `rememberSaveableStateHolder`, keeping service ownership / `DisposableEffect` / `LaunchedEffect` above tab branches so section switching never restarts or drops active connections.

| Module | Persistent Sections (`LabModuleTabBar`) | Notes |
| --- | --- | --- |
| NotiFlow | `Inbox`, `Rules`, `Insights`, `Smart Suggestions` | `Settings` + permission quick action sit cleanly in the top status strip |
| FocusOS | `Focus`, `Usage`, `Profiles`, `History` | Value dropdowns (`Profile`, `Presets`, limits, date window) retained |
| FileLab | Dedicated directory toolbar and breadcrumbs | As of 0.8.6 the browser owns its top bar, selection actions and nested destinations. It shares theme colors and has no module tabs. |
| SystemLab | `Device`, `Monitor`, `Network`, `Security & Diagnostics` | Adapted from `ScrollableTabRow`; `Monitor` composes strictly while selected so `/proc` sampling stops off-tab |
| AudioScope | `Devices`, `Controls` | Organized around real connection and bud controls; RFCOMM session bound to root `AudioScopeScreen` |
| ArchLink | `Devices`, `Settings` | Replaces header `DropdownMenu(settings)` with persistent `Settings` tab; `ArchLinkService.startOnOpen` stays at root |

### 7.2 `Dashboard` (`feature/home/Dashboard.kt`)
1. **Profile Quick Switcher (`LabCard`):** Active `Profile` badge + `LabSegmentedSelector` for `Normal`, `Exam`, `Coding`, `Sleep` + concise `ds_profile_local_only` hint.
2. **Passive Device Summary Strip:** One-shot sticky `ACTION_BATTERY_CHANGED` level/charging label + hidden module count (when `choices.hidden.isNotEmpty()`).
3. **Module Cards (`1` or `2` columns):** Each visible module renders `LabIconBox(LabIcons.moduleIcon(module.id))`, module name, passive status line/badge, optional 1-tap safe quick action (`>= 48.dp`), and trailing `LabIcons.ChevronRight`:
   - `notiflow`: `DashboardNotiSummary(noti)` + quick action `Grant access` (if `!permission`) or `Pause capture` / `Resume capture` (`noti.preferences.capture(...)`).
   - `focusos`: `FocusSummary(focus)` + quick action `Pause` / `Resume` (`focus.pauseResume()`) when active session exists, or `Open timer` when idle.
   - `archlink`: Passive `ArchLinkService.state` (`Off` / `Starting` / `Running (N paired · M reachable)` / `NoNetwork` / `Failed`) + explicit `Start` / `Stop` button (`ArchLinkService.start/stop`). **Never auto-starts on composition.**
   - `audioscope`: Passive `LabApplication.audioScope.state` (`Idle` / `Permission needed` / `Connecting…` / `Connected · <name>` / `Disconnected`) + `Open` (`open(module.route)`). **Never calls `AudioScopeModel.start()` on composition.**
   - `filelab`: Passive `persistedUriPermissions` tree URI count (`N authorized folders` / `No folders authorized`) + `Open`.
   - `systemlab`: Passive sticky battery level (`Battery N% · Charging` / `Battery N%`) + `Inspect`.

### 7.3 `Settings` (`feature/settings/Settings.kt` & `ThemePreview.kt`)
1. **Live Theme Preview (`ThemePreviewCard`):** Renders current `ThemeStyle` + resolved light/dark + `VisualEffects` miniature card, sample status badge, and primary pill live.
2. **Appearance Mode (`LabCard`):** `LabSegmentedSelector` for `Dark`, `Light`, `System`.
3. **Visual Style (`ThemeStyleSelector`):** Responsive 1/2-column grid of all 4 styles with miniature palette swatches, title, description, and active checkmark.
4. **Visual Effects (`LabCard`):** `LabSegmentedSelector` for `Standard`, `Reduced`, `Minimal` + system `ANIMATOR_DURATION_SCALE == 0f` notice when active.
5. **Dashboard Shortcuts (`LabCard`):** 6 switch rows (`heightIn(min = 56.dp)`, `Role.Switch`) with `LabIconBox(LabIcons.moduleIcon(module.id))`, title, visibility caption, and `HorizontalDivider` between rows.
6. **Privacy & About:** Grounded `LabInfoBanner(privacy_info, LabIcons.Shield)` + `LabCard` displaying `LabBrandMark`, `DroidLab <VERSION_NAME>`, and `ds_about_local_first`.
