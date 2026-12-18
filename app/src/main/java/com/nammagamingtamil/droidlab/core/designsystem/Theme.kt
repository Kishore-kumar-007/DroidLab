package com.nammagamingtamil.droidlab.core.designsystem

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.core.model.LabModule
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects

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

val LocalLabTokens: ProvidableCompositionLocal<LabTokens> =
    staticCompositionLocalOf { resolveLabTokens(ThemeStyle.MaterialExpressive, isDark = true) }

val LocalLabThemeActions: ProvidableCompositionLocal<LabThemeActions> =
    staticCompositionLocalOf { LabThemeActions() }

object LabThemeTokens {
    val current: LabTokens
        @Composable get() = LocalLabTokens.current
}

fun effectiveVisualEffects(preference: VisualEffects, animatorDurationScale: Float): VisualEffects =
    if (animatorDurationScale <= 0f && preference == VisualEffects.Standard) {
        VisualEffects.Reduced
    } else {
        preference
    }

internal fun readAnimatorDurationScale(context: Context): Float = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
}.getOrDefault(1f)

private val MaterialExpressiveDark = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF03261A),
    primaryContainer = Color(0xFF0F4F3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF7DD3C0),
    onSecondary = Color(0xFF072B24),
    secondaryContainer = Color(0xFF19483C),
    onSecondaryContainer = Color(0xFFBAF7DC),
    tertiary = Color(0xFF76ADFF),
    onTertiary = Color(0xFF0B2447),
    tertiaryContainer = Color(0xFF1D3B68),
    onTertiaryContainer = Color(0xFFD4E4FF),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE8F0EE),
    surface = Color(0xFF171D24),
    onSurface = Color(0xFFE8F0EE),
    surfaceVariant = Color(0xFF232C36),
    onSurfaceVariant = Color(0xFFB7C6C4),
    surfaceContainerLowest = Color(0xFF0B0F13),
    surfaceContainerLow = Color(0xFF151B22),
    surfaceContainer = Color(0xFF1B222B),
    surfaceContainerHigh = Color(0xFF222B35),
    surfaceContainerHighest = Color(0xFF2A3440),
    outline = Color(0xFF6F8084),
    outlineVariant = Color(0xFF2D3842),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF69191D),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val MaterialExpressiveLight = lightColorScheme(
    primary = Color(0xFF006B50),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8F3DA),
    onPrimaryContainer = Color(0xFF002117),
    secondary = Color(0xFF2B6656),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC6F3DE),
    onSecondaryContainer = Color(0xFF10392B),
    tertiary = Color(0xFF1B5DA8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD7E6FF),
    onTertiaryContainer = Color(0xFF062044),
    background = Color(0xFFF4F7F6),
    onBackground = Color(0xFF111C18),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111C18),
    surfaceVariant = Color(0xFFE1ECE8),
    onSurfaceVariant = Color(0xFF3D5049),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF4F2),
    surfaceContainer = Color(0xFFE8F0ED),
    surfaceContainerHigh = Color(0xFFE0EAE6),
    surfaceContainerHighest = Color(0xFFD6E2DE),
    outline = Color(0xFF5E716A),
    outlineVariant = Color(0xFFC7D6D0),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private val CyberNeonDark = darkColorScheme(
    primary = Color(0xFF22E6F2),
    onPrimary = Color(0xFF002226),
    primaryContainer = Color(0xFF08444D),
    onPrimaryContainer = Color(0xFFAEFAFF),
    secondary = Color(0xFFD97BFF),
    onSecondary = Color(0xFF2C043F),
    secondaryContainer = Color(0xFF401658),
    onSecondaryContainer = Color(0xFFF4D6FF),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF032610),
    tertiaryContainer = Color(0xFF104425),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = Color(0xFF070B12),
    onBackground = Color(0xFFEAF6FF),
    surface = Color(0xFF0D1422),
    onSurface = Color(0xFFEAF6FF),
    surfaceVariant = Color(0xFF152036),
    onSurfaceVariant = Color(0xFFA8C2E0),
    surfaceContainerLowest = Color(0xFF04070C),
    surfaceContainerLow = Color(0xFF0A101C),
    surfaceContainer = Color(0xFF0F1829),
    surfaceContainerHigh = Color(0xFF162238),
    surfaceContainerHighest = Color(0xFF1E2D47),
    outline = Color(0xFF5186AD),
    outlineVariant = Color(0xFF1E3A54),
    error = Color(0xFFFF6B81),
    onError = Color(0xFF3D000D),
    errorContainer = Color(0xFF661022),
    onErrorContainer = Color(0xFFFFD9E0),
)

