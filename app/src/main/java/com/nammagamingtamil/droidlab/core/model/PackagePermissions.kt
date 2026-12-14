package com.nammagamingtamil.droidlab.core.model

import android.content.pm.PackageInfo

internal fun requestedPermissions(pkg: PackageInfo, installed: Boolean = true): List<Pair<String, Boolean?>> =
    pkg.requestedPermissions.orEmpty().mapIndexed { index, name ->
        val granted = if (installed) pkg.requestedPermissionsFlags?.getOrNull(index)?.let {
            it and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
        } else null
        name to granted
    }.sortedBy { it.first }
