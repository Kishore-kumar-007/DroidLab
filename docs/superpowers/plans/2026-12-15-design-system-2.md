# DroidLab Design System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement DroidLab's tokenized multi-style Compose design system (4 visual styles, `VisualEffects`, pure-Kotlin `LabIcons`, de-duplicated `LabShell` chrome, passive-only `Dashboard` quick actions, and live-preview `Settings`) without modifying module internals, dependencies, manifest permissions, or signing identity.

**Architecture:** Approach A adds `ThemeStyle` and `VisualEffects` preferences to `Registry.kt` / `ChoiceStore.kt`, resolves complete Material 3 `ColorScheme`, `LabTypography`, `labShapes`, and `LabTokens` (`LocalLabTokens` + `LocalLabThemeActions`) in `Theme.kt`, and layers reusable components (`LabCard`, `LabStatusBadge`, `LabIconBox`, `LabSegmentedSelector`, `LabSectionHeader`, `LabInfoBanner`) on top while preserving source-compatible signatures for all module screens. `Dashboard` and `Settings` read only passive state flows, sticky battery broadcasts, and `persistedUriPermissions` with zero automatic service starts or polling loops.

**Tech Stack:** Kotlin `1.9.24`, Jetpack Compose BOM `2024.06.00` (`material3`, `material-icons-core` only), AndroidX DataStore Preferences `1.1.1`, JUnit `4.13.2` (pure JVM unit tests; no Robolectric, no `ui-tooling-preview`, no `material-icons-extended`), `minSdk 29` / `targetSdk 34`.

**Spec:** [`docs/DESIGN_SYSTEM.md`](../../DESIGN_SYSTEM.md)

## Global Constraints

- Work strictly inside `/home/nammagamingtamil/DroidLab-AG` on `feature/design-system` (never touch `/home/nammagamingtamil/Project DroidLab`, except read-only `GRADLE_RO_DEP_CACHE`).
- Offline pinned dependencies: do NOT modify `gradle/libs.versions.toml` or `app/build.gradle.kts`; do NOT import `material-icons-extended`, `androidx.compose.ui.tooling.preview.Preview`, Robolectric, or `compose-ui-test`.
- Keep existing signatures source-compatible: `LabTheme(isDark)`, `useDarkTheme(mode)`, `Page(title)`, `Section(title)`, `ChoiceMenu(...)`, `ModuleDetails(module)`, and `Choices(profile, theme, hidden)`.
- Do NOT modify `feature/{notiflow,focusos,filelab,audioscope,archlink,systemlab}/` internals/backends, `NotiDatabase` Room schemas, `AndroidManifest.xml`, signing material, or `res/values/strings.xml`.
- Isolate all new string resources inside `app/src/main/res/values/design_system.xml` under the `ds_` prefix.
- Frosted Glass uses translucent tonal layers (`alpha` `0.74f`/`0.80f`, or `1.0f` when `Minimal`) + `Brush.linearGradient` hairline borders only — never `Modifier.blur()` or `RenderEffect`.
- Zero continuous idle animations (`rememberInfiniteTransition`); honor `Settings.Global.ANIMATOR_DURATION_SCALE <= 0f`.
- Dashboard passive status & quick actions must NEVER call `ArchLinkService.startOnOpen`, `ArchLinkService.start`, `AudioScopeModel.start`, or start polling loops on composition.
- Use the pinned offline Gradle environment on every build/test invocation:
  ```sh
  export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
  export ANDROID_HOME="$HOME/Android/Sdk"
  export GRADLE_USER_HOME="/home/nammagamingtamil/DroidLab-AG/.local/gradle"
  export GRADLE_RO_DEP_CACHE="/home/nammagamingtamil/Project DroidLab/.local/gradle/caches"
  export ANDROID_USER_HOME="/home/nammagamingtamil/DroidLab-AG/.local/android"
  ```

## Review Focus

1. **Untouched module dark-mode detection heuristics:** `NotiScreen`/`FocusScreen` check `colors.background.red < 0.5f` and `FileLabScreen`/`AudioScopeScreen`/`ArchLinkScreen`/`SystemLabScreen` check `colors.surface.luminance() < 0.4f`; every Dark style must keep `background.red < 0.5f && surface.luminance() < 0.4f` and every Light style must keep `background.red >= 0.5f && surface.luminance() >= 0.4f` (pinned in Task 2.2 `ThemeSystemTest`).
2. **Corrupt or unknown persisted DataStore keys:** Unknown `theme_style` or `visual_effects` strings in `ChoiceStore` must gracefully fall back to `ThemeStyle.MaterialExpressive` and `VisualEffects.Standard` without corrupting `profile`, `theme`, or `hidden` (pinned in Task 2.1 `FoundationTest`).
3. **System `ANIMATOR_DURATION_SCALE <= 0f` and `Minimal` opacity:** When `ANIMATOR_DURATION_SCALE <= 0f`, `VisualEffects.Standard` must resolve to `Reduced` (`enableMotion = false`, `enableGlowAccent = false`); `VisualEffects.Minimal` must force `glassAlpha = 1f` on Frosted Glass (pinned in Task 2.2 `ThemeSystemTest`).
4. **Dashboard passive composition safety:** Mapping `ArchViewState`, `AudioScopeState`, `persistedUriPermissions`, and battery state on composition must remain pure/read-only and cleanly degrade when services are stopped or uninitialized (pinned in Task 4.1 `DashboardStateTest`).
5. **Narrow viewport + 2.0x font scale + missing preview artifact:** Choice controls with `<= 4` options must wrap via `FlowRow` (`>= 48.dp` touch targets) rather than single-line `SegmentedButton` clipping, and `ThemePreview.kt` must never import `androidx.compose.ui.tooling.preview.Preview` (pinned in Task 3.1 `ComponentPolicyTest` and Task 4.2 `SettingsUiTest`).

---

## Stage Dependency Map

