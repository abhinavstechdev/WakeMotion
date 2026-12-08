package com.example.alarm

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.local.CustomRingtoneEntity
import com.example.domain.model.BuiltInRingtone
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.SoundOutputMode
import com.example.domain.model.VibrationPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackStartResult(
    val usedFallbackRingtone: Boolean = false,
    val fallbackReason: String = ""
)

class AlarmAudioEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var mediaPlayer: MediaPlayer? = null
    private var fadeAndDurationJob: Job? = null
    private var trimJob: Job? = null
    private var flashJob: Job? = null
    private var vibrator: Vibrator? = null
    private var activeTorchCameraId: String? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var modeChangedListener: Any? = null

    private var targetGain = 0.9f
    private var currentGain = 0.9f

    @Volatile private var manualDuckRequested = false
    @Volatile private var audioFocusLostOrDucked = false
    @Volatile private var inPhoneCallMode = false
    @Volatile private var pausedVibrationForCall = false
    @Volatile private var temporarilySilenced = false

    private var activeSoundOutputMode = SoundOutputMode.SOUND_AND_VIBRATION
    private var activeVibPattern = VibrationPattern.DOUBLE_PULSE
    private var activeCustomPulseMs = 300
    private var activeCustomPauseMs = 250
    private var activeVibIntensity = 0.9f

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                audioFocusLostOrDucked = true
                refreshEffectiveAudioAndVibrationState()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                audioFocusLostOrDucked = false
                refreshEffectiveAudioAndVibrationState()
            }
        }
    }

    fun start(
        sourceType: RingtoneSourceType,
        builtInRingtoneId: String,
        customRingtone: CustomRingtoneEntity?,
        soundOutputMode: SoundOutputMode,
        volumePercent: Int,
        gradualVolume: Boolean,
        fadeInSeconds: Int,
        loopPlayback: Boolean,
        maxRingingSeconds: Int,
        vibrationPattern: VibrationPattern,
        customPulseMs: Int,
        customPauseMs: Int,
        vibrationIntensity: Float,
        enableFlashAlert: Boolean,
        onAutoTimeout: () -> Unit = {}
    ): AudioPlaybackStartResult {
        stop()

        activeSoundOutputMode = soundOutputMode
        activeVibPattern = vibrationPattern
        activeCustomPulseMs = customPulseMs
        activeCustomPauseMs = customPauseMs
        activeVibIntensity = vibrationIntensity
        manualDuckRequested = false
        audioFocusLostOrDucked = false
        pausedVibrationForCall = false
        temporarilySilenced = false
        inPhoneCallMode = isPhoneCallAudioMode(audioManager.mode)

        if (soundOutputMode == SoundOutputMode.SILENT) {
            scheduleMaxDurationOnly(maxRingingSeconds, onAutoTimeout)
            return AudioPlaybackStartResult()
        }

        if (soundOutputMode == SoundOutputMode.SOUND_AND_VIBRATION ||
            soundOutputMode == SoundOutputMode.VIBRATION_ONLY
        ) {
            if (!inPhoneCallMode) {
                startVibration(vibrationPattern, customPulseMs, customPauseMs, vibrationIntensity)
            } else {
                pausedVibrationForCall = true
            }
        }

        if (enableFlashAlert) {
            startSafeFlashPulse()
        }

        if (soundOutputMode == SoundOutputMode.VIBRATION_ONLY) {
            scheduleMaxDurationOnly(maxRingingSeconds, onAutoTimeout)
            return AudioPlaybackStartResult()
        }

        requestAlarmAudioFocus()
        registerCallModeObserver()

        targetGain = (volumePercent.coerceIn(5, 100) / 100f)
        currentGain = if (gradualVolume) (targetGain * 0.12f).coerceAtLeast(0.05f) else targetGain

        val result = startMediaPlayback(
            sourceType = sourceType,
            builtInRingtoneId = builtInRingtoneId,
            customRingtone = customRingtone,
            loopPlayback = loopPlayback
        )
        refreshEffectiveAudioAndVibrationState()

        fadeAndDurationJob = CoroutineScope(Dispatchers.Default).launch {
            val fadeSteps = (fadeInSeconds.coerceIn(5, 60) * 2)
            val startGain = currentGain
            var step = 0
            val startedAt = System.currentTimeMillis()
            val maxMs = maxRingingSeconds.coerceAtLeast(15) * 1000L

            while (isActive) {
                delay(500L)
                val callActiveNow = isPhoneCallAudioMode(audioManager.mode)
                if (callActiveNow != inPhoneCallMode) {
                    inPhoneCallMode = callActiveNow
                    refreshEffectiveAudioAndVibrationState()
                }
                if (gradualVolume && step < fadeSteps) {
                    step++
                    val fraction = step.toFloat() / fadeSteps.toFloat()
                    currentGain = startGain + (targetGain - startGain) * fraction
                    if (!isAudioDucked() && !temporarilySilenced) {
                        runCatching { mediaPlayer?.setVolume(currentGain, currentGain) }
                    }
                }
                if (System.currentTimeMillis() - startedAt >= maxMs) {
                    onAutoTimeout()
                    break
                }
            }
        }

        return result
    }

    private fun startMediaPlayback(
        sourceType: RingtoneSourceType,
        builtInRingtoneId: String,
        customRingtone: CustomRingtoneEntity?,
        loopPlayback: Boolean
    ): AudioPlaybackStartResult {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val effectiveBuiltIn = when (sourceType) {
            RingtoneSourceType.RANDOM_BUILT_IN -> BuiltInRingtone.entries.random()
            else -> BuiltInRingtone.fromId(builtInRingtoneId)
        }

        // Attempt custom / system URI first if selected
        if ((sourceType == RingtoneSourceType.CUSTOM_STORAGE || sourceType == RingtoneSourceType.SYSTEM_RINGTONE) &&
            customRingtone != null
        ) {
            val uri = runCatching { Uri.parse(customRingtone.uriString) }.getOrNull()
            if (uri != null) {
                val ok = tryPrepareUriPlayer(uri, attrs, customRingtone, loopPlayback)
                if (ok) return AudioPlaybackStartResult(usedFallbackRingtone = false)
            }
            // Fallback to built-in tone when custom file is missing or revoked
            playRawResource(effectiveBuiltIn.rawResId, attrs, loopPlayback)
            return AudioPlaybackStartResult(
                usedFallbackRingtone = true,
                fallbackReason = "Imported ringtone '${customRingtone.name}' was unavailable. Playing ${effectiveBuiltIn.title}."
            )
        }

        val okRaw = playRawResource(effectiveBuiltIn.rawResId, attrs, loopPlayback)
        if (!okRaw) {
            val sysUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            if (sysUri != null) {
                tryPrepareUriPlayer(sysUri, attrs, null, loopPlayback)
            }
        }
        return AudioPlaybackStartResult()
    }

    private fun tryPrepareUriPlayer(
        uri: Uri,
        attrs: AudioAttributes,
        custom: CustomRingtoneEntity?,
        loopPlayback: Boolean
    ): Boolean {
        return try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(context, uri)
                val useLoop = custom?.loopPlayback ?: loopPlayback
                isLooping = useLoop && (custom == null || (custom.trimStartMs == 0L && custom.trimEndMs == 0L))
                prepare()
                if (custom != null && custom.trimStartMs > 0L && custom.trimStartMs < duration) {
                    seekTo(custom.trimStartMs.toInt())
                }
                setVolume(currentGain, currentGain)
                start()
            }
            mediaPlayer = mp

            if (custom != null && (custom.trimStartMs > 0L || custom.trimEndMs > 0L)) {
                val startMs = custom.trimStartMs.coerceAtLeast(0L).toInt()
                val endMs = if (custom.trimEndMs > startMs) custom.trimEndMs.toInt() else mp.duration
                trimJob = CoroutineScope(Dispatchers.Default).launch {
                    while (isActive) {
                        delay(150L)
                        val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                        if (pos >= endMs) {
                            if (custom.loopPlayback && loopPlayback) {
                                runCatching { mp.seekTo(startMs) }
                            } else {
                                runCatching { mp.pause() }
                                break
                            }
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun playRawResource(rawResId: Int, attrs: AudioAttributes, loopPlayback: Boolean): Boolean {
        return try {
            val afd: AssetFileDescriptor = context.resources.openRawResourceFd(rawResId) ?: return false
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = loopPlayback
                prepare()
                setVolume(currentGain, currentGain)
                start()
            }
            mediaPlayer = mp
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun scheduleMaxDurationOnly(maxRingingSeconds: Int, onAutoTimeout: () -> Unit) {
        fadeAndDurationJob = CoroutineScope(Dispatchers.Default).launch {
            val startedAt = System.currentTimeMillis()
            val maxMs = maxRingingSeconds.coerceAtLeast(15) * 1000L
            while (isActive) {
                delay(500L)
                val callActiveNow = isPhoneCallAudioMode(audioManager.mode)
                if (callActiveNow != inPhoneCallMode) {
                    inPhoneCallMode = callActiveNow
                    refreshEffectiveAudioAndVibrationState()
                }
                if (System.currentTimeMillis() - startedAt >= maxMs) {
                    onAutoTimeout()
                    break
                }
            }
        }
    }

    fun playGentleVerificationCue(intensity: Float = 0.7f) {
        triggerCompletionHaptic(intensity)
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone?.volume = 0.45f
            }
            ringtone?.play()
        }
    }

    fun startVibration(
        pattern: VibrationPattern,
        customPulseMs: Int = 300,
        customPauseMs: Int = 250,
        intensity: Float = 0.9f,
        repeat: Boolean = true
    ) {
        if (pattern == VibrationPattern.OFF) return
        val timings = pattern.buildTimings(customPulseMs, customPauseMs)
        if (timings.isEmpty()) return

        val vib = resolveVibrator()
        vibrator = vib
        if (!vib.hasVibrator()) return

        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        val repeatIdx = if (repeat) 0 else -1

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (vib.hasAmplitudeControl()) {
                val amp = (intensity.coerceIn(0.2f, 1f) * 255).toInt().coerceIn(30, 255)
                val amps = IntArray(timings.size) { idx ->
                    if (idx == 0) 0 else if (idx % 2 == 1) amp else 0
                }
                VibrationEffect.createWaveform(timings, amps, repeatIdx)
            } else {
                VibrationEffect.createWaveform(timings, repeatIdx)
            }
            @Suppress("DEPRECATION")
            vib.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(timings, repeatIdx, attrs)
        }
    }

    fun stopVibrationOnly() {
        runCatching { vibrator?.cancel() }
    }

    private fun startSafeFlashPulse() {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val rearTorchId = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull() ?: return

        activeTorchCameraId = rearTorchId
        // Safe non-strobing slow pulse (0.7s on / 1.0s off, < 1 Hz)
        flashJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                runCatching { cm.setTorchMode(rearTorchId, true) }
                delay(700L)
                runCatching { cm.setTorchMode(rearTorchId, false) }
                delay(1000L)
            }
        }
    }

    fun triggerCompletionHaptic(intensity: Float) {
        if (intensity <= 0.05f) return
        val vib = resolveVibrator()
        if (!vib.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amp = (intensity * 220).toInt().coerceIn(30, 255)
            vib.vibrate(VibrationEffect.createOneShot(140L, amp))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(140L)
        }
    }

    fun duckForCall(duck: Boolean) {
        manualDuckRequested = duck
        refreshEffectiveAudioAndVibrationState()
    }

    private fun isAudioDucked(): Boolean =
        manualDuckRequested || audioFocusLostOrDucked || inPhoneCallMode

    private fun isPhoneCallAudioMode(mode: Int): Boolean {
        return mode == AudioManager.MODE_RINGTONE ||
            mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION
    }

    fun pauseForTemporarySilence() {
        temporarilySilenced = true
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        stopVibrationOnly()
    }

    fun resumeFromTemporarySilence() {
        if (!temporarilySilenced) return
        temporarilySilenced = false
        if (activeSoundOutputMode == SoundOutputMode.SOUND_AND_VIBRATION ||
            activeSoundOutputMode == SoundOutputMode.SOUND_ONLY
        ) {
            runCatching {
                mediaPlayer?.let { mp ->
                    if (!mp.isPlaying) mp.start()
                }
            }
        }
        if ((activeSoundOutputMode == SoundOutputMode.SOUND_AND_VIBRATION ||
                activeSoundOutputMode == SoundOutputMode.VIBRATION_ONLY) &&
            !isAudioDucked()
        ) {
            startVibration(activeVibPattern, activeCustomPulseMs, activeCustomPauseMs, activeVibIntensity)
        }
        refreshEffectiveAudioAndVibrationState()
    }

    private fun refreshEffectiveAudioAndVibrationState() {
        if (temporarilySilenced) {
            runCatching { mediaPlayer?.setVolume(0f, 0f) }
            stopVibrationOnly()
            return
        }
        if (isAudioDucked()) {
            val gain = if (inPhoneCallMode && audioManager.mode == AudioManager.MODE_IN_CALL) 0.0f else 0.08f
            runCatching { mediaPlayer?.setVolume(gain, gain) }
            if (vibrator != null && !pausedVibrationForCall) {
                pausedVibrationForCall = true
                runCatching { vibrator?.cancel() }
            }
        } else {
            runCatching { mediaPlayer?.setVolume(currentGain, currentGain) }
            if (pausedVibrationForCall) {
                pausedVibrationForCall = false
                if (activeSoundOutputMode == SoundOutputMode.SOUND_AND_VIBRATION ||
                    activeSoundOutputMode == SoundOutputMode.VIBRATION_ONLY
                ) {
                    startVibration(activeVibPattern, activeCustomPulseMs, activeCustomPauseMs, activeVibIntensity)
                }
            }
        }
    }

    private fun requestAlarmAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonAlarmAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(audioFocusListener)
            }
        }
    }

    private fun registerCallModeObserver() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && modeChangedListener == null) {
            runCatching {
                val listener = AudioManager.OnModeChangedListener { mode ->
                    inPhoneCallMode = isPhoneCallAudioMode(mode)
                    refreshEffectiveAudioAndVibrationState()
                }
                audioManager.addOnModeChangedListener(context.mainExecutor, listener)
                modeChangedListener = listener
            }
        }
    }

    private fun unregisterCallModeObserver() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (modeChangedListener as? AudioManager.OnModeChangedListener)?.let { listener ->
                runCatching { audioManager.removeOnModeChangedListener(listener) }
            }
            modeChangedListener = null
        }
    }

    fun silenceAudioOnly() {
        fadeAndDurationJob?.cancel()
        trimJob?.cancel()
        abandonAlarmAudioFocus()
        unregisterCallModeObserver()
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun stop() {
        fadeAndDurationJob?.cancel()
        fadeAndDurationJob = null
        trimJob?.cancel()
        trimJob = null
        flashJob?.cancel()
        flashJob = null
        abandonAlarmAudioFocus()
        unregisterCallModeObserver()
        manualDuckRequested = false
        audioFocusLostOrDucked = false
        inPhoneCallMode = false
        pausedVibrationForCall = false
        temporarilySilenced = false
        activeTorchCameraId?.let { camId ->
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            runCatching { cm?.setTorchMode(camId, false) }
        }
        activeTorchCameraId = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun resolveVibrator(): Vibrator {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }
}
