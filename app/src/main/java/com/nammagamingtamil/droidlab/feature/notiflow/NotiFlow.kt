package com.nammagamingtamil.droidlab.feature.notiflow

import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.model.LabModule

val notiflow = LabModule(
    id = "notiflow",
    name = R.string.notiflow,
    category = R.string.notiflow_category,
    description = R.string.notiflow_desc,
    plannedFeatures = listOf(R.string.notiflow_first, R.string.notiflow_second),
    availability = R.string.nf_available,
    accent = 0xFF76ADFF,
)
