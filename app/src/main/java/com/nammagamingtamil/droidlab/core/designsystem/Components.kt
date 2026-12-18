package com.nammagamingtamil.droidlab.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects

/** Responsive layout breakpoints and accessibility sizing invariants for the UI kit. */
internal object ComponentPolicy {
    const val MIN_TOUCH_TARGET_DP = 48f
    const val SWITCH_ROW_MIN_HEIGHT_DP = 56f
    const val GRID_TWO_COL_BREAKPOINT_DP = 500f
    const val NAV_RAIL_BREAKPOINT_DP = 600f
    const val MAX_CONTENT_WIDTH_DP = 840f

    fun columnsForWidth(widthDp: Float): Int =
        if (widthDp >= GRID_TWO_COL_BREAKPOINT_DP) 2 else 1

    fun useNavigationRail(widthDp: Float): Boolean =
        widthDp >= NAV_RAIL_BREAKPOINT_DP

    fun horizontalPagePaddingDp(widthDp: Float): Float =
        if (widthDp >= NAV_RAIL_BREAKPOINT_DP) 24f else 16f

    fun prefersSegmentedControls(optionCount: Int): Boolean =
        optionCount in 1..4

    fun scrollableModuleTabs(widthDp: Float, fontScale: Float, tabCount: Int): Boolean = when {
        tabCount > 4 -> true
        tabCount == 4 -> widthDp < 540f || fontScale >= 1.35f
        else -> widthDp < 360f || fontScale >= 1.45f
    }
}

/** Semantic status and emphasis tones used across badges, banners, and compact actions. */
enum class LabBadgeTone { Neutral, Active, Warning, Error, Accent }

/** Canonical empty, permission, error, and loading card states. */
enum class LabStateKind { Loading, Empty, Permission, Error }

@Immutable
internal data class LabInteractionState(
    val interactionSource: MutableInteractionSource,
    val isPressed: Boolean,
    val isFocused: Boolean,
    val isHovered: Boolean,
)

@Composable
internal fun rememberLabInteractionState(
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
): LabInteractionState {
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    return LabInteractionState(
        interactionSource = interactionSource,
        isPressed = isPressed,
        isFocused = isFocused,
        isHovered = isHovered,
    )
}

@Immutable
private data class ToneColors(
    val container: Color,
    val content: Color,
    val border: Color,
    val accent: Color,
)

@Composable
private fun resolveToneColors(
    tone: LabBadgeTone,
    tokens: LabTokens,
    accentColor: Color? = null,
): ToneColors {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        LabBadgeTone.Active -> ToneColors(
            container = tokens.statusActiveContainer,
            content = tokens.onStatusActiveContainer,
            border = tokens.statusActive.copy(alpha = 0.45f),
            accent = tokens.statusActive,
        )
        LabBadgeTone.Warning -> ToneColors(
            container = tokens.statusWarningContainer,
            content = tokens.onStatusWarningContainer,
            border = tokens.statusWarning.copy(alpha = 0.45f),
            accent = tokens.statusWarning,
        )
        LabBadgeTone.Error -> ToneColors(
            container = tokens.statusErrorContainer,
            content = tokens.onStatusErrorContainer,
            border = tokens.statusError.copy(alpha = 0.45f),
            accent = tokens.statusError,
        )
        LabBadgeTone.Accent -> if (accentColor != null) {
            ToneColors(
                container = accentColor.copy(alpha = if (tokens.isDark) 0.18f else 0.12f),
                content = accentColor,
                border = accentColor.copy(alpha = 0.48f),
                accent = accentColor,
            )
        } else {
            ToneColors(
                container = scheme.primaryContainer,
                content = scheme.onPrimaryContainer,
                border = scheme.primary.copy(alpha = 0.45f),
                accent = scheme.primary,
            )
        }
        LabBadgeTone.Neutral -> ToneColors(
            container = tokens.statusNeutralContainer,
            content = tokens.statusNeutral,
            border = tokens.cardBorder,
            accent = tokens.statusNeutral,
        )
    }
}

@Composable
internal fun labAnimatedColor(target: Color, tokens: LabTokens = LabThemeTokens.current): Color =
    if (tokens.enableMotion) {
        animateColorAsState(targetValue = target, animationSpec = tween(180), label = "labColor").value
    } else {
        target
    }

