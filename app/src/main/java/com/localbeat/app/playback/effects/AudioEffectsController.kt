package com.localbeat.app.playback.effects

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AudioEffectsState(
    val masterEnabled: Boolean = false,
    val activePresetName: String = "Normal",
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bandRangeMinMb: Int = -1500,
    val bandRangeMaxMb: Int = 1500,
    val bandFreqLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 0,
    val virtualizerEnabled: Boolean = false,
    val loudnessEnabled: Boolean = false,
    val hardwareWarning: Boolean = false
)

/**
 * Safely manages Android AudioFX bound to ExoPlayer's audioSessionId.
 * Gracefully handles emulators/devices lacking hardware EQ/Virtualizer support.
 */
@Singleton
class AudioEffectsController @Inject constructor() {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var boundSessionId: Int = 0

    private val _state = MutableStateFlow(AudioEffectsState())
    val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == boundSessionId) return
        release()
        boundSessionId = audioSessionId
        var unsupported = false

        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = _state.value.masterEnabled
            }
            equalizer?.let { eq ->
                val range = eq.bandLevelRange
                val bandCount = eq.numberOfBands.toInt().coerceAtMost(5)
                val labels = (0 until bandCount).map { idx ->
                    val hz = eq.getCenterFreq(idx.toShort()) / 1000
                    if (hz >= 1000) "${hz / 1000}.${(hz % 1000) / 100}kHz" else "${hz}Hz"
                }
                if (labels.size == 5) {
                    _state.value = _state.value.copy(
                        bandRangeMinMb = range[0].toInt(),
                        bandRangeMaxMb = range[1].toInt(),
                        bandFreqLabels = labels
                    )
                }
            }
        } catch (_: Throwable) {
            equalizer = null
            unsupported = true
        }

        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = _state.value.masterEnabled && _state.value.bassBoostEnabled
            }
        } catch (_: Throwable) {
            bassBoost = null
            unsupported = true
        }

        try {
            @Suppress("DEPRECATION")
            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = _state.value.masterEnabled && _state.value.virtualizerEnabled
            }
        } catch (_: Throwable) {
            virtualizer = null
            unsupported = true
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                enabled = _state.value.masterEnabled && _state.value.loudnessEnabled
            }
        } catch (_: Throwable) {
            loudnessEnhancer = null
            unsupported = true
        }

        _state.value = _state.value.copy(hardwareWarning = unsupported)
        applyAll()
    }

    fun setMasterEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(masterEnabled = enabled)
        applyAll()
    }

    fun applyPreset(name: String, bandLevelsMb: List<Int>, bass: Int, virt: Int, loudness: Int) {
        val padded = (0 until 5).map { idx -> bandLevelsMb.getOrElse(idx) { 0 } }
        _state.value = _state.value.copy(
            activePresetName = name,
            bandLevelsMb = padded,
            bassBoostStrength = bass.coerceIn(0, 1000),
            bassBoostEnabled = bass > 0,
            virtualizerEnabled = virt > 0,
            loudnessEnabled = loudness > 0
        )
        applyAll()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        if (bandIndex !in 0..4) return
        val clamped = levelMb.coerceIn(current.bandRangeMinMb, current.bandRangeMaxMb)
        val updated = current.bandLevelsMb.toMutableList().apply { this[bandIndex] = clamped }
        _state.value = current.copy(
            activePresetName = "Custom",
            bandLevelsMb = updated
        )
        applyBand(bandIndex, clamped)
    }

    fun setBassBoost(enabled: Boolean, strength: Int) {
        _state.value = _state.value.copy(
            bassBoostEnabled = enabled,
            bassBoostStrength = strength.coerceIn(0, 1000)
        )
        applyAll()
    }

    fun setVirtualizerEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(virtualizerEnabled = enabled)
        applyAll()
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(loudnessEnabled = enabled)
        applyAll()
    }

    private fun applyBand(index: Int, levelMb: Int) {
        try {
            equalizer?.let { eq ->
                if (index < eq.numberOfBands) {
                    eq.setBandLevel(index.toShort(), levelMb.toShort())
                }
            }
        } catch (_: Throwable) {
            // Safe hardware fallback
        }
    }

    private fun applyAll() {
        val s = _state.value
        try {
            equalizer?.let { eq ->
                eq.enabled = s.masterEnabled
                if (s.masterEnabled) {
                    val count = eq.numberOfBands.toInt().coerceAtMost(s.bandLevelsMb.size)
                    for (i in 0 until count) {
                        val clamped = s.bandLevelsMb[i].coerceIn(s.bandRangeMinMb, s.bandRangeMaxMb)
                        eq.setBandLevel(i.toShort(), clamped.toShort())
                    }
                }
            }
        } catch (_: Throwable) {
        }

        try {
            bassBoost?.let { bb ->
                bb.enabled = s.masterEnabled && s.bassBoostEnabled
                if (s.masterEnabled && s.bassBoostEnabled && bb.strengthSupported) {
                    bb.setStrength(s.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Throwable) {
        }

        try {
            @Suppress("DEPRECATION")
            virtualizer?.let { v ->
                v.enabled = s.masterEnabled && s.virtualizerEnabled
                if (s.masterEnabled && s.virtualizerEnabled && v.strengthSupported) {
                    v.setStrength(500.toShort())
                }
            }
        } catch (_: Throwable) {
        }

        try {
            loudnessEnhancer?.let { le ->
                le.enabled = s.masterEnabled && s.loudnessEnabled
                if (s.masterEnabled && s.loudnessEnabled) {
                    le.setTargetGain(400)
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        try { equalizer?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        try { virtualizer?.release() } catch (_: Throwable) {}
        try { loudnessEnhancer?.release() } catch (_: Throwable) {}
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        boundSessionId = 0
    }
}
