package com.example.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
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

@OptIn(UnstableApi::class)
class OfflineAudioController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: OfflineAudioListener
) {
    companion object {
        private const val STREAM_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }

    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null
    private var hasNotifiedPrepared = false
    private var currentUri: String? = null
    private var currentRemoteUrl: String? = null

    private fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(STREAM_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_READY -> {
                                if (!hasNotifiedPrepared) {
                                    hasNotifiedPrepared = true
                                    val dur = duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
                                    listener.onOfflinePrepared(dur)
                                }
                            }
                            Player.STATE_ENDED -> {
                                stopProgressPolling()
                                listener.onOfflineCompletion()
                            }
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) {
                            startProgressPolling()
                        } else {
                            stopProgressPolling()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        stopProgressPolling()
                        hasNotifiedPrepared = false
                        listener.onOfflineError("Không thể phát tệp âm thanh này.")
                    }
                })
            }
            .also { exoPlayer = it }
    }

    fun load(uriString: String, autoPlay: Boolean) {
        currentUri = uriString
        currentRemoteUrl = null
        val item = MediaItem.fromUri(Uri.parse(uriString))
        prepareItem(item, autoPlay)
    }

    fun loadRemoteUrl(streamUrl: String, autoPlay: Boolean) {
        currentRemoteUrl = streamUrl
        currentUri = null
        val isHls = streamUrl.contains(".m3u8", ignoreCase = true) ||
            streamUrl.contains("/hls", ignoreCase = true)
        val item = MediaItem.Builder()
            .setUri(streamUrl)
            .apply {
                if (isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            .build()
        prepareItem(item, autoPlay)
    }

    private fun prepareItem(item: MediaItem, autoPlay: Boolean) {
        scope.launch(Dispatchers.Main.immediate) {
            stopProgressPolling()
            hasNotifiedPrepared = false
            runCatching {
                val player = getOrCreatePlayer()
                player.setMediaItem(item)
                player.playWhenReady = autoPlay
                player.prepare()
            }.onFailure {
                listener.onOfflineError("Không thể mở tệp âm thanh đã chọn.")
            }
        }
    }

    fun play() {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer
            if (player == null) {
                currentUri?.let { load(it, autoPlay = true) }
                    ?: currentRemoteUrl?.let { loadRemoteUrl(it, autoPlay = true) }
                return@launch
            }
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.playWhenReady = true
            player.play()
        }
    }

    fun pause() {
        scope.launch(Dispatchers.Main.immediate) {
            stopProgressPolling()
            exoPlayer?.playWhenReady = false
            exoPlayer?.pause()
        }
    }

    fun seekToRatio(ratio: Float) {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: return@launch
            val target = (dur * ratio.coerceIn(0f, 1f)).toLong()
            player.seekTo(target)
            listener.onOfflineProgress(target, dur)
        }
    }

    fun restartAndPlay() {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer
            if (player != null) {
                player.seekTo(0L)
                player.playWhenReady = true
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                player.play()
            } else {
                currentUri?.let { load(it, autoPlay = true) }
                    ?: currentRemoteUrl?.let { loadRemoteUrl(it, autoPlay = true) }
            }
        }
    }

    fun stop() {
        scope.launch(Dispatchers.Main.immediate) {
            stopProgressPolling()
            hasNotifiedPrepared = false
            runCatching { exoPlayer?.release() }
            exoPlayer = null
        }
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = exoPlayer
                if (player != null && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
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
