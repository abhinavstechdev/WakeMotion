package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import com.example.domain.model.BuiltInRingtone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SystemAudioChoice(
    val title: String,
    val uriString: String,
    val typeLabel: String
)

data class PreviewPlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (durationMs <= 0L) 0f else (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

class RingtonePreviewController(private val context: Context) {

    private var player: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PreviewPlaybackState())
    val state: StateFlow<PreviewPlaybackState> = _state.asStateFlow()

    fun toggleBuiltIn(ringtone: BuiltInRingtone, volumePercent: Int = 90) {
        val key = "builtin:${ringtone.id}"
        if (_state.value.activeKey == key && _state.value.isPlaying) {
            stop()
            return
        }
        stop()
        try {
            val afd = context.resources.openRawResourceFd(ringtone.rawResId) ?: return
            val gain = (volumePercent.coerceIn(10, 100) / 100f)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = true
                prepare()
                setVolume(gain, gain)
                start()
            }
            player = mp
            _state.value = PreviewPlaybackState(
                activeKey = key,
                isPlaying = true,
                currentPositionMs = 0L,
                durationMs = mp.duration.toLong()
            )
            startProgressTicker(0L, mp.duration.toLong())
        } catch (e: Exception) {
            _state.value = PreviewPlaybackState(errorMessage = "Preview unavailable: ${e.message}")
        }
    }

    fun toggleUri(
        key: String,
        uriString: String,
        volumePercent: Int = 90,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L,
        loop: Boolean = true
    ) {
        if (_state.value.activeKey == key && _state.value.isPlaying) {
            stop()
            return
        }
        stop()
        try {
            val uri = Uri.parse(uriString)
            val gain = (volumePercent.coerceIn(10, 100) / 100f)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = loop && trimStartMs == 0L && trimEndMs == 0L
                prepare()
                if (trimStartMs > 0L && trimStartMs < duration) {
                    seekTo(trimStartMs.toInt())
                }
                setVolume(gain, gain)
                start()
            }
            player = mp
            val dur = mp.duration.toLong()
            _state.value = PreviewPlaybackState(
                activeKey = key,
                isPlaying = true,
                currentPositionMs = trimStartMs,
                durationMs = dur
            )
            startProgressTicker(trimStartMs, if (trimEndMs > trimStartMs) trimEndMs else dur)
        } catch (_: Exception) {
            _state.value = PreviewPlaybackState(
                errorMessage = "Audio file could not be played or permission expired."
            )
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = player ?: return
        val dur = _state.value.durationMs
        if (dur <= 0L) return
        val target = (dur * fraction.coerceIn(0f, 1f)).toInt()
        runCatching { mp.seekTo(target) }
        _state.value = _state.value.copy(currentPositionMs = target.toLong())
    }

    private fun startProgressTicker(trimStartMs: Long, trimEndMs: Long) {
        progressJob?.cancel()
        progressJob = CoroutineScope(Dispatchers.Main).launch {
            while (isActive) {
                delay(150L)
                val mp = player ?: break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                if (trimEndMs > trimStartMs && pos >= trimEndMs) {
                    runCatching { mp.seekTo(trimStartMs.toInt()) }
                }
                _state.value = _state.value.copy(currentPositionMs = pos)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _state.value = PreviewPlaybackState()
    }

    fun probeAudioMetadata(uri: Uri): Pair<String, Long> {
        var duration = 0L
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }
        runCatching { retriever.release() }

        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Custom Sound"
        runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx) ?: displayName
                    }
                }
            }
        }
        return displayName.substringBeforeLast('.') to duration
    }

    fun querySystemSounds(): List<SystemAudioChoice> {
        val list = mutableListOf<SystemAudioChoice>()
        val types = listOf(
            RingtoneManager.TYPE_ALARM to "System Alarm",
            RingtoneManager.TYPE_RINGTONE to "Ringtone",
            RingtoneManager.TYPE_NOTIFICATION to "Notification"
        )
        types.forEach { (type, label) ->
            runCatching {
                val rm = RingtoneManager(context).apply { setType(type) }
                val cursor = rm.cursor
                var count = 0
                while (cursor.moveToNext() && count < 15) {
                    val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: label
                    val uri = rm.getRingtoneUri(cursor.position)?.toString()
                    if (!uri.isNullOrBlank()) {
                        list += SystemAudioChoice(title = title, uriString = uri, typeLabel = label)
                        count++
                    }
                }
            }
        }
        return list.distinctBy { it.uriString }
    }

    fun isUriAccessible(uriString: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }
}
