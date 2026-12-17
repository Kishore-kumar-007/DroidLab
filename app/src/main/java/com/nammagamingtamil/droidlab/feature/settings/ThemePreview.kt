package com.nammagamingtamil.droidlab.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.ComponentPolicy
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabBrandMark
import com.nammagamingtamil.droidlab.core.designsystem.LabCard
import com.nammagamingtamil.droidlab.core.designsystem.LabIconBox
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabStatusBadge
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.LabTokens
import com.nammagamingtamil.droidlab.core.designsystem.LabTypography
import com.nammagamingtamil.droidlab.core.designsystem.LocalLabTokens
import com.nammagamingtamil.droidlab.core.designsystem.effectiveVisualEffects
import com.nammagamingtamil.droidlab.core.designsystem.labShapes
import com.nammagamingtamil.droidlab.core.designsystem.readAnimatorDurationScale
import com.nammagamingtamil.droidlab.core.designsystem.rememberLabInteractionState
import com.nammagamingtamil.droidlab.core.designsystem.resolveColorScheme
import com.nammagamingtamil.droidlab.core.designsystem.resolveLabTokens
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects

/** Pure resolved theme preview state used for live Settings previews and unit verification. */
internal data class ThemePreviewSpec(
    val style: ThemeStyle,
    val isDark: Boolean,
    val effectiveEffects: VisualEffects,
    val colorScheme: ColorScheme,
    val tokens: LabTokens,
)

/** Resolves the effective [ColorScheme] and [LabTokens] for a style, mode, and animator scale. */
internal fun buildThemePreviewSpec(
    style: ThemeStyle,
    mode: ThemeMode,
    systemDark: Boolean,
    effects: VisualEffects,
    animatorScale: Float = 1f,
): ThemePreviewSpec {
    val isDark = when (mode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> systemDark
    }
    val effectiveEffects = effectiveVisualEffects(effects, animatorScale)
    return ThemePreviewSpec(
        style = style,
        isDark = isDark,
        effectiveEffects = effectiveEffects,
        colorScheme = resolveColorScheme(style, isDark),
        tokens = resolveLabTokens(style, isDark, effectiveEffects),
    )
}

private fun resolvePreviewBorder(tokens: LabTokens): BorderStroke {
    val brush: Brush = when {
        tokens.style == ThemeStyle.FrostedGlass && tokens.effects != VisualEffects.Minimal ->
            Brush.linearGradient(listOf(tokens.cardBorderHighlight, tokens.cardBorder))
        tokens.enableGlowAccent -> SolidColor(tokens.cardBorderHighlight)
        else -> SolidColor(tokens.cardBorder)
    }
    return BorderStroke(tokens.borderWidth, brush)
}

/**
 * Live miniature preview of the active [ThemeStyle], resolved light/dark [ThemeMode], and [VisualEffects].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePreviewCard(
    style: ThemeStyle,
    mode: ThemeMode,
    effects: VisualEffects,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val animatorScale = remember(context) { readAnimatorDurationScale(context) }
    val spec = remember(style, mode, systemDark, effects, animatorScale) {
        buildThemePreviewSpec(style, mode, systemDark, effects, animatorScale)
    }
    val hostTokens = LabThemeTokens.current
    val hostScheme = MaterialTheme.colorScheme
    val caption = stringResource(
        R.string.ds_theme_preview_caption,
        stringResource(style.label),
        stringResource(mode.label),
        stringResource(spec.effectiveEffects.label),
    )

    LabCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(hostTokens.spacingMd),
        ) {
            LabIconBox(
                icon = LabIcons.Palette,
                tint = hostScheme.primary,
                containerColor = hostScheme.primaryContainer,
                size = 36.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.ds_theme_preview),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    color = hostScheme.onSurface,
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = hostScheme.onSurfaceVariant,
                )
            }
        }

        CompositionLocalProvider(LocalLabTokens provides spec.tokens) {
            MaterialTheme(
                colorScheme = spec.colorScheme,
                typography = LabTypography,
                shapes = labShapes(spec.style),
            ) {
                val previewScheme = spec.colorScheme
                val previewTokens = spec.tokens
                val previewShape = RoundedCornerShape(previewTokens.cardCorner)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = previewShape,
                    color = previewScheme.background,
                    contentColor = previewScheme.onBackground,
                    border = BorderStroke(1.dp, previewTokens.cardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = previewShape,
                            color = previewTokens.surfaceCard,
                            contentColor = previewScheme.onSurface,
                            border = resolvePreviewBorder(previewTokens),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LabBrandMark(size = 20.dp)
                                        Text(
                                            text = stringResource(R.string.ds_preview_sample_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = previewScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    LabStatusBadge(
                                        text = stringResource(R.string.ds_preview_sample_badge),
                                        tone = LabBadgeTone.Active,
                                        icon = LabIcons.CheckCircle,
                                    )
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        SwatchDot(previewScheme.primary, previewTokens.cardBorder)
                                        SwatchDot(previewScheme.secondary, previewTokens.cardBorder)
                                        SwatchDot(previewScheme.tertiary, previewTokens.cardBorder)
                                        SwatchDot(previewTokens.surfaceElevated, previewTokens.cardBorderHighlight)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(previewTokens.badgeCorner),
                                        color = previewScheme.primary,
                                        contentColor = previewScheme.onPrimary,
                                        tonalElevation = 0.dp,
                                        shadowElevation = 0.dp,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = LabIcons.QuickAction,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = previewScheme.onPrimary,
                                            )
                                            Text(
                                                text = stringResource(R.string.ds_preview_sample_action),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = previewScheme.onPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Responsive 1- or 2-column radio selector for choosing among all 4 [ThemeStyle] options.
 */
