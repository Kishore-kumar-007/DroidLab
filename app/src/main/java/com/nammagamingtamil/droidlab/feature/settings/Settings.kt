package com.nammagamingtamil.droidlab.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.BuildConfig
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.ComponentPolicy
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabBrandMark
import com.nammagamingtamil.droidlab.core.designsystem.LabCard
import com.nammagamingtamil.droidlab.core.designsystem.LabIconBox
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabInfoBanner
import com.nammagamingtamil.droidlab.core.designsystem.LabSectionHeader
import com.nammagamingtamil.droidlab.core.designsystem.LabSegmentedSelector
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.LocalLabThemeActions
import com.nammagamingtamil.droidlab.core.designsystem.Page
import com.nammagamingtamil.droidlab.core.designsystem.labContentSizeModifier
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.moduleBadgeContainer
import com.nammagamingtamil.droidlab.core.designsystem.readAnimatorDurationScale
import com.nammagamingtamil.droidlab.core.designsystem.rememberLabInteractionState
import com.nammagamingtamil.droidlab.core.designsystem.useDarkTheme
import com.nammagamingtamil.droidlab.core.model.Choices
import com.nammagamingtamil.droidlab.core.model.LabModule
import com.nammagamingtamil.droidlab.core.model.ThemeMode
import com.nammagamingtamil.droidlab.core.model.ThemeStyle
import com.nammagamingtamil.droidlab.core.model.VisualEffects
import com.nammagamingtamil.droidlab.core.model.modules

/** Pure summary state derived from persisted [Choices] and system animator scale. */
internal data class SettingsSummaryState(
    val visibleCount: Int,
    val totalCount: Int,
    val animatorScaleReduced: Boolean,
)

internal fun settingsSummaryState(
    choices: Choices,
    animatorDurationScale: Float,
): SettingsSummaryState = SettingsSummaryState(
    visibleCount = choices.visibleModules.size,
    totalCount = modules.size,
    animatorScaleReduced = animatorDurationScale <= 0f,
)

@Composable
fun Settings(
    choices: Choices,
    theme: (ThemeMode) -> Unit,
    visibility: (String, Boolean) -> Unit,
    style: (ThemeStyle) -> Unit = LocalLabThemeActions.current.onStyle,
    effects: (VisualEffects) -> Unit = LocalLabThemeActions.current.onEffects,
) {
    val context = LocalContext.current
    val animatorScale = remember(context) { readAnimatorDurationScale(context) }
    val summary = remember(choices, animatorScale) {
        settingsSummaryState(choices, animatorScale)
    }
    val isDark = useDarkTheme(choices.theme)
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme

    Page(R.string.settings, showHeader = false) {
        ThemePreviewCard(
            style = choices.style,
            mode = choices.theme,
            effects = choices.effects,
        )

        LabCard(Modifier.fillMaxWidth()) {
            LabSectionHeader(R.string.theme)
            LabSegmentedSelector(
                selected = choices.theme,
                options = ThemeMode.entries,
                label = { stringResource(it.label) },
                onSelect = theme,
            )
        }

        LabSectionHeader(R.string.ds_visual_style)
        ThemeStyleSelector(
            selected = choices.style,
            isDark = isDark,
            effects = choices.effects,
            onSelect = style,
        )

        LabCard(Modifier.fillMaxWidth().then(labContentSizeModifier())) {
            LabSectionHeader(
                title = R.string.ds_visual_effects,
                subtitle = stringResource(choices.effects.description),
            )
            LabSegmentedSelector(
                selected = choices.effects,
                options = VisualEffects.entries,
                label = { stringResource(it.label) },
                onSelect = effects,
            )
            if (summary.animatorScaleReduced) {
                LabInfoBanner(
                    text = stringResource(R.string.ds_effects_system_reduced),
                    icon = LabIcons.Warning,
                    tone = LabBadgeTone.Warning,
                )
            }
        }

        LabSectionHeader(R.string.visibility)
        LabCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(0.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.cardCorner)),
            ) {
                modules.forEachIndexed { index, module ->
                    val visible = module.id !in choices.hidden
                    ShortcutVisibilityRow(
                        module = module,
                        visible = visible,
                        isDark = isDark,
                        onToggle = { visibility(module.id, it) },
                    )
                    if (index < modules.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = tokens.spacingLg),
                            color = tokens.cardBorder,
                        )
                    }
                }
            }
        }

        LabSectionHeader(R.string.privacy)
        LabInfoBanner(
            text = stringResource(R.string.privacy_info),
            icon = LabIcons.Shield,
        )

        LabSectionHeader(R.string.about)
        LabCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(tokens.badgeCorner),
                    color = tokens.surfaceSubtle,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LabBrandMark(size = 24.dp)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.ds_about_local_first),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutVisibilityRow(
    module: LabModule,
    visible: Boolean,
    isDark: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val interaction = rememberLabInteractionState()
    val accent = moduleAccent(module, isDark)
    val container = moduleBadgeContainer(module, isDark)
    val rowBg = if (interaction.isPressed || interaction.isHovered || interaction.isFocused) {
        tokens.surfaceSubtle
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ComponentPolicy.SWITCH_ROW_MIN_HEIGHT_DP.dp)
            .background(rowBg)
            .toggleable(
                value = visible,
                role = Role.Switch,
                interactionSource = interaction.interactionSource,
                indication = LocalIndication.current,
                onValueChange = onToggle,
            )
            .padding(horizontal = tokens.spacingLg, vertical = tokens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
    ) {
        LabIconBox(
            icon = LabIcons.moduleIcon(module.id),
            tint = if (visible) accent else scheme.onSurfaceVariant,
            containerColor = if (visible) container else tokens.surfaceSubtle,
            size = 38.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(module.name),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(
                    if (visible) R.string.ds_shortcut_visible else R.string.ds_shortcut_hidden,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Switch(checked = visible, onCheckedChange = null)
    }
}
