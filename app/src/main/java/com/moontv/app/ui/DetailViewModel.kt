package com.moontv.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import com.moontv.app.data.GroupSnapshotStore
import com.moontv.app.data.MovieGroup
import com.moontv.app.data.PlaybackSession
import com.moontv.app.data.WatchHistory
import com.moontv.app.data.toPlaybackPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DetailUiState(
    val variantIndex: Int = 0,
    val reversed: Boolean = false,
    val descriptionExpanded: Boolean = false
)

class DetailViewModel(
    val group: MovieGroup,
    initialVariantIndex: Int = 0
) : ViewModel() {
    private val _state = MutableStateFlow(
        DetailUiState(
            variantIndex = initialVariantIndex.coerceIn(0, (group.variants.size - 1).coerceAtLeast(0))
        )
    )
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    val selectedVariant get() = group.variants.getOrElse(_state.value.variantIndex) { group.variants.first() }
    val episodeCount get() = selectedVariant.episodes.size
    val watchRecord get() = WatchHistory.find(group.key)

    fun selectVariant(index: Int) {
        if (index !in group.variants.indices) return
        _state.update { it.copy(variantIndex = index) }
    }

    fun syncVariant(index: Int) {
        if (index !in group.variants.indices) return
        _state.update {
            if (it.variantIndex == index) it else it.copy(variantIndex = index)
        }
    }

    fun toggleReverse() {
        _state.update { it.copy(reversed = !it.reversed) }
    }

    fun toggleDescription() {
        _state.update { it.copy(descriptionExpanded = !it.descriptionExpanded) }
    }

    fun play(context: Context, episodeIndex: Int, startPositionMs: Long = 0L) {
        GroupSnapshotStore.put(context, group)
        val payload = group.toPlaybackPayload(
            variantIndex = _state.value.variantIndex,
            episodeIndex = episodeIndex,
            startPositionMs = startPositionMs
        )
        PlaybackSession.start(context, payload)
    }
}
