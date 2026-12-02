package com.sonara.music.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.DynamicsProcessing
import com.sonara.music.data.local.db.AudioDeviceProfileEntity
import com.sonara.music.data.local.db.EqDao
import com.sonara.music.data.local.db.EqPresetEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveAudioDevice(
    val deviceKey: String,
    val displayName: String,
    val shortLabel: String
)

data class DspState(
    val enabled: Boolean = true,
    val activePresetId: String = "preset_flat",
    val activePresetName: String = "Flat Reference",
    val bandGainsDb: List<Float> = List(10) { 0f },
    val bassBoostStrength: Float = 0f,
    val preampDb: Float = 0f,
    val loudnessEnabled: Boolean = true,
    val activeDevice: ActiveAudioDevice = ActiveAudioDevice("SPEAKER", "Phone Speaker", "SPK"),
    val isAttachedToAudioSession: Boolean = false
)

/**
 * 10-Band DSP engine backed by Android's DynamicsProcessing (API 28+):
 * - 10-Band EQ: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz (-12..+12 dB)
 * - Input Pre-amp + Bass Boost low-shelf shaping + Protective Limiter (anti-clipping)
 * - Loudness normalization offset per track
 * - Automatic preset switching per output device via AudioDeviceCallback
 */
@Singleton
class DspController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eqDao: EqDao
) {
    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )
        val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var attachedSessionId: Int = 0
    private var trackLoudnessOffsetDb: Float = 0f
    private var callbackRegistered = false

    private val _state = MutableStateFlow(DspState())
    val state: StateFlow<DspState> = _state.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveDeviceAndApplyProfile()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshActiveDeviceAndApplyProfile()
        }
    }

    init {
        scope.launch {
            ensureDefaultPresetsSeeded()
            refreshActiveDeviceAndApplyProfile()
        }
        registerDeviceListener()
    }

    private suspend fun ensureDefaultPresetsSeeded() {
        val existing = eqDao.getAllPresetsSnapshot()
        if (existing.isEmpty()) {
            eqDao.upsertPresets(EqPresetEntity.BUILT_IN_PRESETS)
        }
    }

    private fun registerDeviceListener() {
        if (!callbackRegistered) {
            runCatching {
                audioManager.registerAudioDeviceCallback(deviceCallback, null)
                callbackRegistered = true
            }
        }
    }

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == attachedSessionId) return
        releaseEffect()
        attachedSessionId = audioSessionId

        runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, BAND_FREQUENCIES_HZ.size,
                false, 0,
                false, 0,
                true // Protective limiter enabled to prevent distortion on heavy bass boost
            ).build()

            val dp = DynamicsProcessing(0, audioSessionId, config)
            val limiter = DynamicsProcessing.Limiter(
                true, true, 0, 1f, 60f, 10f, -1.5f, 0f
            )
            dp.setLimiterAllChannelsTo(limiter)
            dynamicsProcessing = dp
            _state.value = _state.value.copy(isAttachedToAudioSession = true)
            applyCurrentStateToHardware()
        }.onFailure {
            _state.value = _state.value.copy(isAttachedToAudioSession = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(enabled = enabled)
        applyCurrentStateToHardware()
    }

    fun applyPreset(preset: EqPresetEntity) {
        _state.value = _state.value.copy(
            activePresetId = preset.id,
            activePresetName = preset.name,
            bandGainsDb = preset.gains(),
            bassBoostStrength = preset.bassBoostStrength,
            preampDb = preset.preampDb,
            loudnessEnabled = preset.loudnessEnabled
        )
        applyCurrentStateToHardware()
    }

    fun updateBandGain(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0 until BAND_FREQUENCIES_HZ.size) return
        val updated = _state.value.bandGainsDb.toMutableList()
        updated[bandIndex] = gainDb.coerceIn(-12f, 12f)
        _state.value = _state.value.copy(
            activePresetId = "custom",
            activePresetName = "Custom",
            bandGainsDb = updated
        )
        applyCurrentStateToHardware()
    }

    fun updateBassBoost(strength: Float) {
        _state.value = _state.value.copy(
            bassBoostStrength = strength.coerceIn(0f, 1f)
        )
        applyCurrentStateToHardware()
    }

    fun updatePreamp(preampDb: Float) {
        _state.value = _state.value.copy(
            preampDb = preampDb.coerceIn(-6f, 6f)
        )
        applyCurrentStateToHardware()
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(loudnessEnabled = enabled)
        applyCurrentStateToHardware()
    }

    fun updateTrackLoudnessDb(loudnessDb: Float?) {
        // Target -14 LUFS loudness normalization offset, clamped safely to [-6, +4] dB
        trackLoudnessOffsetDb = if (loudnessDb != null) {
            (-14f - loudnessDb).coerceIn(-6f, 4f)
        } else {
            0f
        }
        applyCurrentStateToHardware()
    }

    fun bindCurrentPresetToActiveDevice(customName: String? = null) {
        scope.launch {
            val current = _state.value
            val presetIdToBind = if (current.activePresetId == "custom") {
                val id = "preset_custom_${System.currentTimeMillis()}"
                val name = customName?.takeIf { it.isNotBlank() }
                    ?: "${current.activeDevice.shortLabel} Custom"
                val newPreset = EqPresetEntity(
                    id = id,
                    name = name,
                    isBuiltIn = false,
                    bandGainsJson = EqPresetEntity.encodeGains(current.bandGainsDb),
                    bassBoostStrength = current.bassBoostStrength,
                    preampDb = current.preampDb,
                    loudnessEnabled = current.loudnessEnabled
                )
                eqDao.upsertPreset(newPreset)
                _state.value = _state.value.copy(activePresetId = id, activePresetName = name)
                id
            } else {
                current.activePresetId
            }

            eqDao.upsertDeviceProfile(
                AudioDeviceProfileEntity(
                    deviceKey = current.activeDevice.deviceKey,
                    displayName = current.activeDevice.displayName,
                    assignedPresetId = presetIdToBind
                )
            )
        }
    }

    fun refreshActiveDeviceAndApplyProfile() {
        val detected = detectCurrentOutputDevice()
        _state.value = _state.value.copy(activeDevice = detected)
        scope.launch {
            ensureDefaultPresetsSeeded()
            val mapped = eqDao.getDeviceProfile(detected.deviceKey)
            val preset = mapped?.assignedPresetId?.let { eqDao.getPresetById(it) }
            if (preset != null) {
                applyPreset(preset)
            }
        }
    }

    private fun detectCurrentOutputDevice(): ActiveAudioDevice {
        val outputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrDefault(emptyArray())

        val bluetooth = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bluetooth != null) {
            val name = bluetooth.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
            return ActiveAudioDevice(
                deviceKey = "BT:${name.lowercase()}",
                displayName = "$name (Bluetooth)",
                shortLabel = name.take(10)
            )
        }

        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        if (wired != null) {
            val isUsb = wired.type == AudioDeviceInfo.TYPE_USB_HEADSET || wired.type == AudioDeviceInfo.TYPE_USB_DEVICE
            val name = if (isUsb) "USB-C DAC / Audio" else "Wired Headphones"
            return ActiveAudioDevice(
                deviceKey = if (isUsb) "USB_DAC" else "WIRED",
                displayName = name,
                shortLabel = if (isUsb) "DAC" else "WIRED"
            )
        }

        return ActiveAudioDevice(
            deviceKey = "SPEAKER",
            displayName = "Phone Speaker",
            shortLabel = "SPK"
        )
    }

    @Synchronized
    private fun applyCurrentStateToHardware() {
        val dp = dynamicsProcessing ?: return
        val s = _state.value
        runCatching {
            dp.enabled = s.enabled
            if (!s.enabled) return

            val eq = DynamicsProcessing.Eq(true, true, BAND_FREQUENCIES_HZ.size)
            for (i in BAND_FREQUENCIES_HZ.indices) {
                // Bass boost adds smooth low-shelf gain to 31Hz, 62Hz, and 125Hz
                val bassBoostExtra = when (i) {
                    0 -> s.bassBoostStrength * 5.0f
                    1 -> s.bassBoostStrength * 4.0f
                    2 -> s.bassBoostStrength * 2.0f
                    else -> 0f
                }
                val gain = (s.bandGainsDb.getOrElse(i) { 0f } + bassBoostExtra).coerceIn(-12f, 12f)
                val band = DynamicsProcessing.EqBand(true, BAND_FREQUENCIES_HZ[i], gain)
                eq.setBand(i, band)
            }
            dp.setPreEqAllChannelsTo(eq)

            val loudnessGain = if (s.loudnessEnabled) trackLoudnessOffsetDb else 0f
            val totalInputGain = (s.preampDb + loudnessGain).coerceIn(-10f, 8f)
            dp.setInputGainAllChannelsTo(totalInputGain)
        }
    }

    @Synchronized
    fun releaseEffect() {
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
        attachedSessionId = 0
        _state.value = _state.value.copy(isAttachedToAudioSession = false)
    }
}