private val CyberNeonLight = lightColorScheme(
    primary = Color(0xFF006B78),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8F2FA),
    onPrimaryContainer = Color(0xFF002025),
    secondary = Color(0xFF7C22B8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEDBFF),
    onSecondaryContainer = Color(0xFF2A0545),
    tertiary = Color(0xFF0D6E3B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC2F5D7),
    onTertiaryContainer = Color(0xFF032412),
    background = Color(0xFFEEF4FA),
    onBackground = Color(0xFF0B1726),
    surface = Color(0xFFF8FBFF),
    onSurface = Color(0xFF0B1726),
    surfaceVariant = Color(0xFFDCE7F5),
    onSurfaceVariant = Color(0xFF2D4561),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6FC),
    surfaceContainer = Color(0xFFE7EFF9),
    surfaceContainerHigh = Color(0xFFDCE7F5),
    surfaceContainerHighest = Color(0xFFCFDDF0),
    outline = Color(0xFF496582),
    outlineVariant = Color(0xFFBDD0E4),
    error = Color(0xFFC2183B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDCE3),
    onErrorContainer = Color(0xFF440312),
)

private val FrostedGlassDark = darkColorScheme(
    primary = Color(0xFF60C5FF),
    onPrimary = Color(0xFF032338),
    primaryContainer = Color(0xFF12486B),
    onPrimaryContainer = Color(0xFFCBEBFF),
    secondary = Color(0xFF7CE8D1),
    onSecondary = Color(0xFF042923),
    secondaryContainer = Color(0xFF144B41),
    onSecondaryContainer = Color(0xFFC2FAED),
    tertiary = Color(0xFFA5B4FC),
    onTertiary = Color(0xFF171F4F),
    tertiaryContainer = Color(0xFF2D3878),
    onTertiaryContainer = Color(0xFFE0E7FF),
    background = Color(0xFF0B131E),
    onBackground = Color(0xFFEEF5FC),
    surface = Color(0xFF142030),
    onSurface = Color(0xFFEEF5FC),
    surfaceVariant = Color(0xFF1E2E42),
    onSurfaceVariant = Color(0xFFBACCE0),
    surfaceContainerLowest = Color(0xFF070D16),
    surfaceContainerLow = Color(0xFF101A28),
    surfaceContainer = Color(0xFF162436),
    surfaceContainerHigh = Color(0xFF1E2F46),
    surfaceContainerHighest = Color(0xFF273B56),
    outline = Color(0xFF6A85A0),
    outlineVariant = Color(0xFF334A63),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF6E1B20),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val FrostedGlassLight = lightColorScheme(
    primary = Color(0xFF005F94),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7E7FF),
    onPrimaryContainer = Color(0xFF001E33),
    secondary = Color(0xFF146657),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFBDF2E6),
    onSecondaryContainer = Color(0xFF02241E),
    tertiary = Color(0xFF434EA8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDFE2FF),
    onTertiaryContainer = Color(0xFF101752),
    background = Color(0xFFE8F0F8),
    onBackground = Color(0xFF0F1D2C),
    surface = Color(0xFFF7FAFE),
    onSurface = Color(0xFF0F1D2C),
    surfaceVariant = Color(0xFFD9E6F4),
    onSurfaceVariant = Color(0xFF354B63),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6FC),
    surfaceContainer = Color(0xFFE4EDF7),
    surfaceContainerHigh = Color(0xFFDAE5F2),
    surfaceContainerHighest = Color(0xFFCEDCEB),
    outline = Color(0xFF546C85),
    outlineVariant = Color(0xFFB7CBE0),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private val AmoledMinimalDark = darkColorScheme(
    primary = Color(0xFFE8EEF2),
    onPrimary = Color(0xFF0A0D10),
    primaryContainer = Color(0xFF232A31),
    onPrimaryContainer = Color(0xFFF0F5F9),
    secondary = Color(0xFF7CD4C0),
    onSecondary = Color(0xFF052820),
    secondaryContainer = Color(0xFF183630),
    onSecondaryContainer = Color(0xFFC3F5E8),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF0B2340),
    tertiaryContainer = Color(0xFF1C324E),
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F7FA),
    surface = Color(0xFF0A0C0E),
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFF161A1E),
    onSurfaceVariant = Color(0xFFB3BDC7),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080A0C),
    surfaceContainer = Color(0xFF0F1215),
    surfaceContainerHigh = Color(0xFF171B20),
    surfaceContainerHighest = Color(0xFF20252B),
    outline = Color(0xFF6E7882),
    outlineVariant = Color(0xFF242A30),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1418),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val AmoledMinimalLight = lightColorScheme(
    primary = Color(0xFF14191F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE3E9),
    onPrimaryContainer = Color(0xFF0B0E11),
    secondary = Color(0xFF0E6655),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC7EFE5),
    onSecondaryContainer = Color(0xFF062B24),
    tertiary = Color(0xFF1E559B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD7E7FF),
    onTertiaryContainer = Color(0xFF071F40),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0B0E11),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B0E11),
    surfaceVariant = Color(0xFFEDF0F3),
    onSurfaceVariant = Color(0xFF434C55),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FA),
    surfaceContainer = Color(0xFFF0F3F6),
    surfaceContainerHigh = Color(0xFFE7ECEF),
    surfaceContainerHighest = Color(0xFFDCE2E6),
    outline = Color(0xFF636D77),
    outlineVariant = Color(0xFFD1D8DF),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

