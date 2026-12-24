package com.ayoub.baclimits.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val speedFracPerSec: Float,
    val swayAmpFrac: Float,
    val swayFreq: Float,
    val phase: Float,
    val alpha: Float
)

/**
 * Lightweight, non-blocking ambient snowfall overlay across the whole app.
 * Consumes zero CPU/GPU when disabled (not composed).
 */
@Composable
fun SnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 42
) {
    val flakes = remember(flakeCount) {
        val rng = Random(20261224)
        List(flakeCount) {
            val depth = rng.nextFloat() // 0 = far/slow, 1 = near/slightly larger
            Snowflake(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusDp = 1.1f + depth * 2.1f,
                speedFracPerSec = 0.022f + depth * 0.048f,
                swayAmpFrac = 0.008f + depth * 0.018f,
                swayFreq = 0.45f + rng.nextFloat() * 0.85f,
                phase = rng.nextFloat() * 6.28318f,
                alpha = 0.14f + depth * 0.30f
            )
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec += dt
                }
                lastNs = nowNs
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = timeSec
        flakes.forEach { f ->
            val y = ((f.yFrac + t * f.speedFracPerSec) % 1.04f) - 0.02f
            val x = (f.xFrac + sin(t * f.swayFreq + f.phase) * f.swayAmpFrac)
            val cx = ((x % 1f) + 1f) % 1f * w
            val cy = y * h
            drawCircle(
                color = Color.White.copy(alpha = f.alpha),
                radius = f.radiusDp.dp.toPx(),
                center = Offset(cx, cy)
            )
        }
    }
}
