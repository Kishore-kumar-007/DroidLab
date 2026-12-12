package com.nammagamingtamil.droidlab.feature.audioscope

import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.model.LabModule

val audioscope = LabModule(
    id = "audioscope",
    name = R.string.audioscope,
    category = R.string.audioscope_category,
    description = R.string.audioscope_desc,
    plannedFeatures = listOf(R.string.audioscope_first, R.string.audioscope_second),
    availability = R.string.nf_available,
    accent = 0xFFF2CB75,
)