- **Stage 1 (Parallel prerequisite):** `LabIcons.kt` + `LabIconsTest.kt` (`core/designsystem/LabIcons.kt` exporting `object LabIcons` with `NotiFlow`, `FocusOS`, `ArchLink`, `AudioScope`, `FileLab`, `SystemLab`, `Palette`, `Effects`, `QuickAction`, `ChevronRight`, `Shield`, `CheckCircle`, `Warning`, `Pause`, `Play`, `Link`, and `fun moduleIcon(moduleId: String): ImageVector`).
- **Stage 2 (`theme-engine`):** Tasks 2.1, 2.2, 2.3.
- **Stage 3 (`ui-kit`, depends on Stage 1 + Stage 2):** Tasks 3.1, 3.2.
- **Stage 4 (`dashboard` & `settings` in parallel, depends on Stage 1 + Stage 2 + Stage 3):** Task 4.1 (`dashboard`) and Task 4.2 (`settings`) touch disjoint files.
- **Stage 5 (`verifier`, depends on Stage 4):** Task 5.1.

---

## Stage 2 — `theme-engine`

### Task 2.1: Theme Style & Visual Effects Models + DataStore Persistence

**Files:**
- Create: `app/src/main/res/values/design_system.xml`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/core/model/Registry.kt`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/core/preferences/ChoiceStore.kt`
- Test: `app/src/test/java/com/nammagamingtamil/droidlab/FoundationTest.kt`

**Interfaces:**
- Consumes: Existing `Profile`, `ThemeMode`, `LabModule`, `modules` in `Registry.kt`; `profileKey`, `themeKey`, `hiddenKey` in `ChoiceStore.kt`.
- Produces (package `com.nammagamingtamil.droidlab.core.model`):
  ```kotlin
  enum class ThemeStyle(val key: String, @StringRes val label: Int, @StringRes val description: Int) {
      MaterialExpressive("material_expressive", R.string.ds_style_material, R.string.ds_style_material_desc),
      CyberNeon("cyber_neon", R.string.ds_style_cyber, R.string.ds_style_cyber_desc),
      FrostedGlass("frosted_glass", R.string.ds_style_frosted, R.string.ds_style_frosted_desc),
      AmoledMinimal("amoled_minimal", R.string.ds_style_amoled, R.string.ds_style_amoled_desc),
  }

  enum class VisualEffects(val key: String, @StringRes val label: Int, @StringRes val description: Int) {
      Standard("standard", R.string.ds_effects_standard, R.string.ds_effects_standard_desc),
      Reduced("reduced", R.string.ds_effects_reduced, R.string.ds_effects_reduced_desc),
      Minimal("minimal", R.string.ds_effects_minimal, R.string.ds_effects_minimal_desc),
  }

  data class Choices(
      val profile: Profile,
      val theme: ThemeMode,
      val hidden: Set<String>,
      val style: ThemeStyle = ThemeStyle.MaterialExpressive,
      val effects: VisualEffects = VisualEffects.Standard,
  )
  ```
- Produces (package `com.nammagamingtamil.droidlab.core.preferences`):
  ```kotlin
  internal val styleKey = stringPreferencesKey("theme_style")
  internal val effectsKey = stringPreferencesKey("visual_effects")
  suspend fun ChoiceStore.style(value: ThemeStyle)
  suspend fun ChoiceStore.effects(value: VisualEffects)
  ```

- [ ] **Step 1: Add Stage 2 string resources in `app/src/main/res/values/design_system.xml`**

Create `app/src/main/res/values/design_system.xml` containing ONLY Stage 2 entries (`ds_style_material`, `ds_style_material_desc`, `ds_style_cyber`, `ds_style_cyber_desc`, `ds_style_frosted`, `ds_style_frosted_desc`, `ds_style_amoled`, `ds_style_amoled_desc`, `ds_effects_standard`, `ds_effects_standard_desc`, `ds_effects_reduced`, `ds_effects_reduced_desc`, `ds_effects_minimal`, `ds_effects_minimal_desc`) matching exact copy in `docs/DESIGN_SYSTEM.md`.

- [ ] **Step 2: Write failing tests in `app/src/test/java/com/nammagamingtamil/droidlab/FoundationTest.kt`**

Add test cases alongside existing tests:
```kotlin
@Test fun styleAndEffectsDefaultAndDecodeSafely() {
    val empty = decode(emptyPreferences())
    assertEquals(ThemeStyle.MaterialExpressive, empty.style)
    assertEquals(VisualEffects.Standard, empty.effects)

    val custom = decode(preferencesOf(
        profileKey to "coding",
        themeKey to "light",
        styleKey to "frosted_glass",
        effectsKey to "minimal",
    ))
    assertEquals(Profile.Coding, custom.profile)
    assertEquals(ThemeMode.Light, custom.theme)
    assertEquals(ThemeStyle.FrostedGlass, custom.style)
    assertEquals(VisualEffects.Minimal, custom.effects)

    val corrupt = decode(preferencesOf(
        profileKey to "exam",
        styleKey to "unknown_legacy_style",
        effectsKey to "bad_fx",
    ))
    assertEquals(Profile.Exam, corrupt.profile)
    assertEquals(ThemeStyle.MaterialExpressive, corrupt.style)
    assertEquals(VisualEffects.Standard, corrupt.effects)
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.FoundationTest" --console=plain`
Expected: FAIL with unresolved symbols `ThemeStyle`, `VisualEffects`, `styleKey`, `effectsKey`.

- [ ] **Step 4: Implement `ThemeStyle`, `VisualEffects`, `Choices` defaults in `Registry.kt` and DataStore keys/methods in `ChoiceStore.kt`**

Update `Registry.kt` with `ThemeStyle`, `VisualEffects`, and defaulted `style`/`effects` fields on `Choices`. Update `ChoiceStore.kt` with `styleKey`, `effectsKey`, `decode()` mapping, and `suspend fun style(value: ThemeStyle)` / `suspend fun effects(value: VisualEffects)`.

- [ ] **Step 5: Run tests to verify `FoundationTest` passes**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.FoundationTest" --console=plain`
Expected: PASS (all 5 tests in `FoundationTest`).

- [ ] **Step 6: Commit Task 2.1**