fun resolveColorScheme(style: ThemeStyle, isDark: Boolean): ColorScheme = when (style) {
    ThemeStyle.MaterialExpressive -> if (isDark) MaterialExpressiveDark else MaterialExpressiveLight
    ThemeStyle.CyberNeon -> if (isDark) CyberNeonDark else CyberNeonLight
    ThemeStyle.FrostedGlass -> if (isDark) FrostedGlassDark else FrostedGlassLight
    ThemeStyle.AmoledMinimal -> if (isDark) AmoledMinimalDark else AmoledMinimalLight
}

private data class StatusPalette(
    val active: Color,
    val onActive: Color,
    val activeContainer: Color,
    val onActiveContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
)

private val DarkStatusPalette = StatusPalette(
    active = Color(0xFF34D399),
    onActive = Color(0xFF03261A),
    activeContainer = Color(0xFF0F4F3B),
    onActiveContainer = Color(0xFFA7F3D0),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF2E1C00),
    warningContainer = Color(0xFF4A3208),
    onWarningContainer = Color(0xFFFDE68A),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF69191D),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val LightStatusPalette = StatusPalette(
    active = Color(0xFF006B50),
    onActive = Color(0xFFFFFFFF),
    activeContainer = Color(0xFFC6F3DE),
    onActiveContainer = Color(0xFF0B3325),
    warning = Color(0xFF945400),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFDE8C4),
    onWarningContainer = Color(0xFF3B2000),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private data class StyleChromeSpec(
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val cardBorder: Color,
    val cardBorderHighlight: Color,
    val borderWidth: Dp,
    val cardCorner: Dp,
    val badgeCorner: Dp,
)

