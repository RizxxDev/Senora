package com.sonara.music.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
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
    // Disabled by default so playback uses pure unmodified audio output (bit-perfect passthrough)
    // until the user explicitly turns on the 10-band EQ or selects a non-flat preset.
    val enabled: Boolean = false,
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
 * - Pure passthrough when disabled (no AudioEffect attached, avoiding OEM HAL audio muting).
 * - Proper upper-cutoff 10-band Pre-EQ (31Hz..20kHz, -12..+12 dB) + safe input headroom clamping.
 * - Automatic preset switching per output device via AudioDeviceCallback.
 */
@Singleton
class DspController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eqDao: EqDao
) {
    companion object {
        // Upper cutoff frequencies in Hz (last band spans up to 20kHz Nyquist range)
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 20000f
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
        if (audioSessionId <= 0) return
        if (audioSessionId != attachedSessionId) {
            releaseEffectOnly()
            attachedSessionId = audioSessionId
        }
        if (_state.value.enabled) {
            ensureEffectCreatedAndApplied()
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(enabled = enabled)
        if (!enabled) {
            // Fully detach DynamicsProcessing so audio passes through untouched
            releaseEffectOnly()
        } else {
            ensureEffectCreatedAndApplied()
        }
    }

    fun applyPreset(preset: EqPresetEntity) {
        val shouldEnable = preset.id != "preset_flat" || _state.value.enabled
        _state.value = _state.value.copy(
            enabled = shouldEnable,
            activePresetId = preset.id,
            activePresetName = preset.name,
            bandGainsDb = preset.gains(),
            bassBoostStrength = preset.bassBoostStrength,
            preampDb = preset.preampDb,
            loudnessEnabled = preset.loudnessEnabled
        )
        if (shouldEnable) ensureEffectCreatedAndApplied() else releaseEffectOnly()
    }

    fun updateBandGain(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0 until BAND_FREQUENCIES_HZ.size) return
        val updated = _state.value.bandGainsDb.toMutableList()
        updated[bandIndex] = gainDb.coerceIn(-12f, 12f)
        _state.value = _state.value.copy(
            enabled = true,
            activePresetId = "custom",
            activePresetName = "Custom",
            bandGainsDb = updated
        )
        ensureEffectCreatedAndApplied()
    }

    fun updateBassBoost(strength: Float) {
        _state.value = _state.value.copy(
            enabled = true,
            bassBoostStrength = strength.coerceIn(0f, 1f)
        )
        ensureEffectCreatedAndApplied()
    }

    fun updatePreamp(preampDb: Float) {
        _state.value = _state.value.copy(
            preampDb = preampDb.coerceIn(-6f, 6f)
        )
        if (_state.value.enabled) ensureEffectCreatedAndApplied()
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(loudnessEnabled = enabled)
        if (_state.value.enabled) ensureEffectCreatedAndApplied()
    }

    fun updateTrackLoudnessDb(loudnessDb: Float?) {
        trackLoudnessOffsetDb = if (loudnessDb != null) {
            (-14f - loudnessDb).coerceIn(-6f, 4f)
        } else {
            0f
        }
        if (_state.value.enabled) ensureEffectCreatedAndApplied()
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
    private fun ensureEffectCreatedAndApplied() {
        val sessionId = attachedSessionId
        if (sessionId <= 0 || !_state.value.enabled) return

        runCatching {
            val dp = dynamicsProcessing ?: run {
                // Keep limiterInUse = false to avoid OEM HAL silence bugs on MediaTek/Qualcomm/Xiaomi;
                // headroom safety is handled cleanly via input preamp gain clamping below.
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true, BAND_FREQUENCIES_HZ.size,
                    false, 0,
                    false, 0,
                    false
                ).build()
                DynamicsProcessing(0, sessionId, config).also { dynamicsProcessing = it }
            }

            val s = _state.value
            val eq = DynamicsProcessing.Eq(true, true, BAND_FREQUENCIES_HZ.size)
            var peakBoostDb = 0f
            for (i in BAND_FREQUENCIES_HZ.indices) {
                val bassBoostExtra = when (i) {
                    0 -> s.bassBoostStrength * 5.0f
                    1 -> s.bassBoostStrength * 4.0f
                    2 -> s.bassBoostStrength * 2.0f
                    else -> 0f
                }
                val gain = (s.bandGainsDb.getOrElse(i) { 0f } + bassBoostExtra).coerceIn(-12f, 12f)
                if (gain > peakBoostDb) peakBoostDb = gain
                eq.setBand(i, DynamicsProcessing.EqBand(true, BAND_FREQUENCIES_HZ[i], gain))
            }
            // Configure Pre-EQ and Input Gain BEFORE enabling effect to avoid glitch/mute
            dp.setPreEqAllChannelsTo(eq)

            val autoHeadroomDb = if (peakBoostDb > 3f) -(peakBoostDb - 3f) * 0.5f else 0f
            val loudnessGain = if (s.loudnessEnabled) trackLoudnessOffsetDb else 0f
            val totalInputGain = (s.preampDb + autoHeadroomDb + loudnessGain).coerceIn(-8f, 6f)
            dp.setInputGainAllChannelsTo(totalInputGain)

            val status = dp.setEnabled(true)
            if (status != AudioEffect.SUCCESS) {
                throw IllegalStateException("AudioEffect enable returned $status")
            }
            _state.value = _state.value.copy(isAttachedToAudioSession = true)
        }.onFailure {
            releaseEffectOnly()
            _state.value = _state.value.copy(enabled = false, isAttachedToAudioSession = false)
        }
    }

    @Synchronized
    private fun releaseEffectOnly() {
        runCatching {
            dynamicsProcessing?.enabled = false
            dynamicsProcessing?.release()
        }
        dynamicsProcessing = null
        _state.value = _state.value.copy(isAttachedToAudioSession = false)
    }

    @Synchronized
    fun releaseEffect() {
        releaseEffectOnly()
        attachedSessionId = 0
    }
}
