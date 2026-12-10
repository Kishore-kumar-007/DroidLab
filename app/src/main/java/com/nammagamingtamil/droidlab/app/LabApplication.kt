package com.nammagamingtamil.droidlab.app

import android.app.Application
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess

import com.nammagamingtamil.droidlab.feature.focusos.FocusStore
import com.nammagamingtamil.droidlab.core.preferences.ChoiceStore
import kotlinx.coroutines.flow.first

class LabApplication : Application() {
    val focus by lazy { FocusStore(this) }
    val noti by lazy {
        NotiAccess(this) { focus.effectiveProfile(ChoiceStore(this).choices.first().profile) }
    }
}
