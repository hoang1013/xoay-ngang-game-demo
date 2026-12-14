package com.example.ui.scenes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamLilyPad
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamBankSide

/**
 * Lightweight Compose visual bridge synchronizing the active single-bank stream asset
 * (`bg_stream_bank_right` default vs `bg_stream_bank_left` unlocked at Lv 10), smooth midpoint
 * crossfade alpha, and randomized round lily pad layout between [StreamOfKnowledgeSceneRenderer],
 * `ThreeZoneGroundLayer`, `AnimatedStreamWaterLayer`, and `EnvironmentCanvas`
 * without adding state or wiring logic to `WorldViewModel.kt` or `KnowledgeWorldScreen.kt`.
 */
object StreamBankVisualBridge {
    var activeBankSide: StreamBankSide by mutableStateOf(StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE)
        private set

    var activeLilyPads: List<StreamLilyPad> by mutableStateOf(StreamMeadowGeometry.LILY_PADS)
        private set

    var bankLayerAlpha: Float by mutableFloatStateOf(1f)
        private set

    fun sync(
        bankSide: StreamBankSide,
        lilyPads: List<StreamLilyPad>,
        layerAlpha: Float = 1f,
    ) {
        if (activeBankSide != bankSide) {
            activeBankSide = bankSide
            StreamMeadowGeometry.setActiveBankSide(bankSide)
        }
        val resolvedPads = lilyPads.ifEmpty { StreamMeadowGeometry.LILY_PADS }
        if (activeLilyPads !== resolvedPads) {
            activeLilyPads = resolvedPads
        }
        val safeAlpha = if (layerAlpha.isFinite()) layerAlpha.safeCoerceIn(0f, 1f) else 1f
        if (bankLayerAlpha != safeAlpha) {
            bankLayerAlpha = safeAlpha
        }
    }
}
