package com.rotagozu.app.ui.record

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.recording.GraphPoint
import com.rotagozu.app.data.recording.RecordingRepository
import com.rotagozu.app.data.recording.RecordingState
import com.rotagozu.app.domain.model.ModeSelection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class RecordViewModel(recordingRepository: RecordingRepository) : ViewModel() {

    val recording: StateFlow<RecordingState> = recordingRepository.state
    val graph: StateFlow<List<GraphPoint>> = recordingRepository.graph

    private val _selection = MutableStateFlow(ModeSelection.AUTO)
    val selection: StateFlow<ModeSelection> = _selection.asStateFlow()

    /** Kayıt sürerken saniyede birkaç kez güncellenen geçen süre. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val elapsedMillis: StateFlow<Long> = recording
        .distinctUntilChangedBy { it.isRecording to it.startedElapsedMillis }
        .flatMapLatest { state ->
            flow {
                while (state.isRecording) {
                    emit(SystemClock.elapsedRealtime() - state.startedElapsedMillis)
                    delay(TICK_MILLIS)
                }
                emit(state.finishedDurationMillis)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    fun select(selection: ModeSelection) {
        _selection.value = selection
    }

    private companion object {
        const val TICK_MILLIS = 250L
    }
}
