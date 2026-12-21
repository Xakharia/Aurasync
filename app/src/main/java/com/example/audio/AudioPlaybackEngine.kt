package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Circular PCM delay buffer supporting 0..1500 ms delay compensation without stopping playback.
 */
class PcmDelayBuffer(
    private val sampleRate: Int = 44100,
    maxDelayMs: Int = 1500
) {
    private val capacity = ((sampleRate * maxDelayMs) / 1000) + 4096
    private val ring = ShortArray(capacity)
    private var writeIndex = 0
    @Volatile
    private var targetDelaySamples = 0
    private var currentDelaySamples = 0f

    fun setDelayMs(delayMs: Int) {
        val clamped = delayMs.coerceIn(0, 1500)
        targetDelaySamples = (sampleRate * clamped) / 1000
    }

    fun pushAndRead(input: ShortArray, output: ShortArray, count: Int) {
        for (i in 0 until count) {
            ring[writeIndex] = input[i]
            // Smoothly slew delay index to prevent clicks/pops while adjusting live
            val diff = targetDelaySamples - currentDelaySamples
            if (abs(diff) > 1f) {
                currentDelaySamples += diff.coerceIn(-0.08f, 0.08f)
            } else {
                currentDelaySamples = targetDelaySamples.toFloat()
            }
            var readIdx = writeIndex - currentDelaySamples.toInt()
            while (readIdx < 0) readIdx += capacity
            output[i] = ring[readIdx % capacity]
            writeIndex = (writeIndex + 1) % capacity
        }
    }

    fun reset() {
        ring.fill(0)
        writeIndex = 0
    }
}

/**
 * Real local audio engine providing:
 * - Built-in warm ambient chord reference loop (pure math PCM, zero external files needed)
 * - Real local audio file decoding via MediaExtractor + MediaCodec (user-selected via OpenDocument)
 * - Click-free per-device delay buffer + smooth volume/ducking gain ramp
 * - Live PCM broadcast callback for Wi-Fi Mesh Host mode
 */
class AudioPlaybackEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    val sampleRate = 44100
    private val chunkSamples = 1024

    private val delayBuffer = PcmDelayBuffer(sampleRate, maxDelayMs = 1500)
    private var audioTrack: AudioTrack? = null
    private var playbackJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _waveformLevels = MutableStateFlow(List(28) { 0.14f })
    val waveformLevels: StateFlow<List<Float>> = _waveformLevels.asStateFlow()

    @Volatile
    private var targetGain = 0.8f
    private var currentGain = 0.8f

    @Volatile
    private var localUri: Uri? = null

    @Volatile
    private var isReferenceMode = true

    /** Optional hook invoked on every produced raw PCM chunk so Wi-Fi Host streams to receivers. */
    @Volatile
    var onPcmChunkProduced: ((ShortArray, Int) -> Unit)? = null

    fun setVolumeGain(gain: Float) {
        targetGain = gain.coerceIn(0f, 1f)
    }

    fun setDelayMs(delayMs: Int) {
        delayBuffer.setDelayMs(delayMs)
    }

    fun resolveDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()?.substringBeforeLast('.') ?: "Local Audio Track"
    }

    fun loadLocalFile(uri: Uri) {
        localUri = uri
        isReferenceMode = false
        _positionMs.value = 0L
        _durationMs.value = probeDurationMs(uri)
        if (_isPlaying.value) {
            stop()
            start()
        }
    }

    fun selectReferenceLoop() {
        localUri = null
        isReferenceMode = true
        _positionMs.value = 0L
        _durationMs.value = 0L
    }

    fun start() {
        if (playbackJob?.isActive == true) return
        _isPlaying.value = true
        playbackJob = scope.launch(Dispatchers.IO) {
            ensureTrack()
            try {
                if (isReferenceMode || localUri == null) {
                    runReferenceSynthLoop()
                } else {
                    runMediaCodecFileLoop(localUri!!)
                }
            } catch (_: CancellationException) {
                // Normal stop
            } catch (_: Throwable) {
                // Graceful fallback to idle
            } finally {
                _isPlaying.value = false
                releaseTrack()
                _waveformLevels.value = List(28) { 0.10f }
            }
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
        _isPlaying.value = false
        _waveformLevels.value = List(28) { 0.10f }
    }

    /** Used by Wi-Fi Receiver mode to play incoming host PCM packets with delay & smooth gain. */
    fun startReceiverOutput() {
        ensureTrack()
    }

    fun feedReceiverPcm(samples: ShortArray, count: Int) {
        val track = ensureTrack() ?: return
        val delayed = ShortArray(count)
        delayBuffer.pushAndRead(samples, delayed, count)
        applyGainRamp(delayed, count)
        track.write(delayed, 0, count)
        updateMeter(delayed, count)
    }

    fun stopReceiverOutput() {
        delayBuffer.reset()
        releaseTrack()
        _waveformLevels.value = List(28) { 0.10f }
    }

    private fun ensureTrack(): AudioTrack? {
        audioTrack?.let { return it }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkSamples * 4)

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
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return null

        track.play()
        audioTrack = track
        return track
    }

    private fun releaseTrack() {
        audioTrack?.let { t ->
            runCatching { t.pause() }
            runCatching { t.flush() }
            runCatching { t.stop() }
            runCatching { t.release() }
        }
        audioTrack = null
    }

    private suspend fun runReferenceSynthLoop() {
        val raw = ShortArray(chunkSamples)
        val out = ShortArray(chunkSamples)
        // Lush warm ambient chord progression (Dm9 -> Bbmaj7 -> Fmaj7 -> C6)
        val chords = arrayOf(
            doubleArrayOf(146.83, 220.00, 261.63, 329.63),
            doubleArrayOf(116.54, 174.61, 220.00, 293.66),
            doubleArrayOf(174.61, 220.00, 261.63, 329.63),
            doubleArrayOf(130.81, 196.00, 220.00, 261.63)
        )
        val phases = DoubleArray(4)
        var beatPhase = 0.0
        var totalSamples = 0L

        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            val seconds = totalSamples.toDouble() / sampleRate
            val chordIdx = ((seconds / 4.0).toInt()) % chords.size
            val freqs = chords[chordIdx]

            for (i in 0 until chunkSamples) {
                var sum = 0.0
                for (v in 0 until 4) {
                    phases[v] += 2.0 * PI * freqs[v] / sampleRate
                    val detune = 0.996 + 0.008 * sin(seconds * 0.25 + v)
                    sum += sin(phases[v] * detune) * 0.16
                }
                // Gentle rhythmic pulse for easy audible sync verification
                beatPhase += 1.0 / sampleRate
                val pulsePos = beatPhase % 0.5
                val pulseEnv = if (pulsePos < 0.08) sin(PI * (pulsePos / 0.08)) else 0.0
                val sub = sin(2.0 * PI * 73.42 * beatPhase) * pulseEnv * 0.30
                val mixed = (sum + sub).coerceIn(-0.92, 0.92)
                raw[i] = (mixed * 32767.0).toInt().toShort()
            }

            onPcmChunkProduced?.invoke(raw, chunkSamples)
            delayBuffer.pushAndRead(raw, out, chunkSamples)
            applyGainRamp(out, chunkSamples)
            audioTrack?.write(out, 0, chunkSamples)
            updateMeter(out, chunkSamples)

            totalSamples += chunkSamples
            _positionMs.value = (totalSamples * 1000L) / sampleRate
            delay(1L)
        }
    }

    private suspend fun runMediaCodecFileLoop(uri: Uri) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                runReferenceSynthLoop()
                return
            }
            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            val monoBuf = ShortArray(4096)
            val outBuf = ShortArray(4096)

            while (kotlinx.coroutines.currentCoroutineContext().isActive && !sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buffer = codec.getInputBuffer(inIdx)
                        val sampleSize = if (buffer != null) extractor.readSampleData(buffer, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val output = codec.getOutputBuffer(outIdx)
                    if (output != null && info.size > 0) {
                        val shortCount = info.size / 2
                        val frameCount = shortCount / channels
                        val useCount = frameCount.coerceAtMost(monoBuf.size)
                        output.position(info.offset)
                        for (f in 0 until useCount) {
                            var acc = 0
                            for (ch in 0 until channels) {
                                val lo = output.get().toInt() and 0xFF
                                val hi = output.get().toInt()
                                val sample = (hi shl 8) or lo
                                acc += sample.toShort().toInt()
                            }
                            monoBuf[f] = (acc / channels).coerceIn(-32767, 32767).toShort()
                        }
                        onPcmChunkProduced?.invoke(monoBuf, useCount)
                        delayBuffer.pushAndRead(monoBuf, outBuf, useCount)
                        applyGainRamp(outBuf, useCount)
                        audioTrack?.write(outBuf, 0, useCount)
                        updateMeter(outBuf, useCount)
                        _positionMs.value = (info.presentationTimeUs / 1000L).coerceAtLeast(0L)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        sawOutputEos = true
                    }
                }
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun applyGainRamp(samples: ShortArray, count: Int) {
        val target = targetGain
        for (i in 0 until count) {
            currentGain += (target - currentGain) * 0.008f
            val v = (samples[i] * currentGain).toInt().coerceIn(-32767, 32767)
            samples[i] = v.toShort()
        }
    }

    private var meterThrottle = 0
    private fun updateMeter(samples: ShortArray, count: Int) {
        meterThrottle++
        if (meterThrottle % 2 != 0 || count <= 0) return
        val bars = 28
        val step = (count / bars).coerceAtLeast(1)
        val levels = List(bars) { idx ->
            var sumSq = 0.0
            val start = idx * step
            val end = (start + step).coerceAtMost(count)
            for (k in start until end) {
                val n = samples[k] / 32768.0
                sumSq += n * n
            }
            val rms = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
            (0.08f + rms * 2.8f).coerceIn(0.08f, 1f)
        }
        _waveformLevels.value = levels
    }

    private fun probeDurationMs(uri: Uri): Long = runCatching {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var dur = 0L
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/") &&
                f.containsKey(MediaFormat.KEY_DURATION)
            ) {
                dur = f.getLong(MediaFormat.KEY_DURATION) / 1000L
                break
            }
        }
        extractor.release()
        dur
    }.getOrDefault(0L)
}
