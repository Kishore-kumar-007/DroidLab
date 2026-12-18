package com.nammagamingtamil.droidlab.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.core.model.LabModule
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects
import kotlin.math.roundToInt

/** Sizing constants for [LabModuleTabBar]. */
internal object ModuleTabPolicy {
    const val INDICATOR_HEIGHT_DP = 3f
    const val SELECTED_BORDER_WIDTH_DP = 1.5f
    const val UNSELECTED_BORDER_WIDTH_DP = 1f
}

/** Definition of one primary section destination inside a DroidLab module screen. */
@Immutable
data class LabModuleTab<T>(
    val value: T,
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val enabled: Boolean = true,
)

@Immutable
internal data class ModuleTabColors(
    val selectedContainer: Color,
    val selectedContent: Color,
    val selectedBorder: Color,
    val unselectedContainer: Color,
    val unselectedContent: Color,
    val unselectedBorder: Color,
    val indicator: Color,
)

internal fun resolveModuleTabColors(
    accentColor: Color,
    selectedContainerColor: Color,
    tokens: LabTokens,
    scheme: ColorScheme,
): ModuleTabColors {
    val containerAlpha = if (tokens.style == ThemeStyle.FrostedGlass && tokens.effects != VisualEffects.Minimal) {
        0.92f
    } else {
        1f
    }
    return ModuleTabColors(
        selectedContainer = selectedContainerColor.copy(alpha = containerAlpha),
        selectedContent = accentColor,
        selectedBorder = if (tokens.enableGlowAccent) accentColor else accentColor.copy(alpha = 0.72f),
        unselectedContainer = tokens.surfaceSubtle.copy(alpha = if (tokens.isDark) 0.55f else 0.72f),
        unselectedContent = scheme.onSurfaceVariant,
        unselectedBorder = tokens.cardBorder,
        indicator = accentColor,
    )
}

/**
 * Shared persistent icon-and-label tab strip for DroidLab module screens.
 *
 * Convenience overload resolving module accent palette from [LabTokens.isDark].
 */
@Composable
fun <T> LabModuleTabBar(
    module: LabModule,
    tabs: List<LabModuleTab<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LabThemeTokens.current
    LabModuleTabBar(
        tabs = tabs,
        selected = selected,
        onSelect = onSelect,
        accentColor = moduleAccent(module, tokens.isDark),
        selectedContainerColor = moduleBadgeContainer(module, tokens.isDark),
        modifier = modifier,
    )
}

/**
 * Shared persistent icon-and-label tab strip adapting seamlessly across 320dp widths,
 * landscape breakpoints, 2.0x font scales, keyboard focus, hover/press states, and all 4 visual styles.
 */
@Composable
fun <T> LabModuleTabBar(
    tabs: List<LabModuleTab<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = accentColor.copy(alpha = if (LabThemeTokens.current.isDark) 0.22f else 0.14f),
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val tabColors = remember(accentColor, selectedContainerColor, tokens, scheme) {
        resolveModuleTabColors(accentColor, selectedContainerColor, tokens, scheme)
    }
    val scrollState = rememberScrollState()
    val itemBounds = remember(tabs.size) { IntArray(tabs.size * 2) }
    val selectedIndex = tabs.indexOfFirst { it.value == selected }.coerceAtLeast(0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = tokens.surfaceCard,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val widthDp = maxWidth.value
                val scrollable = ComponentPolicy.scrollableModuleTabs(widthDp, fontScale, tabs.size)
                val density = LocalDensity.current
                val viewportPx = with(density) { maxWidth.toPx().roundToInt() }

                LaunchedEffect(selectedIndex, scrollable, viewportPx) {
                    if (scrollable && selectedIndex in tabs.indices && viewportPx > 0) {
                        val itemStart = itemBounds[selectedIndex * 2]
                        val itemWidth = itemBounds[selectedIndex * 2 + 1]
                        if (itemWidth > 0) {
                            val target = (itemStart - (viewportPx - itemWidth) / 2)
                                .coerceIn(0, scrollState.maxValue)
                            if (tokens.enableMotion) scrollState.animateScrollTo(target)
                            else scrollState.scrollTo(target)
                        }
                    }
                }

                val horizontalPad = if (widthDp >= ComponentPolicy.NAV_RAIL_BREAKPOINT_DP) 24.dp else 16.dp
                val rowModifier = Modifier
                    .fillMaxWidth()
                    .let { if (scrollable) it.horizontalScroll(scrollState) else it }
                    .padding(horizontal = horizontalPad, vertical = 8.dp)
                    .selectableGroup()

                Row(
                    modifier = rowModifier,
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = tab.value == selected
                        val pillModifier = (if (scrollable) Modifier else Modifier.weight(1f))
                            .onGloballyPositioned { coords ->
                                itemBounds[index * 2] = coords.positionInParent().x.roundToInt()
                                itemBounds[index * 2 + 1] = coords.size.width
                            }
                        LabModuleTabPill(
                            tab = tab,
                            isSelected = isSelected,
                            colors = tabColors,
                            tokens = tokens,
                            scheme = scheme,
                            onSelect = { onSelect(tab.value) },
                            modifier = pillModifier,
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = if (tokens.enableGlowAccent) accentColor.copy(alpha = 0.24f) else tokens.cardBorder,
            )
        }
    }
}

@Composable
private fun <T> LabModuleTabPill(
    tab: LabModuleTab<T>,
    isSelected: Boolean,
    colors: ModuleTabColors,
    tokens: LabTokens,
    scheme: ColorScheme,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = rememberLabInteractionState()
    val targetContainer = when {
        isSelected && (interaction.isPressed || interaction.isHovered) ->
            colors.selectedContainer.copy(alpha = 1f)
        isSelected -> colors.selectedContainer
        interaction.isPressed || interaction.isHovered -> tokens.surfaceElevated
        else -> colors.unselectedContainer
    }
    val container = labAnimatedColor(targetContainer, tokens)
    val contentColor = labAnimatedColor(
        if (isSelected) colors.selectedContent else colors.unselectedContent,
        tokens,
    )
    val borderColor = when {
        interaction.isFocused -> scheme.primary
        isSelected -> colors.selectedBorder
        interaction.isPressed || interaction.isHovered -> tokens.cardBorderHighlight
        else -> colors.unselectedBorder
    }
    val borderWidth = when {
        interaction.isFocused -> maxOf(tokens.borderWidth, 2.dp)
        isSelected -> ModuleTabPolicy.SELECTED_BORDER_WIDTH_DP.dp
        else -> ModuleTabPolicy.UNSELECTED_BORDER_WIDTH_DP.dp
    }
    val pillShape = RoundedCornerShape(tokens.badgeCorner)

    Surface(
        modifier = modifier
            .heightIn(min = ComponentPolicy.MIN_TOUCH_TARGET_DP.dp)
            .alpha(if (tab.enabled) 1f else 0.45f)
            .selectable(
                selected = isSelected,
                enabled = tab.enabled,
                role = Role.Tab,
                interactionSource = interaction.interactionSource,
                indication = LocalIndication.current,
                onClick = onSelect,
            ),
        shape = pillShape,
        color = container,
        contentColor = contentColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = contentColor,
                )
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .width(28.dp)
                        .height(ModuleTabPolicy.INDICATOR_HEIGHT_DP.dp)
                        .background(colors.indicator, RoundedCornerShape(999.dp)),
                )
            } else {
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