private fun resolveStyleChrome(
    style: ThemeStyle,
    isDark: Boolean,
    effects: VisualEffects,
    glassAlpha: Float,
    elevatedGlassAlpha: Float,
    enableGlowAccent: Boolean,
): StyleChromeSpec = when (style) {
    ThemeStyle.MaterialExpressive -> StyleChromeSpec(
        surfaceCard = if (isDark) Color(0xFF1B222B) else Color(0xFFFFFFFF),
        surfaceElevated = if (isDark) Color(0xFF222B35) else Color(0xFFEFF4F2),
        surfaceSubtle = if (isDark) Color(0xFF232C36) else Color(0xFFE1ECE8),
        cardBorder = if (isDark) Color(0xFF2D3842) else Color(0xFFC7D6D0),
        cardBorderHighlight = if (isDark) Color(0xFF3A4956) else Color(0xFFDCE7E2),
        borderWidth = 1.dp,
        cardCorner = 20.dp,
        badgeCorner = 12.dp,
    )
    ThemeStyle.CyberNeon -> {
        val border = if (isDark) Color(0xFF27658A) else Color(0xFF7DA3C9)
        val glowHighlight = if (isDark) Color(0xFF22E6F2).copy(alpha = 0.48f) else Color(0xFF006B78).copy(alpha = 0.38f)
        StyleChromeSpec(
            surfaceCard = if (isDark) Color(0xFF0F1829) else Color(0xFFF8FBFF),
            surfaceElevated = if (isDark) Color(0xFF162238) else Color(0xFFF1F6FC),
            surfaceSubtle = if (isDark) Color(0xFF152036) else Color(0xFFDCE7F5),
            cardBorder = border,
            cardBorderHighlight = if (enableGlowAccent) glowHighlight else border,
            borderWidth = 1.25.dp,
            cardCorner = 14.dp,
            badgeCorner = 8.dp,
        )
    }
    ThemeStyle.FrostedGlass -> {
        val border = if (isDark) Color(0xFF4A6C90).copy(alpha = 0.55f) else Color(0xFF9CB8D6).copy(alpha = 0.65f)
        val highlight = if (effects == VisualEffects.Minimal) {
            border
        } else if (isDark) {
            Color(0xFFCBEBFF).copy(alpha = 0.34f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = 0.92f)
        }
        StyleChromeSpec(
            surfaceCard = (if (isDark) Color(0xFF1A293C) else Color(0xFFFFFFFF)).copy(alpha = glassAlpha),
            surfaceElevated = (if (isDark) Color(0xFF1E2F46) else Color(0xFFFFFFFF)).copy(alpha = elevatedGlassAlpha),
            surfaceSubtle = if (isDark) Color(0xFF1E2E42) else Color(0xFFD9E6F4),
            cardBorder = border,
            cardBorderHighlight = highlight,
            borderWidth = 1.dp,
            cardCorner = 22.dp,
            badgeCorner = 12.dp,
        )
    }
    ThemeStyle.AmoledMinimal -> StyleChromeSpec(
        surfaceCard = if (isDark) Color(0xFF0F1215) else Color(0xFFF7F9FA),
        surfaceElevated = if (isDark) Color(0xFF171B20) else Color(0xFFFFFFFF),
        surfaceSubtle = if (isDark) Color(0xFF161A1E) else Color(0xFFEDF0F3),
        cardBorder = if (isDark) Color(0xFF242A30) else Color(0xFFD1D8DF),
        cardBorderHighlight = if (isDark) Color(0xFF353E47) else Color(0xFFBFC8D1),
        borderWidth = 1.dp,
        cardCorner = 16.dp,
        badgeCorner = 10.dp,
    )
}

