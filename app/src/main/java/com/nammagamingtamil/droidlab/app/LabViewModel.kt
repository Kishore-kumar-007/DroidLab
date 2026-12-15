package com.nammagamingtamil.droidlab.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nammagamingtamil.droidlab.core.model.*
import com.nammagamingtamil.droidlab.core.preferences.ChoiceStore
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface ScreenState {
    data object Loading : ScreenState
    data object ReadError : ScreenState
    data class Ready(val choices: Choices) : ScreenState
}

class LabViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ChoiceStore(app)
    private val mutableState = MutableStateFlow<ScreenState>(ScreenState.Loading)
    val state = mutableState.asStateFlow()
    private val failures = Channel<Unit>(Channel.CONFLATED)
    val writeFailures = failures.receiveAsFlow()
    private var reader: Job? = null

    init { load() }

    fun load() {
        reader?.cancel()
        reader = viewModelScope.launch {
            mutableState.value = ScreenState.Loading
            try {
                store.choices.collect { mutableState.value = ScreenState.Ready(it) }
            } catch (e: IOException) {
                mutableState.value = ScreenState.ReadError
            }
        }
    }

    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch {
            try { action() } catch (e: IOException) { failures.send(Unit) }
        }
    }

    fun profile(value: Profile) = write { store.profile(value) }
    fun theme(value: ThemeMode) = write { store.theme(value) }
    fun style(value: ThemeStyle) = write { store.style(value) }
    fun effects(value: VisualEffects) = write { store.effects(value) }
    fun visibility(id: String, visible: Boolean) = write { store.visibility(id, visible) }
}