```bash
git add app/src/main/res/values/design_system.xml \
  app/src/main/java/com/nammagamingtamil/droidlab/core/model/Registry.kt \
  app/src/main/java/com/nammagamingtamil/droidlab/core/preferences/ChoiceStore.kt \
  app/src/test/java/com/nammagamingtamil/droidlab/FoundationTest.kt
git commit -m "feat(model): add ThemeStyle and VisualEffects models and DataStore keys"
```

---

### Task 2.2: Tokenized Theme Engine (`Typography.kt`, `Theme.kt`) + WCAG & Module-Detection Unit Tests

**Files:**
- Create: `app/src/main/java/com/nammagamingtamil/droidlab/core/designsystem/Typography.kt`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/core/designsystem/Theme.kt`
- Test: `app/src/test/java/com/nammagamingtamil/droidlab/core/designsystem/ThemeSystemTest.kt`

**Interfaces:**
- Consumes: `ThemeStyle`, `VisualEffects`, `ThemeMode`, `LabModule`, `modules` from `core.model.Registry`.
- Produces (package `com.nammagamingtamil.droidlab.core.designsystem`):
  ```kotlin
  // Typography.kt
  val LabTypography: Typography
  fun labShapes(style: ThemeStyle): Shapes

  // Theme.kt
  @Immutable
  data class LabTokens(
      val style: ThemeStyle,
      val isDark: Boolean,
      val effects: VisualEffects,
      val surfaceElevated: Color,
      val surfaceCard: Color,
      val surfaceSubtle: Color,
      val cardBorder: Color,
      val cardBorderHighlight: Color,
      val glassAlpha: Float,
      val borderWidth: Dp,
      val brandAccent: Color,
      val statusActive: Color,
      val onStatusActive: Color,
      val statusActiveContainer: Color,
      val onStatusActiveContainer: Color,
      val statusWarning: Color,
      val onStatusWarning: Color,
      val statusWarningContainer: Color,
      val onStatusWarningContainer: Color,
      val statusError: Color,
      val onStatusError: Color,
      val statusErrorContainer: Color,
      val onStatusErrorContainer: Color,
      val statusNeutral: Color,
      val statusNeutralContainer: Color,
      val spacingXs: Dp = 4.dp,
      val spacingSm: Dp = 8.dp,
      val spacingMd: Dp = 12.dp,
      val spacingLg: Dp = 16.dp,
      val spacingXl: Dp = 24.dp,
      val minTouchTarget: Dp = 48.dp,
      val cardCorner: Dp,
      val badgeCorner: Dp,
      val enableGlowAccent: Boolean,
      val enableMotion: Boolean,
  )

  data class LabThemeActions(
      val onMode: (ThemeMode) -> Unit = {},
      val onStyle: (ThemeStyle) -> Unit = {},
      val onEffects: (VisualEffects) -> Unit = {},
  )

  val LocalLabTokens: ProvidableCompositionLocal<LabTokens>
  val LocalLabThemeActions: ProvidableCompositionLocal<LabThemeActions>
  object LabThemeTokens { val current: LabTokens @Composable get() = LocalLabTokens.current }

  fun effectiveVisualEffects(preference: VisualEffects, animatorDurationScale: Float): VisualEffects
  fun resolveColorScheme(style: ThemeStyle, isDark: Boolean): ColorScheme
  fun resolveLabTokens(style: ThemeStyle, isDark: Boolean, effects: VisualEffects = VisualEffects.Standard): LabTokens
  fun moduleAccent(module: LabModule, isDark: Boolean): Color
  fun onModuleAccent(module: LabModule, isDark: Boolean): Color
  fun moduleBadgeContainer(module: LabModule, isDark: Boolean): Color
  fun onModuleBadgeContainer(module: LabModule, isDark: Boolean): Color
  internal fun readAnimatorDurationScale(context: Context): Float

  @Composable fun useDarkTheme(mode: ThemeMode): Boolean
  @Composable fun LabTheme(
      isDark: Boolean,
      style: ThemeStyle = ThemeStyle.MaterialExpressive,
      effects: VisualEffects = VisualEffects.Standard,
      content: @Composable () -> Unit,
  )
  ```

- [ ] **Step 1: Write failing unit tests in `app/src/test/java/com/nammagamingtamil/droidlab/core/designsystem/ThemeSystemTest.kt`**

Implement pure JVM WCAG 2.1 luminance/contrast helper (compositing translucent `surfaceCard` over `background`) and assert across all `ThemeStyle.entries` × `{true, false}`:
- `contrast(onBackground, background) >= 4.5`
- `contrast(onSurface, surface) >= 4.5`
- `contrast(onSurface, compositedCard) >= 4.5`
- `contrast(onSurfaceVariant, compositedCard) >= 4.5`
- `contrast(primary, compositedCard) >= 4.5`
- `contrast(onPrimary, primary) >= 4.5`
- `contrast(onPrimaryContainer, primaryContainer) >= 4.5`
- `contrast(onSecondaryContainer, secondaryContainer) >= 4.5`
- `contrast(error, compositedCard) >= 4.5`
- `contrast(onError, error) >= 4.5`
- `contrast(outline, compositedCard) >= 3.0`
- Semantic status pairs (`statusActive`/`onStatusActive`, `statusWarning`/`onStatusWarning`, `statusError`/`onStatusError`, and `*Container`) >= `4.5`.
- Untouched module dark-detection thresholds: for `isDark == true`, `scheme.background.red < 0.5f && scheme.surface.luminance() < 0.4f`; for `isDark == false`, `scheme.background.red >= 0.5f && scheme.surface.luminance() >= 0.4f`.
- All 6 `modules` pass `contrast(onModuleAccent(m, isDark), moduleAccent(m, isDark)) >= 4.5` and `contrast(onModuleBadgeContainer(m, isDark), moduleBadgeContainer(m, isDark)) >= 4.5`.
- `effectiveVisualEffects(VisualEffects.Standard, 0f) == VisualEffects.Reduced` and `effectiveVisualEffects(VisualEffects.Minimal, 0f) == VisualEffects.Minimal`.
- `resolveLabTokens(ThemeStyle.FrostedGlass, true, VisualEffects.Minimal)` yields `glassAlpha == 1f`, `enableMotion == false`, `enableGlowAccent == false`.
- `resolveLabTokens(ThemeStyle.CyberNeon, true, VisualEffects.Standard).enableGlowAccent == true` and under `Reduced`/`Minimal` is `false`.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.core.designsystem.ThemeSystemTest" --console=plain`
Expected: FAIL with missing `LabTokens`, `resolveColorScheme`, `resolveLabTokens`, `effectiveVisualEffects`, `moduleAccent`.

