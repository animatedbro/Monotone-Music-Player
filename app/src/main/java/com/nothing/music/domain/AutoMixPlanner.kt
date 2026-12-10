package com.nothing.music.domain

import com.nothing.music.data.db.SongAnalysisEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.prefs.AutoMixLength
import kotlin.math.abs
import kotlin.math.roundToLong

data class PlannedTransition(
    val useAutoMix: Boolean,
    val outgoingStartMs: Long,
    val incomingEntryMs: Long,
    val durationMs: Long,
    val outgoingTargetSpeed: Float,
    val incomingInitialSpeed: Float,
    val beatMatched: Boolean,
    val useBassSwap: Boolean
)

object AutoMixPlanner {

    fun plan(
        outgoing: SongEntity,
        incoming: SongEntity,
        outAnalysis: SongAnalysisEntity?,
        inAnalysis: SongAnalysisEntity?,
        lengthPref: AutoMixLength,
        autoMixEnabled: Boolean,
        isAlbumPlayback: Boolean
    ): PlannedTransition? {
        val outDur = outgoing.durationMs
        val inDur = incoming.durationMs
        if (outDur < 60_000L || inDur < 60_000L) return null
        if (!autoMixEnabled || isAlbumPlayback) return null
        if (outAnalysis == null || inAnalysis == null) {
            // Graceful fallback to short equal-power crossfade
            val dur = 5000L
            return PlannedTransition(
                useAutoMix = false,
                outgoingStartMs = (outDur - dur).coerceAtLeast(outDur / 2L),
                incomingEntryMs = 0L,
                durationMs = dur,
                outgoingTargetSpeed = 1.0f,
                incomingInitialSpeed = 1.0f,
                beatMatched = false,
                useBassSwap = false
            )
        }
        if (outAnalysis.isGaplessAlbum || inAnalysis.isGaplessAlbum) return null

        val lowConfidence = outAnalysis.confidence < 0.25f || inAnalysis.confidence < 0.25f
        val bpmRatio = inAnalysis.bpm / outAnalysis.bpm.coerceAtLeast(60f)
        val bpmWithin8Pct = abs(1f - bpmRatio) <= 0.08f
        val keyCompatible = AutoMixAnalyzer.isCamelotCompatible(outAnalysis.camelotKey, inAnalysis.camelotKey)
        val beatMatched = !lowConfidence && bpmWithin8Pct

        val baseDurMs = when (lengthPref) {
            AutoMixLength.SHORT -> 6000L
            AutoMixLength.LONG -> 13_000L
            AutoMixLength.AUTO -> when {
                beatMatched && keyCompatible -> 12_000L
                beatMatched -> 9000L
                else -> 6500L
            }
        }

        // Snap outgoing transition start to a beat boundary near outroStartMs
        val outBeatPeriod = (60_000f / outAnalysis.bpm.coerceIn(60f, 180f)).roundToLong().coerceAtLeast(250L)
        val latestOutStart = (outDur - outAnalysis.trailingSilenceMs - baseDurMs).coerceAtLeast(outDur / 2L)
        val idealOutStart = outAnalysis.outroStartMs.coerceAtMost(latestOutStart)
        val outBeats = ((idealOutStart - outAnalysis.beatOffsetMs).coerceAtLeast(0L) / outBeatPeriod)
        val snappedOutStart = (outAnalysis.beatOffsetMs + outBeats * outBeatPeriod)
            .coerceIn(outDur / 2L, latestOutStart)

        // Snap incoming entry point to a beat boundary near leadingSilenceMs / introEndMs
        val inBeatPeriod = (60_000f / inAnalysis.bpm.coerceIn(60f, 180f)).roundToLong().coerceAtLeast(250L)
        val rawEntry = inAnalysis.leadingSilenceMs.coerceAtMost(inAnalysis.introEndMs)
        val inBeats = ((rawEntry - inAnalysis.beatOffsetMs).coerceAtLeast(0L) / inBeatPeriod)
        val snappedInEntry = (inAnalysis.beatOffsetMs + inBeats * inBeatPeriod)
            .coerceIn(0L, minOf(12_000L, inDur / 4L))

        val (outSpeed, inSpeed) = if (beatMatched) {
            val sharedBpm = (outAnalysis.bpm + inAnalysis.bpm) / 2f
            val os = (sharedBpm / outAnalysis.bpm).coerceIn(0.92f, 1.08f)
            val ins = (sharedBpm / inAnalysis.bpm).coerceIn(0.92f, 1.08f)
            os to ins
        } else {
            1.0f to 1.0f
        }

        return PlannedTransition(
            useAutoMix = beatMatched,
            outgoingStartMs = snappedOutStart,
            incomingEntryMs = snappedInEntry,
            durationMs = baseDurMs,
            outgoingTargetSpeed = outSpeed,
            incomingInitialSpeed = inSpeed,
            beatMatched = beatMatched,
            useBassSwap = beatMatched
        )
    }
}