@Composable
private fun resolveCardBorder(
    tokens: LabTokens,
    accentColor: Color?,
    highlighted: Boolean,
    interaction: LabInteractionState?,
): BorderStroke {
    val scheme = MaterialTheme.colorScheme
    val isFocused = interaction?.isFocused == true
    val isPressed = interaction?.isPressed == true
    val isHovered = interaction?.isHovered == true
    val width = when {
        isFocused -> maxOf(tokens.borderWidth, 2.dp)
        isPressed || highlighted -> maxOf(tokens.borderWidth, 1.5.dp)
        else -> tokens.borderWidth
    }
    val brush: Brush = when {
        isFocused -> SolidColor(accentColor ?: scheme.primary)
        isPressed || highlighted -> SolidColor(
            accentColor ?: if (tokens.enableGlowAccent) {
                tokens.cardBorderHighlight
            } else {
                scheme.primary.copy(alpha = 0.72f)
            },
        )
        isHovered -> SolidColor(accentColor?.copy(alpha = 0.65f) ?: tokens.cardBorderHighlight)
        accentColor != null -> SolidColor(accentColor.copy(alpha = 0.48f))
        tokens.style == ThemeStyle.FrostedGlass && tokens.effects != VisualEffects.Minimal ->
            Brush.linearGradient(listOf(tokens.cardBorderHighlight, tokens.cardBorder))
        tokens.enableGlowAccent -> SolidColor(tokens.cardBorderHighlight)
        else -> SolidColor(tokens.cardBorder)
    }
    return BorderStroke(width, brush)
}

/** Smoothly animates layout size changes only when [LabTokens.enableMotion] is enabled. */
@Composable
fun Modifier.labContentSizeModifier(): Modifier {
    val tokens = LabThemeTokens.current
    return if (tokens.enableMotion) {
        then(Modifier.animateContentSize(animationSpec = tween(180)))
    } else {
        this
    }
}

/** DroidLab geometric brand mark tinted to harmonize with the active [LabTokens] palette. */
@Composable
fun LabBrandMark(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val tokens = LabThemeTokens.current
    Icon(
        painter = painterResource(R.drawable.lab_mark),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tokens.brandAccent,
    )
}

/**
 * Centered, scrollable screen container with responsive horizontal padding and bounded reading width.
 */
@Composable
fun Page(
    @StringRes title: Int,
    showHeader: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LabThemeTokens.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val horizontalPadding = ComponentPolicy.horizontalPagePaddingDp(maxWidth.value).dp
        val resolvedPadding = contentPadding ?: PaddingValues(
            start = horizontalPadding,
            top = tokens.spacingMd,
            end = horizontalPadding,
            bottom = tokens.spacingXl,
        )
        Column(
            modifier = Modifier
                .widthIn(max = ComponentPolicy.MAX_CONTENT_WIDTH_DP.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(resolvedPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingMd),
        ) {
            if (showHeader) {
                Text(
                    text = stringResource(title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            content()
        }
    }
}

/** Heading-annotated section title matching DroidLab typography rhythm. */
@Composable
fun Section(@StringRes title: Int) {
    LabSectionHeader(title = title)
}

/** Heading-annotated section header with optional subtitle and trailing compact action. */
@Composable
fun LabSectionHeader(
    @StringRes title: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val tokens = LabThemeTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            LabCompactAction(
                text = actionLabel,
                onClick = onAction,
                tone = LabBadgeTone.Accent,
            )
        }
    }
}

/**
 * Tokenized card container supporting translucent Frosted Glass, Cyber Neon highlights, and interactive states.
 */
@Composable
fun LabCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentColor: Color? = null,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LabThemeTokens.current
    val shape = RoundedCornerShape(tokens.cardCorner)
    val interaction = if (onClick != null) rememberLabInteractionState() else null
    val targetColor = when {
        interaction?.isPressed == true -> tokens.surfaceElevated
        interaction?.isHovered == true -> tokens.surfaceElevated
        else -> tokens.surfaceCard
    }
    val containerColor = labAnimatedColor(targetColor, tokens)
    val border = resolveCardBorder(tokens, accentColor, highlighted, interaction)
    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingSm),
            content = content,
        )
    }

    if (onClick != null && interaction != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp),
            shape = shape,
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = border,
            interactionSource = interaction.interactionSource,
            content = innerContent,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = border,
            content = innerContent,
        )
    }
}