fun resolveLabTokens(
    style: ThemeStyle,
    isDark: Boolean,
    effects: VisualEffects = VisualEffects.Standard,
): LabTokens {
    val scheme = resolveColorScheme(style, isDark)
    val status = if (isDark) DarkStatusPalette else LightStatusPalette
    val glassAlpha = if (style == ThemeStyle.FrostedGlass) {
        when (effects) {
            VisualEffects.Standard -> if (isDark) 0.74f else 0.80f
            VisualEffects.Reduced -> if (isDark) 0.86f else 0.90f
            VisualEffects.Minimal -> 1f
        }
    } else {
        1f
    }
    val elevatedGlassAlpha = if (style == ThemeStyle.FrostedGlass) {
        when (effects) {
            VisualEffects.Standard -> if (isDark) 0.84f else 0.90f
            VisualEffects.Reduced -> if (isDark) 0.92f else 0.95f
            VisualEffects.Minimal -> 1f
        }
    } else {
        1f
    }
    val enableMotion = effects == VisualEffects.Standard
    val enableGlowAccent = style == ThemeStyle.CyberNeon && effects == VisualEffects.Standard
    val chrome = resolveStyleChrome(
        style = style,
        isDark = isDark,
        effects = effects,
        glassAlpha = glassAlpha,
        elevatedGlassAlpha = elevatedGlassAlpha,
        enableGlowAccent = enableGlowAccent,
    )
    return LabTokens(
        style = style,
        isDark = isDark,
        effects = effects,
        surfaceElevated = chrome.surfaceElevated,
        surfaceCard = chrome.surfaceCard,
        surfaceSubtle = chrome.surfaceSubtle,
        cardBorder = chrome.cardBorder,
        cardBorderHighlight = chrome.cardBorderHighlight,
        glassAlpha = glassAlpha,
        borderWidth = chrome.borderWidth,
        brandAccent = scheme.primary,
        statusActive = status.active,
        onStatusActive = status.onActive,
        statusActiveContainer = status.activeContainer,
        onStatusActiveContainer = status.onActiveContainer,
        statusWarning = status.warning,
        onStatusWarning = status.onWarning,
        statusWarningContainer = status.warningContainer,
        onStatusWarningContainer = status.onWarningContainer,
        statusError = status.error,
        onStatusError = status.onError,
        statusErrorContainer = status.errorContainer,
        onStatusErrorContainer = status.onErrorContainer,
        statusNeutral = scheme.onSurfaceVariant,
        statusNeutralContainer = chrome.surfaceSubtle,
        cardCorner = chrome.cardCorner,
        badgeCorner = chrome.badgeCorner,
        enableGlowAccent = enableGlowAccent,
        enableMotion = enableMotion,
    )
}

private data class ModulePalette(
    val darkAccent: Color,
    val darkOnAccent: Color,
    val darkBadgeContainer: Color,
    val lightAccent: Color,
    val lightOnAccent: Color,
    val lightBadgeContainer: Color,
)

private val modulePalettes = mapOf(
    "notiflow" to ModulePalette(
        darkAccent = Color(0xFF76ADFF),
        darkOnAccent = Color(0xFF10243B),
        darkBadgeContainer = Color(0xFF162D4D),
        lightAccent = Color(0xFF175B9D),
        lightOnAccent = Color(0xFFFFFFFF),
        lightBadgeContainer = Color(0xFFDCEBFF),
    ),
    "focusos" to ModulePalette(
        darkAccent = Color(0xFFB59BFF),
        darkOnAccent = Color(0xFF241440),
        darkBadgeContainer = Color(0xFF2B1C4D),
        lightAccent = Color(0xFF6236A5),
        lightOnAccent = Color(0xFFFFFFFF),
        lightBadgeContainer = Color(0xFFEDE4FF),
    ),
    "archlink" to ModulePalette(
        darkAccent = Color(0xFF65D6A8),
        darkOnAccent = Color(0xFF022A1C),
        darkBadgeContainer = Color(0xFF0F3B2D),
        lightAccent = Color(0xFF14634B),
        lightOnAccent = Color(0xFFFFFFFF),
        lightBadgeContainer = Color(0xFFD4F5E7),
    ),
    "audioscope" to ModulePalette(
        darkAccent = Color(0xFFF2CB75),
        darkOnAccent = Color(0xFF302300),
        darkBadgeContainer = Color(0xFF3A2B0A),
        lightAccent = Color(0xFF705400),
        lightOnAccent = Color(0xFFFFFFFF),
        lightBadgeContainer = Color(0xFFFCEEC9),
    ),
    "filelab" to ModulePalette(
        darkAccent = Color(0xFFFFA575),
        darkOnAccent = Color(0xFF2C1608),
        darkBadgeContainer = Color(0xFF42200E),
        lightAccent = Color(0xFF98400D),
        lightOnAccent = Color(0xFFFFFFFF),
        lightBadgeContainer = Color(0xFFFFE4D4),
    ),
    "systemlab" to ModulePalette(
        darkAccent = Color(0xFF6AD8DF),
        darkOnAccent = Color(0xFF00272B),
        darkBadgeContainer = Color(0xFF0C373B),
        lightAccent = Color(0xFF006973),
        lightOnAccent = Color(0xFFFFFFFF),
        lightBadgeContainer = Color(0xFFD4F3F6),
    ),
)