- [ ] **Step 3: Implement `Typography.kt` and `Theme.kt`**

Implement `LabTypography` and `labShapes(style)` matching Section 3.4 of `docs/DESIGN_SYSTEM.md`, and implement `Theme.kt` using the exact hex tokens in Sections 3.1–3.3 of `docs/DESIGN_SYSTEM.md`. Wrap `MaterialTheme(colorScheme = ..., typography = LabTypography, shapes = labShapes(style))` inside `CompositionLocalProvider(LocalLabTokens provides tokens)` in `LabTheme(...)`, reading `readAnimatorDurationScale(LocalContext.current)` once safely via `runCatching`.

- [ ] **Step 4: Run `ThemeSystemTest` to verify all contrast, module-threshold, and VisualEffects invariants pass**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.core.designsystem.ThemeSystemTest" --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit Task 2.2**

```bash
git add app/src/main/java/com/nammagamingtamil/droidlab/core/designsystem/Typography.kt \
  app/src/main/java/com/nammagamingtamil/droidlab/core/designsystem/Theme.kt \
  app/src/test/java/com/nammagamingtamil/droidlab/core/designsystem/ThemeSystemTest.kt
git commit -m "feat(designsystem): add 4-style LabTheme tokens, typography, and shapes"
```

---

### Task 2.3: Wire `LabViewModel` & `MainActivity` + Verify `ArchShareActivity` Compatibility

**Files:**
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/app/LabViewModel.kt`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/app/MainActivity.kt`
- Check (read-only): `app/src/main/java/com/nammagamingtamil/droidlab/feature/archlink/ArchShareActivity.kt`

**Interfaces:**
- Consumes: `ChoiceStore.style`, `ChoiceStore.effects`, `LabTheme(...)`, `LocalLabThemeActions`, `LabThemeActions`.
- Produces on `LabViewModel`:
  ```kotlin
  fun style(value: ThemeStyle)
  fun effects(value: VisualEffects)
  ```

- [ ] **Step 1: Add `style(value: ThemeStyle)` and `effects(value: VisualEffects)` to `LabViewModel.kt`**

Delegate via `write { store.style(value) }` and `write { store.effects(value) }`.

- [ ] **Step 2: Update `MainActivity.kt` to pass `style` and `effects` to `LabTheme` and provide `LocalLabThemeActions`**

Read `val style = ready?.choices?.style ?: ThemeStyle.MaterialExpressive` and `val effects = ready?.choices?.effects ?: VisualEffects.Standard`, pass `LabTheme(isDark = dark, style = style, effects = effects)`, and wrap `LabShell(...)` in `CompositionLocalProvider(LocalLabThemeActions provides LabThemeActions(model::theme, model::style, model::effects))` while preserving the existing `LabShell(...)` call arguments so Stage 2 compiles independently before Stage 3.

- [ ] **Step 3: Inspect `ArchShareActivity.kt` (no modification needed)**

Confirm line 67 `LabTheme(useDarkTheme(ThemeMode.System)) { ... }` compiles unchanged via default arguments `style = ThemeStyle.MaterialExpressive, effects = VisualEffects.Standard`.

- [ ] **Step 4: Compile and run unit tests for Stage 2**

Run: `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest --console=plain`
Expected: `BUILD SUCCESSFUL` with zero errors.

- [ ] **Step 5: Commit Task 2.3**

```bash
git add app/src/main/java/com/nammagamingtamil/droidlab/app/LabViewModel.kt \
  app/src/main/java/com/nammagamingtamil/droidlab/app/MainActivity.kt
git commit -m "feat(app): wire ThemeStyle and VisualEffects through LabViewModel and MainActivity"
```

---

## Stage 3 — `ui-kit`

### Task 3.1: Design System String Catalog, Component Kit (`Components.kt`), and Layout Policy Tests

