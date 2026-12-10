package com.nammagamingtamil.droidlab.feature.systemlab

import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.model.LabModule

val systemlab = LabModule(
    id = "systemlab",
    name = R.string.systemlab,
    category = R.string.systemlab_category,
    description = R.string.systemlab_desc,
    plannedFeatures = listOf(R.string.systemlab_first, R.string.systemlab_second),
    accent = 0xFF6AD8DF,
)
