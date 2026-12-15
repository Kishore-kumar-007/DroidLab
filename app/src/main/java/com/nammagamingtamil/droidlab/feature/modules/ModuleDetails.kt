package com.nammagamingtamil.droidlab.feature.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabCard
import com.nammagamingtamil.droidlab.core.designsystem.LabIconBox
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabSectionHeader
import com.nammagamingtamil.droidlab.core.designsystem.LabStatusBadge
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.Page
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.moduleBadgeContainer
import com.nammagamingtamil.droidlab.core.model.LabModule

@Composable
fun ModuleDetails(module: LabModule) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val accent = moduleAccent(module, tokens.isDark)
    val container = moduleBadgeContainer(module, tokens.isDark)

    Page(module.name) {
        LabCard(
            modifier = Modifier.fillMaxWidth(),
            accentColor = accent,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
            ) {
                LabIconBox(
                    icon = LabIcons.moduleIcon(module.id),
                    tint = accent,
                    containerColor = container,
                )
                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacingXs)) {
                    LabStatusBadge(
                        text = stringResource(module.availability),
                        tone = LabBadgeTone.Neutral,
                    )
                    Text(
                        text = stringResource(module.category),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(module.description),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
            )
        }
        LabSectionHeader(R.string.planned)
        LabCard(Modifier.fillMaxWidth()) {
            module.plannedFeatures.forEachIndexed { index, featureRes ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = tokens.spacingXs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
                ) {
                    Icon(
                        imageVector = LabIcons.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = accent,
                    )
                    Text(
                        text = stringResource(featureRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }
                if (index < module.plannedFeatures.lastIndex) {
                    HorizontalDivider(color = tokens.cardBorder)
                }
            }
        }
    }
}