**Files:**
- Modify: `app/src/main/res/values/design_system.xml`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/core/designsystem/Components.kt`
- Test: `app/src/test/java/com/nammagamingtamil/droidlab/core/designsystem/ComponentPolicyTest.kt`

**Interfaces:**
- Consumes: `LabTokens`, `LabThemeTokens`, `LabIcons` (from Stage 1 `LabIcons.kt`), `R.drawable.lab_mark`, `R.string.ds_*`.
- Produces (package `com.nammagamingtamil.droidlab.core.designsystem`):
  ```kotlin
  internal object ComponentPolicy {
      const val MIN_TOUCH_TARGET_DP = 48f
      const val SWITCH_ROW_MIN_HEIGHT_DP = 56f
      const val GRID_TWO_COL_BREAKPOINT_DP = 500f
      const val NAV_RAIL_BREAKPOINT_DP = 600f
      const val MAX_CONTENT_WIDTH_DP = 840f
      fun columnsForWidth(widthDp: Float): Int
      fun useNavigationRail(widthDp: Float): Boolean
      fun prefersSegmentedControls(optionCount: Int): Boolean
  }

  enum class LabBadgeTone { Neutral, Active, Warning, Error, Accent }

  @Composable fun Page(
      @StringRes title: Int,
      showHeader: Boolean = true,
      contentPadding: PaddingValues? = null,
      content: @Composable ColumnScope.() -> Unit,
  )
  @Composable fun Section(@StringRes title: Int)
  @Composable fun <T> ChoiceMenu(
      @StringRes title: Int,
      selected: T,
      options: List<T>,
      label: (T) -> Int,
      select: (T) -> Unit,
  )
  @Composable fun LabCard(
      modifier: Modifier = Modifier,
      onClick: (() -> Unit)? = null,
      accentColor: Color? = null,
      highlighted: Boolean = false,
      contentPadding: PaddingValues = PaddingValues(16.dp),
      content: @Composable ColumnScope.() -> Unit,
  )
  @Composable fun LabStatusBadge(
      text: String,
      tone: LabBadgeTone = LabBadgeTone.Neutral,
      icon: ImageVector? = null,
      accentColor: Color? = null,
      modifier: Modifier = Modifier,
  )
  @Composable fun LabIconBox(
      icon: ImageVector,
      tint: Color,
      containerColor: Color,
      contentDescription: String? = null,
      size: Dp = 40.dp,
      modifier: Modifier = Modifier,
  )
  @Composable fun <T> LabSegmentedSelector(
      selected: T,
      options: List<T>,
      label: @Composable (T) -> String,
      onSelect: (T) -> Unit,
      modifier: Modifier = Modifier,
      icon: ((T) -> ImageVector)? = null,
  )
  @Composable fun LabSectionHeader(
      @StringRes title: Int,
      modifier: Modifier = Modifier,
      subtitle: String? = null,
      actionLabel: String? = null,
      onAction: (() -> Unit)? = null,
  )
  @Composable fun LabInfoBanner(
      text: String,
      icon: ImageVector = LabIcons.Shield,
      tone: LabBadgeTone = LabBadgeTone.Neutral,
      modifier: Modifier = Modifier,
      actionLabel: String? = null,
      onAction: (() -> Unit)? = null,
  )
  @Composable fun LabBrandMark(modifier: Modifier = Modifier, size: Dp = 24.dp)
  @Composable fun labContentSizeModifier(): Modifier
  ```

- [ ] **Step 1: Add Stage 3/4 `ds_*` string entries to `app/src/main/res/values/design_system.xml`**

Add all Stage 3/4 strings defined in Section 7 / Section 5 of `docs/DESIGN_SYSTEM.md` (`ds_visual_style`, `ds_visual_effects`, `ds_effects_system_reduced`, `ds_theme_preview`, `ds_theme_preview_caption`, `ds_preview_sample_*`, `ds_planned_badge`, `ds_about_local_first`, `ds_profile_local_only`, `ds_open_settings`, `ds_hidden_count`, `ds_battery_*`, `ds_nf_*`, `ds_fo_*`, `ds_al_*`, `ds_as_*`, `ds_fl_*`, `ds_sl_*`, `ds_shortcut_*`) so Stage 4 parallel workers do not edit XML files.

- [ ] **Step 2: Write failing tests in `app/src/test/java/com/nammagamingtamil/droidlab/core/designsystem/ComponentPolicyTest.kt`**

Assert:
- `ComponentPolicy.MIN_TOUCH_TARGET_DP >= 48f` and `ComponentPolicy.SWITCH_ROW_MIN_HEIGHT_DP >= 56f`.
- `ComponentPolicy.columnsForWidth(320f) == 1`, `columnsForWidth(499f) == 1`, `columnsForWidth(500f) == 2`, `columnsForWidth(900f) == 2`.
- `ComponentPolicy.useNavigationRail(599f) == false` and `useNavigationRail(600f) == true`.
- `ComponentPolicy.prefersSegmentedControls(3) == true`, `prefersSegmentedControls(4) == true`, `prefersSegmentedControls(5) == false`.
- Every `LabModule` in `modules` resolves a non-null distinct `LabIcons.moduleIcon(module.id)` (`24f x 24f` bounds).

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.core.designsystem.ComponentPolicyTest" --console=plain`
Expected: FAIL with unresolved `ComponentPolicy`.

- [ ] **Step 4: Implement `ComponentPolicy` and the design system component catalog in `Components.kt`**

Implement `LabCard` (with `FrostedGlass` hairline `Brush.linearGradient` border when `effects != Minimal` and translucent `tokens.surfaceCard`, static `CyberNeon` highlight border when `highlighted || effects == Standard`, `heightIn(min = 48.dp)` when `onClick != null`), `LabStatusBadge`, `LabIconBox`, `LabSegmentedSelector` (`FlowRow` + `heightIn(min = 48.dp)` + `Role.RadioButton` + `selected`), `LabSectionHeader`, `LabInfoBanner`, `LabBrandMark`, `labContentSizeModifier()` (`animateContentSize(tween(180))` gated by `tokens.enableMotion`), and source-compatible `Page`, `Section`, `ChoiceMenu`.

- [ ] **Step 5: Run `ComponentPolicyTest` to verify it passes**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.core.designsystem.ComponentPolicyTest" --console=plain`
Expected: PASS.

- [ ] **Step 6: Commit Task 3.1**

```bash
git add app/src/main/res/values/design_system.xml \
  app/src/main/java/com/nammagamingtamil/droidlab/core/designsystem/Components.kt \
  app/src/test/java/com/nammagamingtamil/droidlab/core/designsystem/ComponentPolicyTest.kt
git commit -m "feat(designsystem): add reusable UI kit components and responsive policy"
```

---

### Task 3.2: Streamline `LabShell`, `Automation`, and `ModuleDetails`

