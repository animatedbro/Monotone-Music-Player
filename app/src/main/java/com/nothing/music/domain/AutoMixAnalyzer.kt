package com.nothing.music.domain

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.nothing.music.data.db.SongAnalysisEntity
import com.nothing.music.data.db.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object AutoMixAnalyzer {

    // Krumhansl-Schmuckler major & minor key profiles (C=0 .. B=11)
    private val MAJOR_PROFILE = floatArrayOf(6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f)
    private val MINOR_PROFILE = floatArrayOf(6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f)

    private val MAJOR_TO_CAMELOT = arrayOf("8B", "3B", "10B", "5B", "12B", "7B", "2B", "9B", "4B", "11B", "6B", "1B")
    private val MINOR_TO_CAMELOT = arrayOf("5A", "12A", "7A", "2A", "9A", "4A", "11A", "6A", "1A", "8A", "3A", "10A")

    // Pitch class frequencies (octave 3, Hz)
    private val NOTE_FREQS = floatArrayOf(130.81f, 138.59f, 146.83f, 155.56f, 164.81f, 174.61f, 185.00f, 196.00f, 207.65f, 220.00f, 233.08f, 246.94f)

    suspend fun analyzeAndBuildEntity(context: Context, song: SongEntity): SongAnalysisEntity =
        withContext(Dispatchers.IO) {
            val file = song.path.takeIf { it.isNotBlank() }?.let { File(it) }
            val modMs = file?.lastModified() ?: 0L
            val sizeBytes = file?.length() ?: 0L

            val result = runCatching {
                val extractor = MediaExtractor()
                extractor.setDataSource(context, Uri.parse(song.uriString), null)
                var trackIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        trackIdx = i
                        format = fmt
                        break
                    }
                }
                if (trackIdx < 0 || format == null) {
                    extractor.release()
                    return@runCatching fallbackEntity(song, modMs, sizeBytes)
                }

                extractor.selectTrack(trackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: "audio/mpeg"
                val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
                val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1) else 2

                val codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                // 1. Intro & Leading Silence (first ~24s)
                val introFrames = decodeWindow(extractor, codec, 0L, channels, sampleRate, maxSamplesTarget = 22050 * 24)
                val leadingSilenceMs = detectLeadingSilenceMs(introFrames, 22050)
                val introEndMs = detectIntroEndMs(introFrames, 22050, leadingSilenceMs)

                // 2. Middle window (~28s) for BPM, Beat Grid, Energy, and Chroma Key
                val dur = song.durationMs.coerceAtLeast(30_000L)
                val midUs = (dur * 350L) // 35% into track
                extractor.seekTo(midUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()
                val midFrames = decodeWindow(extractor, codec, midUs, channels, sampleRate, maxSamplesTarget = 22050 * 26)
                val (bpm, beatOffsetMs, confidence) = estimateBpmAndBeatGrid(midFrames, 22050, leadingSilenceMs)
                val energy = computeRmsEnergy(midFrames)
                val camelot = estimateCamelotKey(midFrames, 22050)

                // 3. Outro & Trailing Silence (last ~24s)
                val outroSeekMs = (dur - 24_000L).coerceAtLeast(0L)
                extractor.seekTo(outroSeekMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()
                val outroFrames = decodeWindow(extractor, codec, outroSeekMs * 1000L, channels, sampleRate, maxSamplesTarget = 22050 * 24)
                val trailingSilenceMs = detectTrailingSilenceMs(outroFrames, 22050)
                val outroStartMs = (dur - detectOutroLengthMs(outroFrames, 22050, trailingSilenceMs)).coerceAtLeast(dur / 2L)

                runCatching { codec.stop(); codec.release() }
                runCatching { extractor.release() }

                val gaplessAlbum = leadingSilenceMs < 80L && trailingSilenceMs < 80L &&
                    (song.album.contains("live", true) || song.album.contains("continuous", true) || song.album.contains("mix", true))

                SongAnalysisEntity(
                    songId = song.id,
                    fileModifiedMs = modMs,
                    fileSizeBytes = sizeBytes,
                    bpm = bpm,
                    beatOffsetMs = beatOffsetMs,
                    camelotKey = camelot,
                    energy = energy,
                    confidence = confidence,
                    leadingSilenceMs = leadingSilenceMs,
                    trailingSilenceMs = trailingSilenceMs,
                    introEndMs = introEndMs,
                    outroStartMs = outroStartMs,
                    isGaplessAlbum = gaplessAlbum
                )
            }.getOrElse { fallbackEntity(song, modMs, sizeBytes) }

            result
        }

    private fun decodeWindow(
        extractor: MediaExtractor,
        codec: MediaCodec,
        startUs: Long,
        channels: Int,
        origSampleRate: Int,
        maxSamplesTarget: Int
    ): FloatArray {
        val out = FloatArray(maxSamplesTarget)
        var outPos = 0
        val stride = max(1, (origSampleRate / 22050))
        val info = MediaCodec.BufferInfo()
        var eos = false
        var loops = 0

        while (outPos < maxSamplesTarget && !eos && loops < 450) {
            loops++
            val inIdx = codec.dequeueInputBuffer(2500L)
            if (inIdx >= 0) {
                val inBuf = codec.getInputBuffer(inIdx)!!
                val sz = extractor.readSampleData(inBuf, 0)
                if (sz < 0) {
                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eos = true
                } else {
                    codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 2500L)
            if (outIdx >= 0) {
                val buf = codec.getOutputBuffer(outIdx)
                if (buf != null && info.size > 0) {
                    val sb = buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    val rem = sb.remaining()
                    var i = 0
                    while (i < rem && outPos < maxSamplesTarget) {
                        var mono = 0f
                        for (c in 0 until channels) {
                            if (i + c < rem) mono += sb.get(i + c) / 32768f
                        }
                        out[outPos++] = mono / channels
                        i += channels * stride
                    }
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
        return if (outPos == maxSamplesTarget) out else out.copyOf(outPos)
    }

    private fun detectLeadingSilenceMs(samples: FloatArray, sr: Int): Long {
        val threshold = 0.008f // ~ -42 dBFS
        for (i in samples.indices) {
            if (abs(samples[i]) > threshold) {
                return ((i * 1000L) / sr).coerceIn(0L, 12_000L)
            }
        }
        return 0L
    }

    private fun detectTrailingSilenceMs(samples: FloatArray, sr: Int): Long {
        val threshold = 0.008f
        for (i in samples.indices.reversed()) {
            if (abs(samples[i]) > threshold) {
                val silentSamples = samples.size - 1 - i
                return ((silentSamples * 1000L) / sr).coerceIn(0L, 12_000L)
            }
        }
        return 0L
    }

    private fun detectIntroEndMs(samples: FloatArray, sr: Int, leadSilenceMs: Long): Long {
        val hop = sr / 10 // 100ms frames
        if (samples.size < hop * 4) return leadSilenceMs + 4000L
        val frameRms = FloatArray(samples.size / hop) { f ->
            var sum = 0f
            val base = f * hop
            for (k in 0 until hop) {
                val s = samples[base + k]
                sum += s * s
            }
            sqrt(sum / hop)
        }
        val peakRms = frameRms.maxOrNull() ?: 0.2f
        val target = peakRms * 0.48f
        val idx = frameRms.indexOfFirst { it >= target }.takeIf { it >= 0 } ?: 40
        return (idx * 100L).coerceIn(leadSilenceMs + 1000L, 16_000L)
    }

    private fun detectOutroLengthMs(samples: FloatArray, sr: Int, trailSilenceMs: Long): Long {
        val hop = sr / 10
        if (samples.size < hop * 4) return 10_000L + trailSilenceMs
        val frameRms = FloatArray(samples.size / hop) { f ->
            var sum = 0f
            val base = f * hop
            for (k in 0 until hop) {
                val s = samples[base + k]
                sum += s * s
            }
            sqrt(sum / hop)
        }
        val peakRms = frameRms.maxOrNull() ?: 0.2f
        val dropThreshold = peakRms * 0.42f
        val lastStrong = frameRms.indexOfLast { it >= dropThreshold }.takeIf { it >= 0 } ?: (frameRms.size - 40)
        val outroFrames = (frameRms.size - lastStrong).coerceIn(40, 180)
        return (outroFrames * 100L).coerceAtLeast(trailSilenceMs + 6000L)
    }

    private fun computeRmsEnergy(samples: FloatArray): Float {
        if (samples.isEmpty()) return 0.4f
        var sum = 0.0
        for (s in samples) sum += s * s
        return sqrt(sum / samples.size).toFloat().coerceIn(0.05f, 1.0f)
    }

    private fun estimateBpmAndBeatGrid(samples: FloatArray, sr: Int, leadSilenceMs: Long): Triple<Float, Long, Float> {
        val hop = 512 // ~23.2ms per frame at 22050 Hz
        val numFrames = samples.size / hop
        if (numFrames < 64) return Triple(120f, leadSilenceMs, 0.3f)

        val env = FloatArray(numFrames)
        var prevE = 0f
        for (f in 0 until numFrames) {
            var sum = 0f
            val base = f * hop
            for (k in 0 until hop) {
                val s = samples[base + k]
                sum += s * s
            }
            val e = sqrt(sum / hop)
            env[f] = max(0f, e - prevE) // positive onset flux
            prevE = e
        }

        val fps = sr.toFloat() / hop
        val minLag = (fps * 60f / 180f).roundToInt().coerceAtLeast(4)
        val maxLag = (fps * 60f / 60f).roundToInt().coerceAtMost(numFrames / 2)

        val acf = FloatArray(maxLag + 1)
        var bestLag = minLag
        var bestScore = -1f
        var totalScore = 0f
        for (lag in minLag..maxLag) {
            var sum = 0f
            val limit = numFrames - lag
            for (i in 0 until limit) {
                sum += env[i] * env[i + lag]
            }
            acf[lag] = sum / limit.coerceAtLeast(1)
            totalScore += acf[lag]
            if (acf[lag] > bestScore) {
                bestScore = acf[lag]
                bestLag = lag
            }
        }

        var bpm = (fps * 60f) / bestLag.toFloat()
        // Half / double-tempo octave correction
        if (bpm < 82f && bestLag / 2 >= minLag && acf[bestLag / 2] > bestScore * 0.72f) {
            bpm *= 2f
            bestLag /= 2
        } else if (bpm > 158f && bestLag * 2 <= maxLag && acf[bestLag * 2] > bestScore * 0.72f) {
            bpm /= 2f
            bestLag *= 2
        }

        // Beat phase offset
        var bestPhase = 0
        var bestPhaseSum = -1f
        for (p in 0 until bestLag) {
            var s = 0f
            var idx = p
            while (idx < numFrames) {
                s += env[idx]
                idx += bestLag
            }
            if (s > bestPhaseSum) {
                bestPhaseSum = s
                bestPhase = p
            }
        }

        val beatOffsetMs = leadSilenceMs + ((bestPhase * hop * 1000L) / sr)
        val avg = (totalScore / (maxLag - minLag + 1).coerceAtLeast(1)).coerceAtLeast(1e-6f)
        val conf = ((bestScore / avg - 1f) / 3f).coerceIn(0.2f, 0.98f)
        return Triple(bpm.coerceIn(60f, 180f), beatOffsetMs, conf)
    }

    private fun estimateCamelotKey(samples: FloatArray, sr: Int): String {
        if (samples.size < 4096) return "8A"
        val chroma = FloatArray(12)
        val window = minOf(samples.size, sr * 10)
        val step = 4
        for (pc in 0 until 12) {
            var magSum = 0f
            for (oct in 0..2) {
                val freq = NOTE_FREQS[pc] * (1 shl oct)
                val omega = 2.0 * PI * freq / (sr / step)
                val coeff = 2.0 * cos(omega)
                var q1 = 0.0
                var q2 = 0.0
                var i = 0
                while (i < window) {
                    val q0 = coeff * q1 - q2 + samples[i]
                    q2 = q1
                    q1 = q0
                    i += step
                }
                val mag = sqrt(q1 * q1 + q2 * q2 - q1 * q2 * coeff).toFloat()
                magSum += mag
            }
            chroma[pc] = magSum
        }

        var bestKey = "8A"
        var bestCorr = Float.NEGATIVE_INFINITY
        for (root in 0 until 12) {
            val majCorr = correlate(chroma, MAJOR_PROFILE, root)
            if (majCorr > bestCorr) {
                bestCorr = majCorr
                bestKey = MAJOR_TO_CAMELOT[root]
            }
            val minCorr = correlate(chroma, MINOR_PROFILE, root)
            if (minCorr > bestCorr) {
                bestCorr = minCorr
                bestKey = MINOR_TO_CAMELOT[root]
            }
        }
        return bestKey
    }

    private fun correlate(chroma: FloatArray, profile: FloatArray, shift: Int): Float {
        var sum = 0f
        for (i in 0 until 12) {
            sum += chroma[(i + shift) % 12] * profile[i]
        }
        return sum
    }

    fun isCamelotCompatible(k1: String, k2: String): Boolean {
        val n1 = k1.dropLast(1).toIntOrNull() ?: return false
        val l1 = k1.lastOrNull() ?: return false
        val n2 = k2.dropLast(1).toIntOrNull() ?: return false
        val l2 = k2.lastOrNull() ?: return false
        if (n1 == n2 && l1 == l2) return true
        if (n1 == n2 && l1 != l2) return true // relative major/minor
        val diff = abs(n1 - n2)
        return l1 == l2 && (diff == 1 || diff == 11)
    }

    private fun fallbackEntity(song: SongEntity, modMs: Long, sizeBytes: Long): SongAnalysisEntity {
        val dur = song.durationMs.coerceAtLeast(60_000L)
        return SongAnalysisEntity(
            songId = song.id,
            fileModifiedMs = modMs,
            fileSizeBytes = sizeBytes,
            bpm = 120f,
            beatOffsetMs = 0L,
            camelotKey = "8A",
            energy = 0.4f,
            confidence = 0.15f,
            leadingSilenceMs = 0L,
            trailingSilenceMs = 0L,
            introEndMs = 4000L,
            outroStartMs = (dur - 10_000L).coerceAtLeast(dur / 2L),
            isGaplessAlbum = false
        )
    }
}
