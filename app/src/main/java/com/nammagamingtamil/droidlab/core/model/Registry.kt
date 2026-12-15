package com.nammagamingtamil.droidlab.core.model

import androidx.annotation.StringRes
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.feature.notiflow.notiflow
import com.nammagamingtamil.droidlab.feature.focusos.focusos
import com.nammagamingtamil.droidlab.feature.archlink.archlink
import com.nammagamingtamil.droidlab.feature.audioscope.audioscope
import com.nammagamingtamil.droidlab.feature.filelab.filelab
import com.nammagamingtamil.droidlab.feature.systemlab.systemlab

data class LabModule(
    val id: String,
    @StringRes val name: Int,
    @StringRes val category: Int,
    @StringRes val description: Int,
    val plannedFeatures: List<Int>,
    val accent: Long,
    @StringRes val availability: Int = R.string.unavailable,
) {
    val route get() = "module/$id"
}

val modules = listOf(notiflow, focusos, archlink, audioscope, filelab, systemlab)

enum class Profile(val key: String, @StringRes val label: Int) {
    Normal("normal", R.string.normal), Exam("exam", R.string.exam),
    Coding("coding", R.string.coding), Sleep("sleep", R.string.sleep)
}

enum class ThemeMode(val key: String, @StringRes val label: Int) {
    Dark("dark", R.string.dark), Light("light", R.string.light), System("system", R.string.system)
}

enum class ThemeStyle(val key: String, @StringRes val label: Int, @StringRes val description: Int) {
    MaterialExpressive("material_expressive", R.string.ds_style_material, R.string.ds_style_material_desc),
    CyberNeon("cyber_neon", R.string.ds_style_cyber, R.string.ds_style_cyber_desc),
    FrostedGlass("frosted_glass", R.string.ds_style_frosted, R.string.ds_style_frosted_desc),
    AmoledMinimal("amoled_minimal", R.string.ds_style_amoled, R.string.ds_style_amoled_desc),
}

enum class VisualEffects(val key: String, @StringRes val label: Int, @StringRes val description: Int) {
    Standard("standard", R.string.ds_effects_standard, R.string.ds_effects_standard_desc),
    Reduced("reduced", R.string.ds_effects_reduced, R.string.ds_effects_reduced_desc),
    Minimal("minimal", R.string.ds_effects_minimal, R.string.ds_effects_minimal_desc),
}

data class Choices(
    val profile: Profile,
    val theme: ThemeMode,
    val hidden: Set<String>,
    val style: ThemeStyle = ThemeStyle.MaterialExpressive,
    val effects: VisualEffects = VisualEffects.Standard,
) {
    val visibleModules get() = modules.filterNot { it.id in hidden }
}
