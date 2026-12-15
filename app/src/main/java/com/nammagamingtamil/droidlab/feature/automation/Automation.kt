package com.nammagamingtamil.droidlab.feature.automation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.ChoiceMenu
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabCard
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabInfoBanner
import com.nammagamingtamil.droidlab.core.designsystem.LabSectionHeader
import com.nammagamingtamil.droidlab.core.designsystem.LabStatusBadge
import com.nammagamingtamil.droidlab.core.designsystem.Page
import com.nammagamingtamil.droidlab.core.model.Profile

@Composable
fun Automation(profile: Profile, select: (Profile) -> Unit) {
    Page(R.string.automation, showHeader = false) {
        ChoiceMenu(R.string.profile, profile, Profile.entries, Profile::label, select)
        LabInfoBanner(
            text = stringResource(R.string.automation_info),
            icon = LabIcons.Shield,
        )
        LabSectionHeader(R.string.engine)
        LabCard(Modifier.fillMaxWidth()) {
            LabStatusBadge(
                text = stringResource(R.string.ds_planned_badge),
                tone = LabBadgeTone.Neutral,
            )
            Text(
                text = stringResource(R.string.engine_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
