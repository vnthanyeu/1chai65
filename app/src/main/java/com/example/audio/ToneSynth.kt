package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

object ToneSynth {
    private const val SAMPLE_RATE = 22050

    suspend fun playChime() = withContext(Dispatchers.Default) {
        val durationSec = 0.18
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = if (t < 0.08) 660.0 else 880.0
            val env = (1.0 - t / durationSec).coerceIn(0.0, 1.0)
            val sample = sin(2.0 * PI * freq * t) * env * 0.25
            samples[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        playPcm(samples)
    }

    suspend fun playBuzz() = withContext(Dispatchers.Default) {
        val durationSec = 0.36
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(numSamples)
        var phase = 0.0
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 140.0 - (50.0 * (t / durationSec))
            phase += freq / SAMPLE_RATE
            val saw = 2.0 * (phase - kotlin.math.floor(phase + 0.5))
            val env = (1.0 - t / durationSec).coerceIn(0.0, 1.0)
            val sample = saw * env * 0.35
            samples[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        playPcm(samples)
    }

    private fun playPcm(samples: ShortArray) {
        runCatching {
            val bufferBytes = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L / SAMPLE_RATE) + 40L)
            track.stop()
            track.release()
        }
    }
}