/** Compact passive status pill with semantic tone colors and optional leading glyph. */
@Composable
fun LabStatusBadge(
    text: String,
    tone: LabBadgeTone = LabBadgeTone.Neutral,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LabThemeTokens.current
    val colors = resolveToneColors(tone, tokens, accentColor)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(tokens.badgeCorner),
        color = colors.container,
        contentColor = colors.content,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = colors.content,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Rounded icon badge container sized consistently with [LabTokens.badgeCorner]. */
@Composable
fun LabIconBox(
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    contentDescription: String? = null,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val tokens = LabThemeTokens.current
    val glyphSize = (size * 0.55f).coerceAtLeast(16.dp)
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(tokens.badgeCorner),
        color = containerColor,
        contentColor = tint,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(glyphSize),
                tint = tint,
            )
        }
    }
}

/**
 * Wrapping radio-pill selector enforcing >= 48.dp touch targets and non-color selection state.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> LabSegmentedSelector(
    selected: T,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val pillShape = RoundedCornerShape(tokens.badgeCorner)

    FlowRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingSm),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val interaction = rememberLabInteractionState()
            val targetBg = when {
                isSelected -> scheme.primaryContainer
                interaction.isPressed || interaction.isHovered -> tokens.surfaceElevated
                else -> tokens.surfaceSubtle
            }
            val targetContent = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface
            val borderColor = when {
                interaction.isFocused -> scheme.primary
                isSelected -> scheme.primary
                interaction.isPressed || interaction.isHovered -> tokens.cardBorderHighlight
                else -> tokens.cardBorder
            }
            val borderWidth = if (interaction.isFocused || isSelected) {
                maxOf(tokens.borderWidth, 1.5.dp)
            } else {
                tokens.borderWidth
            }
            val bgColor = labAnimatedColor(targetBg, tokens)
            val contentColor = labAnimatedColor(targetContent, tokens)

            Surface(
                modifier = Modifier
                    .heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp)
                    .clip(pillShape)
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(option) },
                        role = Role.RadioButton,
                        interactionSource = interaction.interactionSource,
                        indication = LocalIndication.current,
                    ),
                shape = pillShape,
                color = bgColor,
                contentColor = contentColor,
                border = BorderStroke(borderWidth, borderColor),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val glyph = icon?.invoke(option) ?: if (isSelected) LabIcons.CheckCircle else null
                    if (glyph != null) {
                        Icon(
                            imageVector = glyph,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = contentColor,
                        )
                    }
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor,
                    )
                    if (icon != null && isSelected) {
                        Icon(
                            imageVector = LabIcons.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = contentColor,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Source-compatible single-choice control inside [LabCard], using [LabSegmentedSelector] for <= 4 options.
 */
@Composable
fun <T> ChoiceMenu(
    @StringRes title: Int,
    selected: T,
    options: List<T>,
    label: (T) -> Int,
    select: (T) -> Unit,
) {
    LabCard(Modifier.fillMaxWidth()) {
        Section(title)
        if (ComponentPolicy.prefersSegmentedControls(options.size)) {
            LabSegmentedSelector(
                selected = selected,
                options = options,
                label = { stringResource(label(it)) },
                onSelect = select,
            )
        } else {
            val resolvedLabels = options.associateWith { stringResource(label(it)) }
            LabMenu(
                label = stringResource(label(selected)),
                options = options,
                optionText = { resolvedLabels[it].orEmpty() },
                onSelect = select,
            )
        }
    }
}

/** Grounded informational banner replacing loose body paragraphs, with an optional safe action. */
@Composable
fun LabInfoBanner(
    text: String,
    icon: ImageVector = LabIcons.Shield,
    tone: LabBadgeTone = LabBadgeTone.Neutral,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val tokens = LabThemeTokens.current
    val colors = resolveToneColors(tone, tokens)
    val shape = RoundedCornerShape(tokens.cardCorner)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.container.copy(alpha = if (tone == LabBadgeTone.Neutral) 0.72f else 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(tokens.borderWidth, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingSm),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
            ) {
                LabIconBox(
                    icon = icon,
                    tint = colors.accent,
                    containerColor = tokens.surfaceCard,
                    size = 36.dp,
                )
                Text(
                    text = text,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (actionLabel != null && onAction != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    LabCompactAction(
                        text = actionLabel,
                        onClick = onAction,
                        tone = tone,
                    )
                }
            }
        }
    }
}

/** Primary filled action button meeting >= 48.dp touch target and keyboard focus outline invariants. */
@Composable
fun LabPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = rememberLabInteractionState()
    val focusBorder = if (interaction.isFocused) {
        BorderStroke(2.dp, scheme.onPrimaryContainer)
    } else {
        null
    }
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp),
        enabled = enabled,
        shape = RoundedCornerShape(tokens.badgeCorner),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (interaction.isPressed) scheme.primary.copy(alpha = 0.88f) else scheme.primary,
            contentColor = scheme.onPrimary,
        ),
        border = focusBorder,
        interactionSource = interaction.interactionSource,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Secondary outlined action button meeting >= 48.dp touch target and hover/focus/press states. */
