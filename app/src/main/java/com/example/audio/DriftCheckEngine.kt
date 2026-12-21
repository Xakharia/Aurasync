package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.example.model.ToneFrequencyMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class AcousticMeasurement(
    val measuredOffsetMs: Int?,
    val correlationPercent: Int,
    val envelopePreview: List<Float>,
    val note: String,
    val success: Boolean
)

/**
 * Generates real raised-cosine-windowed sine bursts / linear chirps via AudioTrack
 * and optionally captures microphone loopback via AudioRecord to measure acoustic
 * arrival latency using normalized envelope cross-correlation.
 */
class DriftCheckEngine(private val context: Context) {

    private val sampleRate = 44100

    fun hasMicPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    /** Generates a smooth windowed PCM16 reference probe burst (~85 ms). */
    fun generateProbeBurst(mode: ToneFrequencyMode, amplitude: Double = 0.55): ShortArray {
        val durationMs = 85
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / (count - 1).coerceAtLeast(1)
            val freq = mode.startHz + (mode.endHz - mode.startHz) * t
            phase += 2.0 * PI * freq / sampleRate
            // Hann window prevents audible clicks
            val window = 0.5 * (1.0 - cos(2.0 * PI * t))
            val v = sin(phase) * window * amplitude
            samples[i] = (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return samples
    }

    /** Plays the probe burst locally on this device (used both directly and on Wi-Fi receivers). */
    suspend fun playProbeBurst(mode: ToneFrequencyMode, gain: Float = 0.6f) = withContext(Dispatchers.IO) {
        val burst = generateProbeBurst(mode, amplitude = 0.65 * gain.coerceIn(0.1f, 1f))
        val byteSize = burst.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteSize)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return@withContext

        try {
            track.write(burst, 0, burst.size)
            track.play()
            delay(140L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    /**
     * Triggers an optional remote playback lambda (for Wi-Fi receiver speaker) while
     * recording a 750 ms acoustic window on the Host mic and correlating against the
     * reference probe template.
     */
    @SuppressLint("MissingPermission")
    suspend fun measureAcousticDelay(
        mode: ToneFrequencyMode,
        triggerRemotePlayback: (suspend () -> Unit)? = null
    ): AcousticMeasurement = withContext(Dispatchers.IO) {
        val template = generateProbeBurst(mode, amplitude = 0.85)
        if (!hasMicPermission()) {
            // Still play the tone so user can hear/verify probe, honestly report mic required
            if (triggerRemotePlayback != null) {
                triggerRemotePlayback()
            } else {
                playProbeBurst(mode, gain = 0.6f)
            }
            return@withContext AcousticMeasurement(
                measuredOffsetMs = null,
                correlationPercent = 0,
                envelopePreview = synthesizeProbePreview(mode),
                note = "Probe sent — grant mic permission to measure echo offset",
                success = false
            )
        }

        val captureDurationMs = 700
        val captureSamples = (sampleRate * captureDurationMs) / 1000
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 5)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.UNPROCESSED.takeIf { android.os.Build.VERSION.SDK_INT >= 24 }
                    ?: MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf
            )
        }.getOrElse {
            runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf
                )
            }.getOrNull()
        } ?: return@withContext AcousticMeasurement(
            measuredOffsetMs = null,
            correlationPercent = 0,
            envelopePreview = synthesizeProbePreview(mode),
            note = "Microphone unavailable on this device",
            success = false
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext AcousticMeasurement(
                measuredOffsetMs = null,
                correlationPercent = 0,
                envelopePreview = synthesizeProbePreview(mode),
                note = "AudioRecord failed to initialize",
                success = false
            )
        }

        val captured = ShortArray(captureSamples)
        try {
            recorder.startRecording()
            coroutineScope {
                val readJob = async(Dispatchers.IO) {
                    var offset = 0
                    while (offset < captureSamples) {
                        val read = recorder.read(captured, offset, (captureSamples - offset).coerceAtMost(2048))
                        if (read <= 0) break
                        offset += read
                    }
                    offset
                }
                delay(45L)
                if (triggerRemotePlayback != null) {
                    triggerRemotePlayback()
                } else {
                    playProbeBurst(mode, gain = 0.7f)
                }
                readJob.await()
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }

        analyzeEcho(captured, template, mode)
    }

    private fun analyzeEcho(
        captured: ShortArray,
        template: ShortArray,
        mode: ToneFrequencyMode
    ): AcousticMeasurement {
        // Compute decimated correlation envelope across the 700ms window
        val stride = 44 // ~1 ms resolution
        val steps = ((captured.size - template.size) / stride).coerceAtLeast(1)
        val env = FloatArray(steps)

        var templateEnergy = 0.0
        for (i in template.indices step 2) {
            val s = template[i] / 32768.0
            templateEnergy += s * s
        }
        val normTemplate = sqrt(templateEnergy).coerceAtLeast(1e-6)

        var bestStep = 0
        var bestScore = 0.0
        var noiseSum = 0.0

        for (step in 0 until steps) {
            val start = step * stride
            var dot = 0.0
            var winEnergy = 0.0
            for (j in template.indices step 2) {
                val x = captured[start + j] / 32768.0
                val y = template[j] / 32768.0
                dot += x * y
                winEnergy += x * x
            }
            val score = abs(dot) / (normTemplate * sqrt(winEnergy).coerceAtLeast(1e-4))
            env[step] = score.toFloat()
            noiseSum += score
            if (score > bestScore) {
                bestScore = score
                bestStep = step
            }
        }

        val mean = (noiseSum / steps).coerceAtLeast(1e-4)
        val snrRatio = bestScore / mean
        val peakPercent = ((bestScore * 140.0).coerceIn(0.0, 99.0)).toInt()
        val preview = downsample(env, 42)
        // Subtract the 45ms pre-roll recording lead
        val rawDelayMs = (bestStep - 45).coerceAtLeast(0)

        return if (snrRatio >= 2.1 && bestScore >= 0.14) {
            AcousticMeasurement(
                measuredOffsetMs = rawDelayMs,
                correlationPercent = peakPercent.coerceAtLeast(35),
                envelopePreview = preview,
                note = "Echo locked at ${rawDelayMs} ms (${mode.label})",
                success = true
            )
        } else {
            AcousticMeasurement(
                measuredOffsetMs = null,
                correlationPercent = peakPercent,
                envelopePreview = preview,
                note = "Low echo SNR (${peakPercent}%) — move closer or try 2.4 kHz ping",
                success = false
            )
        }
    }

    private fun downsample(input: FloatArray, targetSize: Int): List<Float> {
        if (input.isEmpty()) return List(targetSize) { 0.05f }
        val maxVal = input.maxOrNull()?.coerceAtLeast(0.05f) ?: 0.05f
        val out = ArrayList<Float>(targetSize)
        for (i in 0 until targetSize) {
            val from = (i * input.size) / targetSize
            val to = (((i + 1) * input.size) / targetSize).coerceAtLeast(from + 1).coerceAtMost(input.size)
            var peak = 0f
            for (k in from until to) {
                if (input[k] > peak) peak = input[k]
            }
            out.add((peak / maxVal).coerceIn(0.04f, 1f))
        }
        return out
    }

    private fun synthesizeProbePreview(mode: ToneFrequencyMode): List<Float> {
        val bars = 42
        val freqFactor = when (mode) {
            ToneFrequencyMode.NEAR_ULTRASONIC -> 3.0
            ToneFrequencyMode.AUDIBLE_SOFT -> 1.4
            ToneFrequencyMode.CHIRP_SWEEP -> 2.2
        }
        return List(bars) { idx ->
            val t = idx.toDouble() / (bars - 1)
            val env = sin(PI * t)
            val carrier = abs(sin(PI * freqFactor * t * 3.0))
            (0.08 + 0.72 * env * (0.45 + 0.55 * carrier)).toFloat()
        }
    }
}