private val fallbackDarkAccent = Color(0xFF34D399)
private val fallbackDarkOnAccent = Color(0xFF03261A)
private val fallbackDarkContainer = Color(0xFF0F4F3B)
private val fallbackLightAccent = Color(0xFF006B50)
private val fallbackLightOnAccent = Color(0xFFFFFFFF)
private val fallbackLightContainer = Color(0xFFC6F3DE)

fun moduleAccent(module: LabModule, isDark: Boolean): Color {
    val palette = modulePalettes[module.id]
    return if (palette != null) {
        if (isDark) palette.darkAccent else palette.lightAccent
    } else {
        if (isDark) Color(module.accent) else fallbackLightAccent
    }
}

fun onModuleAccent(module: LabModule, isDark: Boolean): Color {
    val palette = modulePalettes[module.id]
    return if (palette != null) {
        if (isDark) palette.darkOnAccent else palette.lightOnAccent
    } else {
        if (isDark) fallbackDarkOnAccent else fallbackLightOnAccent
    }
}

fun moduleBadgeContainer(module: LabModule, isDark: Boolean): Color {
    val palette = modulePalettes[module.id]
    return if (palette != null) {
        if (isDark) palette.darkBadgeContainer else palette.lightBadgeContainer
    } else {
        if (isDark) fallbackDarkContainer else fallbackLightContainer
    }
}

fun onModuleBadgeContainer(module: LabModule, isDark: Boolean): Color {
    val palette = modulePalettes[module.id]
    return if (palette != null) {
        if (isDark) palette.darkAccent else palette.lightAccent
    } else {
        if (isDark) fallbackDarkAccent else fallbackLightAccent
    }
}

@Composable
fun useDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.Dark -> true
    ThemeMode.Light -> false
    ThemeMode.System -> isSystemInDarkTheme()
}

@Composable
fun rememberAnimatorDurationScale(): Float {
    val context = LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var scale by remember(context) { mutableFloatStateOf(readAnimatorDurationScale(context)) }
    DisposableEffect(owner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                scale = readAnimatorDurationScale(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return scale
}

@Composable
fun LabTheme(
    isDark: Boolean,
    style: ThemeStyle = ThemeStyle.MaterialExpressive,
    effects: VisualEffects = VisualEffects.Standard,
    content: @Composable () -> Unit,
) {
    val animatorScale = rememberAnimatorDurationScale()
    val resolvedEffects = remember(effects, animatorScale) {
        effectiveVisualEffects(effects, animatorScale)
    }
    val colorScheme = remember(style, isDark) { resolveColorScheme(style, isDark) }
    val tokens = remember(style, isDark, resolvedEffects) {
        resolveLabTokens(style, isDark, resolvedEffects)
    }
    val shapes = remember(style) { labShapes(style) }

    CompositionLocalProvider(LocalLabTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LabTypography,
            shapes = shapes,
            content = content,
        )
    }
}