**Files:**
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/core/navigation/LabShell.kt`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/feature/automation/Automation.kt`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/feature/modules/ModuleDetails.kt`

**Interfaces:**
- Consumes: `LabCard`, `LabStatusBadge`, `LabIconBox`, `LabInfoBanner`, `LabSectionHeader`, `LabBrandMark`, `ComponentPolicy`, `LabIcons`, `moduleAccent`, `moduleBadgeContainer`, `onModuleBadgeContainer`.
- Preserves existing `LabShell(...)`, `Automation(profile, select)`, and `ModuleDetails(module)` signatures cleanly.

- [ ] **Step 1: Upgrade `LabShell.kt`**

- Wrap shell layout in `BoxWithConstraints`: switch to `NavigationRail` when `ComponentPolicy.useNavigationRail(maxWidth.value)` is `true` and `module == null`, keeping bottom `NavigationBar` for `< 600.dp`.
- Consolidate `TopAppBar`:
  - When `module == null`: show `LabBrandMark` (`24.dp`, `contentDescription = null`), title = active tab label (`stringResource(activeTab.title)`), and compact active `Profile` badge (`LabStatusBadge`) in `actions`.
  - When `module != null`: show `ArrowBack` (`48.dp` min target), `stringResource(R.string.app_name)`, and compact module icon glyph tinted with `moduleAccent(module, isDark)` in `actions` so module screens keep their own subheaders without double-printing module titles.
- Preserve `rememberSaveableStateHolder`, `BackHandler`, and `consumeWindowInsets(insets)`.

- [ ] **Step 2: Upgrade `Automation.kt` and `ModuleDetails.kt`**

- `Automation.kt`: Use `Page(R.string.automation, showHeader = false)`, `ChoiceMenu(R.string.profile, profile, Profile.entries, Profile::label, select)`, `LabInfoBanner(stringResource(R.string.automation_info), icon = LabIcons.Shield)`, `LabSectionHeader(R.string.engine)`, and a `LabCard` showing `LabStatusBadge(stringResource(R.string.ds_planned_badge), LabBadgeTone.Neutral)` + `R.string.engine_info`.
- `ModuleDetails.kt`: Use `Page(module.name)` with `LabIconBox(LabIcons.moduleIcon(module.id), ...)`, `LabStatusBadge(stringResource(module.availability), LabBadgeTone.Neutral)`, description body, `LabSectionHeader(R.string.planned)`, and `LabCard` listing planned items cleanly.

- [ ] **Step 3: Compile and run all unit tests**

Run: `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest --console=plain`
Expected: `BUILD SUCCESSFUL` and all tests pass.

- [ ] **Step 4: Commit Task 3.2**

```bash
git add app/src/main/java/com/nammagamingtamil/droidlab/core/navigation/LabShell.kt \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/automation/Automation.kt \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/modules/ModuleDetails.kt
git commit -m "feat(navigation): consolidate LabShell chrome and update Automation and ModuleDetails"
```

---

## Stage 4 — `dashboard` & `settings` (Parallel Workers)

### Task 4.1 (`dashboard` worker): Passive-First `Dashboard.kt` + `DashboardStateTest.kt`

**Files:**
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/feature/home/Dashboard.kt`
- Create: `app/src/test/java/com/nammagamingtamil/droidlab/feature/home/DashboardStateTest.kt`

**Interfaces:**
- Consumes: `LabCard`, `LabIconBox`, `LabStatusBadge`, `LabSegmentedSelector`, `LabSectionHeader`, `LabInfoBanner`, `Page(showHeader = false)`, `LabIcons`, `moduleAccent`, `moduleBadgeContainer`, `ComponentPolicy`, `NotiAccess`, `FocusStore`, `ArchLinkService.state`, `LabApplication.audioScope.state`, `R.string.ds_*`.
- Produces (package `com.nammagamingtamil.droidlab.feature.home`):
  ```kotlin
  internal enum class QuickActionKind {
      None, GrantNotiAccess, ToggleNotiCapture, ToggleFocusPause, OpenRoute, StartArchLink, StopArchLink
  }

  internal data class PassiveModuleUi(
      @StringRes val badgeTextRes: Int,
      val badgeArg1: Int? = null,
      val badgeArg2: Int? = null,
      val badgeArgStr: String? = null,
      val tone: LabBadgeTone,
      val quickAction: QuickActionKind,
      @StringRes val quickActionLabelRes: Int? = null,
  )

  internal fun dashboardGridColumns(maxWidthDp: Float): Int
  internal fun mapArchLinkPassiveUi(state: ArchViewState, serviceActive: Boolean): PassiveModuleUi
  internal fun mapAudioScopePassiveUi(state: AudioScopeState): PassiveModuleUi
  internal fun mapFileLabPassiveUi(authorizedTreeCount: Int): PassiveModuleUi
  internal fun mapSystemLabPassiveUi(batteryPercent: Int?, isCharging: Boolean): PassiveModuleUi
  internal fun mapNotiFlowQuickAction(permissionGranted: Boolean, captureEnabled: Boolean?): QuickActionKind
  internal fun mapFocusOsQuickAction(hasActiveSession: Boolean, isPaused: Boolean): QuickActionKind

  @Composable fun Dashboard(
      choices: Choices,
      select: (Profile) -> Unit,
      noti: NotiAccess,
      focus: FocusStore,
      open: (String) -> Unit,
  )
  ```

- [ ] **Step 1: Write failing tests in `app/src/test/java/com/nammagamingtamil/droidlab/feature/home/DashboardStateTest.kt`**

Assert:
- `dashboardGridColumns(360f) == 1` and `dashboardGridColumns(520f) == 2`.
- `mapArchLinkPassiveUi(ArchViewState(status = ArchStatus.Off), serviceActive = false)` yields `QuickActionKind.StartArchLink` and `LabBadgeTone.Neutral` (and `StopArchLink` when `serviceActive = true` with `ArchStatus.Running` and reachable count `> 0` -> `LabBadgeTone.Active`).
- `mapAudioScopePassiveUi(AudioScopeState(status = AudioLink.Ready, selected = AudioDevice("1", "Buds", true, true)))` yields `LabBadgeTone.Active`, `badgeArgStr == "Buds"`, and `QuickActionKind.OpenRoute`; `permissionNeeded = true` yields `LabBadgeTone.Warning`.
- `mapFileLabPassiveUi(0)` -> `R.string.ds_fl_no_folders`, `mapFileLabPassiveUi(3)` -> `R.string.ds_fl_folders_count` with `badgeArg1 == 3`.
- `mapSystemLabPassiveUi(82, true)` -> `R.string.ds_battery_charging` (`82`), `mapSystemLabPassiveUi(null, false)` -> `R.string.ds_battery_unavailable`.
- `mapNotiFlowQuickAction(false, true) == QuickActionKind.GrantNotiAccess`; `mapNotiFlowQuickAction(true, false) == QuickActionKind.ToggleNotiCapture`; `mapNotiFlowQuickAction(true, null) == QuickActionKind.None`.
- `mapFocusOsQuickAction(false, false) == QuickActionKind.OpenRoute`; `mapFocusOsQuickAction(true, true) == QuickActionKind.ToggleFocusPause`.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.feature.home.DashboardStateTest" --console=plain`
Expected: FAIL with unresolved `PassiveModuleUi` / mapper symbols.

