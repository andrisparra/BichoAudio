package com.parraanimation.parraamp

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.sqrt

// Ritmo de una canción: BPM, duración de un golpe y posición del primer golpe (en ms)
data class BeatGrid(val bpm: Double, val firstBeatMs: Long, val periodMs: Long)

object BpmAnalyzer {

    private const val HOP = 512
    private const val MIN_BPM = 60.0
    private const val MAX_BPM = 200.0
    private const val WINDOW_SEC = 30
    private const val START_SEC = 30

    private class Decoded(val samples: FloatArray, val sampleRate: Int, val startSec: Int)

    fun analyzeUri(ctx: Context, uri: Uri, maxSeconds: Int = WINDOW_SEC): Double? =
        grid(ctx, uri)?.bpm

    fun grid(ctx: Context, uri: Uri): BeatGrid? {
        val d = decode { it.setDataSource(ctx, uri, null) } ?: return null
        val onset = onsetEnvelope(d.samples)
        if (onset.size < 10) return null
        val fps = d.sampleRate.toDouble() / HOP
        val bpm = estimateBpm(onset, fps)
        val period = 60.0 / bpm
        val pFrames = fps * period
        // Busca en qué cuadro cae el golpe más fuerte dentro de cada compás
        var bestO = 0
        var best = Double.NEGATIVE_INFINITY
        val steps = pFrames.toInt().coerceAtLeast(1)
        for (o in 0 until steps) {
            var sum = 0.0
            var t = o.toDouble()
            while (t < onset.size) {
                sum += onset[t.toInt()]
                t += pFrames
            }
            if (sum > best) {
                best = sum
                bestO = o
            }
        }
        val golpeSeg = d.startSec + bestO / fps
        // Primer golpe desde el inicio de la canción
        val primero = ((golpeSeg % period) + period) % period
        return BeatGrid(bpm, (primero * 1000).toLong(), (period * 1000).toLong())
    }

    private fun decode(setSource: (MediaExtractor) -> Unit): Decoded? {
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
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val durUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val startSec = if (durUs > (START_SEC + WINDOW_SEC) * 1_000_000L) START_SEC else 0
            if (startSec > 0) extractor.seekTo(startSec * 1_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val maxSamples = sampleRate * WINDOW_SEC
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
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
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
            return Decoded(out.copyOf(written), sampleRate, startSec)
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
