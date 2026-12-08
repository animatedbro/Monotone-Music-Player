package com.nothing.music.domain

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sqrt

data class TrackTraits(
    val bpm: Float,
    val energy: Float,          // 0f..1f
    val rhythmSteadiness: Float,// 0f..1f (high = steady dance/electronic beat)
    val outroTrimMs: Long       // trailing silence/dead-air to trim
)

enum class AutoMixMove {
    BEAT_MATCH,   // steady beat + compatible tempo -> time-stretch + reverb blend
    FILTER_FADE,  // upbeat/moderate -> filter + smooth fade + silence trim
    BACK_OFF      // sudden ending / ballad / mismatched -> minimal clean fade
}

data class AutoMixPlan(
    val move: AutoMixMove,
    val transitionWindowMs: Long,
    val targetSpeedRatio: Float,
    val outroTrimMs: Long
)

object AutoMixAnalyzer {
    private val cache = ConcurrentHashMap<String, TrackTraits>()

    suspend fun analyzeTrack(context: Context, uriString: String, durationMs: Long): TrackTraits =
        withContext(Dispatchers.IO) {
            cache[uriString]?.let { return@withContext it }

            val traits = runCatching {
                val extractor = MediaExtractor()
                extractor.setDataSource(context, Uri.parse(uriString), null)
                var audioTrackIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        format = fmt
                        break
                    }
                }
                if (audioTrackIdx < 0 || format == null) {
                    extractor.release()
                    return@runCatching fallbackTraits()
                }

                extractor.selectTrack(audioTrackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: "audio/mpeg"
                val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

                // Sample ~16s near the middle for BPM & rhythm steadiness
                val midUs = (durationMs.coerceAtLeast(20_000L) * 400L)
                extractor.seekTo(midUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                val codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val energies = ArrayList<Float>(512)
                val bufInfo = MediaCodec.BufferInfo()
                var decodedFrames = 0
                val maxFrames = 320

                while (decodedFrames < maxFrames) {
                    val inIdx = codec.dequeueInputBuffer(5000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            break
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(bufInfo, 5000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufInfo.size > 0) {
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            var sumSq = 0.0
                            val count = shortBuf.remaining()
                            var i = 0
                            while (i < count) {
                                val s = shortBuf.get(i) / 32768.0
                                sumSq += s * s
                                i += channels
                            }
                            val n = (count / channels).coerceAtLeast(1)
                            energies.add(sqrt(sumSq / n).toFloat())
                            decodedFrames++
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }

                // Quick outro silence probe (last 6 seconds)
                var outroTrimMs = 0L
                if (durationMs > 12_000L) {
                    extractor.seekTo((durationMs - 6000L) * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    var quietChunks = 0
                    var totalChunks = 0
                    while (totalChunks < 80) {
                        val inIdx = codec.dequeueInputBuffer(3000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sz = extractor.readSampleData(inBuf, 0)
                            if (sz < 0) break
                            codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                        val outIdx = codec.dequeueOutputBuffer(bufInfo, 3000L)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufInfo.size > 0) {
                                val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                var peak = 0
                                for (k in 0 until sb.remaining() step channels) {
                                    val v = abs(sb.get(k).toInt())
                                    if (v > peak) peak = v
                                }
                                if (peak < 500) quietChunks++ else quietChunks = 0
                                totalChunks++
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                        }
                    }
                    outroTrimMs = (quietChunks * 55L).coerceIn(0L, 4000L)
                }

                runCatching { codec.stop(); codec.release() }
                runCatching { extractor.release() }

                computeTraitsFromEnergies(energies, sampleRate, outroTrimMs)
            }.getOrElse { fallbackTraits() }

            cache[uriString] = traits
            traits
        }

    private fun computeTraitsFromEnergies(energies: List<Float>, sampleRate: Int, outroTrimMs: Long): TrackTraits {
        if (energies.size < 16) return fallbackTraits()
        val avgEnergy = energies.average().toFloat().coerceIn(0f, 1f)
        var peaks = 0
        for (i in 1 until energies.lastIndex) {
            if (energies[i] > avgEnergy * 1.25f && energies[i] > energies[i - 1] && energies[i] > energies[i + 1]) {
                peaks++
            }
        }
        val approxSec = (energies.size * 1024f / sampleRate.coerceAtLeast(16000)).coerceAtLeast(2f)
        val rawBpm = ((peaks / approxSec) * 60f).coerceIn(70f, 175f)
        val variance = energies.map { (it - avgEnergy) * (it - avgEnergy) }.average().toFloat()
        val steadiness = (1f - (variance * 12f)).coerceIn(0.1f, 0.95f)
        return TrackTraits(rawBpm, avgEnergy, steadiness, outroTrimMs)
    }

    private fun fallbackTraits() = TrackTraits(bpm = 118f, energy = 0.45f, rhythmSteadiness = 0.5f, outroTrimMs = 0L)

    fun planTransition(outgoing: TrackTraits, incoming: TrackTraits): AutoMixPlan {
        val ratio = (incoming.bpm / outgoing.bpm.coerceAtLeast(60f))
        val bpmDiff = abs(1f - ratio)
        return when {
            outgoing.rhythmSteadiness >= 0.55f && incoming.rhythmSteadiness >= 0.55f && bpmDiff <= 0.16f -> {
                AutoMixPlan(
                    move = AutoMixMove.BEAT_MATCH,
                    transitionWindowMs = 6500L,
                    targetSpeedRatio = ratio.coerceIn(0.90f, 1.12f),
                    outroTrimMs = outgoing.outroTrimMs
                )
            }
            outgoing.energy >= 0.25f && incoming.energy >= 0.25f -> {
                AutoMixPlan(
                    move = AutoMixMove.FILTER_FADE,
                    transitionWindowMs = 4200L,
                    targetSpeedRatio = 1.0f,
                    outroTrimMs = outgoing.outroTrimMs
                )
            }
            else -> {
                // Back off on sudden endings, dramatic pauses, or mismatched quiet styles
                AutoMixPlan(
                    move = AutoMixMove.BACK_OFF,
                    transitionWindowMs = 1200L,
                    targetSpeedRatio = 1.0f,
                    outroTrimMs = 0L
                )
            }
        }
    }
}
