package com.parraanimation.parraamp

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.sqrt

object BpmAnalyzer {

    private const val HOP = 512
    private const val MIN_BPM = 60.0
    private const val MAX_BPM = 200.0

    fun analyzeUri(ctx: android.content.Context, uri: android.net.Uri, maxSeconds: Int = 30): Double? {
        val decoded = decodeToMono({ it.setDataSource(ctx, uri, null) }, maxSeconds, 30) ?: return null
        val (samples, sampleRate) = decoded
        val onset = onsetEnvelope(samples)
        if (onset.size < 10) return null
        return estimateBpm(onset, sampleRate.toDouble() / HOP)
    }

    /** Devuelve el BPM estimado, o null si no se pudo leer el audio. */
    fun analyze(path: String, maxSeconds: Int = 60): Double? {
        val decoded = decodeToMono({ it.setDataSource(path) }, maxSeconds) ?: return null
        val (samples, sampleRate) = decoded
        val onset = onsetEnvelope(samples)
        if (onset.size < 10) return null
        val fps = sampleRate.toDouble() / HOP
        return estimateBpm(onset, fps)
    }

    private fun decodeToMono(setSource: (MediaExtractor) -> Unit, maxSeconds: Int, startSeconds: Int = 0): Pair<FloatArray, Int>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            setSource(extractor)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) return null

            extractor.selectTrack(trackIndex)
            val durUs = format.getLong(MediaFormat.KEY_DURATION, 0L)
            val startUs = if (durUs > (startSeconds + maxSeconds) * 1_000_000L) startSeconds * 1_000_000L else 0L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val maxSamples = sampleRate * maxSeconds
            val out = FloatArray(maxSamples)
            var written = 0

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && written < maxSamples) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val buf = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                if (outIndex >= 0) {
                    val buf = codec.getOutputBuffer(outIndex)!!
                    buf.position(info.offset)
                    buf.limit(info.offset + info.size)
                    val shorts = buf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()

                    while (shorts.remaining() >= channels && written < maxSamples) {
                        var sum = 0f
                        for (c in 0 until channels) sum += shorts.get()
                        out[written++] = sum / channels / 32768f
                    }

                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }

            return Pair(out.copyOf(written), sampleRate)
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            extractor.release()
        }
    }

    private fun onsetEnvelope(samples: FloatArray): DoubleArray {
        val frames = samples.size / HOP
        val energy = DoubleArray(frames)
        for (f in 0 until frames) {
            var sum = 0.0
            val start = f * HOP
            for (i in start until start + HOP) sum += samples[i] * samples[i]
            energy[f] = sqrt(sum / HOP)
        }
        val onset = DoubleArray(frames)
        for (f in 1 until frames) {
            onset[f] = maxOf(0.0, energy[f] - energy[f - 1])
        }
        val mean = onset.average()
        for (f in onset.indices) onset[f] -= mean
        return onset
    }

    private fun estimateBpm(onset: DoubleArray, fps: Double): Double {
        var bestBpm = MIN_BPM
        var bestScore = Double.NEGATIVE_INFINITY
        var bpm = MIN_BPM
        while (bpm <= MAX_BPM) {
            val lag = (fps * 60.0 / bpm).toInt()
            if (lag < 1 || lag >= onset.size) {
                bpm += 0.25
                continue
            }
            var score = 0.0
            for (i in 0 until onset.size - lag) score += onset[i] * onset[i + lag]
            if (score > bestScore) {
                bestScore = score
                bestBpm = bpm
            }
            bpm += 0.25
        }
        return bestBpm
    }
}