- [ ] **Step 3: Implement passive mappers and upgraded `Dashboard.kt`**

- Use `Page(R.string.home, showHeader = false)`.
- Top Profile Card (`LabCard`): `LabIconBox(LabIcons.QuickAction, ...)`, `LabStatusBadge(choices.profile.label, LabBadgeTone.Accent)`, `LabSegmentedSelector` for `Profile.entries`, and `R.string.ds_profile_local_only`.
- Passive Summary Strip: sticky `ACTION_BATTERY_CHANGED` read refreshed once on `ON_RESUME` via `LifecycleEventObserver` (zero timers/loops) + hidden shortcut count when `choices.hidden.isNotEmpty()`.
- Module Cards (`1` or `2` columns via `dashboardGridColumns`): `LabIconBox`, `DashboardNotiSummary(noti)` / `FocusSummary(focus)` / passive badges, explicit `>= 48.dp` 1-tap quick action button (`Grant access` / `Pause capture` / `Resume capture` / `Pause` / `Resume` / `Start` / `Stop` / `Open` / `Inspect`), and trailing `LabIcons.ChevronRight`.
- When `choices.visibleModules.isEmpty()`, render a `LabInfoBanner` with `"Open Settings"` action calling `open("Settings")`.
- **Forbidden calls check:** NEVER invoke `ArchLinkService.startOnOpen`, `ArchLinkService.start` in a `LaunchedEffect`, or `AudioScopeModel.start()`.

- [ ] **Step 4: Run `DashboardStateTest` and compile debug**

Run: `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.feature.home.DashboardStateTest" --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit Task 4.1**

```bash
git add app/src/main/java/com/nammagamingtamil/droidlab/feature/home/Dashboard.kt \
  app/src/test/java/com/nammagamingtamil/droidlab/feature/home/DashboardStateTest.kt
git commit -m "feat(dashboard): add passive module status, icons, and safe quick actions"
```

---

### Task 4.2 (`settings` worker): `ThemePreview.kt`, `Settings.kt`, and `SettingsUiTest.kt`

**Files:**
- Create: `app/src/main/java/com/nammagamingtamil/droidlab/feature/settings/ThemePreview.kt`
- Modify: `app/src/main/java/com/nammagamingtamil/droidlab/feature/settings/Settings.kt`
- Create: `app/src/test/java/com/nammagamingtamil/droidlab/feature/settings/SettingsUiTest.kt`

**Interfaces:**
- Consumes: `ThemeStyle`, `ThemeMode`, `VisualEffects`, `Choices`, `modules`, `resolveColorScheme`, `resolveLabTokens`, `effectiveVisualEffects`, `useDarkTheme`, `LocalLabThemeActions`, `moduleAccent`, `moduleBadgeContainer`, `LabCard`, `LabIconBox`, `LabStatusBadge`, `LabSegmentedSelector`, `LabSectionHeader`, `LabInfoBanner`, `LabBrandMark`, `Page(showHeader = false)`, `LabIcons`, `ComponentPolicy`, `R.string.ds_*`.
- **Dependency rule:** Do NOT import `androidx.compose.ui.tooling.preview.Preview` (absent from `libs.versions.toml`).
- Produces (package `com.nammagamingtamil.droidlab.feature.settings`):
  ```kotlin
  // ThemePreview.kt
  internal data class ThemePreviewSpec(
      val style: ThemeStyle,
      val isDark: Boolean,
      val effectiveEffects: VisualEffects,
      val colorScheme: ColorScheme,
      val tokens: LabTokens,
  )

  internal fun buildThemePreviewSpec(
      style: ThemeStyle,
      mode: ThemeMode,
      systemDark: Boolean,
      effects: VisualEffects,
      animatorScale: Float = 1f,
  ): ThemePreviewSpec

  @Composable fun ThemePreviewCard(
      style: ThemeStyle,
      mode: ThemeMode,
      effects: VisualEffects,
      modifier: Modifier = Modifier,
  )

  @Composable fun ThemeStyleSelector(
      selected: ThemeStyle,
      isDark: Boolean,
      effects: VisualEffects,
      onSelect: (ThemeStyle) -> Unit,
      modifier: Modifier = Modifier,
  )

  // Settings.kt
  internal data class SettingsSummaryState(
      val visibleCount: Int,
      val totalCount: Int,
      val animatorScaleReduced: Boolean,
  )

  internal fun settingsSummaryState(choices: Choices, animatorDurationScale: Float): SettingsSummaryState

  @Composable fun Settings(
      choices: Choices,
      theme: (ThemeMode) -> Unit,
      visibility: (String, Boolean) -> Unit,
      style: (ThemeStyle) -> Unit = LocalLabThemeActions.current.onStyle,
      effects: (VisualEffects) -> Unit = LocalLabThemeActions.current.onEffects,
  )
  ```

- [ ] **Step 1: Write failing tests in `app/src/test/java/com/nammagamingtamil/droidlab/feature/settings/SettingsUiTest.kt`**

Assert:
- `buildThemePreviewSpec(ThemeStyle.CyberNeon, ThemeMode.System, systemDark = true, VisualEffects.Standard, animatorScale = 0f)` resolves `isDark == true`, `effectiveEffects == VisualEffects.Reduced`, and `tokens.enableGlowAccent == false`.
- `buildThemePreviewSpec(ThemeStyle.FrostedGlass, ThemeMode.Light, systemDark = true, VisualEffects.Minimal, animatorScale = 1f)` resolves `isDark == false` and `tokens.glassAlpha == 1f`.
- All 4 `ThemeStyle.entries` return distinct `colorScheme.primary` values in Dark mode (`size == 4`).
- `settingsSummaryState(Choices(Profile.Normal, ThemeMode.Dark, setOf("archlink", "filelab")), animatorDurationScale = 0f)` returns `visibleCount == 4`, `totalCount == 6`, `animatorScaleReduced == true`.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew --offline :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.feature.settings.SettingsUiTest" --console=plain`
Expected: FAIL with unresolved `ThemePreviewSpec` / `buildThemePreviewSpec` / `settingsSummaryState`.