@Composable
fun LabSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = rememberLabInteractionState()
    val borderColor = when {
        !enabled -> tokens.cardBorder.copy(alpha = 0.5f)
        interaction.isFocused -> scheme.primary
        interaction.isPressed || interaction.isHovered -> tokens.cardBorderHighlight
        else -> tokens.cardBorder
    }
    val borderWidth = if (interaction.isFocused) maxOf(tokens.borderWidth, 2.dp) else tokens.borderWidth
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp),
        enabled = enabled,
        shape = RoundedCornerShape(tokens.badgeCorner),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (interaction.isPressed || interaction.isHovered) tokens.surfaceSubtle else Color.Transparent,
            contentColor = scheme.onSurface,
        ),
        border = BorderStroke(borderWidth, borderColor),
        interactionSource = interaction.interactionSource,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Accessible >= 48.dp icon button with explicit hover, press, and focus states. */
@Composable
fun LabIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = rememberLabInteractionState()
    val bgColor = labAnimatedColor(
        target = if (enabled && (interaction.isPressed || interaction.isHovered)) {
            tokens.surfaceSubtle
        } else {
            Color.Transparent
        },
        tokens = tokens,
    )
    val border = if (interaction.isFocused && enabled) {
        BorderStroke(2.dp, scheme.primary)
    } else {
        null
    }
    Surface(
        onClick = onClick,
        modifier = modifier.sizeIn(
            minWidth = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp,
            minHeight = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp,
        ),
        enabled = enabled,
        shape = RoundedCornerShape(tokens.badgeCorner),
        color = bgColor,
        contentColor = if (enabled) tint else tint.copy(alpha = 0.38f),
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        interactionSource = interaction.interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
                tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            )
        }
    }
}

internal fun compactActionContainerColor(
    baseContainer: Color,
    subtleSurface: Color,
    enabled: Boolean,
    active: Boolean,
): Color = when {
    !enabled -> subtleSurface.copy(alpha = 0.5f)
    active -> if (baseContainer.alpha < 0.5f) {
        baseContainer.copy(alpha = (baseContainer.alpha + 0.10f).coerceAtMost(0.32f))
    } else {
        baseContainer
    }
    else -> baseContainer
}

/**
 * Compact pill action for card footers and section headers while preserving >= 48.dp tap height.
 */
@Composable
fun LabCompactAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tone: LabBadgeTone = LabBadgeTone.Accent,
    accentColor: Color? = null,
) {
    val tokens = LabThemeTokens.current
    val colors = resolveToneColors(tone, tokens, accentColor)
    val interaction = rememberLabInteractionState()
    val container = labAnimatedColor(
        target = compactActionContainerColor(
            baseContainer = colors.container,
            subtleSurface = tokens.surfaceSubtle,
            enabled = enabled,
            active = interaction.isPressed || interaction.isHovered,
        ),
        tokens = tokens,
    )
    val contentColor = if (enabled) colors.content else colors.content.copy(alpha = 0.45f)
    val borderColor = if (interaction.isFocused && enabled) MaterialTheme.colorScheme.primary else colors.border
    val borderWidth = if (interaction.isFocused && enabled) 2.dp else 1.dp

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp),
        enabled = enabled,
        shape = RoundedCornerShape(tokens.badgeCorner),
        color = container,
        contentColor = contentColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        interactionSource = interaction.interactionSource,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = contentColor,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Structured key-value or navigational list row with optional icon box, trailing text/badge, and click support.
 */
