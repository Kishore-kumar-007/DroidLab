package com.nammagamingtamil.droidlab.feature.automation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.Profile

@Composable
fun Automation(profile: Profile, select: (Profile) -> Unit) {
    Page(R.string.automation) {
        ChoiceMenu(R.string.profile, profile, Profile.entries, Profile::label, select)
        Text(stringResource(R.string.automation_info))
        Section(R.string.engine)
        Text(stringResource(R.string.engine_info))
    }
}