- [ ] **Step 3: Implement `ThemePreview.kt` and upgrade `Settings.kt`**

- `ThemePreview.kt`: Implement `buildThemePreviewSpec`, `ThemePreviewCard` (live miniature surface + hairline border + sample status badge + sample primary pill + resolved style/mode/effects caption), and `ThemeStyleSelector` (`BoxWithConstraints` 1 vs 2 columns at `500.dp`, swatch preview bar, title, description, `Role.RadioButton` + `selected` semantics, `LabIcons.CheckCircle` badge, `>= 48.dp` target).
- `Settings.kt`: Use `Page(R.string.settings, showHeader = false)`:
  1. `ThemePreviewCard(choices.style, choices.theme, choices.effects)`
  2. `Appearance` `LabCard` with `LabSegmentedSelector` for `ThemeMode.entries`
  3. `ThemeStyleSelector` under `LabSectionHeader(R.string.ds_visual_style)`
  4. `VisualEffects` `LabCard` with `LabSegmentedSelector` for `VisualEffects.entries` + system animator scale banner when `readAnimatorDurationScale(context) <= 0f`
  5. `Dashboard shortcuts` `LabCard` with 6 `toggleable(Role.Switch)` rows (`heightIn(min = 56.dp)`), `LabIconBox(LabIcons.moduleIcon(module.id), ...)`, and `HorizontalDivider` between rows
  6. `Privacy` (`LabInfoBanner(stringResource(R.string.privacy_info), icon = LabIcons.Shield)`) and `About` (`LabCard` with `LabBrandMark`, `BuildConfig.VERSION_NAME`, and `R.string.ds_about_local_first`).

- [ ] **Step 4: Run `SettingsUiTest` and compile debug**

Run: `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest --tests "com.nammagamingtamil.droidlab.feature.settings.SettingsUiTest" --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit Task 4.2**

```bash
git add app/src/main/java/com/nammagamingtamil/droidlab/feature/settings/ThemePreview.kt \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/settings/Settings.kt \
  app/src/test/java/com/nammagamingtamil/droidlab/feature/settings/SettingsUiTest.kt
git commit -m "feat(settings): add live ThemePreview, style cards, and VisualEffects controls"
```

---

## Stage 5 — `verifier`

### Task 5.1: Full Regression, Offline Build/Test/Lint, Native Fixtures, and `RMX3853` Readiness

**Files:**
- Read/verify only (no code edits unless fixing a discovered verification defect on the branch).
- Optional docs checkpoint update only after verification passes (`docs/PROGRESS.md`, `docs/HANDOFF.md` if instructed by coordinator).

- [ ] **Step 1: Verify untouched module, manifest, schema, and dependency invariants**

```sh
cd /home/nammagamingtamil/DroidLab-AG
git diff 0df3bf6 -- \
  gradle/libs.versions.toml app/build.gradle.kts \
  app/src/main/AndroidManifest.xml \
  app/schemas/ \
  app/src/main/res/values/strings.xml \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/notiflow/ \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/focusos/ \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/filelab/ \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/audioscope/ \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/archlink/ \
  app/src/main/java/com/nammagamingtamil/droidlab/feature/systemlab/
```
Expected: Empty diff (`0` lines).

- [ ] **Step 2: Run full offline Gradle clean build, debug/release unit tests, and lint**

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"
export GRADLE_USER_HOME="/home/nammagamingtamil/DroidLab-AG/.local/gradle"
export GRADLE_RO_DEP_CACHE="/home/nammagamingtamil/Project DroidLab/.local/gradle/caches"
export ANDROID_USER_HOME="/home/nammagamingtamil/DroidLab-AG/.local/android"

cd /home/nammagamingtamil/DroidLab-AG
./gradlew --offline clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain
```
Expected: `BUILD SUCCESSFUL`, zero test failures/skips (`LabIconsTest`, `FoundationTest`, `ThemeSystemTest`, `ComponentPolicyTest`, `DashboardStateTest`, `SettingsUiTest`, plus all existing module tests), zero lint errors.

- [ ] **Step 3: Verify FileLab native tests, fixtures, and APK permission parity**

```sh
cd /home/nammagamingtamil/DroidLab-AG
bash scripts/test-filelab-native.sh
python3 scripts/verify-filelab-fixtures.py
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump permissions app/build/outputs/apk/debug/app-debug.apk
```
Expected: Native test & fixture verification pass; `aapt dump permissions` matches `v0.7.2-alpha` (`0df3bf6`) identically.

- [ ] **Step 4: Prepare `RMX3853` device install & post-install checks (Owner Approval Gate)**

Do **NOT** run `adb install -r` or modify device state without explicit owner approval (`AGENTS.md` / `HANDOFF.md`). Once owner approves transitional-signed install (`-PdroidlabTransitionalSigning=true`), verify:
1. Signing cert matches `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`, `adb install -r` preserves existing user data.
2. Capture screenshots across `MaterialExpressive`, `CyberNeon`, `FrostedGlass`, `AmoledMinimal` (Dark & Light) on Dashboard & Settings (verify `SystemLab` and `About` are reachable/unclipped, zero crashes across all 6 module tabs and `ArchShareActivity`).
3. Capture `adb shell dumpsys gfxinfo com.nammagamingtamil.droidlab` and `dumpsys meminfo com.nammagamingtamil.droidlab` and compare against `v0.7.2-alpha` baseline (`19 frames`, `1 janky (5.26%)`, `50th=6ms`, `90th=14ms`, `TOTAL PSS=50,842 KiB`).
4. Check TalkBack traversal, landscape `NavigationRail` (`>= 600.dp`), and large font scaling (`1.3x` / `2.0x`).