@Composable
fun LabInfoRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainer: Color = LabThemeTokens.current.surfaceSubtle,
    trailingBadgeText: String? = null,
    trailingBadgeTone: LabBadgeTone = LabBadgeTone.Neutral,
    onClick: (() -> Unit)? = null,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = if (onClick != null) rememberLabInteractionState() else null
    val rowShape = RoundedCornerShape(tokens.badgeCorner)
    val bgColor = labAnimatedColor(
        target = if (interaction != null && (interaction.isPressed || interaction.isHovered)) {
            tokens.surfaceSubtle
        } else {
            Color.Transparent
        },
        tokens = tokens,
    )
    val border = if (interaction?.isFocused == true) {
        BorderStroke(2.dp, scheme.primary)
    } else {
        null
    }

    val rowBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp)
                .padding(horizontal = tokens.spacingMd, vertical = tokens.spacingSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
        ) {
            if (icon != null) {
                LabIconBox(
                    icon = icon,
                    tint = iconTint,
                    containerColor = iconContainer,
                    size = 36.dp,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (trailingBadgeText != null) {
                LabStatusBadge(text = trailingBadgeText, tone = trailingBadgeTone)
            }
            if (onClick != null) {
                Icon(
                    imageVector = LabIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }

    if (onClick != null && interaction != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = rowShape,
            color = bgColor,
            contentColor = scheme.onSurface,
            border = border,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            interactionSource = interaction.interactionSource,
            content = rowBody,
        )
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            rowBody()
        }
    }
}

/** Accessible labeled slider themed with active [LabTokens] and >= 48.dp touch height. */
@Composable
fun LabSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    valueLabel: String? = null,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = rememberLabInteractionState()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(tokens.spacingXs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.45f),
            )
            if (valueLabel != null) {
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp),
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary,
                inactiveTrackColor = tokens.surfaceSubtle,
            ),
            interactionSource = interaction.interactionSource,
        )
    }
}

/** Accessible dropdown selector for > 4 options, meeting >= 48.dp touch target and focus outlines. */
@Composable
fun <T> LabMenu(
    label: String,
    options: List<T>,
    optionText: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = rememberLabInteractionState()
    var expanded by remember { mutableStateOf(false) }
    val borderColor = when {
        !enabled -> tokens.cardBorder.copy(alpha = 0.5f)
        interaction.isFocused || expanded -> scheme.primary
        interaction.isPressed || interaction.isHovered -> tokens.cardBorderHighlight
        else -> tokens.cardBorder
    }
    val borderWidth = if (interaction.isFocused || expanded) {
        maxOf(tokens.borderWidth, 2.dp)
    } else {
        tokens.borderWidth
    }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp),
            enabled = enabled,
            shape = RoundedCornerShape(tokens.badgeCorner),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (interaction.isHovered || interaction.isPressed) {
                    tokens.surfaceElevated
                } else {
                    tokens.surfaceSubtle
                },
                contentColor = scheme.onSurface,
            ),
            border = BorderStroke(borderWidth, borderColor),
            interactionSource = interaction.interactionSource,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionText(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** Material 3 alert dialog styled with [LabTokens.surfaceElevated] and active theme shapes. */
@Composable
fun LabDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = onDismissRequest,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        icon = icon?.let { { Icon(it, contentDescription = null, tint = scheme.primary) } },
        title = {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(tokens.spacingSm),
                content = content,
            )
        },
        confirmButton = {
            LabCompactAction(
                text = confirmLabel,
                onClick = onConfirm,
                tone = LabBadgeTone.Accent,
            )
        },
        dismissButton = if (dismissLabel != null && onDismiss != null) {
            {
                LabCompactAction(
                    text = dismissLabel,
                    onClick = onDismiss,
                    tone = LabBadgeTone.Neutral,
                )
            }
        } else {
            null
        },
        shape = RoundedCornerShape(tokens.cardCorner),
        containerColor = tokens.surfaceElevated,
        iconContentColor = scheme.primary,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
    )
}

/** Material 3 modal bottom sheet styled with [LabTokens.surfaceElevated] and active corner rhythm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LabThemeTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = tokens.cardCorner, topEnd = tokens.cardCorner),
        containerColor = tokens.surfaceElevated,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = tokens.spacingLg, vertical = tokens.spacingMd),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingMd),
        ) {
            if (title != null) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
            Spacer(Modifier.height(tokens.spacingMd))
        }
    }
}

/** Unified card presentation for loading, empty, permission-needed, and error states without idle animations. */
@Composable
fun LabStateCard(
    kind: LabStateKind,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val (tone, icon) = when (kind) {
        LabStateKind.Loading -> LabBadgeTone.Accent to LabIcons.QuickAction
        LabStateKind.Empty -> LabBadgeTone.Neutral to LabIcons.FileLab
        LabStateKind.Permission -> LabBadgeTone.Warning to LabIcons.Shield
        LabStateKind.Error -> LabBadgeTone.Error to LabIcons.Warning
    }
    val colors = resolveToneColors(tone, tokens)

    LabCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = if (kind == LabStateKind.Empty) null else colors.accent,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
        ) {
            LabIconBox(
                icon = icon,
                tint = colors.accent,
                containerColor = colors.container,
                size = 40.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                LabCompactAction(
                    text = actionLabel,
                    onClick = onAction,
                    tone = tone,
                )
            }
        }
    }
}
