package com.nammagamingtamil.droidlab.feature.filelab

import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.model.LabModule

val filelab = LabModule(
    id = "filelab",
    name = R.string.filelab,
    category = R.string.filelab_category,
    description = R.string.filelab_desc,
    plannedFeatures = listOf(R.string.filelab_first, R.string.filelab_second),
    availability = R.string.nf_available,
    accent = 0xFFFFA575,
)
