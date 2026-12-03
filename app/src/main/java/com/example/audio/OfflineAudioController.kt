package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface OfflineAudioListener {
    fun onOfflinePrepared(durationMs: Long)
    fun onOfflineProgress(currentPositionMs: Long, durationMs: Long)
    fun onOfflineCompletion()
    fun onOfflineError(message: String)
}

class OfflineAudioController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: OfflineAudioListener
) {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var isPrepared = false
    private var playOnPrepared = false
    private var currentUri: String? = null
    private var currentRemoteUrl: String? = null

    fun load(uriString: String, autoPlay: Boolean) {
        currentUri = uriString
        currentRemoteUrl = null
        preparePlayer(autoPlay) { player ->
            player.setDataSource(context, Uri.parse(uriString))
        }
    }

    fun loadRemoteUrl(streamUrl: String, autoPlay: Boolean) {
        currentRemoteUrl = streamUrl
        currentUri = null
        preparePlayer(autoPlay) { player ->
            player.setDataSource(streamUrl)
        }
    }

    private fun preparePlayer(autoPlay: Boolean, setSource: (MediaPlayer) -> Unit) {
        playOnPrepared = autoPlay
        isPrepared = false
        releasePlayer()

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setOnPreparedListener { mp ->
                isPrepared = true
                val dur = mp.duration.coerceAtLeast(0).toLong()
                listener.onOfflinePrepared(dur)
                if (playOnPrepared) {
                    mp.start()
                    startProgressPolling()
                }
            }
            setOnCompletionListener {
                stopProgressPolling()
                listener.onOfflineCompletion()
            }
            setOnErrorListener { _, _, _ ->
                stopProgressPolling()
                isPrepared = false
                listener.onOfflineError("Không thể phát tệp âm thanh này.")
                true
            }
        }
        mediaPlayer = player
        runCatching {
            setSource(player)
            player.prepareAsync()
        }.onFailure {
            releasePlayer()
            listener.onOfflineError("Không thể mở tệp âm thanh đã chọn.")
        }
    }

    fun play() {
        val player = mediaPlayer
        if (player == null) {
            currentUri?.let { load(it, autoPlay = true) }
                ?: currentRemoteUrl?.let { loadRemoteUrl(it, autoPlay = true) }
            return
        }
        if (isPrepared && !player.isPlaying) {
            player.start()
            startProgressPolling()
        } else {
            playOnPrepared = true
        }
    }

    fun pause() {
        playOnPrepared = false
        stopProgressPolling()
        runCatching {
            if (isPrepared && mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
    }

    fun seekToRatio(ratio: Float) {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        val dur = player.duration
        if (dur > 0) {
            val target = (dur * ratio.coerceIn(0f, 1f)).toInt()
            player.seekTo(target)
            listener.onOfflineProgress(target.toLong(), dur.toLong())
        }
    }

    fun restartAndPlay() {
        val player = mediaPlayer
        if (player != null && isPrepared) {
            player.seekTo(0)
            player.start()
            startProgressPolling()
        } else {
            currentUri?.let { load(it, autoPlay = true) }
                ?: currentRemoteUrl?.let { loadRemoteUrl(it, autoPlay = true) }
        }
    }

    fun stop() {
        playOnPrepared = false
        stopProgressPolling()
        releasePlayer()
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && isPrepared && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0).toLong()
                    val dur = player.duration.coerceAtLeast(0).toLong()
                    listener.onOfflineProgress(pos, dur)
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releasePlayer() {
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        isPrepared = false
    }

    fun extractMetadata(uri: Uri): Pair<String, Long> {
        var displayName = "Audio Track"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                    }
                }
        }
        var durationMs = 0L
        runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(context, uri)
            val durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationMs = durStr?.toLongOrNull() ?: 0L
            mmr.release()
        }
        return displayName to durationMs
    }
}
