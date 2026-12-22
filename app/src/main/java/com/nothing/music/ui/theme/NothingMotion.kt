package com.nothing.music.ui.theme

import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Centralized Swiss / Nothing OS motion vocabulary for Monotone.
 * Personality: Engineered, Tactile, Beat-Synced.
 */
object NothingMotion {
    // 1 signature easing curve for 80% of UI entrances & settles
    val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    // Crisp exit curve (65-75% of entrance duration)
    val EaseInSharp = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    // Smooth on-screen state transitions
    val EaseInOutSmooth = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

    // 3-tier duration scale
    const val MICRO_MS = 85
    const val CONTROL_MS = 140
    const val CONTROL_EXIT_MS = 100
    const val SCREEN_MS = 220
    const val SCREEN_EXIT_MS = 150

    val TactilePressSpring = spring<Float>(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessHigh
    )

    val SnappyControlSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = Spring.StiffnessMedium
    )

    val GentleSettleSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = Spring.StiffnessLow
    )

    val PopHeartSpring = spring<Float>(
        dampingRatio = 0.45f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> enterTween(durationMs: Int = CONTROL_MS) =
        tween<T>(durationMillis = durationMs, easing = EaseOutExpo)

    fun <T> exitTween(durationMs: Int = CONTROL_EXIT_MS) =
        tween<T>(durationMillis = durationMs, easing = EaseInSharp)

    /**
     * Converts track BPM into a clean beat-synced cycle duration (ms)
     * clamped to keep visuals calm and readable.
     */
    fun beatCycleMs(bpm: Float, beatsPerCycle: Float = 2f): Int {
        val safeBpm = bpm.coerceIn(60f, 190f)
        val msPerBeat = 60_000f / safeBpm
        return (msPerBeat * beatsPerCycle).toInt().coerceIn(550, 2600)
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Draw-phase tactile press modifier (scale applied inside graphicsLayer to avoid recomposition).
 */
fun Modifier.tactilePress(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = NothingMotion.TactilePressSpring,
        label = "tactilePressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Composable helper returning a lightweight tactile haptic callback
 * using Compose's LocalHapticFeedback API.
 */
@Composable
fun rememberTactileHaptic(strong: Boolean = false): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic, strong) {
        {
            haptic.performHapticFeedback(
                if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }
}

/**
 * Drop-in predictive back handler wrapper using AndroidX PredictiveBackHandler
 * with safe CancellationException handling when the user cancels a back swipe.
 */
@Composable
fun MonotonePredictiveBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit
) {
    PredictiveBackHandler(enabled = enabled) { progress ->
        try {
            progress.collect { /* system predictive back preview active */ }
            onBack()
        } catch (_: CancellationException) {
            // User aborted the back gesture; stay on the current screen.
        }
    }
}