@Composable
fun ThemeStyleSelector(
    selected: ThemeStyle,
    isDark: Boolean,
    effects: VisualEffects,
    onSelect: (ThemeStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animatorScale = remember(context) { readAnimatorDurationScale(context) }
    val resolvedEffects = remember(effects, animatorScale) {
        effectiveVisualEffects(effects, animatorScale)
    }
    val tokens = LabThemeTokens.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth().selectableGroup()) {
        val columns = ComponentPolicy.columnsForWidth(maxWidth.value)
        val rows = ThemeStyle.entries.chunked(columns)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingMd),
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
                ) {
                    rowItems.forEach { style ->
                        ThemeStyleOptionCard(
                            style = style,
                            isSelected = style == selected,
                            isDark = isDark,
                            effects = resolvedEffects,
                            onClick = { onSelect(style) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeStyleOptionCard(
    style: ThemeStyle,
    isSelected: Boolean,
    isDark: Boolean,
    effects: VisualEffects,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styleScheme = remember(style, isDark) { resolveColorScheme(style, isDark) }
    val styleTokens = remember(style, isDark, effects) {
        resolveLabTokens(style, isDark, effects)
    }
    val interaction = rememberLabInteractionState()
    val cardShape = RoundedCornerShape(styleTokens.cardCorner)

    val containerColor = if (interaction.isPressed || interaction.isHovered) {
        styleTokens.surfaceElevated
    } else {
        styleTokens.surfaceCard
    }
    val border: BorderStroke = when {
        interaction.isFocused || isSelected -> BorderStroke(2.dp, styleScheme.primary)
        interaction.isPressed || interaction.isHovered -> BorderStroke(
            maxOf(styleTokens.borderWidth, 1.5.dp),
            styleTokens.cardBorderHighlight,
        )
        else -> resolvePreviewBorder(styleTokens)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp)
            .clip(cardShape)
            .selectable(
                selected = isSelected,
                onClick = onClick,
                role = Role.RadioButton,
                interactionSource = interaction.interactionSource,
                indication = LocalIndication.current,
            ),
        shape = cardShape,
        color = containerColor,
        contentColor = styleScheme.onSurface,
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(styleTokens.badgeCorner),
                color = styleScheme.background,
                border = BorderStroke(1.dp, styleTokens.cardBorder),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tileBorder = if (styleTokens.enableGlowAccent) {
                        styleTokens.cardBorderHighlight
                    } else {
                        styleTokens.cardBorder
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 14.dp)
                            .background(styleTokens.surfaceCard, RoundedCornerShape(4.dp))
                            .border(1.dp, tileBorder, RoundedCornerShape(4.dp)),
                    )
                    Spacer(Modifier.weight(1f))
                    SwatchDot(styleScheme.primary, styleTokens.cardBorder)
                    SwatchDot(styleScheme.secondary, styleTokens.cardBorder)
                    SwatchDot(styleScheme.tertiary, styleTokens.cardBorder)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(style.label),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = styleScheme.onSurface,
                )
                if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(styleTokens.badgeCorner),
                        color = styleScheme.primaryContainer,
                        border = BorderStroke(1.dp, styleScheme.primary.copy(alpha = 0.55f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                    ) {
                        Icon(
                            imageVector = LabIcons.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(16.dp),
                            tint = styleScheme.primary,
                        )
                    }
                }
            }

            Text(
                text = stringResource(style.description),
                style = MaterialTheme.typography.bodySmall,
                color = styleScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SwatchDot(color: Color, borderColor: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(color, CircleShape)
            .border(1.dp, borderColor, CircleShape),
    )
}
